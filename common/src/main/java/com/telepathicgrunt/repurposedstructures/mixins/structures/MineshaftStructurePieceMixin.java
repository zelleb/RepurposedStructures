package com.telepathicgrunt.repurposedstructures.mixins.structures;

import com.telepathicgrunt.repurposedstructures.world.structures.MineshaftWriteProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructurePiece.class)
public abstract class MineshaftStructurePieceMixin {
    @Shadow
    protected abstract BlockPos.MutableBlockPos getWorldPos(int x, int y, int z);

    // Skip placement-associated fluid ticks and shape postprocessing as well as the write.
    @Inject(method = "placeBlock", at = @At("HEAD"), cancellable = true)
    private void repurposedstructures_protectPieceBlock(WorldGenLevel level, BlockState state,
            int x, int y, int z, BoundingBox bounds, CallbackInfo ci) {
        if (MineshaftWriteProtection.isActive(level) && MineshaftWriteProtection.blocks(level, this.getWorldPos(x, y, z))) {
            ci.cancel();
        }
    }
}
