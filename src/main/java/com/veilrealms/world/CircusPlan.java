package com.veilrealms.world;

import com.veilrealms.registry.ModEntities;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The Magician's: a circus behind a striped fence, with three tents and a wheel. The way to the arena leads through the largest tent, whose entrance is at its side. */
final class CircusPlan extends FortPlan {
    CircusPlan(FortPiece b) {
        super(b);
    }

    @Override
    double edge(int x, int z) {
        return Math.min(disc(x, z, 28.5, 0, 29), box(x, z, 0, LONG - 1, 5));
    }

    @Override
    int[][] wards() {
        return new int[][] {{41, 0, -13 * side, 38, -10 * side}, {40, 0, 14 * side, 37, 12 * side}, {17, 0, 0, 21, 4 * side}};
    }

    @Override
    void build(RandomSource random) {
        fence();
        tent(17, 0, 16, 18, 0, side, true);
        tent(41, -13 * side, 9.5, 12, 0, side, false);
        tent(40, 14 * side, 8.5, 11, 0, -side, false);
        wheel(22, 11, -22 * side, 8);
        gate();
        // the ring in the large tent, with benches around it
        round(17, 0, 0, 0, 7.5, (x, y, z) -> Math.hypot(x - 17, z) > 6.4 ? look().trim() : (x + z & 1) == 0 ? Blocks.PURPLE_CONCRETE : Blocks.BLACK_CONCRETE);
        round(17, 0, 1, 2, 14, (x, y, z) -> {
            double r = Math.hypot(x - 17, z), a = Math.abs(Math.toDegrees(Math.atan2(z * side, x - 17)));
            boolean way = Math.abs(x - 17) < 4 && z * side > 0 || Math.abs(z) < 4 && x < 17;
            return way || r < 10.5 || a % 45 < 5 ? null : r >= 12.3 || r < 12.3 && y == 1 ? Blocks.PURPUR_BLOCK : null;
        });
        for (int[] p : new int[][] {{49, 8}, {48, -7}, {33, 20}, {28, 23}, {10, -21}}) booth(p[0], p[1] * side);
        for (int s : new int[] {-1, 1}) {
            grunt(52, s * 3);
            grunt(44, s * 2);
            grunt(12, s * 5);
            shooter(24, 1, s * 7);
            shooter(36, 1, s * 3);
        }
        grunt(44, -9 * side);
        grunt(37, -17 * side);
        grunt(43, 11 * side);
        grunt(38, 18 * side);
        grunt(26, 20 * side);
        grunt(17, 20 * side);
        grunt(30, -18 * side);
        soldier(ModEntities.SPORELING.get(), 45, 1, 5 * side);
        soldier(ModEntities.SPORELING.get(), 33, 1, -2 * side);
        spawner(look().grunt(), 46, 1, -16 * side);
        spawner(look().shooter(), 34, 1, 15 * side);
        spawner(look().grunt(), 27, 1, -6 * side);
        chest(random, 41, 1, -20 * side, loot(false));
        chest(random, 45, 1, 17 * side, loot(false));
        chest(random, 8, 1, -7 * side, loot(true));
        chest(random, 12, 1, -20 * side, loot(false));
    }

    private Block stripe(double turn, int parts) {
        return switch (Math.floorMod(Mth.floor(turn / (2 * Math.PI) * parts), 4)) {
            case 0, 2 -> Blocks.PURPLE_WOOL;
            case 1 -> Blocks.YELLOW_WOOL;
            default -> Blocks.BLACK_WOOL;
        };
    }

    private void fence() {
        round(28, 0, 1, 7, 30, (x, y, z) -> {
            double r = Math.hypot(x - 28.5, z);
            if (r < 27.4 || r > 28.8 || Math.abs(z) < 5) return null;
            double a = Math.atan2(z, x - 28.5);
            boolean post = Mth.frac(a / (2 * Math.PI) * 24) < 0.09;
            return post ? y == 7 ? look().light() : look().trim() : y > 4 ? null : y == 4 ? look().trim() : stripe(a, 96);
        });
    }

    /** @param dx,dz where its entrance is */
    private void tent(int cx, int cz, double r, int high, int dx, int dz, boolean back) {
        int turns = r > 10 ? 32 : 24;
        round(cx, cz, 1, 8 + high + 5, r + 2, (x, y, z) -> {
            int ox = x - cx, oz = z - cz;
            double d = Math.hypot(ox, oz), a = Math.atan2(oz, ox);
            if (y <= 7) {
                if (d > r) return null;
                if (d <= r - 1.4) return Blocks.AIR;
                boolean door = dx != 0 ? ox * dx > 0 && Math.abs(oz) <= 2 : oz * dz > 0 && Math.abs(ox) <= 2;
                if (back && ox < 0 && Math.abs(oz) <= 2) door = true;
                return door && y <= 5 ? Blocks.AIR : door ? look().trim() : stripe(a, turns);
            }
            double up = (y - 8) / (double) high, wide = up > 1 ? 0 : (r + 1.6) * Math.pow(1 - up, 1.35);
            if (up > 1) return ox == 0 && oz == 0 ? look().trim() : oz == 0 && ox > 0 && ox < 3 && y > 8 + high + 2 ? Blocks.MAGENTA_WOOL : null;
            if (d > wide + 0.4) return null;
            return d < wide - 1.7 && up < 0.9 ? Blocks.AIR : y == 8 && Math.floorMod(Mth.floor(a * 9), 2) == 0 ? look().trim() : stripe(a, turns);
        });
        // garlands of lamps under the roof
        int lamps = r > 10 ? 8 : 5;
        for (int i = 0; i < lamps; i++) {
            double a = (i + 0.5) * 2 * Math.PI / lamps;
            int x = cx + (int) Math.round(Math.cos(a) * r * 0.6), z = cz + (int) Math.round(Math.sin(a) * r * 0.6);
            fill(x, 8, z, x, 8, z, look().light());
        }
        if (r > 10) for (int s : new int[] {-1, 1}) { // two masts with a rope between them
            fill(cx + s * 9, 1, cz - side * 3, cx + s * 9, 10, cz - side * 3, look().pillar());
            fill(cx - 8, 10, cz - side * 3, cx + 8, 10, cz - side * 3, Blocks.CHAIN.defaultBlockState().getBlock());
        }
    }

    /** It stands still. Its cabins have different colours. */
    private void wheel(int cx, int cy, int cz, int r) {
        paint(cx - r - 2, 1, cz - 1, cx + r + 2, cy + r + 2, cz + 1, (x, y, z) -> {
            double dx = x - cx, dy = y - cy, d = Math.hypot(dx, dy), a = Mth.frac(Math.atan2(dy, dx) / (2 * Math.PI) * 8);
            if (d < 1.6) return look().trim();
            if (z == cz) return Math.abs(d - r) < 0.75 ? look().trim() : null;
            boolean leg = y <= cy && Math.abs(Math.abs(dx) - (cy - y) * 0.45) < 0.8;
            if (leg) return look().wall();
            return d < r && (Math.min(a, 1 - a) * 2 * Math.PI * d / 8) < 0.55 ? look().fence() : null;
        });
        Block[] colours = {Blocks.RED_WOOL, Blocks.ORANGE_WOOL, Blocks.YELLOW_WOOL, Blocks.LIME_WOOL, Blocks.CYAN_WOOL, Blocks.BLUE_WOOL, Blocks.PURPLE_WOOL, Blocks.MAGENTA_WOOL};
        for (int i = 0; i < 8; i++) {
            int x = cx + (int) Math.round(Math.cos(i * Math.PI / 4) * r), y = cy + (int) Math.round(Math.sin(i * Math.PI / 4) * r);
            fill(x - 1, y - 1, cz - 1, x + 1, y, cz + 1, colours[i]);
            fill(x - 1, y + 1, cz - 1, x + 1, y + 1, cz + 1, look().wall());
            set(x, y, cz - 1, look().light());
            set(x, y, cz + 1, look().light());
        }
    }

    private void booth(int x, int z) {
        fill(x - 1, 1, z - 1, x + 1, 1, z + 1, Blocks.BARREL);
        for (int dx : new int[] {-1, 1}) for (int dz : new int[] {-1, 1}) fill(x + dx, 2, z + dz, x + dx, 3, z + dz, look().fence());
        paint(x - 2, 4, z - 2, x + 2, 5, z + 2, (a, y, c) -> y == 5 && Math.max(Math.abs(a - x), Math.abs(c - z)) > 1 ? null : Math.floorMod(a + (y == 5 ? 1 : 0), 2) == 0 ? Blocks.YELLOW_WOOL : Blocks.PURPLE_WOOL);
    }

    /** Two card houses with a hat between them. */
    private void gate() {
        for (int s : new int[] {-1, 1}) {
            paint(LONG - 5, 1, s < 0 ? -9 : 5, LONG - 1, 13, s < 0 ? -5 : 9, (x, y, z) -> y == 13 || y == 1 ? look().trim() : x == LONG - 1 && z == s * 7 && y > 4 && y < 10 ? y == 7 ? look().light() : s < 0 ? Blocks.RED_CONCRETE : Blocks.BLACK_CONCRETE : Blocks.WHITE_CONCRETE);
            round(LONG - 3, s * 7, 14, 18, 3, (x, y, z) -> Math.hypot(x - LONG + 3, z - s * 7) < 3 * (1 - (y - 14) / 5.0) + 0.2 ? stripe(Math.atan2(z - s * 7, x - LONG + 3), 16) : null);
        }
        paint(LONG - 4, 8, -4, LONG - 2, 10, 4, (x, y, z) -> y == 8 && Math.abs(z) < 3 ? null : (z & 1) == 0 ? Blocks.YELLOW_WOOL : Blocks.PURPLE_WOOL);
        round(LONG - 3, 0, 11, 18, 4, (x, y, z) -> Math.hypot(x - LONG + 3, z) < (y == 11 ? 3.9 : 2.3) ? y == 12 ? look().trim() : Blocks.BLACK_WOOL : null);
    }
}
