package com.telepathicgrunt.repurposedstructures.world.structures;

import com.telepathicgrunt.repurposedstructures.modinit.RSTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.MineshaftStructure;

import java.util.ArrayList;
import java.util.List;

public final class MineshaftWriteProtection {
    private static final ThreadLocal<Scope> ACTIVE = new ThreadLocal<>();

    private MineshaftWriteProtection() {}

    public static void place(Structure writer, WorldGenRegion region, StructureManager manager, ChunkPos target, Runnable place) {
        Scope previous = ACTIVE.get();
        Scope scope = writer instanceof MineshaftStructure ? scope(region, manager, target) : null;
        if (scope == null && previous == null) {
            place.run();
            return;
        }
        try {
            if (scope == null) ACTIVE.remove();
            else ACTIVE.set(scope);
            place.run();
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    private static Scope scope(WorldGenRegion region, StructureManager manager, ChunkPos target) {
        Registry<Structure> registry = region.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var protectedStructures = registry.get(RSTags.MINESHAFT_PROTECTED);
        if (protectedStructures.isEmpty() || protectedStructures.get().size() == 0) return null;

        var holders = protectedStructures.get();
        List<BoundingBox> boxes = new ArrayList<>();
        // Use the same region-bound manager and destination references as StructureStart placement.
        for (var start : manager.startsForStructure(target.x(), target.z(),
                structure -> !(structure instanceof MineshaftStructure) && holders.contains(registry.wrapAsHolder(structure)))) {
            for (var piece : start.getPieces()) {
                BoundingBox box = piece.getBoundingBox();
                if (box.intersects(target.getMinBlockX(), target.getMinBlockZ(), target.getMaxBlockX(), target.getMaxBlockZ())) {
                    boxes.add(box);
                }
            }
        }
        return boxes.isEmpty() ? null : new Scope(region, boxes);
    }

    public static boolean isActive(LevelReader level) {
        Scope scope = ACTIVE.get();
        return scope != null && scope.region == level;
    }

    public static boolean blocks(LevelReader level, BlockPos pos) {
        Scope scope = ACTIVE.get();
        if (scope == null || scope.region != level) return false;
        for (BoundingBox box : scope.boxes) {
            if (box.isInside(pos)) return true;
        }
        return false;
    }

    private record Scope(WorldGenRegion region, List<BoundingBox> boxes) {}
}
