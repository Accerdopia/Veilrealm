package com.veilrealms.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;

/** Finds the ground in a realm with a roof, where height maps only know the top of the roof. */
final class CavernFloor {
    /** Halfway between ground and roof: open air everywhere except inside the pillars. */
    private static final int MIDDLE = 106;
    static final int NONE = Integer.MIN_VALUE;

    /** Height of the ground block, or NONE inside a pillar. */
    static int at(GenerationContext context, int x, int z) {
        NoiseColumn column = context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState());
        int y = MIDDLE;
        if (!column.getBlock(y).isAir()) return NONE;
        while (y > context.heightAccessor().getMinBuildHeight() && column.getBlock(y).isAir()) y--;
        return y;
    }

    /** Average ground height of a square, or NONE if it contains a pillar or is too uneven. */
    static int level(GenerationContext context, BlockPos middle, int radius, int step, int maxSlope) {
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, sum = 0, count = 0;
        for (int x = -radius; x <= radius; x += step) for (int z = -radius; z <= radius; z += step) {
            int y = at(context, middle.getX() + x, middle.getZ() + z);
            if (y == NONE) return NONE;
            low = Math.min(low, y);
            high = Math.max(high, y);
            sum += y;
            count++;
        }
        return high - low > maxSlope ? NONE : Math.round((float) sum / count);
    }

    /** The quarter turn whose way out, this far from the middle, ends closest to the given height; -1 if all are too far off. */
    static int easiestWay(GenerationContext context, BlockPos middle, int distance, int floor, int maxStep) {
        int best = -1, least = maxStep + 1;
        for (int turn = 0; turn < 4; turn++) {
            BlockPos p = BuiltPiece.toWorld(middle, turn, distance, 0, 0);
            int y = at(context, p.getX(), p.getZ());
            if (y == NONE || Math.abs(y - floor) >= least) continue;
            least = Math.abs(y - floor);
            best = turn;
        }
        return best;
    }

    private CavernFloor() {}
}
