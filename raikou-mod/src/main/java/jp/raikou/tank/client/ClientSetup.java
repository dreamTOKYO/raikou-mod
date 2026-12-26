package jp.raikou.tank.client;

import com.mojang.blaze3d.platform.InputConstants;
import jp.raikou.tank.RaikouMod;
import jp.raikou.tank.TankEntity;
import jp.raikou.tank.TankKind;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = RaikouMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    static final KeyMapping CYCLE = new KeyMapping("key.raikou.cycle", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R, "itemGroup.raikou");

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(CYCLE);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(RaikouMod.MBT.get(), TankRenderer::new);
        e.registerEntityRenderer(RaikouMod.BMPT.get(), TankRenderer::new);
        e.registerEntityRenderer(RaikouMod.GAT.get(), TankRenderer::new);
        e.registerEntityRenderer(RaikouMod.SHELL.get(), NoopRenderer::new);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("tank", (gui, g, partial, w, h) -> hud(g, w, h));
    }

    private static void hud(GuiGraphics g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !(mc.player.getVehicle() instanceof TankEntity t)) return;
        int x = 8, y = h - 70;
        String weapon = t.kind == TankKind.GAT ? "バルカン砲"
                : t.kind == TankKind.BMPT && t.getShell() == 0 ? "35mm機関砲" : TankEntity.SHELL_NAMES[t.getShell()];
        g.drawString(mc.font, "耐久 " + (int) t.getHealth() + " / " + (int) t.kind.maxHealth, x, y, 0xFFFFFF);
        g.drawString(mc.font, weapon + "  残り " + t.getAmmo(), x, y + 11, 0xFFD060);
        g.drawString(mc.font, "機関銃 " + t.getMgAmmo(), x, y + 22, 0xCCCCCC);
        g.drawString(mc.font, t.kmh() + " km/h", x, y + 33, 0xCCCCCC);
        if (t.kind == TankKind.GAT) {
            g.drawString(mc.font, "砲身温度 " + (int) t.getHeat() + "%", x, y + 44, t.getHeat() > 70 ? 0xFF5030 : 0xCCCCCC);
        } else if (t.getReload() > 0) {
            g.drawString(mc.font, String.format("装填中 %.1f", t.getReload() / 20.0), x, y + 44, 0xFF8060);
        }
        if (!mc.options.getCameraType().isFirstPerson()) {
            g.drawCenteredString(mc.font, "+", w / 2, h / 2 - 4, 0xFFFFFF);
        }
    }
}
