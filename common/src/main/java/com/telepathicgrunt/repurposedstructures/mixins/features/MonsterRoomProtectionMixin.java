package com.telepathicgrunt.repurposedstructures.mixins.features;

import com.telepathicgrunt.repurposedstructures.world.structures.MineshaftWriteProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.MonsterRoomFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.function.Predicate;

@Mixin(MonsterRoomFeature.class)
public abstract class MonsterRoomProtectionMixin {
    // At the vanilla wall-opening limit, the random dimensions and all validation
    // reads are complete, but there have not been any block or block entity writes.
    @Inject(method = "place", at = @At(value = "CONSTANT", args = "intValue=5"),
            cancellable = true, locals = LocalCapture.CAPTURE_FAILHARD)
    private void repurposedstructures$rejectOverlappingRoom(
            WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin,
            CallbackInfoReturnable<Boolean> cir, Predicate<?> replaceable, int roofWrite,
            int xRadius, int minX, int maxX, int minY, int roofCheck, int zRadius,
            int minZ, int maxZ, int openings) {
        if (openings >= 1 && openings <= 5 && MineshaftWriteProtection.rejectsDungeon(level,
                BoundingBox.fromCorners(origin.offset(minX, minY, minZ), origin.offset(maxX, roofWrite, maxZ)))) {
            cir.setReturnValue(false);
        }
    }
}
