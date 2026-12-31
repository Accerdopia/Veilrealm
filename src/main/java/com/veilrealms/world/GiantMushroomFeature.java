package com.veilrealms.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.Veilrealms;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** A mushroom as tall as a tree or a tower, with glowing gills below its cap. */
public class GiantMushroomFeature extends Feature<GiantMushroomFeature.Config> {
    public static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, Veilrealms.id("mushroom_ground"));
    /** Built by somebody: no mushroom grows through it. */
    private static final TagKey<Block> BUILT = TagKey.create(Registries.BLOCK, Veilrealms.id("mushroom_avoids"));
    /** Together no more than 16: a feature may only touch the chunks next to its own. */
    private static final int MAX_RADIUS = 12, MAX_LEAN = 3;

    public enum Shape implements StringRepresentable {
        DOME, FLAT, BELL;

        public static final Codec<Shape> CODEC = StringRepresentable.fromEnum(Shape::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** @param spread radius of the cap, as a share of the height */
    public record Config(BlockState cap, BlockState gills, BlockState stem, Shape shape, int minHeight, int maxHeight, float spread) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockState.CODEC.fieldOf("cap").forGetter(Config::cap),
                BlockState.CODEC.fieldOf("gills").forGetter(Config::gills),
                BlockState.CODEC.fieldOf("stem").forGetter(Config::stem),
                Shape.CODEC.fieldOf("shape").forGetter(Config::shape),
                Codec.intRange(3, 48).fieldOf("min_height").forGetter(Config::minHeight),
                Codec.intRange(3, 48).fieldOf("max_height").forGetter(Config::maxHeight),
                Codec.floatRange(0.1F, 1.5F).fieldOf("spread").forGetter(Config::spread)).apply(i, Config::new));
    }

    public GiantMushroomFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        Config c = context.config();
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos foot = context.origin();
        if (!isFree(level, foot) || !level.getBlockState(foot.below()).is(GROUND)) return false;

        int height = Mth.randomBetweenInclusive(random, c.minHeight, c.maxHeight);
        double radius = Mth.clamp(height * c.spread * (0.9 + random.nextDouble() * 0.2), 2, MAX_RADIUS), turn = random.nextDouble() * 2 * Math.PI, lean = Math.min(MAX_LEAN, height * 0.12) * random.nextDouble();
        if (isTaken(level, foot, Mth.ceil(radius) + MAX_LEAN)) return false;
        int up = (int) Math.ceil(switch (c.shape) { case DOME -> radius * 0.62; case FLAT -> 2 + radius / 8; case BELL -> radius * 1.5; });
        if (foot.getY() + height + up >= level.getMaxBuildHeight() - 1) return false;
        BlockPos top = foot.offset(Mth.floor(Math.cos(turn) * lean + 0.5), height, Mth.floor(Math.sin(turn) * lean + 0.5));
        int reach = Mth.ceil(radius);
        for (int x = -reach; x <= reach; x += 2) for (int z = -reach; z <= reach; z += 2) for (int y = -2; y <= up; y += 2) if (level.getBlockState(top.offset(x, y, z)).is(BUILT)) return false;
        for (int y = 0; y < height; y += 2) if (level.getBlockState(foot.above(y)).is(BUILT)) return false;

        double thick = height > 20 ? 1.9 : height > 11 ? 1.2 : 0.5;
        int wide = Mth.ceil(thick) + 1;
        for (int y = -4; y <= height + Math.min(up - 1, 2); y++) {
            double t = Mth.clamp(y / (double) height, 0, 1), here = thick * (1 + 0.6 * Math.pow(1 - t, 4)); // wider at the foot
            double cx = Math.cos(turn) * lean * t * t, cz = Math.sin(turn) * lean * t * t;
            for (int x = -wide; x <= wide + MAX_LEAN; x++) for (int z = -wide; z <= wide + MAX_LEAN; z++) {
                int px = Mth.floor(cx + 0.5) + x, pz = Mth.floor(cz + 0.5) + z;
                if (x * x + z * z <= here * here + 0.2) put(level, foot.offset(px, y, pz), c.stem);
            }
        }
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            double r = Math.sqrt(x * x + z * z);
            if (r > radius) continue;
            for (int y = -reach / 2; y <= up; y++) {
                BlockState state = part(c, r, radius, y, up);
                if (state != null) put(level, top.offset(x, y, z), state);
            }
        }
        return true;
    }

    /** Buildings may come later than the mushrooms of the chunk beside them, so look at what is planned and not only at the blocks. */
    static boolean isTaken(WorldGenLevel level, BlockPos foot, int reach) {
        if (!(level instanceof WorldGenRegion region)) return false; // grown by a player
        BoundingBox room = new BoundingBox(foot.getX() - reach, level.getMinBuildHeight(), foot.getZ() - reach, foot.getX() + reach, level.getMaxBuildHeight(), foot.getZ() + reach);
        for (int cx = room.minX() >> 4; cx <= room.maxX() >> 4; cx++) for (int cz = room.minZ() >> 4; cz <= room.maxZ() >> 4; cz++) {
            for (var planned : level.getChunk(cx, cz, ChunkStatus.STRUCTURE_REFERENCES).getAllReferences().entrySet()) for (long at : planned.getValue()) {
                ChunkPos from = new ChunkPos(at);
                // a huge building can begin further away than a region may look: asking for it would stop the game
                if (!region.hasChunk(from.x, from.z)) return true;
                StructureStart start = level.getChunk(from.x, from.z, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(planned.getKey());
                if (start != null && start.isValid() && start.getBoundingBox().intersects(room)) return true;
            }
        }
        return false;
    }
    private static BlockState part(Config c, double r, double radius, int y, int up) {
        switch (c.shape) {
            case FLAT -> {
                if (y < 0) return y == -1 && r > radius - 1.3 ? c.cap : null; // the rim hangs down a little
                if (y == 0) return r > radius - 1.3 ? c.cap : c.gills;
                return r < radius * Math.sqrt(1 - Math.pow(y / (up + 1.0), 2)) ? c.cap : null;
            }
            case BELL -> {
                double low = -radius * 0.4;
                if (y < low) return null;
                double edge = radius * Math.sqrt(Math.max(0, 1 - Math.pow((y - low) / (up - low), 1.7)));
                return r > edge ? null : r > edge - 1.4 || y > up - 2 ? c.cap : r > edge - 2.4 ? c.gills : null;
            }
            default -> {
                if (y < 0) return null;
                double edge = radius * Math.sqrt(Math.max(0, 1 - Math.pow(y / (up + 0.5), 2))), above = radius * Math.sqrt(Math.max(0, 1 - Math.pow((y + 1) / (up + 0.5), 2)));
                if (r > edge) return null;
                if (r > Math.min(above, edge - 1.2)) return c.cap;
                double second = radius * Math.sqrt(Math.max(0, 1 - Math.pow((y + 2) / (up + 0.5), 2)));
                return r > Math.min(second, edge - 2.4) ? c.gills : null;
            }
        }
    }

    private static boolean isFree(WorldGenLevel level, BlockPos p) {
        BlockState state = level.getBlockState(p);
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    private void put(WorldGenLevel level, BlockPos p, BlockState state) {
        if (isFree(level, p)) setBlock(level, p, state);
    }
}