package com.napuruhusu.kamado.client;

import com.napuruhusu.kamado.FurnaceSpeed;
import com.napuruhusu.kamado.KamadoMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ContainerScreenEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Draws the speed slider above the furnace screens and feeds it mouse input.
 *
 * <p>The input is handled here rather than by registering a normal widget, because container
 * screens do not forward drags to widgets, and treat a click outside their background as
 * "throw the held item".
 */
@Mod.EventBusSubscriber(modid = KamadoMod.MOD_ID, value = Dist.CLIENT)
public final class FurnaceScreenSlider {
    private static final int HEIGHT = 20;
    private static final int GAP = 4;
    /** Below this width the open recipe book covers the whole furnace screen. */
    private static final int NARROW_SCREEN_WIDTH = 379;

    private static AbstractContainerMenu syncedMenu;
    private static int syncedSpeed = FurnaceSpeed.MIN;
    private static SpeedSlider slider;
    /** Mouse button that was pressed on the slider and not yet released, or -1. */
    private static int heldButton = -1;

    private FurnaceScreenSlider() {
    }

    /** Called when the server reports the speed of the open furnace. */
    public static void receive(int containerId, int speed) {
        Player player = Minecraft.getInstance().player;
        if (player == null || player.containerMenu.containerId != containerId) {
            return;
        }
        syncedMenu = player.containerMenu;
        syncedSpeed = FurnaceSpeed.clamp(speed);
        if (slider != null && slider.menu() == syncedMenu) {
            slider.showSpeed(syncedSpeed);
        }
    }

    /** Returns the slider for this screen, or null if the screen should not have one. */
    private static SpeedSlider sliderFor(Screen screen) {
        if (!(screen instanceof AbstractFurnaceScreen<?> furnaceScreen)
                || furnaceScreen.getMenu() != syncedMenu) {
            return null;
        }
        if (furnaceScreen.getRecipeBookComponent().isVisible() && furnaceScreen.width < NARROW_SCREEN_WIDTH) {
            return null;
        }
        if (slider == null || slider.menu() != syncedMenu) {
            slider = new SpeedSlider(syncedMenu, furnaceScreen.getXSize(), HEIGHT, syncedSpeed);
            heldButton = -1;
        }
        // The recipe book shifts the screen sideways, so follow it every time.
        slider.setX(furnaceScreen.getGuiLeft());
        slider.setY(Math.max(0, furnaceScreen.getGuiTop() - HEIGHT - GAP));
        return slider;
    }

    @SubscribeEvent
    public static void onRender(ContainerScreenEvent.Render.Background event) {
        SpeedSlider current = sliderFor(event.getContainerScreen());
        if (current != null) {
            current.render(event.getGuiGraphics(), event.getMouseX(), event.getMouseY(), 0.0F);
        }
    }

    @SubscribeEvent
    public static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        heldButton = -1;
        SpeedSlider current = sliderFor(event.getScreen());
        if (current != null && current.isMouseOver(event.getMouseX(), event.getMouseY())) {
            heldButton = event.getButton();
            current.mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMouseDragged(ScreenEvent.MouseDragged.Pre event) {
        SpeedSlider current = sliderFor(event.getScreen());
        if (current != null && heldButton == event.getMouseButton()) {
            current.mouseDragged(event.getMouseX(), event.getMouseY(), event.getMouseButton(),
                    event.getDragX(), event.getDragY());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMouseReleased(ScreenEvent.MouseButtonReleased.Pre event) {
        SpeedSlider current = sliderFor(event.getScreen());
        if (current != null && heldButton == event.getButton()) {
            current.mouseReleased(event.getMouseX(), event.getMouseY(), event.getButton());
            heldButton = -1;
            event.setCanceled(true);
        }
    }

    /** Mouse wheel over the slider: fine adjustment by 1, or by 10 while holding Shift. */
    @SubscribeEvent
    public static void onMouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
        SpeedSlider current = sliderFor(event.getScreen());
        if (current != null && current.isMouseOver(event.getMouseX(), event.getMouseY())) {
            int step = Screen.hasShiftDown() ? 10 : 1;
            current.step((int) Math.signum(event.getScrollDelta()) * step);
            event.setCanceled(true);
        }
    }
}
