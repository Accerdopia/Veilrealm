package com.veilrealms.world;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.BlockStateConfiguration;

/** A flat heap of puffs that hangs in the air: a place to rest between two islands. */
public class CloudBankFeature extends Feature<BlockStateConfiguration> {
    public CloudBankFeature(Codec<BlockStateConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<BlockStateConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        // only where there is no land and no building: never in the wind of a vent
        for (int x = -10; x <= 10; x += 10) for (int z = -10; z <= 10; z += 10) {
            if (level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, context.origin().getX() + x, context.origin().getZ() + z) > level.getMinBuildHeight()) return false;
        }
        for (int i = 3 + random.nextInt(4); i > 0; i--) {
            BlockPos middle = context.origin().offset(random.nextInt(13) - 6, random.nextInt(3) - 1, random.nextInt(13) - 6);
            double wide = 3 + random.nextDouble() * 3, high = 1.2 + random.nextDouble() * 0.9;
            for (BlockPos p : BlockPos.betweenClosed(middle.offset(-6, -2, -6), middle.offset(6, 2, 6))) {
                double x = (p.getX() - middle.getX()) / wide, y = (p.getY() - middle.getY()) / high, z = (p.getZ() - middle.getZ()) / wide;
                if (x * x + y * y + z * z < 1 && level.isEmptyBlock(p)) setBlock(level, p, context.config().state);
            }
        }
        return true;
    }
}
