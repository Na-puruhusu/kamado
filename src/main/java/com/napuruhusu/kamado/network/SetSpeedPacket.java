package com.napuruhusu.kamado.network;

import com.napuruhusu.kamado.FurnaceSpeed;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client to server: the player moved the slider. */
public record SetSpeedPacket(int containerId, int speed) {
    static void encode(SetSpeedPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.containerId);
        buffer.writeVarInt(packet.speed);
    }

    static SetSpeedPacket decode(FriendlyByteBuf buffer) {
        return new SetSpeedPacket(buffer.readVarInt(), buffer.readVarInt());
    }

    static void handle(SetSpeedPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                FurnaceSpeed.requestChange(player, packet.containerId, packet.speed);
            }
        });
        context.setPacketHandled(true);
    }
}
