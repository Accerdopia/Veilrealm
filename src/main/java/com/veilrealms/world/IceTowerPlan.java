package com.veilrealms.world;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The Frozen Sorcerer's: one huge round tower. The way leads around each of its three floors, up inside, and down again on stairs along its outside. */
final class IceTowerPlan extends FortPlan {
    IceTowerPlan(FortPiece b) {
        super(b);
    }
    private static final int CX = 29, FLOOR = 11;
    private static final double OUT = 25.5, IN = 22.5;

    @Override
    double edge(int x, int z) {
        return Math.min(disc(x, z, CX, 0, 28.8), box(x, z, 0, LONG - 1, 6));
    }

    /** 0 is towards the gate, 180 towards the arena. */
    private double angle(int x, int z) {
        double a = Math.toDegrees(Math.atan2(z * side, x - CX));
        return a < 0 ? a + 360 : a;
    }

    private int[] at(double angle, double r) {
        return new int[] {CX + (int) Math.round(Math.cos(Math.toRadians(angle)) * r), side * (int) Math.round(Math.sin(Math.toRadians(angle)) * r)};
    }

    @Override
    int[][] wards() {
        double[][] where = {{255, 14}, {190, 14}, {120, 13}};
        int[][] wards = new int[3][];
        for (int i = 0; i < 3; i++) {
            int[] w = at(where[i][0], where[i][1]), k = at(where[i][0], where[i][1] - 6);
            wards[i] = new int[] {w[0], i * FLOOR, w[1], k[0], k[1]};
        }
        return wards;
    }

    @Override
    void build(RandomSource random) {
        round(CX, 0, 1, 33, OUT, this::inside);
        columns(0, -HALF - 1, LONG - 1, HALF + 1, this::outerStairs);
        crown();
        porch();
        for (int[] p : new int[][] {{330, 14, 0}, {180, 18, 0}, {145, 9, 0}, {95, 9, 11}, {135, 14, 11}, {215, 9, 11}, {250, 18, 11}, {340, 14, 22}, {60, 14, 22}, {160, 17, 22}, {230, 14, 22}}) {
            int[] c = at(p[0], p[1]);
            grunt(c[0], p[2] + 1, c[1]);
        }
        for (int[] p : new int[][] {{315, 9, 0}, {225, 18, 0}, {120, 7, 11}, {255, 9, 11}, {20, 17, 22}, {90, 8, 22}, {200, 18, 22}}) {
            int[] c = at(p[0], p[1]);
            shooter(c[0], p[2] + 1, c[1]);
        }
        int[] a = at(280, 19), c = at(165, 19), d = at(100, 19), e = at(210, 19), f = at(150, 20), g = at(240, 19);
        spawner(look().grunt(), a[0], 1, a[1]);
        spawner(look().shooter(), e[0], FLOOR + 1, e[1]);
        spawner(look().grunt(), d[0], 2 * FLOOR + 1, d[1]);
        chest(random, c[0], 1, c[1], loot(false));
        chest(random, at(172, 20)[0], FLOOR + 1, at(172, 20)[1], loot(false));
        chest(random, f[0], 2 * FLOOR + 1, f[1], loot(true));
        chest(random, g[0], 2 * FLOOR + 1, g[1], loot(false));
    }

    /** Height of the stairs that start at an angle and rise by one floor, or -1 beside them. */
    private static int rise(double a, double from, double to) {
        double part = (a - from) / (to - from);
        return part < 0 || part > 1 ? -1 : (int) Math.ceil(part * FLOOR);
    }

    /** A wall from the pillar in the middle to the outside. The door is near the middle or near the outside, or there is none. */
    private boolean wall(double a, double r, double at, int y, int door) {
        if (Math.abs(r * Math.sin(Math.toRadians(a - at))) > 0.75 || Math.cos(Math.toRadians(a - at)) < 0) return false;
        return door == 0 || y > 5 || (door < 0 ? r < 5 || r > 9 : r < 16 || r > 20);
    }

    private Block inside(int x, int y, int z) {
        double r = Math.hypot(x - CX, z), a = angle(x, z);
        int floor = (y - 1) / FLOOR, h = (y - 1) % FLOOR + 1; // 11 is the ceiling
        if (r >= IN) {
            if (x > CX && Math.abs(z) <= 2 && y <= 6 - Math.max(0, Math.abs(z) - 1)) return Blocks.AIR;
            if (floor == 2 && h <= 4 && a > 263 && a < 272) return Blocks.AIR; // out to the stairs
            double rib = Math.abs(Mth.frac(a / 30) - 0.5) * 30;
            if (r > OUT - 1.4 && rib > 13.2) return look().pillar();
            return h > 3 && h < 9 && rib < 2.6 ? r < IN + 1 ? look().light() : look().glass() : h == FLOOR ? look().trim() : masonry(x, y, z);
        }
        int up = floor == 0 ? rise(a, 130, 75) : floor == 1 ? rise(a, 270, 325) : -1;
        if (r >= 17.5 && up >= 0) {
            if (h <= up) return h == up ? look().tile() : masonry(x, y, z);
            if (h == FLOOR && up >= 6) return Blocks.AIR; // room for the head
            if (h < FLOOR) return Blocks.AIR;
        }
        if (h == FLOOR) return floor == 2 ? look().trim() : paving(x, y, z);
        if (r < 3.2) return h % 4 == 0 ? look().light() : look().pillar();
        boolean solid = switch (floor) {
            case 0 -> wall(a, r, 40, h, 0) || wall(a, r, 300, h, 1) || wall(a, r, 200, h, -1);
            case 1 -> wall(a, r, 40, h, 0) || wall(a, r, 150, h, 1) || wall(a, r, 230, h, -1);
            default -> wall(a, r, 285, h, 0);
        };
        if (solid) return h == 6 ? look().trim() : masonry(x, y, z);
        if (floor == 2 && r > 9.5 && r < 10.6 && Math.abs(Mth.frac(a / 45) - 0.5) < 0.045) return look().pillar(); // the hall on top
        return Blocks.AIR;
    }

    private void outerStairs(int x, int z) {
        double r = Math.hypot(x - CX, z), a = angle(x, z);
        if (r < OUT || r > 28.8 || a < 192 || a > 274) return;
        int top = a > 262 ? 2 * FLOOR : (int) Math.ceil((a - 192) / 70 * 2 * FLOOR);
        for (int y = 1; y <= top; y++) set(x, y, z, y == top ? look().tile() : y > top - 3 || Mth.frac(a / 10) < 0.35 ? masonry(x, y, z) : look().glass());
        fill(x, top + 1, z, x, top + 5, z, Blocks.AIR);
        if (r > 27.8 && top > 1) set(x, top + 1, z, look().fence());
    }

    /** Battlements, a ring of icicles that point upwards, and a spire like a frozen flame. */
    private void crown() {
        round(CX, 0, 34, 35, OUT, (x, y, z) -> Math.hypot(x - CX, z) > OUT - 1.5 && (y == 34 || Math.floorMod(x + z, 3) != 0) ? look().wall() : null);
        round(CX, 0, 34, 46, 18, (x, y, z) -> Math.hypot(x - CX, z) < 17.5 * Math.pow(1 - (y - 34) / 13.0, 1.8) + 0.5 ? roll(x, y, z) < 30 ? look().pillar() : look().roof() : null);
        for (int i = 0; i < 10; i++) {
            int[] c = at(i * 36 + 18, 23);
            int high = 8 + i * 7 % 5;
            round(c[0], c[1], 34, 34 + high, 3, (x, y, z) -> Math.hypot(x - c[0], z - c[1]) < 2.7 * (1 - (y - 34) / (high + 0.5)) + 0.3 ? look().roof() : null);
        }
    }

    private void porch() {
        for (int s : new int[] {-1, 1}) {
            round(LONG - 4, s * 5, 1, 10, 1.6, (x, y, z) -> y == 10 ? look().light() : look().pillar());
            round(LONG - 4, s * 5, 11, 17, 2.4, (x, y, z) -> Math.hypot(x - LONG + 4, z - s * 5) < 2.4 * (1 - (y - 11) / 7.0) + 0.2 ? look().roof() : null);
        }
    }
}
