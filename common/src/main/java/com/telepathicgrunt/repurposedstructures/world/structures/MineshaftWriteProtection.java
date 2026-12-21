package com.telepathicgrunt.repurposedstructures.world.structures;

import com.telepathicgrunt.repurposedstructures.modinit.RSTags;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.MineshaftStructure;

import java.util.ArrayList;
import java.util.List;

public final class MineshaftWriteProtection {
    private static final ThreadLocal<Scope> ACTIVE = new ThreadLocal<>();
    // Vanilla createReferences and the FEATURES step's direct STRUCTURE_STARTS dependency.
    private static final int START_RADIUS = 8;
    private static final int WRITE_RADIUS = 1;

    private static final ThreadLocal<Scope> DUNGEON = new ThreadLocal<>();

    private MineshaftWriteProtection() {}

    public static void place(Structure writer, WorldGenRegion region, StructureManager manager, ChunkPos target, Runnable place) {
        Scope previous = ACTIVE.get();
        Scope scope = scope(writer, region, manager, target);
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

    public static boolean rejectsDungeon(WorldGenLevel level, BoundingBox room) {
        Scope scope = dungeonScope(level);
        return scope != null && scope.intersects(room);
    }

    public static boolean placeDungeon(WorldGenLevel level, BoundingBox room, Runnable place) {
        Scope scope = dungeonScope(level);
        if (scope == null) {
            place.run();
            return true;
        }
        if (scope.intersects(room)) return false;

        // RS's floating-plant cleanup can continue above the room. Keep those
        // incidental writes out of protected pieces too, without truncating the room.
        Scope previous = DUNGEON.get();
        try {
            DUNGEON.set(scope);
            place.run();
            return true;
        } finally {
            if (previous == null) DUNGEON.remove();
            else DUNGEON.set(previous);
        }
    }

    public static boolean blocksDungeonCleanup(LevelReader level, BlockPos pos) {
        return blocks(DUNGEON.get(), level, pos);
    }

    private static Scope dungeonScope(WorldGenLevel level) {
        if (!(level instanceof WorldGenRegion region)) return null;
        Registry<Structure> registry = region.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var targets = registry.get(RSTags.MINESHAFT_PROTECTED);
        if (targets.isEmpty() || targets.get().size() == 0) return null;
        return new Scope(region, region.getLevel().structureManager(), registry, targets.get(),
                registry.get(RSTags.RS_MINESHAFTS).orElse(null), region.getCenter());
    }

    private static Scope scope(Structure writer, WorldGenRegion region, StructureManager manager, ChunkPos target) {
        Registry<Structure> registry = region.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var protectedStructures = registry.get(RSTags.MINESHAFT_PROTECTED);
        if (protectedStructures.isEmpty() || protectedStructures.get().size() == 0) return null;
        var rsMineshafts = registry.get(RSTags.RS_MINESHAFTS);
        if (!(writer instanceof MineshaftStructure)
                && (rsMineshafts.isEmpty() || !rsMineshafts.get().contains(registry.wrapAsHolder(writer)))) return null;

        var scope = new Scope(region, manager, registry, protectedStructures.get(), rsMineshafts.orElse(null), target);
        Zone center = scope.zone(target);
        // Vanilla clips its writes to the placement chunk. RS's sealing processors can
        // write into the immediate neighbor even if there is no protected piece in this chunk.
        return writer instanceof MineshaftStructure && center.boxes.isEmpty() && !center.incomplete ? null : scope;
    }

    public static boolean isActive(LevelReader level) {
        Scope scope = ACTIVE.get();
        return scope != null && scope.region == level;
    }

    public static boolean blocks(LevelReader level, BlockPos pos) {
        return blocks(ACTIVE.get(), level, pos);
    }

    private static boolean blocks(Scope scope, LevelReader level, BlockPos pos) {
        if (scope == null || scope.region != level) return false;
        int x = pos.getX() >> 4;
        int z = pos.getZ() >> 4;
        // Never consult chunks beyond the native FEATURES write footprint.
        if (Math.abs(x - scope.center.x()) > WRITE_RADIUS || Math.abs(z - scope.center.z()) > WRITE_RADIUS) return true;
        Zone zone = scope.zones.get(ChunkPos.pack(x, z));
        if (zone == null) zone = scope.zone(new ChunkPos(x, z));
        if (zone.incomplete) return true;
        for (BoundingBox box : zone.boxes) {
            if (box.isInside(pos)) return true;
        }
        return false;
    }

    private record Zone(List<BoundingBox> boxes, boolean incomplete) {}

    private record Scope(WorldGenRegion region, StructureManager manager, Registry<Structure> registry,
                         HolderSet<Structure> targets, HolderSet<Structure> rsMineshafts, ChunkPos center,
                         Long2ObjectOpenHashMap<Zone> zones) {

        private Scope(WorldGenRegion region, StructureManager manager, Registry<Structure> registry,
                      HolderSet<Structure> targets, HolderSet<Structure> rsMineshafts, ChunkPos center) {
            this(region, manager, registry, targets, rsMineshafts, center, new Long2ObjectOpenHashMap<>());
        }

        private boolean intersects(BoundingBox box) {
            int minX = Math.max(box.minX() >> 4, this.center.x() - WRITE_RADIUS);
            int maxX = Math.min(box.maxX() >> 4, this.center.x() + WRITE_RADIUS);
            int minZ = Math.max(box.minZ() >> 4, this.center.z() - WRITE_RADIUS);
            int maxZ = Math.min(box.maxZ() >> 4, this.center.z() + WRITE_RADIUS);
            for (int x = minX; x <= maxX; ++x) {
                for (int z = minZ; z <= maxZ; ++z) {
                    Zone zone = this.zone(new ChunkPos(x, z));
                    if (zone.incomplete) return true;
                    for (BoundingBox piece : zone.boxes) {
                        if (piece.intersects(box)) return true;
                    }
                }
            }
            return false;
        }

        private Zone zone(ChunkPos target) {
            boolean incomplete = false;
            List<BoundingBox> boxes = new ArrayList<>();
            var refs = this.region.getChunk(target.x(), target.z(), ChunkStatus.STRUCTURE_REFERENCES).getAllReferences();
            for (var entry : refs.entrySet()) {
                var structure = entry.getKey();
                if (structure instanceof MineshaftStructure) continue;
                var holder = this.registry.wrapAsHolder(structure);
                if (!this.targets.contains(holder) || this.rsMineshafts != null && this.rsMineshafts.contains(holder)) continue;

                var iter = entry.getValue().iterator();
                while (iter.hasNext()) {
                    ChunkPos ref = ChunkPos.unpack(iter.nextLong());
                    if (Math.abs((long)ref.x() - this.center.x()) > START_RADIUS
                            || Math.abs((long)ref.z() - this.center.z()) > START_RADIUS) {
                        // Only an adjacent destination can reference a start one chunk beyond the
                        // current step's horizon. Skip its mine writes instead of fetching it.
                        incomplete = true;
                        continue;
                    }
                    var source = this.region.getChunk(ref.x(), ref.z(), ChunkStatus.STRUCTURE_STARTS);
                    var start = this.manager.getStartForStructure(structure, source);
                    if (start == null || !start.isValid()) continue;
                    for (var piece : start.getPieces()) {
                        BoundingBox box = piece.getBoundingBox();
                        if (box.intersects(target.getMinBlockX(), target.getMinBlockZ(), target.getMaxBlockX(), target.getMaxBlockZ())) {
                            boxes.add(box);
                        }
                    }
                }
            }
            Zone zone = new Zone(boxes, incomplete);
            this.zones.put(ChunkPos.pack(target.x(), target.z()), zone);
            return zone;
        }
    }
}
