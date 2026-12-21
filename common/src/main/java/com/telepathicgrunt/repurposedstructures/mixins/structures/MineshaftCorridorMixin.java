package com.telepathicgrunt.repurposedstructures.mixins.structures;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.telepathicgrunt.repurposedstructures.world.structures.MineshaftWriteProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.level.levelgen.structure.structures.MineshaftPieces$MineShaftCorridor")
public abstract class MineshaftCorridorMixin {
    // Reject the spawner before vanilla sets hasPlacedSpider or reads/mutates the block entity.
    @ModifyExpressionValue(method = "postProcess", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/structures/MineshaftPieces$MineShaftCorridor;isInterior(Lnet/minecraft/world/level/LevelReader;IIILnet/minecraft/world/level/levelgen/structure/BoundingBox;)Z",
            ordinal = 0))
    private boolean repurposedstructures_protectSpawner(boolean interior, @Local(argsOnly = true) WorldGenLevel level,
            @Local BlockPos.MutableBlockPos pos) {
        return interior && !MineshaftWriteProtection.blocks(level, pos);
    }
}
