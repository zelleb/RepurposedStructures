package com.telepathicgrunt.repurposedstructures.world.structures.placements;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.codec.RegistryCodecs;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class AdvancedRandomSpread extends RandomSpreadStructurePlacement {
    private static final ThreadLocal<Set<AdvancedRandomSpread>> ACTIVE_EXCLUSIONS = new ThreadLocal<>();

    public static final MapCodec<AdvancedRandomSpread> CODEC = RecordCodecBuilder.<AdvancedRandomSpread>mapCodec((instance) -> instance.group(
            Vec3i.offsetCodec(16).optionalFieldOf("locate_offset", Vec3i.ZERO).forGetter(AdvancedRandomSpread::locateOffset),
            AbstractSpreadingStructurePlacement.FrequencyReductionMethod.CODEC.optionalFieldOf("frequency_reduction_method", AbstractSpreadingStructurePlacement.FrequencyReductionMethod.DEFAULT).forGetter(AdvancedRandomSpread::frequencyReductionMethod),
            Codec.floatRange(0.0F, 1.0F).optionalFieldOf("frequency", 1.0F).forGetter(AdvancedRandomSpread::frequency),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("salt").forGetter(AdvancedRandomSpread::salt),
            AbstractSpreadingStructurePlacement.ExclusionZone.CODEC.optionalFieldOf("exclusion_zone").forGetter(AdvancedRandomSpread::exclusionZone),
            SuperExclusionZone.CODEC.optionalFieldOf("super_exclusion_zone").forGetter(AdvancedRandomSpread::superExclusionZone),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("spacing").forGetter(AdvancedRandomSpread::spacing),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("separation").forGetter(AdvancedRandomSpread::separation),
            RandomSpreadType.CODEC.optionalFieldOf("spread_type", RandomSpreadType.LINEAR).forGetter(AdvancedRandomSpread::spreadType),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("min_distance_from_world_origin").forGetter(AdvancedRandomSpread::minDistanceFromWorldOrigin),
            ExclusionBand.CODEC.listOf().optionalFieldOf("exclusion_zones", List.of()).forGetter(placement -> placement.exclusionZones)
    ).apply(instance, AdvancedRandomSpread::new)).validate(AdvancedRandomSpread::validate);

    private static DataResult<AdvancedRandomSpread> validate(AdvancedRandomSpread c) {
        if (!c.exclusionZones.isEmpty() && (c.exclusionZone().isPresent() || c.superExclusionZone().isPresent())) {
            return DataResult.error(() -> "exclusion_zones cannot be combined with exclusion_zone or super_exclusion_zone");
        }
        return c.spacing <= c.separation ? DataResult.error(() -> "Spacing has to be larger than separation") : DataResult.success(c);
    }

    private final int spacing;
    private final int separation;
    private final RandomSpreadType spreadType;
    private final Optional<Integer> minDistanceFromWorldOrigin;
    private final Optional<SuperExclusionZone> superExclusionZone;
    private final List<ExclusionBand> exclusionZones;

    public AdvancedRandomSpread(Vec3i locationOffset,
                                AbstractSpreadingStructurePlacement.FrequencyReductionMethod frequencyReductionMethod,
                                float frequency,
                                int salt,
                                Optional<ExclusionZone> exclusionZone,
                                Optional<SuperExclusionZone> superExclusionZone,
                                int spacing,
                                int separation,
                                RandomSpreadType spreadType,
                                Optional<Integer> minDistanceFromWorldOrigin
    ) {
        this(locationOffset, frequencyReductionMethod, frequency, salt, exclusionZone, superExclusionZone,
                spacing, separation, spreadType, minDistanceFromWorldOrigin, List.of());
    }

    private AdvancedRandomSpread(Vec3i locationOffset,
                                 AbstractSpreadingStructurePlacement.FrequencyReductionMethod frequencyReductionMethod,
                                 float frequency,
                                 int salt,
                                 Optional<ExclusionZone> exclusionZone,
                                 Optional<SuperExclusionZone> superExclusionZone,
                                 int spacing,
                                 int separation,
                                 RandomSpreadType spreadType,
                                 Optional<Integer> minDistanceFromWorldOrigin,
                                 List<ExclusionBand> exclusionZones) {
        super(locationOffset, frequencyReductionMethod, frequency, salt, exclusionZone, spacing, separation, spreadType);
        this.spacing = spacing;
        this.separation = separation;
        this.spreadType = spreadType;
        this.minDistanceFromWorldOrigin = minDistanceFromWorldOrigin;
        this.superExclusionZone = superExclusionZone;
        this.exclusionZones = List.copyOf(exclusionZones);

        if (spacing <= separation) {
            throw new RuntimeException("""
                Repurposed Structures: Spacing cannot be less or equal to separation.
                Please correct this error as there's no way to spawn this structure properly
                    Spacing: %s
                    Separation: %s.
            """.formatted(spacing, separation));
        }
    }

    @Override
    public int spacing() {
        return this.spacing;
    }

    @Override
    public int separation() {
        return this.separation;
    }

    @Override
    public RandomSpreadType spreadType() {
        return this.spreadType;
    }

    public Optional<Integer> minDistanceFromWorldOrigin() {
        return this.minDistanceFromWorldOrigin;
    }

    public Optional<SuperExclusionZone> superExclusionZone() {
        return this.superExclusionZone;
    }

    @Override
    public boolean isStructureChunk(ChunkGeneratorStructureState state, int x, int z) {
        Set<AdvancedRandomSpread> active = ACTIVE_EXCLUSIONS.get();
        if (active == null) {
            // Check the ordinary gates before allocating a call path for a candidate.
            if (!passesLegacyPlacement(state, x, z)) {
                return false;
            }
            if (this.exclusionZones.isEmpty()) {
                return true;
            }
        }

        // Track the call path, not chunks or previously visited siblings. A cycle can revisit a
        // placement at a different chunk, including through vanilla or another mod's guards.
        boolean root = active == null;
        if (root) {
            active = Collections.newSetFromMap(new IdentityHashMap<>());
            ACTIVE_EXCLUSIONS.set(active);
        }
        if (!active.add(this)) {
            throw new IllegalStateException("Cyclic structure-set exclusion involving advanced random spread (salt " + this.salt() + ")");
        }
        try {
            if (!root && !passesLegacyPlacement(state, x, z)) {
                return false;
            }
            for (ExclusionBand zone : this.exclusionZones) {
                for (Holder<StructureSet> target : zone.otherSet()) {
                    if (target.value().placement() == this) {
                        throw new IllegalStateException("exclusion_zones cannot target its own structure set: "
                                + target.unwrapKey().map(Object::toString).orElse("inline set (salt " + this.salt() + ")"));
                    }
                    if (state.hasStructureChunkInRange(target, x, z, zone.chunkCount())) {
                        return false;
                    }
                }
            }
            return true;
        }
        finally {
            active.remove(this);
            if (root) {
                ACTIVE_EXCLUSIONS.remove();
            }
        }
    }

    private boolean passesLegacyPlacement(ChunkGeneratorStructureState state, int x, int z) {
        return super.isStructureChunk(state, x, z)
                && (this.superExclusionZone.isEmpty() || !this.superExclusionZone.get().isPlacementForbidden(state, x, z));
    }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
        int regionX = Math.floorDiv(x, this.spacing);
        int regionZ = Math.floorDiv(z, this.spacing);
        WorldgenRandom worldgenrandom = new WorldgenRandom(new LegacyRandomSource(0L));
        worldgenrandom.setLargeFeatureWithSalt(seed, regionX, regionZ, this.salt());
        int diff = this.spacing - this.separation;
        int offsetX = this.spreadType.evaluate(worldgenrandom, diff);
        int offsetZ = this.spreadType.evaluate(worldgenrandom, diff);
        return new ChunkPos(regionX * this.spacing + offsetX, regionZ * this.spacing + offsetZ);
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState chunkGeneratorStructureState, int x, int z) {
        if (minDistanceFromWorldOrigin.isPresent()) {
            long xBlockPos = x * 16L;
            long zBlockPos = z * 16L;
            if ((xBlockPos * xBlockPos) + (zBlockPos * zBlockPos) <
                (((long) minDistanceFromWorldOrigin.get()) * minDistanceFromWorldOrigin.get()))
            {
                return false;
            }
        }

        ChunkPos chunkPos = this.getPotentialStructureChunk(chunkGeneratorStructureState.getLevelSeed(), x, z);
        return chunkPos.x() == x && chunkPos.z() == z;
    }

    @Override
    public MapCodec<RandomSpreadStructurePlacement> codec() {
        return (MapCodec<RandomSpreadStructurePlacement>)(Object)CODEC;
    }

    private record ExclusionBand(HolderSet<StructureSet> otherSet, int chunkCount) {
        private static final Codec<ExclusionBand> CODEC = RecordCodecBuilder.create(builder -> builder.group(
                RegistryCodecs.holderSet(Registries.STRUCTURE_SET, StructureSet.DIRECT_CODEC).fieldOf("other_set").forGetter(ExclusionBand::otherSet),
                Codec.intRange(1, 64).fieldOf("chunk_count").forGetter(ExclusionBand::chunkCount)
        ).apply(builder, ExclusionBand::new));
    }

    public record SuperExclusionZone(HolderSet<StructureSet> otherSet, int chunkCount, Optional<Integer> allowedChunkCount) {
        public static final Codec<AdvancedRandomSpread.SuperExclusionZone> CODEC = RecordCodecBuilder.create(builder -> builder.group(
                RegistryCodecs.holderSet(Registries.STRUCTURE_SET, StructureSet.DIRECT_CODEC).fieldOf("other_set").forGetter(AdvancedRandomSpread.SuperExclusionZone::otherSet),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("chunk_count").forGetter(AdvancedRandomSpread.SuperExclusionZone::chunkCount),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("allowed_chunk_count").forGetter(AdvancedRandomSpread.SuperExclusionZone::allowedChunkCount)
        ).apply(builder, AdvancedRandomSpread.SuperExclusionZone::new));

        boolean isPlacementForbidden(ChunkGeneratorStructureState chunkGeneratorStructureState, int l, int j) {
            for (Holder<StructureSet> holder : this.otherSet) {
                if (chunkGeneratorStructureState.hasStructureChunkInRange(holder, l, j, this.chunkCount)) {
                    return true;
                }
            }

            if (this.allowedChunkCount.isPresent() && this.allowedChunkCount.get() > this.chunkCount) {
                boolean isAnyInRange = false;
                for (Holder<StructureSet> holder : this.otherSet) {
                    if (chunkGeneratorStructureState.hasStructureChunkInRange(holder, l, j, this.allowedChunkCount.get())) {
                        isAnyInRange = true;
                    }
                }
                if (!isAnyInRange) {
                    return false;
                }
            }

            return false;
        }
    }
}
