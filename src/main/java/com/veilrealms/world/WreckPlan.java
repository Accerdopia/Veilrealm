package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The Shadow Shark's: a drowned harbour. Piers lead to the wreck of a large ship; one climbs aboard, and leaves it on the other side. */
final class WreckPlan extends FortPlan {
    private static final int KEEL = 27, DECK = 5, BED = -5;
    private final Spot start = new Spot(54, 0, 0, 4), end = new Spot(3, 0, 0, 4), east = new Spot(46, 0, 15 * side, 8), west = new Spot(10, 0, -14 * side, 8);

    WreckPlan(FortPiece b) {
        super(b);
    }

    @Override
    boolean wild() {
        return true;
    }

    @Override
    double edge(int x, int z) {
        double wave = Math.sin(x * 0.4) + Math.sin(z * 0.5 + x * 0.2);
        return Math.min(Math.max(box(x, z, 0, LONG - 2, HALF), (Math.hypot((x - 28) * 0.93, z) - 34)) + (Math.abs(z) > 8 ? wave * 0.7 - 1 : 0), box(x, z, 0, LONG - 1, 5));
    }

    @Override
    int[][] wards() {
        return new int[][] {{46, 0, 15 * side, 49, 17 * side}, {KEEL, BED + 1, -11 * side, KEEL, -5 * side}, {10, 0, -14 * side, 5, -16 * side}};
    }

    @Override
    void build(RandomSource random) {
        columns(0, -HALF - 1, LONG - 1, HALF + 1, this::water);
        ship(random);
        pier(east);
        pier(west);
        BuiltPiece.Paint planks = (x, y, z) -> roll(x, y, z) < 25 ? Blocks.STRIPPED_MANGROVE_LOG : Blocks.MANGROVE_PLANKS;
        bridge(start, east, 1.5, 0, planks, Blocks.MANGROVE_FENCE);
        bridge(east, new Spot(29, DECK, 9 * side, 4), 1.5, 0, planks, Blocks.MANGROVE_FENCE);
        bridge(new Spot(25, DECK, -14 * side, 4), west, 1.5, 0, planks, Blocks.MANGROVE_FENCE);
        bridge(west, end, 1.5, 0, planks, Blocks.MANGROVE_FENCE);
        hut(46, 15 * side, -side);
        for (int[] p : new int[][] {{44, -14}, {38, 24}, {12, 14}, {48, -22}, {8, 22}}) stump(p[0], p[1] * side);
        gate();
        for (int[] p : new int[][] {{42, -8}, {38, -18}, {40, 3}, {14, 2}, {15, 18}, {10, 8}, {45, -20}}) soldier(EntityType.DROWNED, p[0], BED + 1, p[1] * side);
        grunt(52, 1, 2);
        grunt(41, 1, 19 * side);
        grunt(48, 1, 9 * side);
        shooter(40, 1, 12 * side);
        for (int z : new int[] {8, 2, -3, -10, -16}) {
            grunt(KEEL + 3, DECK + 1, z * side);
            if (z != 2) shooter(KEEL - 3, DECK + 1, z * side);
        }
        grunt(15, 1, -10 * side);
        shooter(8, 1, -20 * side);
        spawner(look().grunt(), 50, 1, 11 * side);
        spawner(EntityType.DROWNED, KEEL - 3, BED + 2, 9 * side);
        spawner(look().shooter(), 15, 1, -18 * side);
        chest(random, 43, 1, 21 * side, loot(false));
        chest(random, 7, 1, -9 * side, loot(false));
    }

    private void water(int x, int z) {
        double in = -edge(x, z) - 3;
        if (in <= 0 || x < 5 || x > 52) return;
        int deep = (int) Math.max(BED, -1 - in * 1.4);
        fill(x, 0, z, x, 0, z, Blocks.AIR);
        for (int y = deep + 1; y < 0; y++) set(x, y, z, Blocks.WATER);
        set(x, deep, z, roll(x >> 1, 1, z >> 1) < 40 ? Blocks.MUD : Blocks.MUDDY_MANGROVE_ROOTS);
    }

    private void pier(Spot s) {
        round(s.x(), s.z(), BED + 1, 0, s.r(), (x, y, z) -> {
            if (y == 0) return Math.hypot(x - s.x(), z - s.z()) > s.r() - 1 ? look().pillar() : roll(x, 0, z) < 20 ? Blocks.STRIPPED_MANGROVE_LOG : Blocks.MANGROVE_PLANKS;
            return Math.floorMod(x, 4) == 0 && Math.floorMod(z, 4) == 0 ? look().pillar() : null;
        });
        round(s.x(), s.z(), 1, 6, s.r(), (x, y, z) -> Blocks.AIR);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 + 0.5;
            int x = s.x() + (int) Math.round(Math.cos(a) * (s.r() - 0.8)), z = s.z() + (int) Math.round(Math.sin(a) * (s.r() - 0.8));
            fill(x, 1, z, x, 2 + i % 3, z, look().pillar());
            if (i % 2 == 0) set(x, 3 + i % 3, z, look().light());
        }
    }

    // ---------------------------------------------------------------- the ship
    /** Half its width at a height. Its bow is at the far end. */
    private double hull(int y, int z) {
        double along = z * side, end = along < 0 ? Math.pow(Math.min(1, -along / 25), 2.6) : Math.pow(Math.min(1, along / 24), 8) * 0.35;
        return 7.6 * (1 - end) * (0.62 + 0.38 * Math.min(1, (y - BED) / 8.0));
    }

    private Block plank(int x, int y, int z) {
        return y % 4 == 1 ? Blocks.DARK_OAK_LOG : roll(x, y, z) < 30 ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS;
    }

    private void ship(RandomSource random) {
        paint(KEEL - 8, BED, -24, KEEL + 8, DECK + 2, 24, (x, y, z) -> {
            if (z * side > 23) return null;
            double wide = hull(y, z);
            int off = Math.abs(x - KEEL);
            if (off > wide) return null;
            boolean shell = off > wide - 1.25 || z * side == 23 || off > hull(y, z - side) - 0.3;
            if (y > DECK) return !shell ? Blocks.AIR : y == DECK + 1 || Math.floorMod(z, 4) == 0 ? y == DECK + 1 ? plank(x, y, z) : Blocks.DARK_OAK_FENCE : null;
            if (y == DECK || y == BED) return plank(x, 2, z);
            if (y == BED + 1) return plank(x, y, z);
            if (shell) return y == 2 && Math.floorMod(z, 6) == 0 && off > 5 ? look().glass() : plank(x, y, z);
            return Blocks.AIR;
        });
        // down into the hold
        for (int i = 0; i <= DECK - BED - 1; i++) {
            int y = DECK - i, z = (6 - i) * side;
            fill(KEEL - 1, y, z, KEEL + 1, y, z, look().trim());
            fill(KEEL - 1, y + 1, z, KEEL + 1, y + 4, z, Blocks.AIR);
        }
        for (int z = 6; z >= 1; z--) for (int s : new int[] {-2, 2}) set(KEEL + s, DECK + 1, z * side, Blocks.DARK_OAK_FENCE);
        for (int z : new int[] {12, 3, -7, -15}) for (int s : new int[] {-3, 3}) set(KEEL + s, DECK - 1, z * side, look().light());
        chest(random, KEEL, BED + 2, -16 * side, loot(true));
        chest(random, KEEL + 3, BED + 2, 13 * side, loot(false));
        for (int[] p : new int[][] {{3, 10}, {-3, 13}, {4, 4}, {-4, -2}}) set(KEEL + p[0], BED + 2, p[1] * side, Blocks.BARREL);
        cabin(random);
        mast(12, 27, 8);
        mast(-8, 30, 9);
        mast(-18, 20, 5);
        beam(KEEL, DECK + 2, -21 * side, KEEL, DECK + 8, -27 * side, 0, Blocks.DARK_OAK_LOG);
    }

    /** The captain's, at the stern, one floor above the deck. */
    private void cabin(RandomSource random) {
        paint(KEEL - 7, DECK + 1, 15 * side < 0 ? -23 : 15, KEEL + 7, DECK + 7, 15 * side < 0 ? -15 : 23, (x, y, z) -> {
            int off = Math.abs(x - KEEL), along = z * side;
            if (off > 6) return null;
            if (y == DECK + 6) return plank(x, 2, z);
            boolean rim = off == 6 || along == 15 || along == 23;
            if (y == DECK + 7) return rim && Math.floorMod(x + z, 2) == 0 ? look().trim() : null;
            if (!rim) return Blocks.AIR;
            if (along == 15 && off <= 1 && y < DECK + 5) return Blocks.AIR;
            return y > DECK + 2 && y < DECK + 5 && Math.floorMod(off == 6 ? along : off, 3) == 1 ? look().glass() : plank(x, y, z);
        });
        chest(random, KEEL - 4, DECK + 1, 21 * side, loot(false));
        shooter(KEEL + 3, DECK + 1, 19 * side);
        set(KEEL, DECK + 5, 19 * side, look().light());
    }

    private void mast(int along, int high, int wide) {
        int z = along * side;
        fill(KEEL, DECK + 1, z, KEEL, DECK + high, z, Blocks.DARK_OAK_LOG);
        for (int k = 0; k < 2; k++) { // sails, or what is left of them
            int y0 = DECK + 8 + k * 11, half = wide - k * 2;
            if (y0 + 8 > DECK + high) break;
            fill(KEEL - half, y0 + 8, z, KEEL + half, y0 + 8, z, Blocks.STRIPPED_DARK_OAK_LOG);
            paint(KEEL - half + 1, y0, z, KEEL + half - 1, y0 + 7, z, (x, y, zz) -> x == KEEL || roll(x >> 1, y >> 1, zz) < 22 + (y0 + 7 - y) * 6 ? null : (y + x & 7) == 0 ? Blocks.BLACK_WOOL : Blocks.GREEN_WOOL);
        }
        paint(KEEL - 2, DECK + high - 1, z - 2, KEEL + 2, DECK + high - 1, z + 2, (x, y, zz) -> look().trim());
        set(KEEL, DECK + high + 1, z, look().light());
    }

    private void stump(int cx, int cz) {
        round(cx, cz, BED, 3, 2.2, (x, y, z) -> y > 1 + roll(x, 1, z) % 3 ? null : look().pillar());
        round(cx, cz, 6, 8, 5, (x, y, z) -> Math.hypot(x - cx, z - cz) < 4.6 - (y - 6) * 1.3 ? y == 6 ? ModBlocks.CAP_GILLS.get() : look().roof() : null);
        fill(cx, 1, cz, cx, 5, cz, ModBlocks.FUNGAL_STEM.get());
    }

    /** The jaws of something that was caught here once. */
    private void gate() {
        for (int s : new int[] {-1, 1}) {
            beam(LONG - 3, 0, s * 6, LONG - 3, 9, s * 7, 0.6, Blocks.BONE_BLOCK);
            beam(LONG - 3, 9, s * 7, LONG - 3, 15, 0, 0.6, Blocks.BONE_BLOCK);
            for (int y : new int[] {3, 6, 9}) set(LONG - 3, y, s * 5, Blocks.QUARTZ_BLOCK);
            set(LONG - 2, 8, s * 5, look().light());
        }
        for (int z = -3; z <= 3; z += 2) fill(LONG - 3, 12 - Math.abs(z) / 2, z, LONG - 3, 12, z, Blocks.QUARTZ_BLOCK);
    }
}
