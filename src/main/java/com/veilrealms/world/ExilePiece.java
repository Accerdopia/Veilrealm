package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Jenivia's prison, deep below the Ember Keep: a cavern with a sea of lava, a round platform with a star in the middle,
 * and lava falling from the roof into the pool she rises from. The origin is the middle of the platform's floor.
 * In local +x stands a tower with the stairs down from the courtyard of the keep; a bridge leads from it to the platform.
 */
public class ExilePiece extends BuiltPiece {
    /** The surface of the platform: whoever stands on it is at y -30. */
    static final int FLOOR = -31;
    /** Middle of the stair shaft, and the height of one flight: the keep must be a multiple of it above the platform. */
    static final int SHAFT = 62, FLIGHT = 7;
    private static final int REACH = 88, BOTTOM = -13, LAVA = -8, WALL = 7;
    private static final double PLATFORM = 26, POOL = 4.8;
    private static final BlockState FALLING_LAVA = Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);
    /** Angle, distance, radius and height above the lava. */
    private static final double[][] ISLANDS = {{28, 34, 3.4, 5}, {47, 39, 5.5, 8}, {74, 33, 2.8, 4}, {101, 40, 6, 9}, {133, 35, 3.2, 6}, {160, 41, 5, 8}, {188, 33, 2.6, 5}, {214, 39, 5.8, 10}, {246, 34, 3, 5}, {272, 41, 5.2, 8}, {303, 35, 3.4, 6}, {330, 40, 5, 9}};

    /** Height of the courtyard above the platform. */
    private final int drop;

    public ExilePiece(BlockPos origin, int turn, int drop) {
        super(ModWorldgen.EXILE_PIECE.get(), origin, turn, new BoundingBox(-REACH, BOTTOM - 4, -REACH, SHAFT + WALL + 2, drop + 5, REACH));
        this.drop = drop;
    }

    public ExilePiece(CompoundTag tag) {
        super(ModWorldgen.EXILE_PIECE.get(), tag);
        this.drop = tag.getInt("Drop");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putInt("Drop", drop);
        tag.putString("Kind", "exile");
    }

    // ---------------------------------------------------------------- shapes
    /** Below 1 is the cavern, a little above 1 its wall. */
    private static double cavern(int x, int y, int z) {
        double a = Math.atan2(z, x), radius = 77 + 3 * Math.sin(3 * a) - 2 * Math.sin(5 * a) + Math.sin(9 * a);
        double wide = Math.hypot(x, z) / radius, high = Math.max(0, y - 4) / 46.0;
        return wide * wide * wide + high * high + 0.05 * Math.sin(x * 0.31 + y * 0.2) * Math.sin(z * 0.27) + 0.03 * Math.sin(x * 0.9) * Math.sin(z * 0.8 + y * 0.5);
    }

    private static boolean inside(int x, int y, int z) {
        return y >= BOTTOM && cavern(x, y, z) < 1;
    }

    /** Hell at the bottom, the frozen realm at the top. */
    @Override
    protected Block masonry(int x, int y, int z) {
        int r = roll(x, y, z);
        if (roll(z, y + 57, x) < y * 130 / drop - 25) return r < 18 ? ModBlocks.CRACKED_RIMESTONE_BRICKS.get() : r < 28 ? Blocks.PACKED_ICE : ModBlocks.RIMESTONE_BRICKS.get();
        return r < 16 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : r < 23 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS;
    }

    private Block rock(int x, int y, int z) {
        int r = roll(x, y, z);
        double h = y + 4 * Math.sin(x * 0.13) * Math.sin(z * 0.11) + r * 0.04;
        // wide soft bands instead of single stones
        double band = Math.sin(x * 0.17 + y * 0.35) + Math.sin(z * 0.19 - y * 0.23) + r * 0.004;
        if (h < 3) return r < 5 ? Blocks.MAGMA_BLOCK : band > 1.3 ? Blocks.BLACKSTONE : Blocks.NETHERRACK;
        if (h < 44) return band > 0.9 ? Blocks.TUFF : band < -1.1 && h < 14 ? Blocks.BLACKSTONE : Blocks.SMOOTH_BASALT;
        return band > 0.6 ? Blocks.PACKED_ICE : ModBlocks.RIMESTONE.get();
    }

    // ---------------------------------------------------------------- building
    @Override
    protected void build(RandomSource random) {
        paint(-REACH, BOTTOM - 3, -REACH, REACH, 55, REACH, (x, y, z) -> {
            double c = cavern(x, y, z);
            if (c >= 1.16) return null;
            return y < BOTTOM || c >= 1 ? rock(x, y, z) : y <= LAVA ? Blocks.LAVA : Blocks.AIR;
        });
        // tall basalt along the walls, then two rings of islands; the tower and the bridge stay free
        for (int i = 0; i < 26; i++) {
            double angle = 5 + i * 13.85;
            if (angle > 14 && angle < 346) columns(new double[] {angle, 66 + i * 5 % 4 * 2.2, 3.6 + i * 7 % 4 * 0.9, 17 + i * 11 % 7 * 3});
        }
        for (int i = 0; i < 15; i++) {
            double angle = 21 + i * 22.7;
            island(new double[] {angle, 53 + i * 7 % 5 * 2.3, 5.5 + i * 5 % 4 * 1.2, 7 + i * 3 % 5 * 1.5});
        }
        for (double[] i : ISLANDS) island(i);
        platform();
        ramps();
        falls();
        bridge();
        landing(random);
        shaft();
        set(17, 1, 0, ModBlocks.EMBER_ALTAR.get());
    }

    private void platform() {
        round(0, 0, BOTTOM, 0, PLATFORM, (x, y, z) -> {
            double r = Math.hypot(x, z);
            if (r < POOL && y > -5) return Blocks.LAVA;
            if (y == 0) return pattern(x, z, r);
            // the edge hangs down like torn cloth
            if (r > 23.5 && -y > 3 + roll(x, 0, z) % 8 || r > 21.5 && -y > 8 + roll(x, 1, z) % 6) return null;
            return roll(x, y, z) < 25 ? Blocks.NETHER_BRICKS : Blocks.NETHERRACK;
        });
    }

    /** A dark star with eight rays, four long and four short. */
    private Block pattern(int x, int z, double r) {
        if (r < 6.8) return Blocks.SMOOTH_BASALT;
        double a = Math.toDegrees(Math.atan2(z, x)) - 22.5;
        long ray = Math.round(a / 45);
        double off = Math.toRadians(a - ray * 45), along = r * Math.cos(off), aside = r * Math.abs(Math.sin(off)), length = ray % 2 == 0 ? 24.5 : 18;
        double half = 4.4 * (1 - (along - 6) / (length - 6));
        if (along < length && aside < Math.max(half, 0.5)) return Blocks.NETHER_BRICKS;
        return along < length - 4 && aside < half + 1.1 ? Blocks.WHITE_TERRACOTTA : Blocks.RED_NETHER_BRICKS;
    }

    /** Three ways out of the lava, for whoever survives the fall. */
    private void ramps() {
        for (int i = 25; i <= 25 - LAVA + 1; i++) for (int side = -1; side <= 1; side++) {
            int y = Math.min(0, 25 - i);
            for (int[] p : new int[][] {{side, i}, {side, -i}, {-i, side}}) {
                fill(p[0], BOTTOM, p[1], p[0], y, p[1], Blocks.NETHER_BRICKS);
                fill(p[0], y + 1, p[1], p[0], y + 4, p[1], Blocks.AIR);
            }
        }
    }

    /** Sources in the roof with falling lava below: exactly what the game would make of it, so it never changes. */
    private void falls() {
        for (int i = 0; i < 8; i++) {
            int x = (int) Math.round(Math.cos(i * Math.PI / 4) * 3.9), z = (int) Math.round(Math.sin(i * Math.PI / 4) * 3.9), top = 20;
            while (inside(x, top + 1, z)) top++;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (dx == 0 || dz == 0) fill(x + dx, top, z + dz, x + dx, top + 2, z + dz, Blocks.BLACKSTONE);
            for (int y = 1; y < top; y++) set(x, y, z, FALLING_LAVA);
            set(x, top, z, FALLING_LAVA);
            set(x, top + 1, z, Blocks.LAVA);
        }
    }

    private static int[] polar(double degrees, double distance) {
        return new int[] {(int) Math.round(Math.cos(Math.toRadians(degrees)) * distance), (int) Math.round(Math.sin(Math.toRadians(degrees)) * distance)};
    }

    private void island(double[] i) {
        int[] c = polar(i[0], i[1]);
        round(c[0], c[1], BOTTOM, LAVA + 14, i[2], (x, y, z) -> {
            double r = Math.hypot(x - c[0], z - c[1]);
            int top = LAVA + (int) Math.round(i[3] * (1 - 0.45 * r / i[2]) + roll(x, 2, z) % 3 - 1);
            if (y == top + 1) return y > LAVA && roll(x, 3, z) < 9 ? Blocks.FIRE : null;
            return y > top ? null : y == top && roll(x, 4, z) < 25 ? Blocks.NETHER_BRICKS : roll(x, y, z) < 7 ? Blocks.MAGMA_BLOCK : Blocks.NETHERRACK;
        });
    }

    /** A bundle of basalt columns, tallest in the middle. */
    private void columns(double[] i) {
        int[] c = polar(i[0], i[1]);
        round(c[0], c[1], BOTTOM, LAVA + 40, i[2], (x, y, z) -> {
            int step = roll(Math.floorDiv(x, 2), 5, Math.floorDiv(z, 2)) % 6;
            double r = Math.hypot(x - c[0], z - c[1]);
            return y > LAVA + i[3] * (1 - 0.5 * r / i[2]) - step ? null : roll(x, y, z) < 20 ? Blocks.TUFF : Blocks.SMOOTH_BASALT;
        });
    }

    private void bridge() {
        paint(25, 0, -3, 48, 0, 3, (x, y, z) -> Math.hypot(x, z) < PLATFORM ? null : Math.abs(z) == 3 && roll(x, 0, z) < 25 ? null : roll(x, y, z) < 20 ? Blocks.CRACKED_NETHER_BRICKS : Blocks.NETHER_BRICKS);
        for (int x = 27; x <= 46; x++) for (int z : new int[] {-3, 3}) if (roll(x, 0, z) >= 45) {
            set(x, 1, z, Blocks.NETHER_BRICK_WALL);
        }
        for (int at : new int[] {33, 41}) paint(at - 1, BOTTOM, -2, at + 1, -1, 2, (x, y, z) -> y < -3 && Math.abs(z) == 2 ? null : Blocks.NETHER_BRICKS);
    }

    /** The balcony where the stairs end: the first sight of the prison, and a last chance to get ready. */
    private void landing(RandomSource random) {
        paint(47, BOTTOM, -8, 53, 9, 8, (x, y, z) -> {
            int side = Math.abs(z);
            if (y == 9) return (x == 47 || side == 8) && Math.floorMod(x + z, 4) < 2 ? masonry(x, y, z) : null;
            boolean window = side > 6 && x >= 49 && x <= 51 && y >= 3 && y <= 5, front = x == 47 && (side > 4 || y > 5);
            return window || y >= 1 && y <= 6 && side <= 6 && !front ? Blocks.AIR : masonry(x, y, z);
        });
        for (int z : new int[] {-3, 3}) set(51, 7, z, Blocks.SHROOMLIGHT);
        chest(random, 53, 1, 5, LOOT_EXILE);
        chest(random, 53, 1, 2, LOOT_FROZEN);
        set(53, 1, 0, Blocks.BREWING_STAND);
    }

    private void shaft() {
        paint(SHAFT - WALL - 1, BOTTOM, -WALL - 1, SHAFT + WALL + 1, drop, WALL + 1, (x, y, z) -> {
            int dx = Math.abs(x - SHAFT), dz = Math.abs(z);
            if (dx < WALL && dz < WALL) return y < 1 ? masonry(x, y, z) : Blocks.AIR;
            if (y == drop) return Blocks.GILDED_BLACKSTONE;
            if (x < SHAFT && z >= -6 && z <= -4 && y >= 1 && y <= 4) return Blocks.AIR; // the way out below the first flight
            return y % FLIGHT == 4 && (dx == WALL && dz == 0 || dz == WALL && dx == 0) ? Blocks.SHROOMLIGHT : masonry(x, y, z);
        });
        stairs(new Stairwell(SHAFT - 6, -6, 13, 3), drop / FLIGHT, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        // the stake that holds her down
        paint(SHAFT - 1, 1, -1, SHAFT + 1, drop + 3, 1, (x, y, z) -> {
            int side = Math.abs(x - SHAFT) + Math.abs(z);
            return side == 1 && y % 6 == 3 ? Blocks.SHROOMLIGHT : side == 2 ? Blocks.POLISHED_BASALT : Blocks.CHISELED_POLISHED_BLACKSTONE;
        });
        set(SHAFT, drop + 4, 0, Blocks.CAMPFIRE);
    }
}