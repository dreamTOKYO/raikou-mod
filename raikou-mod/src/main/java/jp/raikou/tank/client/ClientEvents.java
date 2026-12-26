package jp.raikou.tank.client;

import jp.raikou.tank.Net;
import jp.raikou.tank.RaikouMod;
import jp.raikou.tank.TankEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RaikouMod.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private static boolean riding() {
        LocalPlayer p = Minecraft.getInstance().player;
        return p != null && p.getVehicle() instanceof TankEntity;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.START || !riding()) return;
        TankEntity tank = (TankEntity) mc.player.getVehicle();
        boolean active = mc.screen == null;
        tank.inForward = active && mc.options.keyUp.isDown();
        tank.inBack = active && mc.options.keyDown.isDown();
        tank.inLeft = active && mc.options.keyLeft.isDown();
        tank.inRight = active && mc.options.keyRight.isDown();
        boolean cycle = ClientSetup.CYCLE.consumeClick();
        Net.CHANNEL.sendToServer(new Net.Control(active && mc.options.keyAttack.isDown(),
                active && mc.options.keyJump.isDown(), cycle));
    }

    /** 乗車中は左右クリックを射撃とズームに使う */
    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered e) {
        if (riding() && (e.isAttack() || e.isUseItem())) {
            e.setCanceled(true);
            e.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (riding() && Minecraft.getInstance().options.keyUse.isDown()) e.setFOV(e.getFOV() / 4);
    }

    @SubscribeEvent
    public static void hideRider(RenderPlayerEvent.Pre e) {
        if (e.getEntity().getVehicle() instanceof TankEntity) e.setCanceled(true);
    }
}
