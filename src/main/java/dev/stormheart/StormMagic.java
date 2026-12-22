package dev.stormheart;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import static dev.stormheart.StormSignal.Kind.*;

/** All target selection, line-of-sight checks and damage run on the server. */
final class StormMagic {
    static final int VORTEX_TICKS = 160;
    static final int LIFT_TICKS = 40;
    private static final ResourceKey<DamageType> STORM =
            ResourceKey.create(Registries.DAMAGE_TYPE, Stormheart.id("storm"));
    private static final String ACTIVE = "stormheart_active";
    private static final String ARC = "echo_until", WIND = "wind_until";
    private StormMagic() {}

    private static CompoundTag active(ServerPlayer player) {
        var root = player.getPersistentData();
        if (!root.contains(ACTIVE)) root.put(ACTIVE, new CompoundTag());
        var data = root.getCompound(ACTIVE);
        var dimension = player.level().dimension().location().toString();
        if (!dimension.equals(data.getString("dimension"))) {
            data = new CompoundTag();
            data.putString("dimension", dimension);
            root.put(ACTIVE, data);
        }
        return data;
    }

    private static boolean hostile(ServerPlayer player, LivingEntity mob) {
        if (!(mob instanceof Mob target) || !mob.isAlive() || mob.isAlliedTo(player)
                || mob.isInvulnerable() || mob.isSpectator()) return false;
        if (target.getTarget() == player) return true;
        return mob instanceof Enemy && (!(mob instanceof NeutralMob neutral) || neutral.isAngryAt(player));
    }

    private static HitResult clip(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
    }

    private static boolean visible(ServerPlayer p, Vec3 origin, Vec3 point) {
        return clip(p, origin, point).getType() == HitResult.Type.MISS;
    }

    // A low wall may hide the feet while the head remains a valid target.
    private static Vec3 exposed(ServerPlayer p, Vec3 origin, LivingEntity mob) {
        Vec3 mid = mob.getBoundingBox().getCenter();
        if (visible(p, origin, mid)) return mid;
        if (visible(p, origin, mob.getEyePosition())) return mob.getEyePosition();
        Vec3 low = mid.lerp(mob.position(), .65);
        return visible(p, origin, low) ? low : null;
    }

    private record Target(LivingEntity mob, Vec3 point) {}

    private static Target aimed(ServerPlayer p) {
        Vec3 from = p.getEyePosition();
        Vec3 end = clip(p, from, from.add(p.getLookAngle().scale(24))).getLocation();
        Target best = null;
        double score = Double.MAX_VALUE;
        for (var mob : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.2),
                m -> hostile(p, m))) {
            AABB box = mob.getBoundingBox();
            double distance = Math.sqrt(box.distanceToSqr(from));
            if (distance > 24) continue;
            var exact = box.contains(from) ? from : box.clip(from, end).orElse(null);
            Vec3 hit = exact;
            // A direct shot always wins over a near miss on a different mob.
            if (hit == null) {
                var assist = box.inflate(Math.min(1.1, .32 + distance * .032));
                hit = assist.contains(from) ? from : assist.clip(from, end).orElse(null);
            }
            if (hit == null) continue;
            double candidate = (exact == null ? 30 : 0) + hit.distanceTo(from);
            if (candidate >= score) continue;
            Vec3 point = exposed(p, from, mob);
            if (point == null && exact != null && visible(p, from, exact)) point = exact;
            if (point != null) {
                score = candidate;
                best = new Target(mob, point);
            }
        }
        return best;
    }

    private static Target jump(ServerPlayer player, Vec3 from, Set<LivingEntity> used) {
        Target next = null;
        double closest = 36.0001;
        for (var mob : player.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(from,12,12,12),
                m -> !used.contains(m) && hostile(player, m))) {
            double d = from.distanceToSqr(mob.getBoundingBox().getCenter());
            if (d >= closest) continue;
            Vec3 point = exposed(player, from, mob);
            if (point == null) continue;
            next = new Target(mob, point);
            closest = d;
        }
        return next;
    }

    private static boolean damage(ServerPlayer player, LivingEntity mob, float amount) {
        return mob.hurt(player.damageSources().source(STORM, player, player), amount);
    }

    private static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) {
        p.level().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    static int bolt(ServerPlayer p) {
        Target target = aimed(p);
        if (target == null) return 0;
        Set<LivingEntity> hit = new HashSet<>();
        Vec3 origin = p.getEyePosition();
        CompoundTag data = active(p);
        for (int i = 0; i < 3; i++) data.remove("victim" + i);
        while (target != null) {
            LivingEntity mob = target.mob;
            Vec3 point = target.point;
            int index = hit.size();
            if (!damage(p, mob, index == 0 ? 9 : 5)) break;
            hit.add(mob);
            data.putUUID("victim" + index, mob.getUUID());
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, false, false));
            StormSignal.send(p, StormSignal.Kind.ARC, origin, point, index);
            p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y, point.z,
                    15, .23, .3, .23, .095);
            sound(p, point, SoundEvents.LIGHTNING_BOLT_IMPACT, .44F, 1.5F + index * .15F);
            if (hit.size() == 3) break;
            origin = point;
            target = jump(p, origin, hit);
        }
        if (!hit.isEmpty()) {
            data.putLong(ARC, p.level().getGameTime() + 40);
            sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), .75F, 1.3F);
        }
        return hit.size();
    }

    // Only strike surviving, still-visible targets. No entity or chunk is force-loaded.
    private static void echo(ServerPlayer p, CompoundTag data) {
        for (int i = 0; i < 3; i++) {
            String key = "victim" + i;
            if (!data.hasUUID(key) || !(p.serverLevel().getEntity(data.getUUID(key)) instanceof LivingEntity mob)
                    || !hostile(p, mob) || mob.distanceToSqr(p) > 40 * 40) continue;
            Vec3 point = exposed(p, p.getEyePosition(), mob);
            if (point != null && damage(p, mob, 2)) {
                StormSignal.send(p, ECHO, point.add(0, 1.4, 0), point, i);
                sound(p, point, SoundEvents.AMETHYST_BLOCK_HIT, .45F, 1.7F);
                p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y, point.z,
                        7, .2, .25, .2, .07);
            }
        }
    }

    static void lift(ServerPlayer p) {
        Vec3 foot = p.position();
        p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, LIFT_TICKS, 4, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 160, 1, false, false));
        sound(p, foot, SoundEvents.FIREWORK_ROCKET_LAUNCH, .68F, 1.1F);
        sound(p, foot, SoundEvents.TRIDENT_RIPTIDE_1.value(), .55F, 1.45F);
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, foot.x, foot.y+.18, foot.z, 22, .48, .1, .48, .08);
        StormSignal.send(p, LAUNCH, foot, foot, 0);
        pulse(p, true, 7);
        active(p).putLong(WIND, p.level().getGameTime() + LIFT_TICKS);
    }

    static void vortex(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, VORTEX_TICKS, 1, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, VORTEX_TICKS, 1, false, false));
        sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, .7F, .72F);
        active(p).putLong("vortex", p.level().getGameTime() + VORTEX_TICKS);
        vortexPulse(p, 0);
    }

    private static void vortexPulse(ServerPlayer p, int index) {
        pulse(p, false, 3);
        Vec3 center = p.position();
        Vec3 ground = clip(p, center.add(0,.15,0), center.add(0,-12,0)).getLocation();
        StormSignal.send(p, VORTEX, center, ground, index);
        sound(p, center, SoundEvents.AMETHYST_BLOCK_CHIME, .32F, .72F + index * .09F);
        if (index == 7) sound(p, center, SoundEvents.BEACON_DEACTIVATE, .4F, 1.5F);
    }

    // The volume extends downwards so lift + vortex still reaches the ground.
    private static void pulse(ServerPlayer player, boolean lift, int amount) {
        Vec3 at = player.position();
        double radius = lift ? 4.5 : 6;
        AABB area = new AABB(at.x-radius, at.y-12, at.z-radius, at.x+radius, at.y+5, at.z+radius);
        for (var mob : player.level().getEntitiesOfClass(LivingEntity.class, area, m -> hostile(player, m))) {
            double dx = at.x - mob.getX(), dz = at.z - mob.getZ();
            if (dx*dx + dz*dz > radius*radius || mob.getY() < at.y-12
                    || exposed(player, player.getEyePosition(), mob) == null || !damage(player, mob, amount)) continue;
            if (!lift) mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3, false, false));
            player.serverLevel().sendParticles(lift ? ParticleTypes.CRIT : ParticleTypes.WITCH,
                    mob.getX(), mob.getY()+.9, mob.getZ(), 9, .24,.33,.24,.075);
        }
    }

    static void tick(ServerPlayer player) {
        var root = player.getPersistentData();
        if (!root.contains(ACTIVE)) return;
        var data = active(player);
        long now = player.level().getGameTime();
        long arc = data.getLong(ARC)-now, air = data.getLong(WIND)-now, vortex = data.getLong("vortex")-now;
        if (data.contains(ARC) && (arc == 20 || arc == 0)) echo(player, data);
        if (data.contains(WIND) && (air == 20 || air == 0)) pulse(player, true, 3);
        if (vortex > 0 && vortex < VORTEX_TICKS && vortex % 20 == 0)
            vortexPulse(player, (int)((VORTEX_TICKS-vortex) / 20));
        if (air <= 0 && arc <= 0 && vortex <= 0) root.remove(ACTIVE);
    }

    static long vortexLeft(ServerPlayer player) {
        var root = player.getPersistentData();
        return !root.contains(ACTIVE) ? 0 : Math.max(0,
                root.getCompound(ACTIVE).getLong("vortex") - player.level().getGameTime());
    }
}
