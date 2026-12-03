package com.napuruhusu.kamado.mixin;

import com.napuruhusu.kamado.FurnaceSpeed;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Covers the furnace, blast furnace and smoker, which all share this tick method. */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityMixin {
    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void kamado$runExtraTicks(Level level, BlockPos pos, BlockState state,
                                             AbstractFurnaceBlockEntity furnace, CallbackInfo ci) {
        FurnaceSpeed.runExtraTicks(level, pos, furnace);
    }
}
