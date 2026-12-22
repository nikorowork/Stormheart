package dev.stormheart;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class HeartItem extends Item {
    private static final String MODE = "mode", SWITCH = "switch", NOTICE = "notice";
    private static final String PERSIST = "stormheart_state";

    public enum Power {
        BOLT("bolt", 60, ChatFormatting.AQUA),
        LIFT("lift", 200, ChatFormatting.GOLD),
        VORTEX("vortex", 300, ChatFormatting.LIGHT_PURPLE);

        final String key;
        final int cooldown;
        final ChatFormatting color;
        private static final Power[] ALL = values();

        Power(String name, int cooldown, ChatFormatting color) {
            this.key = name;
            this.cooldown = cooldown;
            this.color = color;
        }

        static Power selected(CompoundTag state) {
            return ALL[Math.floorMod(state.getInt(MODE), ALL.length)];
        }

        Power next() { return ALL[(ordinal() + 1) % ALL.length]; }
        MutableComponent label() { return Component.translatable("power.stormheart." + key).withStyle(color); }
        String readyKey() { return "ready_" + key; }
    }

    public HeartItem(Properties properties) { super(properties); }

    /** The server owns the mode. Store a visual hint on the stack for other players and item frames. */
    public static int colorMode(ItemStack stack) {
        return Math.floorMod(stack.getOrDefault(DataComponents.CUSTOM_MODEL_DATA, CustomModelData.DEFAULT).value(), 3);
    }

    private static void attune(ItemStack stack, Power power) {
        if (stack.is(Stormheart.HEART.get()) && colorMode(stack) != power.ordinal()) {
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(power.ordinal()));
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tip.stormheart.use").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tip.stormheart.switch").withStyle(ChatFormatting.YELLOW));
        for (Power power : Power.ALL) {
            lines.add(Component.translatable("tip.stormheart." + power.key, power.cooldown / 20)
                    .withStyle(power.color));
        }
        lines.add(Component.translatable("tip.stormheart.master").withStyle(ChatFormatting.GRAY));
    }

    // NeoForge copies this subtag on respawn. Duplicate wands share cooldowns.
    private static CompoundTag state(ServerPlayer player, boolean create) {
        CompoundTag root = player.getPersistentData();
        if (!create && !root.contains(Player.PERSISTED_NBT_TAG)) return null;
        CompoundTag saved = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (saved.contains(PERSIST)) return saved.getCompound(PERSIST);
        if (!create) return null;
        CompoundTag data = new CompoundTag();
        saved.put(PERSIST, data);
        root.put(Player.PERSISTED_NBT_TAG, saved);
        return data;
    }

    public static long remaining(ServerPlayer player, Power power) {
        CompoundTag data = state(player, false);
        return data == null ? 0 : Math.max(0, data.getLong(power.readyKey()) - player.level().getGameTime());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (user.isSpectator()) return InteractionResultHolder.pass(stack);
        if (user instanceof ServerPlayer player) {
            long now = level.getGameTime();
            CompoundTag data = state(player, true);
            Power power = Power.selected(data);
            if (player.isShiftKeyDown()) {
                if (data.getLong(SWITCH) > now) return InteractionResultHolder.fail(stack);
                power = power.next();
                data.putInt(MODE, power.ordinal());
                attune(stack, power);
                data.putLong(SWITCH, now + 6);
                data.remove(NOTICE);
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                        SoundSource.PLAYERS, 0.8F, 1.3F + power.ordinal() * 0.25F);
            } else if (remaining(player, power) == 0) {
                data.remove(NOTICE);
                switch (power) {
                    case BOLT -> {
                        int hits = StormMagic.bolt(player);
                        data.putLong(NOTICE, now + 19);
                        if (hits == 0) {
                            player.displayClientMessage(Component.translatable("hud.stormheart.miss")
                                    .withStyle(ChatFormatting.YELLOW), true);
                            return InteractionResultHolder.fail(stack);
                        }
                        player.displayClientMessage(Component.translatable("hud.stormheart.hit", hits)
                                .withStyle(ChatFormatting.AQUA), true);
                    }
                    case LIFT -> StormMagic.lift(player);
                    case VORTEX -> StormMagic.vortex(player);
                }
                AdvancementHolder mastery = player.serverLevel().getServer()
                        .getAdvancements().get(Stormheart.id("master"));
                boolean mastered = false;
                if (mastery != null) {
                    var awards = player.getAdvancements();
                    awards.award(mastery, power.key);
                    mastered = awards.getOrStartProgress(mastery).isDone();
                }
                data.putLong(power.readyKey(), now + (mastered ? power.cooldown * 4 / 5 : power.cooldown));
            }
            if (data.getLong(NOTICE) <= now) showStatus(player, power);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    static void tick(ServerPlayer player) {
        long now = player.level().getGameTime();
        CompoundTag data = state(player, false);
        StormMagic.tick(player);
        if (data != null && data.getLong(NOTICE) > now) return;
        if (now % 10 == 0 && (player.getMainHandItem().is(Stormheart.HEART.get())
                || player.getOffhandItem().is(Stormheart.HEART.get()))) {
            Power selected = data == null ? Power.BOLT : Power.selected(data);
            attune(player.getMainHandItem(), selected);
            attune(player.getOffhandItem(), selected);
            showStatus(player, selected);
        }
    }

    private static void showStatus(ServerPlayer player, Power power) {
        long ticks = remaining(player, power);
        MutableComponent status = ticks == 0
                ? Component.translatable("hud.stormheart.ready").withStyle(ChatFormatting.GREEN)
                : Component.translatable("hud.stormheart.wait", (ticks + 19) / 20).withStyle(ChatFormatting.YELLOW);
        long left = StormMagic.vortexLeft(player);
        MutableComponent wind = left > 0 ? Component.translatable("hud.stormheart.active", (left+19)/20)
                .withStyle(ChatFormatting.LIGHT_PURPLE).append("  •  ") : Component.empty();
        player.displayClientMessage(wind.append(Component.literal("✦ ").withStyle(power.color))
                .append(power.label()).append("  ").append(status)
                .append(Component.translatable("hud.stormheart.next", power.next().label())
                        .withStyle(ChatFormatting.GRAY)), true);
    }
}
