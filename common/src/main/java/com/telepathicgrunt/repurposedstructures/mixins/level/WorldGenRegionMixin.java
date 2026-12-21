
package com.telepathicgrunt.repurposedstructures.mixins.level;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.telepathicgrunt.repurposedstructures.configs.RSMainConfig;
import com.telepathicgrunt.repurposedstructures.services.PlatformService;
import com.telepathicgrunt.repurposedstructures.world.structures.MineshaftWriteProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WorldGenRegion.class, priority = 1200)
public class WorldGenRegionMixin {

    // Silence logspam that is only solveable by Mojang by skipping the logging check in production:
    // https://report.bugs.mojang.com/servicedesk/customer/portal/2/MC-308792
    @WrapOperation(method = "getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/WorldGenRegion;warnIfReadOutsideWriteZone(II)V"),
            require = 0)
    private void repurposedstructures_skipWriteBoundCheckLogging1(WorldGenRegion instance, int chunkX, int chunkZ, Operation<Void> original) {
        if (RSMainConfig.disableLogspamHiding || PlatformService.INSTANCE.isDevEnvironment()) {
            original.call(instance, chunkX, chunkZ);
        }
    }

    @WrapOperation(method = "getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/WorldGenRegion;warnIfReadOutsideWriteZone(II)V"),
            require = 0)
    private void repurposedstructures_skipWriteBoundCheckLogging2(WorldGenRegion instance, int chunkX, int chunkZ, Operation<Void> original) {
        if (RSMainConfig.disableLogspamHiding || PlatformService.INSTANCE.isDevEnvironment()) {
            original.call(instance, chunkX, chunkZ);
        }
    }

    @Inject(method = "setBlock", at = @At("HEAD"), cancellable = true)
    private void repurposedstructures_protectMineshaftWrite(BlockPos pos, BlockState state, int flags, int limit,
            CallbackInfoReturnable<Boolean> cir) {
        if (MineshaftWriteProtection.blocks((WorldGenRegion)(Object)this, pos)) cir.setReturnValue(false);
    }

    @Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
    private void repurposedstructures_protectMineshaftEntity(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (MineshaftWriteProtection.blocks((WorldGenRegion)(Object)this, entity.blockPosition())) cir.setReturnValue(false);
    }
}
