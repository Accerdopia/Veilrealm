package com.veilrealms.world;

import net.minecraft.world.level.levelgen.feature.BlockBlobFeature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.BlockStateConfiguration;

/** The game's own boulder, but never beside a building: from the next chunk it would roll into halls that already stand. */
public class BoulderFeature extends BlockBlobFeature {
    private static final int REACH = 6;

    public BoulderFeature() {
        super(BlockStateConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<BlockStateConfiguration> context) {
        return !GiantMushroomFeature.isTaken(context.level(), context.origin(), REACH) && super.place(context);
    }
}