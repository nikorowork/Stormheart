package dev.stormheart.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.stormheart.HeartItem;
import dev.stormheart.Stormheart;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static dev.stormheart.client.StaffMesh.*;

public final class StaffRenderer extends BlockEntityWithoutLevelRenderer {
    static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private StaffRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new StaffRenderer();
                return renderer;
            }
        }, Stormheart.HEART.get());
    }

    private static RenderType layer(String name,boolean aura) {
        return RenderType.create("stormheart_"+name,DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS,65536, false,false,
                RenderType.CompositeState.builder()
                .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                .setCullState(RenderStateShard.NO_CULL)
                .setTransparencyState(aura ? RenderStateShard.LIGHTNING_TRANSPARENCY : RenderStateShard.NO_TRANSPARENCY)
                .setWriteMaskState(aura ? RenderStateShard.COLOR_WRITE : RenderStateShard.COLOR_DEPTH_WRITE)
                .createCompositeState(false));
    }
    private static final RenderType SOLID=layer("staff",false), AURA=layer("glow",true);
    private final StaffMesh[] bodies=new StaffMesh[3], gems=new StaffMesh[3];

    private StaffRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());
        for(int i=0;i<3;i++){
            bodies[i] = body(PALETTES[i]);
            gems[i] = jewel(PALETTES[i]);
        }
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        int mode=HeartItem.colorMode(stack);
        var mc=Minecraft.getInstance();
        double time=mc.level==null ? (Util.getMillis()%600000)*.001
                : (mc.level.getGameTime()%120000 + mc.getTimer().getGameTimeDeltaPartialTick(false))*.05;
        boolean compact=context==ItemDisplayContext.GUI || context==ItemDisplayContext.FIXED
                || context==ItemDisplayContext.GROUND;
        pose.pushPose();
        pose.translate(.5,.5,.5);
        pose.scale(.0625F,.0625F,.0625F);
        if (compact) pose.translate(0,-4.2,0);
        var base=buffers.getBuffer(SOLID);
        bodies[mode].draw(base,pose.last().pose());
        double hover = HEART+.28*Math.sin(time*2.8);
        crystal(base,pose,mode,new Vec3(0,hover,0),1,1,time);
        crystal(base,pose,mode,new Vec3(0,22.74+.18*Math.sin(time*2.8+.9),0),.29,.22,-time);
        for(int i=0;i<3;i++) {
            double theta=time*1.33+i*TAU/3;
            crystal(base,pose,mode,satellite(theta),.18,.165,theta);
        }
        var pen = new Aura(buffers.getBuffer(AURA),pose.last().pose(),PALETTES[mode]);
        pen.draw(time,hover,compact,mode);
        pose.popPose();
    }

    private static Vec3 satellite(double theta) {
        return new Vec3(3.32*Math.cos(theta),HEART+1.29*Math.sin(theta+.55),2.96*Math.sin(theta));
    }
    private void crystal(VertexConsumer out,PoseStack pose,int mode,Vec3 center,double w,double h,double t) {
        pose.pushPose();
        pose.translate(center.x,center.y,center.z);
        pose.mulPose(Axis.YP.rotation((float)((1.2*t)%TAU)));
        pose.scale((float)w,(float)h,(float)w);
        gems[mode].draw(out,pose.last().pose());
        pose.popPose();
    }

    private static final class Aura {
        private final VertexConsumer out;
        private final Matrix4f matrix;
        private final int[] gem;
        private final Vec3 right,up,normal;

        Aura(VertexConsumer out,Matrix4f m,int[] colors){
            this.out=out;
            matrix=m;
            gem=colors;
            Matrix4f inv=new Matrix4f(m).invert();
            right=direction(inv,1,0);
            up=direction(inv,0,1);
            normal=right.cross(up).normalize();
        }
        private static Vec3 direction(Matrix4f m,int x,int y) {
            Vector3f v=m.transformDirection(x,y,0,new Vector3f()).normalize();
            return new Vec3(v.x,v.y,v.z);
        }
        private void vertex(Vec3 p,int c,double alpha) {
            out.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z)
                    .setColor(c>>16&255,c>>8&255,c&255,(int)(255*Math.min(1,Math.max(0,alpha))));
        }
        private void beam(Vec3 a,Vec3 b,double width,int rgb,double alpha){
            Vec3 side=b.subtract(a).cross(normal).normalize().scale(width);
            vertex(a.add(side),rgb,0); vertex(b.add(side),rgb,0);
            vertex(b,rgb,alpha); vertex(a,rgb,alpha);
            vertex(a,rgb,alpha); vertex(b,rgb,alpha);
            vertex(b.subtract(side),rgb,0); vertex(a.subtract(side),rgb,0);
        }
        private void mist(Vec3 at,double r,int rgb,double alpha) {
            Vec3 last=at.add(right.scale(r));
            for(int n=1;n<=20;n++) {
                double a=TAU*n/20;
                Vec3 point=at.add(right.scale(r*Math.cos(a))).add(up.scale(r*Math.sin(a)));
                vertex(at,rgb,alpha); vertex(last,rgb,0); vertex(point,rgb,0); vertex(at,rgb,alpha);
                last=point;
            }
        }
        private void star(Vec3 at,double size,double alpha) {
            Vec3 u=right.scale(.65*size),v=up.scale(size);
            mist(at,size*1.38,gem[2],.39*alpha);
            beam(at.subtract(u),at.add(u),size*.115,gem[4],alpha);
            beam(at.subtract(v),at.add(v),size*.11,0xffffff,alpha);
        }
        void draw(double time,double hover,boolean compact,int mode) {
            double beat=.5+.5*Math.sin(time*3.8);
            Vec3 center=new Vec3(0,hover,0);
            mist(center,6.5+beat*.55,gem[1],.36);
            mist(center,3.07+beat*.29,gem[3],.51);
            mist(new Vec3(0,11.56,1.76),1.62,gem[2],.38);
            mist(new Vec3(0,11.56,-1.76),1.62,gem[2],.38);
            mist(new Vec3(0,-13.64,0),1.65,gem[2],.37);
            for (int ring=0;ring<2;ring++) {
                Vec3 prev=null;
                int steps = compact ? 40 : 64;
                for(int n=0;n<=steps;n++){
                    double a = n*TAU/steps + time*(ring==0?1.33:-.96);
                    Vec3 pt = ring==0 ? satellite(a) :
                            new Vec3(3.95*Math.cos(a),HEART+2.28*Math.sin(a-.51),-3.55*Math.sin(a));
                    if(prev!=null){
                        double k = .55+.45*Math.sin((a-time*(ring==0?1.33:-.96))*3+ring);
                        beam(prev,pt,.23,gem[2],k*.56);
                        beam(prev,pt,.066,gem[4],k*.92);
                    }
                    prev=pt;
                }
            }
            for(int i=0;i<3;i++) {
                double a=time*1.33 + i*TAU/3;
                mist(satellite(a),.85,gem[2],.58);
            }
            // Three arcs jump from the core to the prongs. No full-screen flashes.
            for(int side=-1;side<=1;side++){
                Vec3 a = side==0 ? new Vec3(0,hover+3.12,0) : new Vec3(side*1.14,hover+.26,0);
                Vec3 b = side==0 ? new Vec3(0,22.26,0) : new Vec3(side*4.61,17.95,.18);
                Vec3 prev=a;
                for(int j=1;j<=7;j++){
                    double f=j/7.0, amp=Math.sin(f*Math.PI)*(side==0?.13:.39);
                    Vec3 pt=a.lerp(b,f).add(amp*Math.sin(4.6*j+time*13),
                            amp*Math.cos(j*7.9+time*11+side),amp*Math.sin(j+time*6));
                    beam(prev,pt,.21,gem[2],.53);
                    beam(prev,pt,.068,0xffffff,.85);
                    prev=pt;
                }
            }
            star(new Vec3(0,22.72,0),1+.4*beat,.9);
            // A strand rises from the grip. Vortex has a counter-rotating second helix.
            for(int k=0;k<(mode==2 ? 2:1);k++){
                Vec3 last=null;
                int steps=compact ? 28 : 52;
                for(int j=0;j<=steps;j++) {
                    double f=(double)j/steps;
                    double t=time*(mode==1 ? 3.9 : 2.8);
                    double angle=f*9.1-t+k*Math.PI;
                    double r=.94+f*1.32+.18*Math.sin(4*f+t);
                    Vec3 pt=new Vec3(r*Math.cos(angle),4.95+8.5*f,r*Math.sin(angle));
                    double intensity=Math.sin(f*Math.PI)*(.55+.35*Math.sin(8*f-t));
                    if(last!=null) {
                        beam(last,pt,.22,gem[2],intensity*.48);
                        beam(last,pt,.062,gem[4],intensity);
                    }
                    last=pt;
                }
            }
            if (!compact) {
                for(int i=0;i<16;i++){
                    double a=time*(i%2==0?.82:-.62)+i*2.399;
                    double f=(i*.368+time*.38)%1,r=4.32+1.89*Math.sin(f*Math.PI);
                    Vec3 pt=new Vec3(r*Math.cos(a),12.1+11.4*f,r*Math.sin(a));
                    star(pt,.21+.28*Math.sin(i+f*2)*Math.sin(i+f*2),.95*Math.sin(f*Math.PI));
                }
            }
        }
    }
}
