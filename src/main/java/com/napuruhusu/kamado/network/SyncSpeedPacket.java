package com.napuruhusu.kamado.network;

import com.napuruhusu.kamado.client.FurnaceScreenSlider;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server to client: the speed of the furnace the player has open. */
public record SyncSpeedPacket(int containerId, int speed) {
    static void encode(SyncSpeedPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.containerId);
        buffer.writeVarInt(packet.speed);
    }

    static SyncSpeedPacket decode(FriendlyByteBuf buffer) {
        return new SyncSpeedPacket(buffer.readVarInt(), buffer.readVarInt());
    }

    static void handle(SyncSpeedPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> FurnaceScreenSlider.receive(packet.containerId, packet.speed)));
        context.setPacketHandled(true);
    }
}
