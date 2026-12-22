package dev.stormheart;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Authoritative server-side effects. No block edits or real lightning entities. */
final class StormMagic {
    private static final DustParticleOptions ICE = new DustParticleOptions(new Vector3f(.25F,.9F,1F), .95F);
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1F,.72F,.22F), 1.1F);
    private static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(.75F,.38F,1F), 1.2F);
    private StormMagic() {}

    private static boolean hostile(ServerPlayer player, LivingEntity mob) {
        if (!(mob instanceof Enemy) || !mob.isAlive() || mob.isAlliedTo(player)
                || mob.isInvulnerable() || mob.isSpectator()) return false;
        return !(mob instanceof NeutralMob neutral) || neutral.isAngryAt(player);
    }

    private static Vec3 clip(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player)).getLocation();
    }

    private static boolean visible(ServerPlayer player, Vec3 from, Vec3 to) {
        return clip(player, from, to).distanceToSqr(to) < 1.0e-6;
    }

    private static LivingEntity aimed(ServerPlayer player, Vec3 origin, Vec3 end) {
        double nearest = origin.distanceToSqr(end) + .0001;
        LivingEntity first = null;
        for (LivingEntity mob : player.level().getEntitiesOfClass(LivingEntity.class,
                new AABB(origin, end).inflate(.25), m -> hostile(player, m))) {
            var box = mob.getBoundingBox().inflate(.14);
            var hit = box.contains(origin) ? origin : box.clip(origin, end).orElse(null);
            if (hit == null || origin.distanceToSqr(hit) >= nearest
                    || !visible(player, origin, mob.getBoundingBox().getCenter())) continue;
            first = mob;
            nearest = origin.distanceToSqr(hit);
        }
        return first;
    }

    static void bolt(ServerPlayer player) {
        ServerLevel world = player.serverLevel();
        Vec3 origin = player.getEyePosition();
        Vec3 end = clip(player, origin, origin.add(player.getLookAngle().scale(20)));
        LivingEntity mob = aimed(player, origin, end);
        world.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW.value(),
                SoundSource.PLAYERS, .8F, 1.5F);
        if (mob == null) {
            beam(world, origin, end);
            return;
        }
        Set<LivingEntity> hit = new HashSet<>();
        for (int bounce = 0; mob != null && bounce < 3; ++bounce) {
            hit.add(mob);
            Vec3 center = mob.getBoundingBox().getCenter();
            beam(world, origin, center);
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z,
                    14, .25, .4, .25, .12);
            world.playSound(null, mob.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT,
                    SoundSource.PLAYERS, .42F, 1.7F);
            mob.hurt(world.damageSources().indirectMagic(player, player), bounce == 0 ? 9 : 5);
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
            if (bounce == 2) break;
            origin = center;
            mob = world.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, 11, 11, 11),
                    m -> !hit.contains(m) && hostile(player, m)
                        && m.getBoundingBox().getCenter().distanceToSqr(center) <= 5.5 * 5.5
                        && visible(player, center, m.getBoundingBox().getCenter()))
                .stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(center))).orElse(null);
        }
    }

    private static void beam(ServerLevel world, Vec3 from, Vec3 to) {
        int count = Math.max(1, (int)Math.ceil(from.distanceTo(to) * 3));
        for (int i = 1; i <= count; i++) {
            Vec3 p = from.lerp(to, (double)i / count);
            double s = i == count ? 0 : .085;
            p = p.add(world.random.nextGaussian() * s, world.random.nextGaussian() * s,
                    world.random.nextGaussian() * s);
            dot(world, p, ICE);
            if (i % 4 == 0) world.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z,
                    1, .04, .04, .04, .02);
        }
    }

    static void lift(ServerPlayer player) {
        ServerLevel world = player.serverLevel();
        player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 20, 5, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 120, 0, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 1, false, false));
        world.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH,
                SoundSource.PLAYERS, .75F, 1.35F);
        world.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + .2, player.getZ(),
                24, .35, .1, .35, .075);
        for (int i = 0; i < 28; ++i) {
            double a = i * Math.PI / 7;
            dot(world, player.position().add(Math.cos(a), .15 + .065 * i, Math.sin(a)), GOLD);
        }
    }

    static void vortex(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 1, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 1, false, false));
        player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT,
                SoundSource.PLAYERS, .75F, .72F);
        swirl(player, 80);
    }

    static void swirl(ServerPlayer player, int left) {
        ServerLevel world = player.serverLevel();
        for (int i = 0; i < 4; ++i) {
            for (int j = 0; j < 3; ++j) {
                double a = i * Math.PI / 2 + left * .1 + j * .14;
                dot(world, player.position().add(3.8 * Math.cos(a), .32 + .46 * j, 3.8 * Math.sin(a)),
                        j == 2 ? ICE : PURPLE);
            }
        }
        if (left % 20 != 0) return;
        for (LivingEntity mob : world.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(4),
                m -> hostile(player, m) && m.distanceToSqr(player) <= 16 && player.hasLineOfSight(m))) {
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3, false, false));
            mob.hurt(world.damageSources().indirectMagic(player, player), 3);
            world.sendParticles(ParticleTypes.WITCH, mob.getX(), mob.getY() + 1, mob.getZ(), 9, .25, .3, .25, .04);
        }
    }

    private static void dot(ServerLevel world, Vec3 p, DustParticleOptions color) {
        world.sendParticles(color, p.x, p.y, p.z, 1, 0, 0, 0, 0);
    }
}
