package com.veilrealms.world;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The Dark Angel's: a ruined cathedral with a cross for its ground plan. Screens across the nave lead everybody past both arms. */
final class ChurchPlan extends FortPlan {
    ChurchPlan(FortPiece b) {
        super(b);
    }
    @Override
    double edge(int x, int z) {
        return Math.min(box(x, z, 0, LONG - 1, 18), box(x, z, 15, 35, HALF));
    }

    @Override
    int[][] wards() {
        return new int[][] {{25, 0, -21 * side, 25, -16 * side}, {25, 0, 21 * side, 25, 16 * side}, {9, 0, 0, 13, 0}};
    }

    private static double naveTop(int z) {
        return 19 + (12 - Math.abs(z)) * 1.15;
    }

    private static double armTop(int x) {
        return 19 + (8 - Math.abs(x - 25)) * 1.5;
    }

    /** Where the roof fell in. */
    private boolean broken(int x, int y, int z) {
        return y > 12 && Math.sin(x * 0.29 + 2) * Math.sin(z * 0.33 + side) + 0.35 * Math.sin(x * 0.8 + y * 0.5) + roll(x, y, z) * 0.003 > 0.62;
    }

    @Override
    void build(RandomSource random) {
        for (int x : new int[] {5, 11, 41, 47, 53}) for (int s : new int[] {-1, 1}) buttress(x, s);
        paint(1, 1, -27, 56, 34, 27, this::shell);
        for (int s : new int[] {-1, 1}) {
            tower(53, s * 14, 4.4, 30);
            tower(3, s * 14, 3.4, 22);
        }
        rose();
        screen(44, side * 8);
        screen(33, -side * 8);
        screen(17, side * 8);
        // rubble that fell from above
        for (int[] p : new int[][] {{38, 3, 3}, {48, -8, 2}, {24, 5, 3}, {13, -8, 2}}) round(p[0], p[1] * side, 1, 3, p[2] + 0.5, (x, y, z) -> Math.hypot(x - p[0], z - p[1] * side) < p[2] + 1 - y - roll(x, 1, z) * 0.01 ? look().worn() : null);
        for (int x : new int[] {48, 51}) for (int s : new int[] {-1, 1}) pew(x, s * 4);
        for (int x : new int[] {36, 40}) pew(x, -side * 4);
        for (int s : new int[] {-1, 1}) {
            brazier(29, s * 12);
            grunt(50, s * 7);
            grunt(28, s * 18);
            grunt(22, s * 12);
            grunt(21, s * 5);
            shooter(28, 1, s * 24);
            shooter(6, 1, s * 8);
            chest(random, 20, 1, s * 24, loot(false));
        }
        grunt(40, -side * 7);
        grunt(36, side * 7);
        shooter(39, 1, 0);
        grunt(13, side * 5);
        grunt(13, -side * 4);
        spawner(look().grunt(), 46, 1, -side * 9);
        spawner(look().shooter(), 21, 1, side * 17);
        spawner(look().grunt(), 15, 1, -side * 9);
        chest(random, 35, 1, side * 9, loot(false));
        chest(random, 4, 1, -side * 9, loot(true));
        for (int x : new int[] {38, 25, 9}) {
            fill(x, 13, 0, x, 28, 0, Blocks.CHAIN);
            set(x, 12, 0, look().light());
        }
    }

    private Block shell(int x, int y, int z) {
        int off = Math.abs(z);
        boolean nave = off <= 11, arm = x >= 17 && x <= 33;
        if (!nave && !arm) return null;
        double top = Math.max(nave ? naveTop(z) : 0, arm ? armTop(x) : 0);
        if (y > top) return null;
        boolean inNave = off < 10 && x > 2 && x < 55, inArm = x > 18 && x < 32 && off < 26;
        if (y > 18) { // the roof, and the gables at its ends
            boolean gable = nave && (x <= 2 || x >= 55) || arm && off >= 26;
            if (y <= top - 1.6 && !gable) return Blocks.AIR;
            return broken(x, y, z) ? Blocks.AIR : gable ? masonry(x, y, z) : look().roof();
        }
        if (inNave || inArm) {
            boolean column = inNave && off == 6 && Math.floorMod(x, 6) == 5 && (x < 18 || x > 32);
            return column ? y == 1 || y == 15 ? look().trim() : look().pillar() : inNave && !inArm && off == 6 && y > 15 && !broken(x, y, z) ? look().trim() : Blocks.AIR;
        }
        if (nave && off <= 2 && (x <= 2 || x >= 55) && y <= 8 - off) return Blocks.AIR; // the doors
        if (broken(x, y, z)) return Blocks.AIR;
        // tall pointed windows
        int along = arm && !nave && off < 26 ? off : arm && off >= 26 ? x + 1 : x, part = Math.floorMod(along, 6);
        if (part > 1 && part < 5 && x > 2 && x < 55 && y > 4 && y < 16 - Math.abs(part - 3) * 2) return roll(x, y, z) < 25 ? Blocks.AIR : look().glass();
        return y == 4 || y == 18 ? look().trim() : masonry(x, y, z);
    }

    /** A wall with one door in it, as high as two men. */
    private void screen(int x, int door) {
        paint(x, 1, -9, x, 11, 9, (a, y, z) -> {
            int off = Math.abs(z - door);
            if (off <= 1 && y <= 5) return Blocks.AIR;
            return y > 9 ? Math.floorMod(z, 3) == 0 ? look().trim() : null : y > 5 && Math.floorMod(z, 4) == 1 ? look().fence() : y == 9 || off == 2 ? look().trim() : masonry(a, y, z);
        });
    }

    private void pew(int x, int z) {
        fill(x, 1, z - 1, x, 1, z + 1, Blocks.DARK_OAK_PLANKS);
        fill(x + 1, 1, z - 1, x + 1, 2, z + 1, Blocks.DARK_OAK_PLANKS);
    }

    private void buttress(int x, int s) {
        paint(x, 1, s < 0 ? -17 : 12, x + 1, 18, s < 0 ? -12 : 17, (a, y, z) -> {
            int off = Math.abs(z);
            if (off >= 16) return y <= 13 ? y == 13 ? look().trim() : masonry(a, y, z) : off == 17 || y > 16 ? null : look().fence();
            return Math.abs(y - (12 + (16 - off))) <= 1 ? masonry(a, y, z) : null; // the arch to the wall
        });
    }

    /** The round window above the great door. */
    private void rose() {
        paint(55, 10, -7, 57, 24, 7, (x, y, z) -> {
            double r = Math.hypot(z, y - 17), a = Mth.frac(Math.atan2(y - 17, z) / (2 * Math.PI) * 8);
            if (r > 6.4) return null;
            if (x == 57) return r > 5.4 ? look().trim() : null;
            return r > 5.4 || r < 1.3 ? look().trim() : a < 0.18 ? look().pillar() : r > 3 && r < 3.7 ? look().trim() : x == 55 ? look().light() : r < 3 ? Blocks.PURPLE_STAINED_GLASS : look().glass();
        });
    }
}
