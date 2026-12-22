package dev.stormheart;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Stormheart.ID)
public final class Stormheart {
    public static final String ID = "stormheart";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredItem<HeartItem> HEART = ITEMS.registerItem("heart", HeartItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    public Stormheart(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener(StormSignal::register);
        bus.addListener(Stormheart::addToTab);
        NeoForge.EVENT_BUS.addListener(Stormheart::tick);
    }

    public static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(ID, name);
    }

    private static void addToTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) event.accept(HEART);
    }

    private static void tick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (!player.isSpectator() && player.isAlive()) HeartItem.tick(player);
        }
    }
}
