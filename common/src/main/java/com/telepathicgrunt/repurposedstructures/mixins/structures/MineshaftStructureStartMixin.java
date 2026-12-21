package com.telepathicgrunt.repurposedstructures.mixins.structures;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.telepathicgrunt.repurposedstructures.world.structures.MineshaftWriteProtection;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(StructureStart.class)
public abstract class MineshaftStructureStartMixin {
    @WrapMethod(method = "placeInChunk")
    private void repurposedstructures_scopeMineshaftWrites(WorldGenLevel level, StructureManager manager,
            ChunkGenerator generator, RandomSource random, BoundingBox bounds, ChunkPos target, Operation<Void> original) {
        if (level instanceof WorldGenRegion region) {
            StructureStart start = (StructureStart)(Object)this;
            MineshaftWriteProtection.place(start.getStructure(), region, manager, target,
                    () -> original.call(level, manager, generator, random, bounds, target));
        } else {
            original.call(level, manager, generator, random, bounds, target);
        }
    }
}
