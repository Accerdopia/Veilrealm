package com.veilrealms.world;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;

/** Ghastanious': the inside of a volcano. Causeways lead from rock to rock over a lake of lava. */
final class VolcanoPlan extends FortPlan {
    VolcanoPlan(FortPiece b) {
        super(b);
    }
    private static final int CX = 29;
    private final Spot start = new Spot(50, 0, 0, 5), end = new Spot(3, 0, 0, 4);
    private final Spot[] rocks = {new Spot(38, 0, -14 * side, 7), new Spot(22, 0, -17 * side, 4), new Spot(29, 0, 2 * side, 8), new Spot(41, 0, 14 * side, 4), new Spot(22, 0, 17 * side, 7), new Spot(9, 0, 4 * side, 4)};

    @Override
    double edge(int x, int z) {
        return Math.min(disc(x, z, CX, 0, 29 + 0.8 * Math.sin(Math.atan2(z, x - CX) * 5)), box(x, z, 0, LONG - 1, 5));
    }

    @Override
    int[][] wards() {
        return new int[][] {{39, 0, -16 * side, 36, -11 * side}, {29, 0, 2 * side, 24, 2 * side}, {21, 0, 19 * side, 25, 16 * side}};
    }

    @Override
    void build(RandomSource random) {
        columns(0, -HALF - 2, LONG - 1, HALF + 2, this::bowl);
        for (Spot r : rocks) rock(r);
        rock(start);
        BuiltPiece.Paint deck = (x, y, z) -> roll(x, y, z) < 20 ? look().worn() : roll(x, y, z) < 30 ? look().trim() : look().tile();
        for (int i = 0; i <= rocks.length; i++) {
            Spot from = i == 0 ? start : rocks[i - 1], to = i == rocks.length ? end : rocks[i];
            bridge(from, to, 1.5, 0, deck, null);
        }
        gates();
        smithy();
        for (double a : new double[] {60, 118, 205, 262, 322}) chimney(a);
        // lava runs down the inside
        for (double a : new double[] {95, 140, 228, 290, 335}) {
            int x = CX + (int) Math.round(Math.cos(Math.toRadians(a)) * 21.6), z = (int) Math.round(Math.sin(Math.toRadians(a)) * 21.6);
            for (int k = -1; k <= 1; k++) for (int y = -2; y <= 9; y++) set(x + (Math.abs(z) > 15 ? k : 0), y, z + (Math.abs(z) > 15 ? 0 : k), Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
        }
        for (Spot r : rocks) {
            int in = r.r() > 5 ? 4 : 2, middle = r.z() + (r.z() > 0 ? -in : in); // the wards stand on the outer side
            shooter(r.x() + in, 1, r.z() + 1);
            grunt(r.x() - 1, 1, middle);
            if (r.r() > 5) {
                grunt(r.x() + 2, 1, middle);
                grunt(r.x() - in, 1, r.z() + 1);
            }
        }
        for (int s : new int[] {-1, 1}) grunt(50, s * 3);
        spawner(look().shooter(), 42, 1, -10 * side);
        spawner(look().grunt(), 18, 1, 14 * side);
        spawner(look().grunt(), 34, 1, 5 * side);
        chest(random, 34, 1, -17 * side, loot(false));
        chest(random, 41, 1, 17 * side, loot(false));
        chest(random, 25, 1, -2 * side, loot(false));
        chest(random, 26, 1, 20 * side, loot(true));
    }

    /** A jagged rim, high where nobody walks, and lava from wall to wall. */
    private void bowl(int x, int z) {
        double r = Math.hypot(x - CX, z), a = Math.atan2(z, x - CX);
        if (edge(x, z) > 0) return;
        if (r < 22.6) {
            fill(x, -5, z, x, -4, z, Blocks.BLACKSTONE);
            fill(x, -3, z, x, -3, z, Blocks.LAVA);
            fill(x, -2, z, x, 0, z, Blocks.AIR);
            return;
        }
        int top = (int) Math.round(19 - Math.abs(r - 24.8) * 3.6 + 2.6 * Math.sin(a * 5 + 1) + 1.6 * Math.sin(a * 13));
        for (int y = -4; y <= Math.max(0, top); y++) {
            double crack = Math.sin(a * 17 + y * 0.5) + Math.sin(y * 0.8 - a * 9);
            set(x, y, z, crack > 1.6 ? Blocks.MAGMA_BLOCK : crack < -1.1 ? Blocks.SMOOTH_BASALT : roll(x, y, z) < 25 ? Blocks.BASALT : Blocks.BLACKSTONE);
        }
    }

    private void rock(Spot s) {
        round(s.x(), s.z(), -4, 0, s.r() + 1, (x, y, z) -> {
            double d = Math.hypot(x - s.x(), z - s.z());
            if (y == 0) return d >= s.r() ? null : d > s.r() - 1 ? look().trim() : paving(x, 0, z);
            return d < s.r() - 0.6 + y * -0.3 ? roll(x, y, z) < 15 ? Blocks.MAGMA_BLOCK : Blocks.POLISHED_BASALT : null;
        });
    }

    /** Both ways lead through the rim. */
    private void gates() {
        for (int[] g : new int[][] {{50, LONG - 1}, {0, 8}}) {
            paint(g[0], 0, -4, g[1], 8, 4, (x, y, z) -> {
                double r = Math.hypot(x - CX, z);
                if (y == 0) return Math.abs(z) < 4 ? paving(x, y, z) : null;
                if (Math.abs(z) <= 2 || Math.abs(z) == 3 && y < 6) return y < 8 - Math.abs(z) ? Blocks.AIR : r > 22 ? look().trim() : null;
                return r > 22 && y < 8 ? masonry(x, y, z) : null;
            });
        }
        for (int s : new int[] {-1, 1}) {
            beam(LONG - 2, 6, s * 4, LONG - 1, 15, s * 7, 0.6, look().trim()); // horns above the gate
            beam(LONG - 1, 15, s * 7, LONG - 1, 20, s * 5, 0, look().light());
        }
    }

    /** Four legs and a hood over the ward in the middle, with an anvil and fire. */
    private void smithy() {
        int cx = rocks[2].x(), cz = rocks[2].z();
        for (int x : new int[] {-4, 4}) for (int z : new int[] {-4, 4}) fill(cx + x, 1, cz + z, cx + x, 9, cz + z, look().pillar());
        paint(cx - 5, 10, cz - 5, cx + 5, 26, cz + 5, (x, y, z) -> {
            int d = Math.max(Math.abs(x - cx), Math.abs(z - cz)), wide = y < 15 ? 15 - y : 1;
            return d > wide ? null : d == wide || y == 10 && d > 3 ? y % 4 == 2 ? look().trim() : masonry(x, y, z) : Blocks.AIR;
        });
        set(cx, 26, cz, look().fire());
        set(cx + 5, 1, cz - 2, Blocks.ANVIL);
        set(cx - 2, 1, cz + 5, Blocks.BLAST_FURNACE);
    }

    private void chimney(double angle) {
        int cx = CX + (int) Math.round(Math.cos(Math.toRadians(angle)) * 24.5), cz = (int) Math.round(Math.sin(Math.toRadians(angle)) * 24.5), top = 24 + (int) angle % 7;
        round(cx, cz, 1, top, 3.4, (x, y, z) -> {
            double d = Math.hypot(x - cx, z - cz), wide = 3.4 - y * 0.045;
            return d > wide ? null : y == top ? d < 1.5 ? look().fire() : look().trim() : y % 8 == 0 ? look().trim() : masonry(x, y, z);
        });
    }
}
