package jp.raikou.tank;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.DamageTypeTags;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(RaikouMod.ID)
public class RaikouMod {
    public static final String ID = "raikou";

    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final RegistryObject<EntityType<TankEntity>> MBT = tank(TankKind.MBT);
    public static final RegistryObject<EntityType<TankEntity>> BMPT = tank(TankKind.BMPT);
    public static final RegistryObject<EntityType<TankEntity>> GAT = tank(TankKind.GAT);

    public static final RegistryObject<EntityType<ShellEntity>> SHELL = ENTITIES.register("shell",
            () -> EntityType.Builder.<ShellEntity>of(ShellEntity::new, MobCategory.MISC)
                    .sized(0.3F, 0.3F).clientTrackingRange(16).updateInterval(1).build("shell"));

    public static final RegistryObject<Item> MBT_ITEM = ITEMS.register("mbt", () -> new TankItem(MBT));
    public static final RegistryObject<Item> BMPT_ITEM = ITEMS.register("bmpt", () -> new TankItem(BMPT));
    public static final RegistryObject<Item> GAT_ITEM = ITEMS.register("gat", () -> new TankItem(GAT));

    static {
        TABS.register("tanks", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.raikou"))
                .icon(() -> new ItemStack(MBT_ITEM.get()))
                .displayItems((params, out) -> {
                    out.accept(MBT_ITEM.get());
                    out.accept(BMPT_ITEM.get());
                    out.accept(GAT_ITEM.get());
                }).build());
    }

    private static RegistryObject<EntityType<TankEntity>> tank(TankKind kind) {
        return ENTITIES.register(kind.id, () -> EntityType.Builder
                .<TankEntity>of((type, level) -> new TankEntity(type, level, kind), MobCategory.MISC)
                .sized(3.2F, kind.height).clientTrackingRange(10).updateInterval(1).build(kind.id));
    }

    public RaikouMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        Net.register();
        // 乗員は装甲に守られる
        MinecraftForge.EVENT_BUS.addListener((LivingAttackEvent e) -> {
            LivingEntity who = e.getEntity();
            if (who.getVehicle() instanceof TankEntity && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                e.setCanceled(true);
            }
        });
    }
}
