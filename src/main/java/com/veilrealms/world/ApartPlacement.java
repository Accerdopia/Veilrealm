package com.veilrealms.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * One place in every cell of a grid, like the ordinary random spread, but far enough from the structures of another grid. The
 * exclusion zone of the game gives a cell up when its place is too close; here another place in the same cell is taken. Where
 * the first place was good nothing changes, so structures of older worlds stay where they are.
 */
public class ApartPlacement extends RandomSpreadStructurePlacement {
    /** The other grid, a random spread without conditions, and how many chunks to keep away from it. */
    public record Other(int salt, int spacing, int separation, int distance) {
        static final Codec<Other> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("salt").forGetter(Other::salt), Codec.intRange(1, 4096).fieldOf("spacing").forGetter(Other::spacing),
                Codec.intRange(0, 4096).fieldOf("separation").forGetter(Other::separation), Codec.intRange(1, 64).fieldOf("distance").forGetter(Other::distance)).apply(i, Other::new));
    }

    public static final MapCodec<ApartPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("salt").forGetter(p -> p.salt()), Codec.intRange(1, 4096).fieldOf("spacing").forGetter(RandomSpreadStructurePlacement::spacing),
            Codec.intRange(0, 4096).fieldOf("separation").forGetter(RandomSpreadStructurePlacement::separation), Other.CODEC.fieldOf("away_from").forGetter(p -> p.other)).apply(i, ApartPlacement::new));

    private final Other other;
    private final RandomSpreadStructurePlacement others;

    public ApartPlacement(int salt, int spacing, int separation, Other other) {
        super(spacing, separation, RandomSpreadType.LINEAR, salt);
        this.other = other;
        others = new RandomSpreadStructurePlacement(other.spacing, other.separation, RandomSpreadType.LINEAR, other.salt);
    }

    /** Without a good place this is the first one, which {@link #isFree} then refuses. */
    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
        ChunkPos first = super.getPotentialStructureChunk(seed, x, z);
        if (isFree(seed, first.x, first.z)) return first;
        int cellX = Math.floorDiv(x, spacing()) * spacing(), cellZ = Math.floorDiv(z, spacing()) * spacing(), wide = spacing() - separation(), all = wide * wide;
        int from = RandomSource.create(seed + ChunkPos.asLong(first.x, first.z) * 31 + salt()).nextInt(all);
        for (int k = 0; k < all; k++) {
            int at = (from + k) % all, px = cellX + at % wide, pz = cellZ + at / wide;
            if (isFree(seed, px, pz)) return new ChunkPos(px, pz);
        }
        return first;
    }

    private boolean isFree(long seed, int x, int z) {
        int d = other.distance;
        for (int cx = Math.floorDiv(x - d, other.spacing); cx <= Math.floorDiv(x + d, other.spacing); cx++) for (int cz = Math.floorDiv(z - d, other.spacing); cz <= Math.floorDiv(z + d, other.spacing); cz++) {
            ChunkPos p = others.getPotentialStructureChunk(seed, cx * other.spacing, cz * other.spacing);
            if (Math.abs(p.x - x) <= d && Math.abs(p.z - z) <= d) return false;
        }
        return true;
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
        return super.isPlacementChunk(state, x, z) && isFree(state.getLevelSeed(), x, z);
    }

    /** Also asked by the search for the nearest structure, which then skips cells without a good place at once. */
    @Override
    public boolean applyAdditionalChunkRestrictions(int x, int z, long seed) {
        return super.applyAdditionalChunkRestrictions(x, z, seed) && isFree(seed, x, z);
    }

    @Override
    public StructurePlacementType<?> type() {
        return ModWorldgen.APART.get();
    }
}