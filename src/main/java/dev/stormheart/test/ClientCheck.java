package dev.stormheart.test;

import dev.stormheart.Stormheart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Optional smoke test, never packaged. Run with Gradle runClient -PcheckClient. */
@EventBusSubscriber(modid = Stormheart.ID, value = Dist.CLIENT)
public final class ClientCheck {
    private static int ticks;
    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("stormheart.checkClient")) return;
        var mc = Minecraft.getInstance();
        if (mc.getOverlay() != null || mc.screen == null || ++ticks != 20) return;
        ItemStack stack = new ItemStack(Stormheart.HEART.get());
        var model = mc.getItemRenderer().getModel(stack, null, null, 0);
        if (model == mc.getModelManager().getMissingModel()
                || !model.getParticleIcon().contents().name().equals(Stormheart.id("item/heart"))
                || !I18n.exists("item.stormheart.heart") || !I18n.exists("hud.stormheart.ready")) {
            throw new IllegalStateException("Stormheart model, sprite or language file not loaded");
        }
        String language = mc.getLanguageManager().getSelected();
        if ("ru_ru".equals(language) && !"Сердце грозы".equals(stack.getHoverName().getString())) {
            throw new IllegalStateException("Russian staff name was not resolved");
        }
        System.out.println("STORMHEART CLIENT OK: " + mc.screen.getClass().getSimpleName()
                + " / " + language + " / " + model.getParticleIcon().contents().name());
        mc.stop();
    }
}
