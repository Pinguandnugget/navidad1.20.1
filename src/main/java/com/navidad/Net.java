package com.navidad;

import com.navidad.client.SkyShow;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public class Net {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(NavidadMod.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    /** tick < 0 apaga el show. */
    public record Show(BlockPos center, int tick) {
        void encode(FriendlyByteBuf b) {
            b.writeBlockPos(center);
            b.writeInt(tick);
        }

        static Show decode(FriendlyByteBuf b) {
            return new Show(b.readBlockPos(), b.readInt());
        }

        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> SkyShow.receive(center, tick)));
            ctx.get().setPacketHandled(true);
        }
    }

    public static void register() {
        CHANNEL.registerMessage(0, Show.class, Show::encode, Show::decode, Show::handle);
    }

    public static void sendShow(ServerLevel level, BlockPos center, int tick) {
        CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension), new Show(center, tick));
    }
}
