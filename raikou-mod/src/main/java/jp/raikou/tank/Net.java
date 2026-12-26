package jp.raikou.tank;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public final class Net {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RaikouMod.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record Control(boolean fire, boolean mg, boolean cycle) {
        void write(FriendlyByteBuf buf) {
            buf.writeBoolean(fire);
            buf.writeBoolean(mg);
            buf.writeBoolean(cycle);
        }

        static Control read(FriendlyByteBuf buf) {
            return new Control(buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                ServerPlayer p = ctx.get().getSender();
                if (p != null && p.getVehicle() instanceof TankEntity tank && tank.getControllingPassenger() == p) {
                    tank.fireHeld = fire;
                    tank.mgHeld = mg;
                    if (cycle) tank.cycleShell();
                }
            });
            ctx.get().setPacketHandled(true);
        }
    }

    static void register() {
        CHANNEL.registerMessage(0, Control.class, Control::write, Control::read, Control::handle);
    }
}
