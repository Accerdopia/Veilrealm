package com.veilrealms.world;

import com.veilrealms.registry.ModEntities;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;

/** The Dragoon's: a pyramid with four steps. Each step has its stairs at another side, a passage leads to a chamber inside, and a temple stands on top. */
final class PyramidPlan extends FortPlan {
    PyramidPlan(FortPiece b) {
        super(b);
    }
    private static final int CX = 29, STEP = 4;

    @Override
    double edge(int x, int z) {
        return box(x, z, 0, LONG - 1, HALF);
    }

    @Override
    int[][] wards() {
        return new int[][] {{4, STEP, -26 * side, 9, -26 * side}, {CX, STEP, 0, 33, 0}, {CX, 4 * STEP, 0, 24, 0}};
    }

    private static int half(int step) {
        return HALF - 5 * step;
    }

    @Override
    void build(RandomSource random) {
        paint(1, 1, -HALF, LONG - 1, 4 * STEP, HALF, (x, y, z) -> {
            int step = (y - 1) / STEP, d = Math.max(Math.abs(x - CX), Math.abs(z));
            if (d > half(step)) return null;
            if (y % STEP == 0) return d == half(step) ? look().trim() : paving(x, y, z);
            return d == half(step) && y % STEP == 2 && Math.floorMod(x + z, 5) == 0 ? look().glass() : masonry(x, y, z);
        });
        // up in front, around to one side, around to the other, and up in front again
        for (int i = 0; i < 4; i++) {
            steps(LONG - 1 - i, -3, LONG - 1 - i, 3, i);
            steps(8, (23 - i) * side, 12, (23 - i) * side, STEP + 1 + i);
            steps(43, -(18 - i) * side, 47, -(18 - i) * side, 2 * STEP + 1 + i);
            steps(42 - i, -3, 42 - i, 3, 3 * STEP + 1 + i);
        }
        // the great stairs down to the arena, with walls that keep them apart from the steps
        for (int x = 0; x <= 16; x++) {
            steps(x, -3, x, 3, x);
            int terrace = STEP * (int) Math.ceil(x / 5.0), top = Math.min(4 * STEP, Math.max(x, terrace)) + 2;
            for (int s : new int[] {-4, 4}) {
                fill(x, 1, s, x, top, s, look().wall());
                set(x, top, s, x % 4 == 0 ? look().light() : look().trim());
            }
        }
        chamber(random);
        temple();
        obelisk(56, 27);
        obelisk(56, -27);
        obelisk(2, 27 * side);
        for (int s : new int[] {-1, 1}) {
            grunt(55, STEP + 1, s * 8);
            grunt(50, 2 * STEP + 1, s * 10);
            grunt(45, 3 * STEP + 1, s * 7);
            grunt(38, 4 * STEP + 1, s * 6);
            shooter(48, 2 * STEP + 1, s * 20);
            shooter(20, 4 * STEP + 1, s * 10);
        }
        grunt(34, STEP + 1, 26 * side);
        grunt(18, STEP + 1, 26 * side);
        grunt(26, 2 * STEP + 1, 21 * side);
        grunt(40, STEP + 1, -26 * side);
        shooter(16, STEP + 1, -26 * side);
        shooter(32, 3 * STEP + 1, -16 * side);
        soldier(ModEntities.STORMHAWK.get(), 29, 30, 14);
        soldier(ModEntities.STORMHAWK.get(), 29, 28, -18);
        spawner(look().grunt(), 3, STEP + 1, 20 * side);
        spawner(look().shooter(), 8, 2 * STEP + 1, 12 * side);
        spawner(look().grunt(), 18, 4 * STEP + 1, -11 * side);
        chest(random, 13, 3 * STEP + 1, 13 * side, loot(false));
        chest(random, 40, 4 * STEP + 1, 12 * side, loot(false));
        chest(random, 3, STEP + 1, 23 * side, loot(false));
    }

    private void steps(int x0, int z0, int x1, int z1, int y) {
        fill(x0, y + 1, z0, x1, y + 6, z1, Blocks.AIR);
        fill(x0, y, z0, x1, y, z1, y % 2 == 0 ? look().tile() : look().floor());
    }

    /** From the lowest step straight into the heart of the pyramid. */
    private void chamber(RandomSource random) {
        fill(27, STEP + 1, -23 * side, 31, STEP + 3, -8 * side, Blocks.AIR);
        paint(20, STEP + 1, -8, 38, STEP + 6, 8, (x, y, z) -> {
            boolean pillar = (Math.abs(x - CX) == 6) && Math.abs(z) % 5 == 4;
            return pillar ? y == STEP + 3 ? look().light() : look().pillar() : Blocks.AIR;
        });
        for (int x = 27; x <= 31; x += 4) for (int z = 9; z < 23; z += 4) set(x + (x == 27 ? -1 : 1), STEP + 2, -z * side, look().light());
        fill(20, STEP, -8, 38, STEP, 8, look().floor());
        grunt(24, STEP + 1, 5 * side);
        grunt(34, STEP + 1, 5 * side);
        shooter(29, STEP + 1, 6 * side);
        spawner(look().grunt(), 21, STEP + 1, 7 * side);
        chest(random, 37, STEP + 1, 7 * side, loot(true));
        chest(random, 21, STEP + 1, -7 * side, loot(false));
    }

    /** Pillars with a stepped roof of old copper, and a rod that catches the lightning. */
    private void temple() {
        int y0 = 4 * STEP;
        paint(CX - 9, y0, -9, CX + 9, y0 + 24, 9, (x, y, z) -> {
            int d = Math.max(Math.abs(x - CX), Math.abs(z)), e = Math.min(Math.abs(x - CX), Math.abs(z)), up = y - y0;
            if (up == 0) return d == 9 ? look().trim() : look().tile();
            if (up <= 8) return d == 8 && (e == 8 || e == 3) ? up == 8 ? look().light() : look().pillar() : null;
            if (up <= 15) return d <= 9 - (up - 9) ? d == 9 - (up - 9) ? look().roof() : up == 9 && d > 5 ? look().trim() : null : null;
            return d == 0 ? up == 24 ? Blocks.LIGHTNING_ROD : look().trim() : d == 1 && e == 0 && up == 20 ? look().glass() : null;
        });
    }

    private void obelisk(int x, int z) {
        fill(x, STEP + 1, z, x, STEP + 11, z, look().pillar());
        fill(x, STEP + 12, z, x, STEP + 13, z, look().glass());
        set(x, STEP + 14, z, look().roof());
    }
}
