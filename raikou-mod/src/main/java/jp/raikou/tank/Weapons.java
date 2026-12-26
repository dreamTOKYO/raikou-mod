package jp.raikou.tank;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** 機関銃とバルカンは即着弾（ヒットスキャン） */
final class Weapons {
    static final ParticleOptions RED = new DustParticleOptions(new Vector3f(1.0F, 0.09F, 0.03F), 1.0F);
    static final ParticleOptions YELLOW = new DustParticleOptions(new Vector3f(1.0F, 0.8F, 0.3F), 0.6F);

    static void bullet(ServerLevel level, TankEntity tank, LivingEntity gunner, Vec3 from, Vec3 dir,
                       float damage, double spread, ParticleOptions tracer) {
        Vec3 d = dir.add(level.random.nextGaussian() * spread, level.random.nextGaussian() * spread,
                level.random.nextGaussian() * spread).normalize();
        Vec3 to = from.add(d.scale(160));
        HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, tank));
        if (block.getType() != HitResult.Type.MISS) to = block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, tank, from, to,
                tank.getBoundingBox().expandTowards(to.subtract(from)).inflate(4),
                e -> e != tank && e != gunner && e.getVehicle() != tank && e.isPickable() && !e.isSpectator());
        if (hit != null) {
            to = hit.getLocation();
            Entity target = hit.getEntity();
            target.invulnerableTime = 0;
            target.hurt(level.damageSources().mobProjectile(tank, gunner), damage);
        }
        double len = to.distanceTo(from);
        for (double s = 2 + level.random.nextDouble() * 3; s < len; s += 4) {
            Vec3 p = from.add(d.scale(s));
            level.sendParticles(tracer, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        level.sendParticles(ParticleTypes.CRIT, to.x, to.y, to.z, 4, 0.1, 0.1, 0.1, 0.3);
    }
}
