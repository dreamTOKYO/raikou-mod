package jp.raikou.tank;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public class ShellEntity extends Projectile {
    // 弾種: 0=APFSDS 1=HEAT 2=HE 3=ATGM 4=35mm機関砲
    private static final float[] DIRECT = {90, 70, 20, 100, 9};
    private static final float[] BLAST = {1.5F, 3.0F, 5.0F, 4.5F, 0.8F};
    private int kind;
    private int life;

    public ShellEntity(EntityType<? extends ShellEntity> type, Level level) {
        super(type, level);
    }

    void setup(int kind, LivingEntity owner, Vec3 from, Vec3 velocity) {
        this.kind = kind;
        setOwner(owner);
        setPos(from);
        setDeltaMovement(velocity);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 vel = getDeltaMovement();
        Vec3 from = position();
        if (level().isClientSide) {
            for (int i = 0; i < 4; i++) {
                Vec3 p = from.add(vel.scale(i / 4.0));
                level().addParticle(kind == 4 ? ParticleTypes.CRIT : ParticleTypes.FLAME, true, p.x, p.y, p.z, 0, 0, 0);
            }
            setPos(from.add(vel));
            return;
        }
        Entity owner = getOwner();
        if (kind == 3 && owner instanceof LivingEntity gunner && gunner.isAlive()) {
            // 誘導ミサイル: 射手の視線の先へ向かう
            Vec3 eye = gunner.getEyePosition();
            Vec3 far = eye.add(gunner.getLookAngle().scale(300));
            HitResult look = level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            Vec3 want = look.getLocation().subtract(from).normalize().scale(2.0);
            vel = vel.scale(0.8).add(want.scale(0.2));
            setDeltaMovement(vel);
            hasImpulse = true;
        } else if (kind == 2 || kind == 1) {
            vel = vel.add(0, -0.01, 0);
            setDeltaMovement(vel);
        }
        Vec3 to = from.add(vel);
        HitResult block = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (block.getType() != HitResult.Type.MISS) to = block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level(), this, from, to,
                getBoundingBox().expandTowards(vel).inflate(3),
                e -> e != owner && (owner == null || e != owner.getVehicle()) && e.isPickable() && !e.isSpectator());
        if (hit != null) {
            hit.getEntity().invulnerableTime = 0;
            hit.getEntity().hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity l ? l : null), DIRECT[kind]);
            impact(hit.getLocation());
        } else if (block.getType() != HitResult.Type.MISS) {
            impact(to);
        } else {
            setPos(to);
            if (++life > 200) discard();
        }
    }

    private void impact(Vec3 at) {
        // HEAT・HE・ATGM は地形や建物を壊す
        Level.ExplosionInteraction mode = kind >= 1 && kind <= 3
                ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE;
        level().explode(this, at.x, at.y, at.z, BLAST[kind], mode);
        discard();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        kind = tag.getInt("Kind");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Kind", kind);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
