package com.napuruhusu.kamado;

import com.napuruhusu.kamado.network.KamadoNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = KamadoMod.MOD_ID)
public final class CommonEvents {
    private CommonEvents() {
    }

    /** Tells the client the current speed when a player opens a furnace. */
    @SubscribeEvent
    public static void onContainerOpen(PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AbstractFurnaceBlockEntity furnace = FurnaceSpeed.furnaceOf(event.getContainer());
            if (furnace != null) {
                KamadoNetwork.sendSpeed(player, event.getContainer().containerId, FurnaceSpeed.get(furnace));
            }
        }
    }
}
