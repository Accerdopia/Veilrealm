package com.veilrealms.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;

/** Finds the top of the islands. Between them there is nothing at all. */
final class SkyFloor {
    static final int NONE = Integer.MIN_VALUE;

    /** Height of the highest ground block, or NONE where there is only sky. */
    static int at(GenerationContext context, int x, int z) {
        int y = context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState()) - 1;
        return y <= context.heightAccessor().getMinBuildHeight() ? NONE : y;
    }

    /** Average height of a square of land, or NONE if a part of it is missing or it is too uneven. */
    static int level(GenerationContext context, BlockPos middle, int radius, int step, int maxSlope) {
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, sum = 0, count = 0;
        for (int x = -radius; x <= radius; x += step) for (int z = -radius; z <= radius; z += step) {
            int y = at(context, middle.getX() + x, middle.getZ() + z);
            if (y == NONE) return NONE;
            low = Math.min(low, y);
            high = Math.max(high, y);
            if (high - low > maxSlope) return NONE;
            sum += y;
            count++;
        }
        return Math.round((float) sum / count);
    }

    private SkyFloor() {}
}
