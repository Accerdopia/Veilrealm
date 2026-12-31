package com.veilrealms.world;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The Hydra's: a snake of stone, longer than a street. One goes in through its mouth and walks through its body. */
final class SerpentPlan extends FortPlan {
    private static final double REACH = 17, WAVE = 19, OUT = 8, IN = 5.8, MIDDLE = 3.2;
    private static final int POINTS = 400;
    /** Its spine: x, z and the way from its head. */
    private final double[][] spine = new double[POINTS + 1][];

    SerpentPlan(FortPiece b) {
        super(b);
        double way = 0;
        for (int i = 0; i <= POINTS; i++) {
            double x = 57 - i * 57.0 / POINTS, z = side * REACH * Math.sin(Math.PI * x / WAVE);
            if (i > 0) way += Math.hypot(x - spine[i - 1][0], z - spine[i - 1][1]);
            spine[i] = new double[] {x, z, way};
        }
    }

    private double[] nearest(int x, int z) {
        double least = Double.MAX_VALUE;
        double[] best = spine[0];
        for (double[] p : spine) {
            double d = (x - p[0]) * (x - p[0]) + (z - p[1]) * (z - p[1]);
            if (d < least) {
                least = d;
                best = p;
            }
        }
        return new double[] {Math.sqrt(least), best[2], (x - best[0]) * side + (z - best[1])};
    }

    @Override
    double edge(int x, int z) {
        return Math.max(Math.min(nearest(x, z)[0] - OUT - 1.5, box(x, z, 0, LONG - 1, 5)), x - LONG + 1);
    }

    @Override
    int[][] wards() {
        return new int[][] {{47, 0, 17 * side, 47, 12 * side}, {28, 0, -17 * side, 28, -12 * side}, {10, 0, 17 * side, 10, 12 * side}};
    }

    @Override
    void build(RandomSource random) {
        columns(0, -HALF, LONG - 1, HALF, this::body);
        head();
        for (double way : new double[] {14, 34, 44, 62, 72, 84, 100, 112, 126}) {
            double[] p = spine[0];
            for (double[] q : spine) if (q[2] < way) p = q;
            int x = (int) Math.round(p[0]), z = (int) Math.round(Mth.clamp(p[1], -11, 11)); // further out are the wards
            grunt(x, z);
            if (way % 4 == 0) grunt(x + 1, z + 1);
            else shooter(x - 1, 1, z);
        }
        int[] peak = {47, 28, 10};
        for (int i = 0; i < 3; i++) {
            int z = (i == 1 ? -1 : 1) * side;
            shooter(peak[i] + 3, 1, 14 * z);
            grunt(peak[i] - 3, 1, 14 * z);
            spawner(i == 1 ? look().shooter() : look().grunt(), peak[i] + 3, 1, 19 * z);
            chest(random, peak[i] - 3, 1, 19 * z, loot(i == 2));
        }
        chest(random, 28, 1, -21 * side, loot(false));
        // eggs beside the last ward
        for (int[] e : new int[][] {{4, 14}, {15, 12}, {5, 11}}) {
            fill(e[0], 1, e[1] * side, e[0], 2, e[1] * side, Blocks.VERDANT_FROGLIGHT);
            set(e[0], 3, e[1] * side, Blocks.LIME_STAINED_GLASS);
        }
    }

    private void body(int x, int z) {
        double[] near = nearest(x, z);
        double d = near[0], way = near[1];
        if (d > OUT + 0.4) return;
        for (int y = 1; y <= 16; y++) {
            double r = Math.hypot(d, y - MIDDLE);
            if (r <= IN) {
                boolean rib = way % 8 < 1.3 && r > IN - 0.9;
                set(x, y, z, rib ? Blocks.BONE_BLOCK : Blocks.AIR);
                if (d < 0.9 && way % 16 > 14.6 && r > IN - 1.1) set(x, y, z, look().light());
            } else if (r <= OUT) set(x, y, z, skin(d, y, way, near[2]));
            else if (d < 0.8 && way % 7 < 3 && y <= MIDDLE + OUT + 3 - way % 7) set(x, y, z, look().trim()); // the crest along its back
        }
    }

    /** Scales in two greens, with bright bands. */
    private Block skin(double d, int y, double way, double hand) {
        if (way % 22 < 2.2) return way % 22 < 0.8 ? Blocks.GOLD_BLOCK : Blocks.LIME_CONCRETE;
        double around = Math.atan2(y - MIDDLE, Math.copySign(d, hand)) * 3.6;
        int row = Mth.floor(way / 2.2), scale = Mth.floor(around / 2.2 + (row & 1) * 0.5);
        if (y < 3) return (row & 1) == 0 ? Blocks.PRISMARINE_BRICKS : Blocks.MOSSY_STONE_BRICKS;
        return (scale + row & 1) == 0 ? Blocks.DARK_PRISMARINE : Math.floorMod(scale * 7 + row * 3, 5) == 0 ? Blocks.MOSS_BLOCK : Blocks.PRISMARINE_BRICKS;
    }

    /** Wider than its neck. The mouth stands open; the eyes shine. */
    private void head() {
        paint(43, 1, -11, LONG + 1, 16, 11, (x, y, z) -> {
            double a = (x - 51) / 8.4, c = z / 10.2, e = (y - 3.5) / 9.5, shape = a * a + c * c + e * e;
            if (shape > 1 || x >= LONG && y < 7) return null;
            boolean throat = Math.hypot(nearest(x, z)[0], y - MIDDLE) < IN - 0.3 || x >= 50 && Math.hypot(z / 5.6, (y - 2.5) / 4.6) < 1;
            if (throat) return Blocks.AIR;
            if (x > 50 && Math.hypot(z / 6.6, (y - 2.5) / 5.6) < 1) return Blocks.RED_NETHER_BRICKS; // gums
            return roll(x, y, z) < 18 ? Blocks.MOSS_BLOCK : (x + y + Math.abs(z)) % 4 < 2 ? Blocks.DARK_PRISMARINE : Blocks.PRISMARINE_BRICKS;
        });
        for (int s : new int[] {-1, 1}) {
            fill(LONG - 1, 5, s * 3, LONG - 1, 7, s * 3, Blocks.QUARTZ_BLOCK);
            fill(LONG - 1, 6, s, LONG - 1, 7, s, Blocks.QUARTZ_BLOCK);
            fill(LONG - 1, 1, s * 4, LONG - 1, 2, s * 4, Blocks.QUARTZ_BLOCK);
            paint(52, 8, s < 0 ? -9 : 6, 56, 11, s < 0 ? -6 : 9, (x, y, z) -> Math.hypot(x - 54, y - 9.5) > 1.9 ? null : x == 54 ? Blocks.BLACK_CONCRETE : Blocks.OCHRE_FROGLIGHT);
            beam(49, 11, s * 5, 43, 17, s * 8, 0.5, look().trim());
        }
        fill(50, 0, -1, LONG - 1, 0, 1, Blocks.RED_CONCRETE); // its tongue
    }
}
