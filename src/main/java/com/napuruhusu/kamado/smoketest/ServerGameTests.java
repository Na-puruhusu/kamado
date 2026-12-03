package com.napuruhusu.kamado.smoketest;

import com.napuruhusu.kamado.FurnaceSpeed;
import com.napuruhusu.kamado.KamadoMod;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Runs on a dedicated server, so it also proves the mod loads without client classes. */
@GameTestHolder(KamadoMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class ServerGameTests {
    @GameTest(template = "empty")
    public static void fastFurnaceOnDedicatedServer(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, Blocks.FURNACE);
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) helper.getBlockEntity(pos);
        FurnaceSpeed.set(furnace, 200);
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 64));
        furnace.setItem(1, new ItemStack(Items.COAL, 1));
        helper.runAfterDelay(30, () -> {
            int output = furnace.getItem(2).getCount();
            System.out.println("[KAMADO-SERVER] output after 30 ticks with 1 coal = " + output);
            helper.assertTrue(output == 8, "expected 8 ingots, got " + output);
            helper.succeed();
        });
    }
}
