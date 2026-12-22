package dev.stormheart.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.stormheart.StormSignal;
import dev.stormheart.Stormheart;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.IEventBus;

/**
 * Client-only world-space ribbons. The shader blends light without writing depth:
 * real terrain still occludes the arcs. Effects share one batch and a bounded queue.
 */
@Mod(value = Stormheart.ID, dist = Dist.CLIENT)
public final class StormRenderer {
    private static final double TAU = Math.PI * 2;
    private static final int BLUE = 0x247AFF, ICE = 0x74ECFF, PEARL = 0xEFFDFF;
    private static final int VIOLET = 0xA246FF, LILAC = 0xD29AFF, EMBER = 0xFF7323, GOLD = 0xFFDC62;
    private static final RenderType LIGHT = RenderType.create("stormheart_filaments",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setOutputState(RenderStateShard.PARTICLES_TARGET)
                    .createCompositeState(false));

    private record Flash(StormSignal cue, long start, int duration) {}
    private static final List<Flash> effects = new ArrayList<>();
    private static ClientLevel current;
    private static long clock;

    public StormRenderer(IEventBus bus) {
        bus.addListener(StaffRenderer::register);
        StormSignal.receive = StormRenderer::accept;
        NeoForge.EVENT_BUS.addListener(StormRenderer::render);
        NeoForge.EVENT_BUS.addListener(StormRenderer::tick);
    }

    private static void reset(ClientLevel world) {
        if (current != world) {
            effects.clear();
            current = world;
            clock = 0;
        }
    }

    private static void accept(StormSignal signal) {
        reset(Minecraft.getInstance().level);
        if (current == null || !Double.isFinite(signal.from().distanceToSqr(signal.to()))
                || signal.from().distanceToSqr(signal.to()) > 48 * 48) return;
        if (signal.kind() == StormSignal.Kind.VORTEX) {
            effects.removeIf(e -> e.cue.kind() == signal.kind() && e.cue.owner() == signal.owner());
        }
        if (effects.size() >= 64) effects.remove(0);
        effects.add(new Flash(signal, clock, switch (signal.kind()) {
            case ARC -> 15;
            case ECHO -> 11;
            case LAUNCH -> 46;
            case VORTEX -> 21;
        }));
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        reset(mc.level);
        if (mc.level != null && !mc.isPaused()) {
            ++clock;
            effects.removeIf(e -> clock - e.start >= e.duration);
        }
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || effects.isEmpty()
                || current == null || current != Minecraft.getInstance().level) return;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        Vec3 eye = e.getCamera().getPosition();
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Pen pen = new Pen(buffers.getBuffer(LIGHT), eye);
        int budget = 9600;
        for (int i = effects.size() - 1; i >= 0 && budget > 0; --i) {
            Flash f = effects.get(i);
            var s = f.cue;
            double age = clock - f.start + partial;
            if (age >= f.duration || age < 0 || s.from().distanceToSqr(eye) > 80*80) continue;
            var owner = current.getEntity(s.owner());
            Vec3 pos = owner == null ? s.from() : owner.getPosition(partial);
            if (pos.distanceToSqr(s.from()) > 32*32) pos = s.from();
            int before = pen.quads;
            switch (s.kind()) {
                case ARC, ECHO -> pen.lightning(s, age, f.duration);
                case LAUNCH -> pen.lift(s.from(), pos, age);
                case VORTEX -> pen.vortex(s, pos, age);
            }
            budget -= pen.quads - before;
        }
        buffers.endBatch(LIGHT);
    }

    private static double clamp(double x) { return Math.min(1, Math.max(0, x)); }
    private static Vec3 radial(Vec3 center, double r, double angle, double y) {
        return center.add(r * Math.cos(angle), y, r * Math.sin(angle));
    }

    private static final class Pen {
        private final VertexConsumer out;
        private final Vec3 eye;
        private int quads;
        Pen(VertexConsumer out, Vec3 eye) { this.out = out; this.eye = eye; }

        private void vertex(Vec3 p, int color, double alpha) {
            out.addVertex((float)(p.x - eye.x), (float)(p.y - eye.y), (float)(p.z - eye.z))
                    .setColor(color >> 16 & 255, color >> 8 & 255, color & 255, (int)(clamp(alpha)*255));
        }

        // Each segment has a bright center with a soft gradient out to either edge.
        private void stroke(Vec3 a, Vec3 b, double w, int tint, double opacity) {
            if (opacity < .008 || w < .0005) return;
            Vec3 d = b.subtract(a);
            Vec3 right = d.cross(a.subtract(eye)).normalize().scale(w);
            Vec3 pad = d.normalize().scale(Math.min(.012, w*.28));
            a = a.subtract(pad);
            b = b.add(pad);
            vertex(a.subtract(right), tint, 0); vertex(b.subtract(right), tint, 0);
            vertex(b, tint, opacity); vertex(a, tint, opacity);
            vertex(a, tint, opacity); vertex(b, tint, opacity);
            vertex(b.add(right), tint, 0); vertex(a.add(right), tint, 0);
            quads += 2;
        }

        private void glow(Vec3 a, Vec3 b, double w, int tint, int core, double opacity) {
            stroke(a, b, w*4.4, tint, opacity*.19);
            stroke(a, b, w*1.9, tint, opacity*.46);
            stroke(a, b, w*.66, core, opacity);
        }

        private void ring(Vec3 center, double radius, double height, double spin, int tint,
                          int core, double opacity, double width, int gaps) {
            Vec3 last = radial(center, radius, spin, height);
            for (int i=1; i<=72; i++) {
                Vec3 next = radial(center, radius, spin + TAU*i/72, height);
                if (gaps == 0 || i % (72/gaps) != 0) {
                    stroke(last, next, width*3.5, tint, .32*opacity);
                    stroke(last, next, width, core, .92*opacity);
                }
                last = next;
            }
        }

        private void lightning(StormSignal s, double age, int duration) {
            boolean primary = s.kind() == StormSignal.Kind.ARC;
            double t = age/duration, fade = Math.pow(1-t, 1.4);
            Vec3 a = s.from(), end = s.to();
            if (primary && s.phase() == 0) {
                Vec3 dir = end.subtract(a).normalize();
                Vec3 side = dir.cross(new Vec3(0,1,0)).normalize();
                var entity = current.getEntity(s.owner());
                if (entity instanceof net.minecraft.world.entity.player.Player player
                        && (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT)
                        == player.getMainHandItem().is(Stormheart.HEART.get())) side = side.scale(-1);
                a = a.add(side.scale(.34)).add(0,-.32,0).add(dir.scale(.54));
            }
            Vec3 dir = end.subtract(a);
            double length = dir.length();
            Vec3 u = dir.cross(new Vec3(.15,1,.2)).normalize(), v = u.cross(dir).normalize();
            int steps = Math.max(5, Math.min(52, (int)(length*3.3)));
            Random random = new Random(s.seed());
            Vec3 last = a;
            for (int i=1; i<=steps; i++) {
                double k = (double)i/steps;
                double scale = Math.sin(k*Math.PI)*Math.min(.42,length*.075);
                double wave = Math.sin(k*18 + age*.47)*.21;
                Vec3 tip = a.lerp(end, k)
                        .add(u.scale(scale*(random.nextDouble()-.5+wave)))
                        .add(v.scale(scale*(random.nextDouble()-.5-wave)));
                double w = (primary ? .085 : .056)*(1-k*.38)*(.58+fade*.6);
                glow(last,tip,w,BLUE,PEARL,fade);
                stroke(last.add(u.scale(w)),tip.add(u.scale(w)),w*.6,ICE,fade*.45);
                if (i%5==3 && k<.87 && primary) {
                    double sign = (i%2==1 ? 1 : -1);
                    Vec3 branch = tip;
                    for (int j=0;j<4;j++) {
                        Vec3 p = branch.add(dir.normalize().scale(.19))
                                .add(u.scale(sign*(.09 + random.nextDouble()*.16)))
                                .add(v.scale(random.nextDouble()*.38-.19));
                        glow(branch,p,w*(.58-.13*j),BLUE,ICE,fade*.88);
                        branch = p;
                    }
                }
                last = tip;
            }
            double r = (primary ? 1.05 : .62) * (1-Math.pow(1-t,3));
            ring(end, r, -.08, age*.065, BLUE, ICE, fade, .056, 8);
            for (int n=0;n<10;n++) {
                double phi = TAU*n/10 + s.seed()*.0001;
                Vec3 ray = new Vec3(Math.cos(phi), Math.sin(4*phi+.4)*.8, Math.sin(phi));
                glow(end.add(ray.scale(r*.65)),end.add(ray.scale(r+.22*fade)),.047,BLUE,ICE,fade);
            }
        }
        private void lift(Vec3 origin, Vec3 pos, double age) {
            double fade = clamp((46-age)/11);
            double t = (age%20)/20;
            Vec3 floor = new Vec3(pos.x, Math.min(origin.y+.11, pos.y+.11), pos.z);
            double expand = 1-Math.pow(1-t,3);
            ring(floor, 4.5*expand, .06, age*.025, EMBER, GOLD, fade*(1-t), .10, 8);
            ring(floor, 4.5, .08, -age*.022, EMBER, GOLD, fade*.62, .055, 12);
            for (int arm=0; arm<3; arm++) {
                double phase = TAU*arm/3 + age*.21;
                Vec3 last = floor;
                for (int i=0;i<=34;i++) {
                    double k = i/34.0;
                    double span = Math.min(8, Math.max(1.35, pos.y - floor.y + 1.25));
                    double y = pos.y + .82 - span*(1-k);
                    double r = 1.24 + 1.22*Math.pow(1-k,2) + .23*Math.sin(6*k);
                    Vec3 next = radial(pos, r, phase+k*4.9, y-pos.y);
                    double a = Math.sin(k*Math.PI)*fade;
                    if (i>0) glow(last, next, .087, EMBER, GOLD, a*.92);
                    if (i%5==2) {
                        Vec3 wing = radial(next,.39,phase+k*4.9,-.38);
                        stroke(next,wing,.074,PEARL,a);
                    }
                    last = next;
                }
            }
            for (int i=0;i<12;i++) {
                double a = TAU*i/12 + age*.024;
                double k = (age*.041 + i*.381)%1;
                double r = 2.5 - k*.94;
                Vec3 tip = radial(pos,r,a, .86-(1-k)*2.7);
                glow(tip,tip.add(0,.23,0),.047,EMBER,GOLD,fade*Math.sin(k*Math.PI));
            }
        }

        private void vortex(StormSignal s, Vec3 pos, double age) {
            double t = clamp(age / 20);
            double phase = (s.phase() + t) * Math.PI / 2;
            boolean last = s.phase() == 7;
            double alpha = last ? clamp((20-age)/9) : 1;
            double groundY = s.to().y + .12;
            Vec3 center = new Vec3(pos.x, groundY, pos.z);
            double radius = 6;
            // The perimeter marks the damage radius; each incoming cue restarts one wave.
            ring(center,radius,0,phase*.25,VIOLET,LILAC,.86*alpha,.075,12);
            ring(center,radius-.3,.04,-phase*.5,BLUE,ICE,.48*alpha,.046,6);
            double wave = 1-Math.pow(1-t,3);
            ring(center,.3+5.7*wave,.16+t*.58,phase,VIOLET,last ? PEARL : ICE,
                    (1-t)*alpha,last?.15:.082,0);
            for (int i=0;i<8;i++) {
                double a = TAU*i/8 + phase*.25;
                Vec3 at = radial(center,5.98,a,.26+.07*Math.cos(phase*4+i));
                Vec3 side = new Vec3(-Math.sin(a)*.16,0,Math.cos(a)*.16);
                Vec3 top = at.add(0,.33,0), bottom = at.add(0,-.17,0);
                for (Vec3 p : new Vec3[]{at.add(side),at.subtract(side)}) {
                    glow(top,p,.05,VIOLET,ICE,.84*alpha);
                    glow(bottom,p,.05,VIOLET,ICE,.84*alpha);
                }
            }
            double rise = Math.max(2.35, pos.y - groundY + 1.2);
            for (int arm=0; arm<4; arm++) {
                double head = phase + arm*Math.PI/2;
                Vec3 prev = center;
                for(int i=0; i<=26; i++) {
                    double k = i/26.0;
                    double a = head + k*1.50;
                    double r = 5.9 - 1.6*k*k;
                    Vec3 pt = radial(center,r,a,.18+rise*k*k+.14*Math.sin(k*8+phase));
                    double power = clamp(Math.sin(k*Math.PI)*1.35)*alpha;
                    if (i!=0) {
                        glow(prev,pt,.085,VIOLET,arm%2==0 ? LILAC : ICE,power*.82);
                        stroke(prev.add(0,.18,0),pt.add(0,.18,0),.034,ICE,power*.63);
                    }
                    prev = pt;
                }
            }
        }
    }
}
