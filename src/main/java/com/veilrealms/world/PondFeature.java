package com.veilrealms.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A shallow pond in even ground. The game's own lakes ask for biomes outside of the region being made, and crash there if they hold water. */
public class PondFeature extends Feature<NoneFeatureConfiguration> {
    public PondFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        if (GiantMushroomFeature.isTaken(level, origin, 8)) return false;
        double wide = 3 + context.random().nextDouble() * 2.5, deep = 3 + context.random().nextDouble() * 2.5;
        // the water stands as high as the lowest spot of the shore; higher ground is dug away
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            if (Math.hypot(x / wide, z / deep) > 1.45) continue;
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX() + x, origin.getZ() + z) - 1;
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        if (high - low > 4 || low < level.getMinBuildHeight() + 8) return false;
        for (int pass = 0; pass < 2; pass++) for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            double r = Math.hypot(x / wide, z / deep);
            BlockPos p = new BlockPos(origin.getX() + x, low, origin.getZ() + z);
            if (pass == 0) {
                if (r > 1.45) continue;
                for (int y = 0; y < 4; y++) if (!level.getBlockState(p.below(y)).isSolidRender(level, p.below(y))) return false;
            } else if (r < 1) {
                setBlock(level, p, Blocks.WATER.defaultBlockState());
                if (r < 0.6) setBlock(level, p.below(), Blocks.WATER.defaultBlockState());
                for (int y = low + 1; y <= high; y++) setBlock(level, p.atY(y), Blocks.AIR.defaultBlockState());
            }
        }
        return true;
    }
}