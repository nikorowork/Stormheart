package dev.stormheart.test;

import dev.stormheart.HeartItem;
import dev.stormheart.Stormheart;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.List;

/** Executed only by the development environment. Excluded from the distribution jar. */
@GameTestHolder(Stormheart.ID)
@PrefixGameTestTemplate(false)
public final class StormTests {
    private static final String ROOM = "test_arena";
    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        BlockPos pos = h.absolutePos(new BlockPos(5, 2, 2));
        p.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 0F, 0F);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Stormheart.HEART.get()));
        return p;
    }

    private static void use(ServerPlayer p, boolean shift) {
        p.setShiftKeyDown(shift);
        Stormheart.HEART.get().use(p.level(), p, InteractionHand.MAIN_HAND);
        p.setShiftKeyDown(false);
    }

    @GameTest(template = ROOM)
    public static void attunement(GameTestHelper h) {
        ServerPlayer p = player(h);
        var held = p.getMainHandItem();
        h.assertTrue(HeartItem.colorMode(held) == 0, "Existing plain staff should start blue");
        use(p, true);
        h.assertTrue(HeartItem.colorMode(held.copy()) == 1, "Lift should be gold");
        h.runAfterDelay(7, () -> {
            use(p, true);
            h.assertTrue(HeartItem.colorMode(held.copy()) == 2, "Vortex should be purple");
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Stormheart.HEART.get()));
        });
        h.runAfterDelay(19, () -> {
            h.assertTrue(HeartItem.colorMode(p.getOffhandItem()) == 2, "Off-hand staff should match");
            use(p, true);
            h.assertTrue(HeartItem.colorMode(p.getMainHandItem()) == 0, "Arc should be blue again");
            h.succeed();
        });
    }

    @GameTest(template = ROOM)
    public static void recipe(GameTestHelper h) {
        var input = CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, new ItemStack(Items.AMETHYST_SHARD), ItemStack.EMPTY,
                new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.LIGHTNING_ROD), new ItemStack(Items.COPPER_INGOT),
                ItemStack.EMPTY, new ItemStack(Items.STICK), ItemStack.EMPTY));
        var recipe = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel());
        h.assertTrue(recipe.isPresent(), "Missing shaped recipe");
        var result = recipe.orElseThrow().value().assemble(input, h.getLevel().registryAccess());
        h.assertTrue(result.is(Stormheart.HEART.get()) && result.getCount() == 1, "Wrong crafting output");
        var advancements = h.getLevel().getServer().getAdvancements();
        for (var name : List.of("recipe", "heart", "master")) {
            h.assertTrue(advancements.get(Stormheart.id(name)) != null, "Missing advancement " + name);
        }
        for (var name : List.of("give", "welcome", "master")) {
            h.assertTrue(h.getLevel().getServer().getFunctions().get(Stormheart.id(name)).isPresent(), "Missing function " + name);
        }
        h.succeed();
    }

    @GameTest(template = ROOM)
    public static void chain(GameTestHelper h) {
        ServerPlayer p = player(h);
        var first = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 2, 5);
        var second = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 7, 2, 5);
        var third = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 9, 2, 5);
        var fourth = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 9, 2, 8);
        var animal = h.spawnWithNoFreeWill(EntityType.COW, 6, 2, 4);
        use(p, false);
        h.assertTrue(first.getHealth() == 11, "First target must take 9 damage, got " + first.getHealth());
        h.assertTrue(second.getHealth() == 15 && third.getHealth() == 15, "Arc did not hit two secondary targets");
        h.assertTrue(fourth.getHealth() == 20 && animal.getHealth() == 10, "Stray arc");
        h.assertTrue(HeartItem.remaining(p, HeartItem.Power.BOLT) == 60, "Bolt cooldown");
        h.succeed();
    }

    @GameTest(template = ROOM)
    public static void wall(GameTestHelper h) {
        ServerPlayer p = player(h);
        h.setBlock(5, 3, 4, Blocks.STONE);
        h.setBlock(5, 2, 4, Blocks.STONE);
        var zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 2, 6);
        use(p, false);
        h.assertTrue(zombie.getHealth() == 20, "Bolt hit a mob behind a wall");
        h.assertTrue(HeartItem.remaining(p, HeartItem.Power.BOLT) == 0, "Miss consumed cooldown");
        use(p, true);
        use(p, false);
        h.assertTrue(zombie.getHealth() == 20, "Lift hit a mob behind a wall");
        h.assertBlockPresent(Blocks.STONE, new BlockPos(5, 2, 4));
        h.succeed();
    }

    @GameTest(template = ROOM, timeoutTicks = 200)
    public static void powers(GameTestHelper h) {
        ServerPlayer p = player(h);
        var master = h.getLevel().getServer().getAdvancements().get(Stormheart.id("master"));
        h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 2, 8);
        use(p, false);
        h.runAfterDelay(5, () -> {
            long left = HeartItem.remaining(p, HeartItem.Power.BOLT);
            use(p, false);
            h.assertTrue(HeartItem.remaining(p, HeartItem.Power.BOLT) == left, "Cooldown bypassed");
            use(p, true);
        });
        h.runAfterDelay(12, () -> {
            use(p, false);
            h.assertTrue(p.hasEffect(MobEffects.LEVITATION) && p.hasEffect(MobEffects.SLOW_FALLING), "Lift or slow fall missing");
            h.assertTrue(p.getEffect(MobEffects.LEVITATION).getDuration() == 40 && p.getEffect(MobEffects.SLOW_FALLING).getDuration() == 200, "Wrong air time");
            h.assertTrue(HeartItem.remaining(p, HeartItem.Power.LIFT) == 200, "Lift cooldown");
        });
        h.runAfterDelay(18, () -> use(p, true));
        h.runAfterDelay(25, () -> {
            var z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 10, 2, 2);
            z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(40);
            z.setHealth(40);
            var pig = h.spawnWithNoFreeWill(EntityType.PIG, 4, 2, 3);
            use(p, false);
            h.assertTrue(p.hasEffect(MobEffects.DAMAGE_RESISTANCE) && p.hasEffect(MobEffects.REGENERATION), "Missing defenses");
            h.assertTrue(z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && z.getHealth() == 37, "Initial vortex pulse");
            h.assertTrue(p.getEffect(MobEffects.REGENERATION).getDuration() == 160, "Vortex duration");
            h.assertTrue(pig.getHealth() == pig.getMaxHealth(), "Vortex hit a pig");
            h.assertTrue(p.getAdvancements().getOrStartProgress(master).isDone(), "Mastery not awarded");
            h.assertTrue(HeartItem.remaining(p, HeartItem.Power.VORTEX) == 240, "Mastery bonus not applied");
            z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            h.runAfterDelay(164, () -> {
                h.assertTrue(z.getHealth() == 16, "Expected eight pulses, mob health is " + z.getHealth() + " distance " + z.distanceTo(p));
                h.assertTrue(HeartItem.remaining(p, HeartItem.Power.BOLT) == 0, "Cooldown did not expire independently");
                h.succeed();
            });
        });
    }

    @GameTest(template = ROOM)
    public static void partialCover(GameTestHelper h) {
        var p = player(h);
        h.setBlock(5, 2, 5, Blocks.STONE);
        var mob = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 2, 6);
        use(p, false);
        h.assertTrue(mob.getHealth() == 11, "Visible head behind low cover was missed");
        h.succeed();
    }

    @GameTest(template = ROOM)
    public static void combo(GameTestHelper h) {
        var p = player(h);
        var mob = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 2, 5);
        mob.hurt(p.damageSources().indirectMagic(p,p), 1);
        use(p, false);
        h.assertTrue(mob.getHealth() == 10, "Vanilla damage cooldown reduced bolt");
        use(p, true);
        use(p, false);
        h.assertTrue(mob.getHealth() == 3, "Immediate lift after switching failed");
        h.succeed();
    }

    @GameTest(template = ROOM)
    public static void delayedArc(GameTestHelper h) {
        var p = player(h);
        var z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 2, 7);
        z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        use(p, false);
        h.assertTrue(z.getEffect(MobEffects.GLOWING).getDuration() == 80, "Wrong glow duration");
        h.runAfterDelay(21, () -> h.assertTrue(z.getHealth() == 9, "First echo"));
        h.runAfterDelay(43, () -> {
            h.assertTrue(z.getHealth() == 7, "Second echo");
            h.succeed();
        });
    }

    @GameTest(template = ROOM)
    public static void liftDamage(GameTestHelper h) {
        var p = player(h);
        var z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 2, 6);
        z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        var sheep = h.spawnWithNoFreeWill(EntityType.SHEEP, 6, 2, 3);
        use(p, true);
        use(p, false);
        h.assertTrue(z.getHealth() == 13, "Missing launch damage");
        h.runAfterDelay(43, () -> {
            h.assertTrue(z.getHealth() == 7, "Lift should hit three times");
            h.assertTrue(sheep.getHealth() == sheep.getMaxHealth(), "Sheep hurt");
            h.succeed();
        });
    }

    @GameTest(template = ROOM)
    public static void airborneVortex(GameTestHelper h) {
        var p = player(h);
        var z = h.spawnWithNoFreeWill(EntityType.HUSK, 5, 2, 5);
        var far = h.spawnWithNoFreeWill(EntityType.HUSK, 5, 2, 9);
        use(p, true);
        h.runAfterDelay(7, () -> {
            p.moveTo(p.getX(), p.getY() + 9.0, p.getZ(), 0, 0);
            use(p, true);
            use(p, false);
            h.assertTrue(z.getHealth() == 17 && far.getHealth() == 20, "Wrong airborne reach: " + z.getHealth() + " / " + far.getHealth());
            h.succeed();
        });
    }
}
