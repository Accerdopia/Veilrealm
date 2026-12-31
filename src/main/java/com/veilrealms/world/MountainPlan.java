package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;

/** The Yeti's: a mountain of snow. Nothing was built here; three caves are joined by tunnels that climb and fall. */
final class MountainPlan extends FortPlan {
    MountainPlan(FortPiece b) {
        super(b);
    }
    private static final double WIDE = 30;
    /** x, height of the floor, z and radius. */
    private final int[][] caves = {{41, 0, -14 * side, 7}, {23, 7, 0, 8}, {15, 0, 18 * side, 7}};
    /** Points along the tunnels. */
    private final int[][] way = {{58, 0, 0}, {48, 0, 0}, {41, 0, -14 * side}, {27, 5, -20 * side}, {23, 7, 0}, {36, 4, 15 * side}, {15, 0, 18 * side}, {4, 0, 3 * side}, {-1, 0, 0}};

    @Override
    boolean wild() {
        return true;
    }

    @Override
    double edge(int x, int z) {
        return Math.min(disc(x, z, 29, 0, 29.4), box(x, z, 0, LONG - 1, 5));
    }

    @Override
    int[][] wards() {
        int[][] wards = new int[3][];
        for (int i = 0; i < 3; i++) wards[i] = new int[] {caves[i][0], caves[i][1], caves[i][2], caves[i][0] - 4, caves[i][2]};
        return wards;
    }

    private int height(int x, int z) {
        double d = Math.hypot(x - 29, z) / WIDE, rough = 2.6 * Math.sin(x * 0.36) * Math.sin(z * 0.31 + 1) + 1.7 * Math.sin(x * 0.9 + z * 0.6);
        return (int) Math.round(38 * (1 - d * d) + rough * (1 - d * 0.5)) + (d < 0.3 ? 2 : 0);
    }

    @Override
    void build(RandomSource random) {
        columns(0, -HALF - 2, LONG - 1, HALF + 2, (x, z) -> {
            if (edge(x, z) > 0) return;
            int high = Math.min(height(x, z), 44);
            for (int y = 1; y <= high; y++) {
                double band = Math.sin(y * 0.7 + x * 0.12 + z * 0.09);
                set(x, y, z, y > high - 2 ? Blocks.SNOW_BLOCK : band > 0.82 ? Blocks.PACKED_ICE : band < -0.8 ? ModBlocks.PERMAFROST.get() : ModBlocks.RIMESTONE.get());
            }
            carve(x, z);
        });
        for (int i = 0; i < 3; i++) furnish(caves[i], i, random);
        teeth();
        int[][] guards = {{52, 1, 0}, {46, 1, -5}, {33, 4, -17}, {25, 7, -11}, {32, 6, 9}, {26, 3, 17}, {8, 1, 9}};
        for (int[] g : guards) grunt(g[0], g[1] + 1, g[2] * side);
        chest(random, 45, 1, -17 * side, loot(false));
        chest(random, 22, 8, 6 * side, loot(false));
        chest(random, 11, 1, 21 * side, loot(true));
        chest(random, 18, 1, 22 * side, loot(false));
    }

    private void carve(int x, int z) {
        int c = cave(x, z);
        if (c >= 0) {
            double d = Math.hypot(x - caves[c][0], z - caves[c][2]) / (caves[c][3] + 0.5);
            hollow(x, caves[c][1], z, 4 + (int) ((caves[c][3] - 2) * Math.sqrt(Math.max(0, 1 - d * d))));
            return;
        }
        // where two tunnels meet, the nearer one decides about the floor
        double least = 3.3;
        int floor = Integer.MIN_VALUE;
        for (int i = 0; i + 1 < way.length; i++) {
            int[] from = way[i], to = way[i + 1];
            double dx = to[0] - from[0], dz = to[2] - from[2], t = Mth.clamp(((x - from[0]) * dx + (z - from[2]) * dz) / (dx * dx + dz * dz), 0, 1);
            double d = Math.hypot(x - from[0] - dx * t, z - from[2] - dz * t);
            if (d >= least) continue;
            least = d;
            // it only climbs between the caves, whose floors are flat
            double length = Math.hypot(dx, dz), start = room(from), rise = Mth.clamp((t * length - start) / (length - start - room(to)), 0, 1);
            floor = (int) Math.round(from[1] + (to[1] - from[1]) * rise);
        }
        if (floor != Integer.MIN_VALUE) hollow(x, floor, z, least < 1.6 ? 6 : least < 2.6 ? 5 : 4);
    }
    /** How far a cave reaches around a point of the way. */
    private double room(int[] point) {
        int c = cave(point[0], point[2]);
        return c < 0 ? 0 : caves[c][3] + 0.4;
    }

    private int cave(int x, int z) {
        for (int i = 0; i < 3; i++) if (Math.hypot(x - caves[i][0], z - caves[i][2]) <= caves[i][3] + 0.4) return i;
        return -1;
    }

    private void hollow(int x, int floor, int z, int high) {
        set(x, floor, z, roll(x >> 1, floor, z >> 1) < 25 ? look().tile() : Blocks.SNOW_BLOCK);
        fill(x, floor + 1, z, x, floor + high, z, Blocks.AIR);
        if (roll(x, 5, z) < 9) set(x, floor + high, z, Blocks.PACKED_ICE); // icicles
        if (roll(x, 6, z) < 2) set(x, floor + high + 1, z, look().light());
    }

    /** Ribs of something large, a fire, and stones with a light of their own. */
    private void furnish(int[] c, int i, RandomSource random) {
        int x = c[0], y = c[1], z = c[2];
        for (int k = 0; k < 7; k++) {
            double a = k * 0.9 + 0.5;
            int px = x + (int) Math.round(Math.cos(a) * (c[3] - 1)), pz = z + (int) Math.round(Math.sin(a) * (c[3] - 1));
            boolean door = false;
            for (int[] w : way) if (Math.hypot(w[0] - x, w[2] - z) > 1 && Math.hypot(w[0] - x, w[2] - z) < 30) door |= Math.cos(a - Math.atan2(w[2] - z, w[0] - x)) > 0.75;
            if (door) continue;
            fill(px, y + 1, pz, px, y + 3 + k % 2, pz, look().trim());
            set(px, y + 4 + k % 2, pz, look().light());
        }
        shooter(x + 4, y + 1, z + 2);
        grunt(x + 3, y + 1, z - 3);
        grunt(x - 2, y + 1, z + 4);
        spawner(i == 1 ? look().shooter() : look().grunt(), x + 1, y + 1, z - c[3] + 2);
    }

    /** Two tusks as high as houses beside the way in. */
    private void teeth() {
        for (int s : new int[] {-1, 1}) {
            beam(LONG, -3, s * 6, LONG + 1, 6, s * 8, 1, Blocks.BONE_BLOCK);
            beam(LONG + 1, 6, s * 8, LONG - 1, 13, s * 5, 0.6, Blocks.BONE_BLOCK);
            beam(LONG - 1, 13, s * 5, LONG - 3, 16, s * 1, 0, Blocks.BONE_BLOCK);
            set(LONG - 1, 6, s * 4, look().light());
        }
    }
}
