package com.veilrealms.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.entity.wild.DragonBreed;
import com.veilrealms.entity.wild.DragonEgg;
import com.veilrealms.entity.wild.Drake;
import com.veilrealms.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.phys.Vec3;

/** The nest of a wild dragon with its eggs and the mother. Every breed builds in its own way. */
public class DragonNestFeature extends Feature<DragonNestFeature.Config> {
    /** No block of a nest is further from its middle than this. */
    private static final int REACH = 8;

    public record Config(DragonBreed breed) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(DragonBreed.CODEC.fieldOf("breed").forGetter(Config::breed)).apply(i, Config::new));
    }

    public DragonNestFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        BlockPos foot = context.origin();
        DragonBreed breed = context.config().breed();
        if (!fits(level, foot)) return false;
        Builder b = new Builder(level, foot, context.random());
        int floor = switch (breed) {
            case VERDANT -> verdant(b);
            case EMBER -> ember(b);
            case ASTRAL -> astral(b);
            case LUNAR -> lunar(b);
            case RIME -> rime(b);
            case STORM -> storm(b);
            case SPORE -> spore(b);
        };
        BlockPos nest = foot.above(floor);
        int eggs = context.random().nextInt(3) == 0 ? 2 : 1;
        for (int i = 0; i < eggs; i++) DragonEgg.lay(level, Vec3.atBottomCenterOf(nest).add(i * 1.1 - 0.3, 0.05, i * 0.7 - 0.2), breed);
        orchard(level, foot, breed, context.random());
        Drake mother = breed.type().create(level.getLevel());
        if (mother == null) return true;
        double turn = context.random().nextDouble() * Math.PI * 2;
        Vec3 at = Vec3.atBottomCenterOf(nest);
        for (int i = 0; i < 8; i++, turn += Math.PI / 4) { // beside the eggs if there is room, else above them
            Vec3 spot = at.add(Math.cos(turn) * 2.2, 0.1, Math.sin(turn) * 2.2);
            if (!level.noCollision(mother, mother.getDimensions(mother.getPose()).makeBoundingBox(spot))) continue;
            at = spot;
            break;
        }
        mother.moveTo(at.x, at.y + 0.1, at.z, (float) (turn * Mth.RAD_TO_DEG), 0);
        mother.guard(nest);
        level.addFreshEntityWithPassengers(mother);
        return true;
    }

    /** What the mother lives on. Whoever wants to win her finds it here. */
    private static void orchard(WorldGenLevel level, BlockPos foot, DragonBreed breed, RandomSource random) {
        BlockState bush = breed.bush().defaultBlockState();
        int grown = 0;
        for (int i = 0; i < 40 && grown < 3; i++) {
            double turn = random.nextDouble() * Math.PI * 2, far = 6 + random.nextDouble() * 2;
            BlockPos at = foot.offset(Mth.floor(Math.cos(turn) * far + 0.5), 3, Mth.floor(Math.sin(turn) * far + 0.5));
            for (int y = 0; y < 8; y++, at = at.below()) {
                if (!level.isEmptyBlock(at) || !bush.canSurvive(level, at)) continue;
                level.setBlock(at, bush.setValue(com.veilrealms.block.DragonFruitBush.AGE, grown == 0 ? 2 : random.nextInt(3)), 2);
                grown++;
                break;
            }
        }
    }

    /** Fairly level, dry ground with open air above it, and nobody's house. */
    public static boolean fits(WorldGenLevel level, BlockPos foot) {
        if (foot.getY() < level.getMinBuildHeight() + 6 || foot.getY() > level.getMaxBuildHeight() - 24) return false;
        for (int[] p : new int[][] {{0, 0}, {4, 0}, {-4, 0}, {0, 4}, {0, -4}, {3, 3}, {-3, 3}, {3, -3}, {-3, -3}}) {
            boolean ground = false;
            for (int y = 2; y >= -4 && !ground; y--) {
                BlockState s = level.getBlockState(foot.offset(p[0], y, p[1]));
                if (!s.getFluidState().isEmpty()) return false;
                ground = s.isSolid() && !(s.getBlock() instanceof LeavesBlock);
                if (ground && y > 1) return false;
            }
            if (!ground) return false;
            for (int y = 4; y <= 11; y += 2) if (!level.isEmptyBlock(foot.offset(p[0], y, p[1]))) return false;
        }
        return !GiantMushroomFeature.isTaken(level, foot, REACH + 2);
    }

    // ---------------------------------------------------------------- the seven nests; each returns the height of the eggs
    /** A bowl of logs, leaves and moss with one branch arching over it. */
    private int verdant(Builder b) {
        b.disc(5.2, -1, Blocks.MOSS_BLOCK, Blocks.MOSS_BLOCK, Blocks.PODZOL);
        b.clear(5, 0, 7);
        for (double turn = 0; turn < Math.PI * 2; turn += 0.13) {
            int x = Mth.floor(Math.cos(turn) * 4.6 + 0.5), z = Mth.floor(Math.sin(turn) * 4.6 + 0.5);
            var axis = Math.abs(Math.cos(turn)) > Math.abs(Math.sin(turn)) ? Direction.Axis.Z : Direction.Axis.X;
            b.set(x, 0, z, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
            if (Math.sin(turn * 2 + 1) > -0.3) b.set(x, 1, z, b.random.nextInt(3) == 0 ? leaves(Blocks.FLOWERING_AZALEA_LEAVES) : Blocks.MOSS_BLOCK.defaultBlockState());
        }
        for (int i = 0; i <= 22; i++) { // the branch
            double t = i / 22.0 * Math.PI;
            int x = Mth.floor(-Math.cos(t) * 5.5 + 0.5), y = Mth.floor(Math.sin(t) * 6 + 0.5);
            b.set(x, y, -4, Blocks.OAK_WOOD.defaultBlockState());
            if (y > 3 && i % 2 == 0) for (int k = 0; k < 5; k++) b.fill(x + b.random.nextInt(3) - 1, y + b.random.nextInt(2), -4 + b.random.nextInt(3) - 1, leaves(b.random.nextInt(4) == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES));
        }
        b.set(0, -1, 0, Blocks.HAY_BLOCK.defaultBlockState());
        b.set(1, -1, 0, Blocks.HAY_BLOCK.defaultBlockState());
        for (Block flower : new Block[] {Blocks.PINK_TULIP, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.AZALEA}) b.set(b.random.nextInt(5) - 2, 0, 2 + b.random.nextInt(2), flower.defaultBlockState());
        return 0;
    }

    /** A small volcano: the eggs lie in the warm crater. */
    private int ember(Builder b) {
        b.clear(6, 0, 8);
        for (int y = -3; y <= 3; y++) {
            double out = 7 - Math.max(0, y) * 1.05, in = y < 1 ? 0 : 1.6 + y * 0.45;
            b.ring(out, in, y, b.random.nextInt(2) == 0 ? Blocks.BLACKSTONE : Blocks.BASALT, Blocks.BASALT, Blocks.BLACKSTONE, Blocks.MAGMA_BLOCK);
        }
        for (int y = 1; y <= 3; y++) for (int z = 3; z <= 7; z++) for (int x = -1; x <= 1; x++) b.set(x, y, z, Blocks.AIR.defaultBlockState()); // where it broke open
        for (int z = 3; z <= 6; z++) b.set(0, 0, z, Blocks.MAGMA_BLOCK.defaultBlockState());
        for (int[] p : new int[][] {{3, 0}, {-3, 1}, {0, -3}}) b.set(p[0], 0, p[1], Blocks.MAGMA_BLOCK.defaultBlockState());
        for (int[] p : new int[][] {{4, -4}, {-5, -2}, {5, 2}}) for (int y = 2; y < 5 + b.random.nextInt(3); y++) b.set(p[0], y, p[1], Blocks.POLISHED_BASALT.defaultBlockState());
        return 1;
    }

    /** Six leaning needles of obsidian around a bowl of crystal. */
    private int astral(Builder b) {
        b.clear(5, 0, 9);
        b.disc(4.5, -1, Blocks.PURPUR_BLOCK, Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.AMETHYST_BLOCK);
        for (int i = 0; i < 6; i++) {
            double turn = i * Math.PI / 3 + 0.3;
            int high = 4 + b.random.nextInt(6);
            for (int y = -3; y <= high; y++) {
                double far = 5.4 - Math.max(0, y) * 0.22;
                int x = Mth.floor(Math.cos(turn) * far + 0.5), z = Mth.floor(Math.sin(turn) * far + 0.5);
                b.set(x, y, z, (b.random.nextInt(4) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState());
                if (y < high / 2) b.set(x + (Math.cos(turn) > 0 ? 1 : -1), y, z, Blocks.OBSIDIAN.defaultBlockState());
                if (y == high) b.set(x, y + 1, z, Blocks.END_ROD.defaultBlockState());
            }
        }
        b.set(0, -1, 0, Blocks.AMETHYST_BLOCK.defaultBlockState());
        for (int[] p : new int[][] {{3, 1}, {-2, 3}, {-3, -2}, {1, -3}}) b.set(p[0], 0, p[1], (b.random.nextBoolean() ? Blocks.AMETHYST_CLUSTER : Blocks.LARGE_AMETHYST_BUD).defaultBlockState());
        return 0;
    }

    /** A crescent moon that stands upright behind a bed of flowers. */
    private int lunar(Builder b) {
        b.clear(5, 0, 10);
        b.disc(5.2, -1, ModBlocks.MOONSTONE.get(), ModBlocks.MOONSTONE.get(), ModBlocks.MOONSTONE_BRICKS.get());
        b.disc(3.4, -1, ModBlocks.LUNAR_GRASS.get());
        for (int x = -6; x <= 6; x++) for (int y = -1; y <= 11; y++) {
            double r = Math.sqrt(x * x + (y - 5) * (y - 5)), cut = Math.sqrt((x - 2.6) * (x - 2.6) + (y - 6) * (y - 6));
            if (r > 6.1 || cut < 4.7) continue;
            b.set(x, y, -4, (r > 5.3 || cut < 5.4 ? ModBlocks.CHISELED_MOONSTONE.get() : b.random.nextInt(5) == 0 ? ModBlocks.MOON_LAMP.get() : ModBlocks.MOONSTONE_BRICKS.get()).defaultBlockState());
        }
        for (int[] p : new int[][] {{3, 1}, {-3, 0}, {2, 3}, {-2, 2}, {0, 3}}) b.set(p[0], 0, p[1], ModBlocks.NIGHTBLOOM.get().defaultBlockState());
        b.set(0, -1, 0, Blocks.WHITE_WOOL.defaultBlockState());
        b.set(1, -1, 0, Blocks.WHITE_WOOL.defaultBlockState());
        return 0;
    }

    /** The ribs of something huge, with snow blown between them. */
    private int rime(Builder b) {
        b.clear(5, 0, 8);
        b.disc(5.4, -1, Blocks.PACKED_ICE, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.BLUE_ICE);
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
        for (int z = -6; z <= 6; z += 3) {
            double wide = 5.4 - Math.abs(z) * 0.22, high = 6.5 - Math.abs(z) * 0.35;
            for (int i = 0; i <= 26; i++) {
                double t = i / 26.0 * Math.PI;
                if (t > 1.15 && t < 1.99 && z == 0) continue; // one of them is broken
                b.set(Mth.floor(-Math.cos(t) * wide + 0.5), Mth.floor(Math.sin(t) * high), z, bone);
            }
            if (z != 0) b.set(0, Mth.floor(high) + 1, z, bone);
        }
        for (int z = -7; z <= 5; z++) for (int side = -1; side <= 1; side += 2) { // drifts against the ribs
            int high = 1 + b.random.nextInt(3);
            for (int y = 0; y < high; y++) b.set(side * 5, y, z, (y == 0 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK).defaultBlockState());
        }
        b.set(0, -1, 0, Blocks.SNOW_BLOCK.defaultBlockState());
        b.set(1, -1, 0, Blocks.SNOW_BLOCK.defaultBlockState());
        return 0;
    }

    /** High on a needle of rock, woven from sticks, with copper that calls the lightning. */
    private int storm(Builder b) {
        int top = 8;
        b.clear(5, top, top + 5);
        for (int y = -4; y < top; y++) {
            double r = 1.7 + 1.6 * Math.pow(1 - Math.max(0, y) / (double) top, 2) + (y > top - 3 ? (y - top + 3) * 0.9 : 0);
            b.ring(r, 0, y, ModBlocks.GALESTONE.get(), ModBlocks.GALESTONE.get(), ModBlocks.CRACKED_GALESTONE_BRICKS.get(), ModBlocks.GALESTONE.get());
        }
        b.ring(4.4, 0, top, ModBlocks.GALEWOOD_PLANKS.get(), Blocks.HAY_BLOCK, ModBlocks.GALEWOOD_LOG.get());
        b.ring(5.1, 4.0, top, ModBlocks.GALEWOOD_LOG.get());
        for (double turn = 0; turn < Math.PI * 2; turn += 0.17) {
            int x = Mth.floor(Math.cos(turn) * 4.7 + 0.5), z = Mth.floor(Math.sin(turn) * 4.7 + 0.5);
            if (b.random.nextInt(4) != 0) b.set(x, top + 1, z, ModBlocks.GALEWOOD_LOG.get().defaultBlockState());
        }
        b.set(0, top, 0, Blocks.CUT_COPPER.defaultBlockState()); // warm from the last lightning
        b.set(1, top, 0, Blocks.CUT_COPPER.defaultBlockState());
        for (int[] p : new int[][] {{4, 3}, {-4, 3}, {3, -4}, {-3, -4}}) {
            for (int y = 1; y <= 3; y++) b.set(p[0], top + y, p[1], Blocks.CUT_COPPER.defaultBlockState());
            b.set(p[0], top + 4, p[1], Blocks.LIGHTNING_ROD.defaultBlockState());
        }
        return top + 1;
    }

    /** Below the hat of a great mushroom that leans over it. */
    private int spore(Builder b) {
        b.clear(5, 0, 8);
        b.disc(5.2, -1, Blocks.MYCELIUM, Blocks.MYCELIUM, ModBlocks.SPORE_GRASS.get(), Blocks.MOSS_BLOCK);
        BlockState stem = Blocks.MUSHROOM_STEM.defaultBlockState();
        for (int y = -2; y <= 8; y++) {
            int z = -5 + Mth.floor(Math.max(0, y) * Math.max(0, y) * 0.035 + 0.5);
            for (int x = 0; x <= 1; x++) for (int k = 0; k <= 1; k++) b.set(x, y, z + k, stem);
        }
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = 0; y <= 3; y++) {
            double r = Math.sqrt(x * x + z * z) / 6.3, h = y / 3.6;
            if (r * r + h * h > 1) continue;
            boolean skin = (r * r + (h + 0.32) * (h + 0.32) > 1) || r > 0.86;
            if (!skin && y > 0) continue;
            b.set(x, 8 + y, z - 1, skin ? (b.random.nextInt(6) == 0 ? ModBlocks.SPORE_LAMP.get() : Blocks.RED_MUSHROOM_BLOCK).defaultBlockState() : ModBlocks.CAP_GILLS.get().defaultBlockState());
        }
        for (int[] p : new int[][] {{3, 2}, {-3, 1}, {-2, 3}, {3, -2}}) b.set(p[0], 0, p[1], ModBlocks.GLOWSHROOM.get().defaultBlockState());
        b.set(0, -1, 0, Blocks.MOSS_BLOCK.defaultBlockState());
        b.set(1, -1, 0, Blocks.MOSS_BLOCK.defaultBlockState());
        return 0;
    }

    private static BlockState leaves(Block block) {
        return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    /** Places blocks around the middle of the nest. */
    private final class Builder {
        final WorldGenLevel level;
        final BlockPos middle;
        final RandomSource random;

        Builder(WorldGenLevel level, BlockPos middle, RandomSource random) {
            this.level = level;
            this.middle = middle;
            this.random = random;
        }

        void set(int x, int y, int z, BlockState state) {
            if (Math.abs(x) > REACH || Math.abs(z) > REACH) return;
            BlockPos p = middle.offset(x, y, z);
            if (!level.getBlockState(p).is(Blocks.BEDROCK)) setBlock(level, p, state);
        }

        /** Only where nothing is yet. */
        void fill(int x, int y, int z, BlockState state) {
            if (level.isEmptyBlock(middle.offset(x, y, z))) set(x, y, z, state);
        }

        void clear(int r, int from, int to) {
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) for (int y = from; y <= to; y++) if (x * x + z * z <= r * r + 1 && !level.isEmptyBlock(middle.offset(x, y, z))) set(x, y, z, Blocks.AIR.defaultBlockState());
        }

        /** A floor, with a foundation wherever the ground is lower. */
        void disc(double r, int y, Block... blocks) {
            ring(r, 0, y, blocks);
            int n = Mth.ceil(r);
            for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) if (x * x + z * z <= r * r) for (int k = 1; k <= 4; k++) fill(x, y - k, z, blocks[0].defaultBlockState());
        }

        void ring(double out, double in, int y, Block... blocks) {
            int n = Mth.ceil(out);
            for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
                int far = x * x + z * z;
                if (far <= out * out && far >= in * in) set(x, y, z, blocks[random.nextInt(blocks.length)].defaultBlockState());
            }
        }
    }
}