package com.napuruhusu.kamado.smoketest;

import com.napuruhusu.kamado.FurnaceSpeed;
import com.napuruhusu.kamado.KamadoMod;
import com.napuruhusu.kamado.client.FurnaceScreenSlider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.gui.widget.ForgeSlider;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(modid = KamadoMod.MOD_ID, value = Dist.CLIENT)
public final class ClientSmokeTest {
    private static boolean started;
    private static int titleTicks;
    private static int passed;
    private static int failed;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || started || !Boolean.getBoolean("kamado.smoketest")) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof AccessibilityOnboardingScreen) {
            mc.setScreen(new TitleScreen());
        } else if (mc.screen instanceof TitleScreen && mc.getOverlay() == null && ++titleTicks > 40) {
            started = true;
            new Thread(ClientSmokeTest::run, "kamado-smoketest").start();
        }
    }

    private static void run() {
        Minecraft mc = Minecraft.getInstance();
        try {
            mc.execute(() -> createWorld(mc));
            require("world loaded", 240, () -> onClient(() -> mc.level != null && mc.player != null
                    && mc.screen == null && mc.getSingleplayerServer() != null));
            sleep(5000);
            MinecraftServer server = mc.getSingleplayerServer();
            BlockPos base = onServer(server, () -> player(server).blockPosition());
            speedTests(server, base);
            guiTests(mc, server, base);
        } catch (Throwable t) {
            failed++;
            System.out.println("[KAMADO-TEST] FAIL crashed: " + t);
            t.printStackTrace();
        } finally {
            System.out.println("[KAMADO-RESULT] passed=" + passed + " failed=" + failed);
            sleep(1000);
            mc.execute(mc::stop);
        }
    }

    private static void createWorld(Minecraft mc) {
        LevelSettings settings = new LevelSettings("smoketest", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel("smoketest", settings, new WorldOptions(1L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
    }

    // ---- server-side behaviour ----

    private static void speedTests(MinecraftServer server, BlockPos base) {
        long[] r = measure(server, base.offset(3, 0, -3), Blocks.FURNACE, Items.RAW_IRON, 8, 1, 100);
        check("1x furnace makes nothing in 100 ticks", r[0] == 0, "output=" + r[0] + " ticks=" + r[1]);

        r = measure(server, base.offset(3, 0, -2), Blocks.FURNACE, Items.RAW_IRON, 8, 10, 100);
        check("10x furnace makes ticks/20 items", Math.abs(r[0] - r[1] / 20) <= 1, "output=" + r[0] + " ticks=" + r[1]);

        r = measure(server, base.offset(3, 0, -1), Blocks.FURNACE, Items.RAW_IRON, 8, 200, 20);
        check("200x furnace makes 1 item per tick", Math.abs(r[0] - r[1]) <= 2, "output=" + r[0] + " ticks=" + r[1]);

        r = measure(server, base.offset(3, 0, 0), Blocks.BLAST_FURNACE, Items.RAW_IRON, 8, 200, 10);
        check("200x blast furnace makes 2 items per tick", Math.abs(r[0] - 2 * r[1]) <= 4, "output=" + r[0] + " ticks=" + r[1]);

        r = measure(server, base.offset(3, 0, 1), Blocks.SMOKER, Items.BEEF, 8, 200, 10);
        check("200x smoker makes 2 items per tick", Math.abs(r[0] - 2 * r[1]) <= 4, "output=" + r[0] + " ticks=" + r[1]);

        BlockPos fuelPos = base.offset(3, 0, 2);
        r = measure(server, fuelPos, Blocks.FURNACE, Items.RAW_IRON, 1, 200, 40);
        String after = onServer(server, () -> {
            AbstractFurnaceBlockEntity f = furnace(server, fuelPos);
            return f.getItem(0).getCount() + "," + f.getItem(1).getCount() + ","
                    + server.overworld().getBlockState(fuelPos).getValue(AbstractFurnaceBlock.LIT);
        });
        check("1 coal smelts exactly 8 items at 200x", r[0] == 8 && after.equals("56,0,false"),
                "output=" + r[0] + " input,fuel,lit=" + after);

        int reloaded = onServer(server, () -> {
            AbstractFurnaceBlockEntity f = furnace(server, fuelPos);
            CompoundTag tag = f.saveWithFullMetadata();
            BlockEntity copy = BlockEntity.loadStatic(fuelPos, server.overworld().getBlockState(fuelPos), tag);
            return FurnaceSpeed.get((AbstractFurnaceBlockEntity) copy);
        });
        check("speed survives save and load", reloaded == 200, "loaded=" + reloaded);
    }

    private static long[] measure(MinecraftServer server, BlockPos pos, Block block, Item input,
                                  int coal, int speed, int ticks) {
        long start = onServer(server, () -> {
            AbstractFurnaceBlockEntity f = place(server, pos, block);
            FurnaceSpeed.set(f, speed);
            f.setItem(0, new ItemStack(input, 64));
            f.setItem(1, new ItemStack(Items.COAL, coal));
            return (long) server.getTickCount();
        });
        require("ticks elapsed", 60, () -> onServer(server, () -> server.getTickCount() >= start + ticks));
        return onServer(server, () -> new long[]{
                furnace(server, pos).getItem(2).getCount(), server.getTickCount() - start});
    }

    // ---- GUI driven by real mouse input ----

    private static void guiTests(Minecraft mc, MinecraftServer server, BlockPos base) {
        BlockPos pos = base.offset(-2, 0, 0);
        onServer(server, () -> place(server, pos, Blocks.FURNACE));
        open(mc, server, pos);
        check("slider starts at 1x", sliderValue(mc) == 1, "value=" + sliderValue(mc));
        shot(mc, "01_open");

        int[] g = geometry(mc); // left, top, scale, scaledHeight
        int left = g[0], top = g[1], scale = g[2];
        int y = top - 14;

        cue("CLICK", scale, sliderX(left, 100), y);
        expectSpeed(server, pos, "click in the middle", 98, 102);

        cue("DRAG", scale, sliderX(left, 100), y, left + 206, top + 60);
        expectSpeed(server, pos, "drag past the right end", 200, 200);

        cue("WHEELDOWN", scale, left + 88, y);
        expectSpeed(server, pos, "wheel down", 199, 199);
        cue("WHEELUP", scale, left + 88, y);
        expectSpeed(server, pos, "wheel up", 200, 200);

        cue("DRAG", scale, sliderX(left, 150), y, left - 40, y);
        expectSpeed(server, pos, "drag past the left end", 1, 1);

        cue("CLICK", scale, sliderX(left, 200), y);
        expectSpeed(server, pos, "click on the right end", 200, 200);
        sleep(1000);
        shot(mc, "02_200x");

        onServer(server, () -> {
            AbstractFurnaceBlockEntity f = furnace(server, pos);
            f.setItem(0, new ItemStack(Items.RAW_IRON, 64));
            f.setItem(1, new ItemStack(Items.COAL, 8));
            return true;
        });
        sleep(1200);
        int output = onServer(server, () -> furnace(server, pos).getItem(2).getCount());
        check("furnace with 200x set by the slider smelts quickly", output >= 10, "output=" + output);
        shot(mc, "03_cooking");

        // Holding an item while using the slider must not throw it away.
        onServer(server, () -> {
            player(server).containerMenu.setCarried(new ItemStack(Items.DIAMOND, 5));
            player(server).containerMenu.broadcastChanges();
            return true;
        });
        require("client holds diamonds", 10,
                () -> onClient(() -> mc.player.containerMenu.getCarried().getCount() == 5));
        cue("DRAG", scale, sliderX(left, 100), y, left - 40, top + 80);
        expectSpeed(server, pos, "drag while holding an item", 1, 1);
        sleep(1500);
        String held = onServer(server, () -> {
            ServerPlayer p = player(server);
            int dropped = server.overworld().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(16)).size();
            return p.containerMenu.getCarried().getCount() + "," + dropped;
        });
        int clientHeld = onClient(() -> mc.player.containerMenu.getCarried().getCount());
        check("held item is not thrown", held.equals("5,0") && clientHeld == 5,
                "server held,dropped=" + held + " client held=" + clientHeld);
        onServer(server, () -> {
            player(server).containerMenu.setCarried(ItemStack.EMPTY);
            player(server).containerMenu.broadcastChanges();
            return true;
        });
        sleep(1000);

        cue("CLICK", scale, sliderX(left, 150), y);
        expectSpeed(server, pos, "click at 150", 148, 152);
        int chosen = onServer(server, () -> FurnaceSpeed.get(furnace(server, pos)));
        close(mc);
        open(mc, server, pos);
        check("reopened furnace shows the saved speed", sliderValue(mc) == chosen,
                "slider=" + sliderValue(mc) + " saved=" + chosen);

        // Recipe book moves the furnace screen sideways; the slider must follow.
        cue("CLICK", scale, left + 30, g[3] / 2 - 40);
        require("recipe book opened", 15, () -> onClient(() -> screen(mc).getGuiLeft() != left));
        sleep(1500);
        shot(mc, "04_recipe_book");
        int movedLeft = onClient(() -> screen(mc).getGuiLeft());
        cue("CLICK", scale, sliderX(movedLeft, 50), y);
        expectSpeed(server, pos, "slider follows the recipe book", 48, 52);
        cue("CLICK", scale, movedLeft + 30, g[3] / 2 - 40);
        require("recipe book closed", 15, () -> onClient(() -> screen(mc).getGuiLeft() == left));
        close(mc);

        BlockPos blast = base.offset(-2, 0, 1);
        onServer(server, () -> place(server, blast, Blocks.BLAST_FURNACE));
        open(mc, server, blast);
        check("blast furnace has its own slider at 1x", sliderValue(mc) == 1, "value=" + sliderValue(mc));
        shot(mc, "05_blast_furnace");
        close(mc);

        BlockPos smoker = base.offset(-2, 0, -1);
        onServer(server, () -> place(server, smoker, Blocks.SMOKER));
        open(mc, server, smoker);
        check("smoker has its own slider at 1x", sliderValue(mc) == 1, "value=" + sliderValue(mc));
        shot(mc, "06_smoker");
        close(mc);
    }

    // ---- helpers ----

    private static void open(Minecraft mc, MinecraftServer server, BlockPos pos) {
        onServer(server, () -> {
            player(server).openMenu(furnace(server, pos));
            return true;
        });
        require("slider visible", 20, () -> onClient(() -> mc.screen instanceof AbstractFurnaceScreen<?> s
                && sliderMenuMatches(s)));
        sleep(1500);
    }

    private static void close(Minecraft mc) {
        onClient(() -> {
            mc.player.closeContainer();
            return true;
        });
        require("screen closed", 10, () -> onClient(() -> mc.screen == null));
        sleep(700);
    }

    private static Object sliderObject() {
        try {
            Field field = FurnaceScreenSlider.class.getDeclaredField("slider");
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean sliderMenuMatches(AbstractFurnaceScreen<?> screen) {
        Object slider = sliderObject();
        if (slider == null) {
            return false;
        }
        try {
            Field field = slider.getClass().getDeclaredField("menu");
            field.setAccessible(true);
            return field.get(slider) == screen.getMenu();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int sliderValue(Minecraft mc) {
        return onClient(() -> ((ForgeSlider) sliderObject()).getValueInt());
    }

    private static AbstractFurnaceScreen<?> screen(Minecraft mc) {
        return (AbstractFurnaceScreen<?>) mc.screen;
    }

    private static int[] geometry(Minecraft mc) {
        return onClient(() -> new int[]{screen(mc).getGuiLeft(), screen(mc).getGuiTop(),
                (int) mc.getWindow().getGuiScale(), mc.getWindow().getGuiScaledHeight()});
    }

    private static int sliderX(int left, int value) {
        return (int) Math.round(left + 4 + 168.0 * (value - 1) / 199.0);
    }

    /** Asks the driver script to perform real mouse input at GUI coordinates. */
    private static void cue(String action, int scale, int... coords) {
        StringBuilder line = new StringBuilder("[KAMADO-CUE] ").append(action);
        for (int c : coords) {
            line.append(' ').append(c * scale);
        }
        System.out.println(line);
        sleep(2500);
    }

    private static void expectSpeed(MinecraftServer server, BlockPos pos, String name, int min, int max) {
        Supplier<Integer> speed = () -> onServer(server, () -> FurnaceSpeed.get(furnace(server, pos)));
        boolean ok = waitFor(10, () -> speed.get() >= min && speed.get() <= max);
        int shown = sliderValue(Minecraft.getInstance());
        check(name, ok && shown >= min && shown <= max, "server=" + speed.get() + " slider=" + shown);
    }

    private static void shot(Minecraft mc, String name) {
        onClient(() -> {
            Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), message -> {
            });
            return true;
        });
        sleep(800);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static AbstractFurnaceBlockEntity furnace(MinecraftServer server, BlockPos pos) {
        return (AbstractFurnaceBlockEntity) server.overworld().getBlockEntity(pos);
    }

    private static AbstractFurnaceBlockEntity place(MinecraftServer server, BlockPos pos, Block block) {
        ServerLevel level = server.overworld();
        level.setBlockAndUpdate(pos, block.defaultBlockState());
        return furnace(server, pos);
    }

    private static <T> T onClient(Supplier<T> task) {
        try {
            return Minecraft.getInstance().submit(task).get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static <T> T onServer(MinecraftServer server, Supplier<T> task) {
        try {
            return server.submit(task).get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean waitFor(int seconds, Supplier<Boolean> condition) {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (System.currentTimeMillis() < end) {
            if (condition.get()) {
                return true;
            }
            sleep(20);
        }
        return false;
    }

    private static void require(String name, int seconds, Supplier<Boolean> condition) {
        if (!waitFor(seconds, condition)) {
            throw new IllegalStateException("timed out: " + name);
        }
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            passed++;
        } else {
            failed++;
        }
        System.out.println("[KAMADO-TEST] " + (ok ? "PASS " : "FAIL ") + name + " (" + detail + ")");
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
