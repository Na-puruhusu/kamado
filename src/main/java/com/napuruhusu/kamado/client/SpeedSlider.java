package com.napuruhusu.kamado.client;

import com.napuruhusu.kamado.FurnaceSpeed;
import com.napuruhusu.kamado.network.KamadoNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraftforge.client.gui.widget.ForgeSlider;

/** Integer slider from 1x to 200x that reports changes to the server. */
final class SpeedSlider extends ForgeSlider {
    private final AbstractContainerMenu menu;
    private int speed;

    SpeedSlider(AbstractContainerMenu menu, int width, int height, int speed) {
        super(0, 0, width, height,
                Component.translatable("kamado.slider.prefix"),
                Component.translatable("kamado.slider.suffix"),
                FurnaceSpeed.MIN, FurnaceSpeed.MAX, speed, 1.0D, 0, true);
        this.menu = menu;
        this.speed = speed;
    }

    AbstractContainerMenu menu() {
        return menu;
    }

    /** Updates the display with a value coming from the server. */
    void showSpeed(int newSpeed) {
        speed = newSpeed;
        setValue(newSpeed);
    }

    void step(int amount) {
        setValue(FurnaceSpeed.clamp(speed + amount));
        applyValue();
    }

    @Override
    protected void applyValue() {
        int newSpeed = getValueInt();
        if (newSpeed != speed) {
            speed = newSpeed;
            KamadoNetwork.requestSpeed(menu.containerId, newSpeed);
        }
    }
}
