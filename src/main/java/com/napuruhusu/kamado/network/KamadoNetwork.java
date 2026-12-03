package com.napuruhusu.kamado.network;

import com.napuruhusu.kamado.KamadoMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class KamadoNetwork {
    private static final String PROTOCOL_VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(KamadoMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private KamadoNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, SetSpeedPacket.class,
                SetSpeedPacket::encode, SetSpeedPacket::decode, SetSpeedPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, SyncSpeedPacket.class,
                SyncSpeedPacket::encode, SyncSpeedPacket::decode, SyncSpeedPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    /** Client to server. */
    public static void requestSpeed(int containerId, int speed) {
        CHANNEL.sendToServer(new SetSpeedPacket(containerId, speed));
    }

    /** Server to client. */
    public static void sendSpeed(ServerPlayer player, int containerId, int speed) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SyncSpeedPacket(containerId, speed));
    }
}
