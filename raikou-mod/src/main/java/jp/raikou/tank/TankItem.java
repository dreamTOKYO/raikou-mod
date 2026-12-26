package jp.raikou.tank;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.RegistryObject;

public class TankItem extends Item {
    private final RegistryObject<EntityType<TankEntity>> type;

    public TankItem(RegistryObject<EntityType<TankEntity>> type) {
        super(new Item.Properties().stacksTo(1));
        this.type = type;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        TankEntity tank = type.get().create(level);
        if (tank == null) return InteractionResult.FAIL;
        float yaw = ctx.getRotation();
        tank.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        tank.turretYaw = tank.turretYawO = yaw;
        if (!level.noCollision(tank)) return InteractionResult.FAIL;
        level.addFreshEntity(tank);
        if (ctx.getPlayer() == null || !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
