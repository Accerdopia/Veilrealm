package com.veilrealms.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.Veilrealms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;

/** A slightly leaning cone of one block that stands on the ground or hangs from the roof: ice, crystals, giant bones. */
public class SpireFeature extends Feature<SpireFeature.Config> {
    /** What a spire may grow on. Without this they would stand on the roofs of the dungeons. */
    private static final TagKey<Block> BASE = TagKey.create(Registries.BLOCK, Veilrealms.id("spire_base"));
    private static final int ROOTS = 4, MAX_RADIUS = 7;

    /** @param width radius at the foot, as a share of the length */
    public record Config(BlockState body, boolean hanging, int minLength, int maxLength, float width) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockState.CODEC.fieldOf("body").forGetter(Config::body),
                Codec.BOOL.fieldOf("hanging").forGetter(Config::hanging),
                Codec.intRange(1, 48).fieldOf("min_length").forGetter(Config::minLength),
                Codec.intRange(1, 48).fieldOf("max_length").forGetter(Config::maxLength),
                Codec.floatRange(0.01F, 1).fieldOf("width").forGetter(Config::width)).apply(i, Config::new));
    }

    public SpireFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        Config config = context.config();
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos foot = context.origin();
        int out = config.hanging ? -1 : 1;
        if (!level.isEmptyBlock(foot) || !level.getBlockState(foot.below(out)).is(BASE)) return false;

        int length = Mth.randomBetweenInclusive(random, config.minLength, config.maxLength);
        double radius = Math.min(MAX_RADIUS, 0.6 + length * config.width), leanX = (random.nextDouble() - 0.5) * 0.4, leanZ = (random.nextDouble() - 0.5) * 0.4;
        int reach = Mth.ceil(radius), lastX = 0, lastZ = 0;
        for (int h = -ROOTS; h < length; h++) {
            double here = radius * Math.pow(1 - Math.max(0, h) / (double) length, 1.3), cx = Math.max(0, h) * leanX, cz = Math.max(0, h) * leanZ;
            int midX = Mth.floor(cx + 0.5), midZ = Mth.floor(cz + 0.5);
            // where a thin tip steps sideways, these two blocks join it to the layer before
            put(level, foot.offset(lastX, h * out, lastZ), config.body);
            put(level, foot.offset(midX, h * out, lastZ), config.body);
            lastX = midX;
            lastZ = midZ;
            for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
                if (x * x + z * z > here * here && (x != 0 || z != 0)) continue;
                put(level, foot.offset(midX + x, h * out, midZ + z), config.body);
            }
        }
        return true;
    }

    private void put(WorldGenLevel level, BlockPos p, BlockState body) {
        if (level.isEmptyBlock(p)) setBlock(level, p, body);
    }
}
