package com.napuruhusu.kamado;

import com.napuruhusu.kamado.network.KamadoNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Per-furnace speed multiplier. Everything here runs on the server side. */
public final class FurnaceSpeed {
    public static final int MIN = 1;
    public static final int MAX = 200;

    private static final String KEY = "kamado_speed";
    private static final ThreadLocal<Boolean> RUNNING_EXTRA_TICKS = ThreadLocal.withInitial(() -> false);

    private FurnaceSpeed() {
    }

    public static int clamp(int speed) {
        return Mth.clamp(speed, MIN, MAX);
    }

    public static int get(AbstractFurnaceBlockEntity furnace) {
        // A missing key reads as 0, which clamps to the vanilla speed.
        return clamp(furnace.getPersistentData().getInt(KEY));
    }

    public static void set(AbstractFurnaceBlockEntity furnace, int speed) {
        furnace.getPersistentData().putInt(KEY, clamp(speed));
        furnace.setChanged();
    }

    /** Returns the furnace block entity behind an open menu, or null if there is none. */
    public static AbstractFurnaceBlockEntity furnaceOf(AbstractContainerMenu menu) {
        if (menu instanceof AbstractFurnaceMenu
                && menu.getSlot(0).container instanceof AbstractFurnaceBlockEntity furnace) {
            return furnace;
        }
        return null;
    }

    /**
     * Called after each vanilla furnace tick. Runs the vanilla tick (speed - 1) more times,
     * so cooking and fuel consumption are accelerated by the same factor.
     */
    public static void runExtraTicks(Level level, BlockPos pos, AbstractFurnaceBlockEntity furnace) {
        if (RUNNING_EXTRA_TICKS.get()) {
            return;
        }
        int speed = get(furnace);
        if (speed <= MIN) {
            return;
        }

        RUNNING_EXTRA_TICKS.set(true);
        try {
            for (int i = 1; i < speed && !furnace.isRemoved(); i++) {
                BlockState state = level.getBlockState(pos);
                // An unlit furnace has nothing left to do during this game tick.
                if (!state.hasProperty(AbstractFurnaceBlock.LIT) || !state.getValue(AbstractFurnaceBlock.LIT)) {
                    break;
                }
                AbstractFurnaceBlockEntity.serverTick(level, pos, state, furnace);
            }
        } finally {
            RUNNING_EXTRA_TICKS.set(false);
        }
    }

    /** Handles a slider change sent by a client. */
    public static void requestChange(ServerPlayer player, int containerId, int speed) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu.containerId != containerId || player.isSpectator() || !menu.stillValid(player)) {
            return;
        }
        AbstractFurnaceBlockEntity furnace = furnaceOf(menu);
        if (furnace == null) {
            return;
        }
        set(furnace, speed);

        // Keep the sliders of other players looking at the same furnace up to date.
        for (ServerPlayer other : player.server.getPlayerList().getPlayers()) {
            if (other != player && furnaceOf(other.containerMenu) == furnace) {
                KamadoNetwork.sendSpeed(other, other.containerMenu.containerId, get(furnace));
            }
        }
    }
}
