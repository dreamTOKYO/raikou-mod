package jp.raikou.tank;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public class TankEntity extends Entity {
    /** 見た目の縮尺（ゲーム内の1m = 0.8ブロック） */
    public static final float SCALE = 0.8F;
    public static final String[] SHELL_NAMES = {"APFSDS", "HEAT", "HE", "ATGM"};

    private static final EntityDataAccessor<Float> HEALTH = data(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> SHELL = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AMMO = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MG_AMMO = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> RELOAD = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HEAT = data(EntityDataSerializers.FLOAT);

    private static <T> EntityDataAccessor<T> data(net.minecraft.network.syncher.EntityDataSerializer<T> s) {
        return SynchedEntityData.defineId(TankEntity.class, s);
    }

    public final TankKind kind;
    private final int[] ammo = new int[4];
    private int mgAmmo = 2000;
    private int shell, reload, spin;
    private float heat;
    private boolean overheated;

    // クライアントの運転入力
    public boolean inForward, inBack, inLeft, inRight;
    private float speed;
    private double lastX, lastZ;
    // サーバーの射撃入力
    boolean fireHeld, mgHeld;

    public float turretYaw, turretYawO, gunPitch, gunPitchO;

    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYaw;

    public TankEntity(EntityType<?> type, Level level, TankKind kind) {
        super(type, level);
        this.kind = kind;
        this.blocksBuilding = true;
        setMaxUpStep(1.1F);
        entityData.set(HEALTH, kind.maxHealth);
        resupply();
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(HEALTH, 1.0F);
        entityData.define(SHELL, 0);
        entityData.define(AMMO, 0);
        entityData.define(MG_AMMO, 0);
        entityData.define(RELOAD, 0);
        entityData.define(HEAT, 0.0F);
    }

    public float getHealth() { return entityData.get(HEALTH); }
    public int getShell() { return entityData.get(SHELL); }
    public int getAmmo() { return entityData.get(AMMO); }
    public int getMgAmmo() { return entityData.get(MG_AMMO); }
    public int getReload() { return entityData.get(RELOAD); }
    public float getHeat() { return entityData.get(HEAT); }
    public int kmh() { return Math.round(Math.abs(speed) / 1.11F * 80); }

    private void resupply() {
        switch (kind) {
            case MBT -> { ammo[0] = 14; ammo[1] = 6; ammo[2] = 6; ammo[3] = 4; }  // 合計30発
            case BMPT -> { ammo[0] = 1200; ammo[3] = 4; }
            case GAT -> ammo[0] = 3000;
        }
        mgAmmo = 2000;
    }

    void cycleShell() {
        if (kind == TankKind.GAT) return;
        if (kind == TankKind.BMPT) shell = shell == 0 ? 3 : 0;
        else shell = (shell + 1) % 4;
        reload = kind == TankKind.BMPT ? 20 : 80;
    }

    @Override
    public void tick() {
        super.tick();
        turretYawO = turretYaw;
        gunPitchO = gunPitch;
        interpolate();
        if (getControllingPassenger() == null) speed = 0;

        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            drive();
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
        aim();
        if (!level().isClientSide) serverTick((ServerLevel) level());
    }

    private void drive() {
        float max = kind.maxSpeed;
        boolean forward = inForward && getControllingPassenger() != null;
        boolean back = inBack && getControllingPassenger() != null;
        if (forward) speed = Math.min(max, speed + (speed < 0 ? 0.05F : 0.014F));
        else if (back) speed = Math.max(-0.35F, speed - (speed > 0 ? 0.05F : 0.012F));
        else speed = Math.abs(speed) < 0.02F ? 0 : speed * 0.93F;
        if (getControllingPassenger() != null) {
            if (inLeft) setYRot(getYRot() - kind.hullTurn);
            if (inRight) setYRot(getYRot() + kind.hullTurn);
        }
        Vec3 f = Vec3.directionFromRotation(0, getYRot());
        double vy = onGround() ? -0.08 : Math.max(-2.0, getDeltaMovement().y - 0.08);
        setDeltaMovement(f.x * speed, vy, f.z * speed);
        move(MoverType.SELF, getDeltaMovement());
        if (horizontalCollision) speed *= 0.3F;
    }

    private void interpolate() {
        if (isControlledByLocalInstance()) {
            syncPacketPositionCodec(getX(), getY(), getZ());
        }
        if (lerpSteps <= 0) return;
        double x = getX() + (lerpX - getX()) / lerpSteps;
        double y = getY() + (lerpY - getY()) / lerpSteps;
        double z = getZ() + (lerpZ - getZ()) / lerpSteps;
        setYRot(getYRot() + (float) Mth.wrapDegrees(lerpYaw - getYRot()) / lerpSteps);
        lerpSteps--;
        setPos(x, y, z);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYaw = yaw;
        lerpSteps = 3;
    }

    /** 照準（画面中央）の先へ砲を向ける */
    private void aim() {
        LivingEntity rider = getControllingPassenger();
        if (rider == null) return;
        Vec3 eye = rider.getEyePosition();
        Vec3 look = Vec3.directionFromRotation(rider.getXRot(), rider.getYHeadRot());
        Vec3 target = level().clip(new ClipContext(eye, eye.add(look.scale(300)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
        Vec3 d = target.subtract(gunPivot());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
        pitch = Mth.clamp(pitch, -kind.maxElevation, 12);
        turretYaw += Mth.clamp(Mth.wrapDegrees(yaw - turretYaw), -kind.turretTurn, kind.turretTurn);
        gunPitch += Mth.clamp(pitch - gunPitch, -2.5F, 2.5F);
    }

    private Vec3 local(double x, double y, double z, float yaw) {
        return new Vec3(x, y, z).scale(SCALE).yRot(-yaw * Mth.DEG_TO_RAD);
    }

    Vec3 gunPivot() {
        boolean gat = kind == TankKind.GAT;
        return position()
                .add(local(0, gat ? 2.69 : 2.15, gat ? -0.25 : -0.2, getYRot()))
                .add(local(0, 0, gat ? 1.56 : 1.25, turretYaw));
    }

    private void serverTick(ServerLevel level) {
        LivingEntity rider = getControllingPassenger();
        if (rider == null) {
            fireHeld = mgHeld = false;
        }
        if (reload > 0) reload--;
        boolean firing = false;
        if (rider != null) {
            Vec3 dir = Vec3.directionFromRotation(gunPitch, turretYaw);
            Vec3 muzzle = gunPivot().add(dir.scale(4.0));
            if (kind == TankKind.GAT) firing = gatling(level, rider, muzzle, dir);
            else if (fireHeld && reload == 0 && ammo[shell] > 0) cannon(level, rider, muzzle, dir);

            if (mgHeld && mgAmmo > 0 && tickCount % 2 == 0) {
                mgAmmo--;
                Weapons.bullet(level, this, rider, gunPivot().add(dir.scale(1.5)).add(0, 0.5, 0), dir, 5, 0.008, Weapons.YELLOW);
                sound(SoundEvents.FIREWORK_ROCKET_BLAST, 1.5F, 1.6F);
            }
        }
        if (!firing) {
            spin = 0;
            heat = Math.max(0, heat - 0.5F);
        }
        if (overheated && heat < 40) overheated = false;

        // 走行中は葉を踏み倒す
        if (tickCount % 4 == 0 && (getX() != lastX || getZ() != lastZ)) {
            lastX = getX();
            lastZ = getZ();
            AABB box = getBoundingBox().inflate(0.4, 0, 0.4).move(0, 0.3, 0);
            for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                    BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
                if (level.getBlockState(p).is(BlockTags.LEAVES)) level.destroyBlock(p, false);
            }
        }
        if (getHealth() < kind.maxHealth * 0.3F && tickCount % 4 == 0) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 2, getZ(), 3, 0.5, 0.2, 0.5, 0.02);
        }
        entityData.set(SHELL, shell);
        entityData.set(AMMO, ammo[shell]);
        entityData.set(MG_AMMO, mgAmmo);
        entityData.set(RELOAD, reload);
        entityData.set(HEAT, heat);
    }

    private boolean gatling(ServerLevel level, LivingEntity rider, Vec3 muzzle, Vec3 dir) {
        if (!fireHeld || overheated || ammo[0] <= 0) return false;
        if (++spin < 10) return true; // 回り始めるまで0.5秒
        for (int i = 0; i < 2 && ammo[0] > 0; i++) {
            ammo[0]--;
            Weapons.bullet(level, this, rider, muzzle, dir, 9, 0.012, Weapons.RED);
        }
        heat += 0.3F; // 約17秒撃ち続けるとオーバーヒート
        if (heat >= 100) overheated = true;
        if (spin % 2 == 0) sound(SoundEvents.FIREWORK_ROCKET_BLAST, 4.0F, 0.6F);
        return true;
    }

    private void cannon(ServerLevel level, LivingEntity rider, Vec3 muzzle, Vec3 dir) {
        boolean auto = kind == TankKind.BMPT && shell == 0;
        int type = auto ? 4 : shell;
        ShellEntity s = RaikouMod.SHELL.get().create(level);
        if (s == null) return;
        s.setup(type, rider, muzzle, dir.scale(type == 3 ? 1.5 : 3.8));
        level.addFreshEntity(s);
        ammo[shell]--;
        reload = auto ? 4 : shell == 3 ? (kind == TankKind.BMPT ? 60 : 140) : 120;
        sound(auto ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.GENERIC_EXPLODE, auto ? 3 : 6, auto ? 0.8F : 1.2F);
        if (!auto) {
            level.sendParticles(ParticleTypes.EXPLOSION, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 20, 0.4, 0.3, 0.4, 0.05);
        }
    }

    private void sound(net.minecraft.sounds.SoundEvent e, float volume, float pitch) {
        level().playSound(null, getX(), getY() + 2, getZ(), e, SoundSource.PLAYERS, volume, pitch);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean repair = held.is(Items.IRON_INGOT) && getHealth() < kind.maxHealth;
        boolean supply = held.is(Items.GUNPOWDER);
        if (repair || supply) {
            if (!level().isClientSide) {
                if (repair) entityData.set(HEALTH, Math.min(kind.maxHealth, getHealth() + 40));
                else resupply();
                if (!player.getAbilities().instabuild) held.shrink(1);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!level().isClientSide) player.startRiding(this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) return true;
        if (source.getEntity() != null && source.getEntity().getVehicle() == this) return false;
        // クリエイティブはしゃがみ殴りで撤去
        if (source.getEntity() instanceof Player p && p.getAbilities().instabuild && p.isShiftKeyDown()) {
            discard();
            return true;
        }
        if (amount < 8) return false; // 素手や矢は装甲が弾く
        float left = getHealth() - amount;
        entityData.set(HEALTH, left);
        if (left <= 0) {
            ejectPassengers();
            discard();
            level().explode(this, getX(), getY() + 1, getZ(), 4.0F, Level.ExplosionInteraction.NONE);
        }
        return true;
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (hasPassenger(passenger)) move.accept(passenger, getX(), getY() + kind.seatY, getZ());
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 side = local(3.2, 0, 0, getYRot());
        return new Vec3(getX() + side.x, getY() + 0.5, getZ() + side.z);
    }

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(4); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Health")) entityData.set(HEALTH, tag.getFloat("Health"));
        int[] a = tag.getIntArray("Ammo");
        if (a.length == 4) System.arraycopy(a, 0, ammo, 0, 4);
        if (tag.contains("Mg")) mgAmmo = tag.getInt("Mg");
        shell = Mth.clamp(tag.getInt("Shell"), 0, 3);
        turretYaw = turretYawO = tag.getFloat("Turret");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Health", getHealth());
        tag.putIntArray("Ammo", ammo.clone());
        tag.putInt("Mg", mgAmmo);
        tag.putInt("Shell", shell);
        tag.putFloat("Turret", turretYaw);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
