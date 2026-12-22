package dev.stormheart.test;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import dev.stormheart.Stormheart;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.joml.Matrix4f;

/** Only used by the isolated -PstaffCheck client, never included in the mod jar. */
@EventBusSubscriber(modid=Stormheart.ID,value=Dist.CLIENT)
public final class StaffCheck {
    private static int frames;
    private static final int[] colors={0xff76ebff,0xffffce67,0xffdf9aff};
    private static final String[] names={"РАЗРЯД","ВЗЛЁТ","ВИХРЬ"};

    private static ItemStack staff(int i) {
        ItemStack s = new ItemStack(Stormheart.HEART.get());
        s.set(DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(i));
        return s;
    }

    private static void save(Minecraft mc,String file) {
        try (var image=Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(mc.gameDirectory.toPath().resolve(file+".png"));
            System.out.println("STAFF RENDER OK "+file);
        } catch(IOException problem) {
            throw new UncheckedIOException(problem);
        }
    }

    @SubscribeEvent public static void render(ScreenEvent.Render.Post event) {
        if (!Boolean.getBoolean("stormheart.staffCheck")) return;
        var mc=Minecraft.getInstance();
        if(mc.getOverlay()!=null || ++frames<10) return;
        GuiGraphics g=event.getGuiGraphics();
        int w=g.guiWidth(),h=g.guiHeight();
        g.flush();
        RenderSystem.clear(256,Minecraft.ON_OSX);
        g.fillGradient(0,0,w,h,0xff12192d,0xff060915);
        for(int i=0;i<3;i++){
            int x=(2*i+1)*w/6;
            int tint=colors[i];
            g.fillGradient(x-w/6,0,x+w/6,h*2/3,tint&0xffffff|0x12000000,0x00000000);
            if(i!=0)g.fill(i*w/3,h/14,i*w/3+1,h-h/14,0x19486a91);
            g.pose().pushPose();
            g.pose().translate(x,h-42,0);
            g.pose().scale(1.5f,1.5f,1);
            g.drawCenteredString(mc.font,names[i],0,0,tint);
            g.pose().popPose();
        }
        g.flush();
        RenderSystem.clear(256,Minecraft.ON_OSX);
        if(frames<44){
            for(int i=0;i<3;i++){
                var ps=g.pose();
                ps.pushPose();
                ps.translate((i*2+1)*w/6.0,h*.47,230);
                float a=h*.665f;
                ps.scale(a,-a,a);
                ps.mulPose(Axis.ZP.rotationDegrees(24));
                mc.getItemRenderer().renderStatic(staff(i),ItemDisplayContext.GUI,15728880,
                        OverlayTexture.NO_OVERLAY,ps,g.bufferSource(),null,0);
                ps.popPose();
                g.flush();
            }
            if (frames==12 || frames==42) save(mc,"modes"+frames);
        } else {
            g.fillGradient(0,0,w,h,0xff3d5774,0xff161e2a);
            g.flush();
            var ps=g.pose();
            ps.pushPose();
            ps.translate(w*.26,h*.47,0);
            ps.scale(h*.034f,h*.034f,1);
            g.renderFakeItem(staff(0),-8,-8);
            ps.popPose();
            g.renderFakeItem(staff(0),w/4,h-34);
            g.flush();
            var mv=RenderSystem.getModelViewStack();
            RenderSystem.backupProjectionMatrix();
            mv.pushMatrix().identity();
            RenderSystem.applyModelViewMatrix();
            try {
                RenderSystem.clear(256,Minecraft.ON_OSX);
                RenderSystem.setProjectionMatrix(new Matrix4f().perspective((float)Math.toRadians(70),
                        (float)mc.getWindow().getWidth()/mc.getWindow().getHeight(),.05f,256f),VertexSorting.DISTANCE_TO_ORIGIN);
                var hand=new PoseStack();
                hand.translate(.56f,-.52f,-.72f);
                mc.getItemRenderer().renderStatic(staff(0),ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                        15728880,OverlayTexture.NO_OVERLAY,hand,g.bufferSource(),null,0);
                g.bufferSource().endBatch();
            } finally {
                mv.popMatrix();
                RenderSystem.applyModelViewMatrix();
                RenderSystem.restoreProjectionMatrix();
            }
            if (frames==55) {
                save(mc,"hand");
                mc.stop();
            }
        }
    }
}
