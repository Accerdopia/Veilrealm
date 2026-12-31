package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;

/** The Tornado Witch's: small islands that hang above a whirlwind, with crooked huts on them. */
final class IsletPlan extends FortPlan {
    IsletPlan(FortPiece b) {
        super(b);
    }
    private final Spot start = new Spot(52, 0, 0, 6), end = new Spot(5, 0, 0, 6);
    private final Spot[] islands = {new Spot(42, 4, -17 * side, 8), new Spot(37, 8, 3 * side, 6), new Spot(42, 4, 19 * side, 6), new Spot(24, 9, 19 * side, 8), new Spot(23, 11, -3 * side, 6), new Spot(15, 6, -19 * side, 8)};

    @Override
    boolean wild() {
        return true;
    }

    @Override
    double edge(int x, int z) {
        return Math.min(Math.min(disc(x, z, 52, 0, 7), disc(x, z, 4, 0, 7)), Math.min(box(x, z, 0, 6, 5), box(x, z, 50, LONG - 1, 4)));
    }

    @Override
    int[][] wards() {
        return new int[][] {hut(0), hut(3), hut(5)};
    }

    private int[] hut(int i) {
        Spot s = islands[i];
        return new int[] {s.x(), s.y(), s.z(), s.x() + 6, s.z()};
    }

    @Override
    void build(RandomSource random) {
        clear();
        whirlwind();
        for (int i = 0; i < islands.length; i++) island(islands[i], i);
        BuiltPiece.Paint deck = (x, y, z) -> roll(x, y, z) < 30 ? Blocks.WARPED_PLANKS : Blocks.DARK_OAK_PLANKS;
        for (int i = 0; i <= islands.length; i++) {
            Spot from = i == 0 ? start : islands[i - 1], to = i == islands.length ? end : islands[i];
            bridge(from, to, 1.5, 0, deck, Blocks.DARK_OAK_FENCE);
        }
        for (int i : new int[] {0, 3, 5}) {
            Spot s = islands[i];
            int door = s.z() > 0 ? -1 : 1;
            lift = s.y();
            crookedHut(s.x(), s.z(), door);
            lift = 0;
            grunt(s.x() - 6, s.y() + 1, s.z());
            shooter(s.x() + 3, s.y() + 1, s.z() + door * 6);
            chest(random, s.x() - 3, s.y() + 1, s.z() - door, loot(i == 5));
        }
        for (int i : new int[] {1, 2, 4}) {
            Spot s = islands[i];
            cauldron(s);
            shooter(s.x() + 2, s.y() + 1, s.z() - 3);
            grunt(s.x() - 2, s.y() + 1, s.z() + 3);
            grunt(s.x() - 3, s.y() + 1, s.z() - 1);
            spawner(i == 2 ? look().shooter() : look().grunt(), s.x() + 3, s.y() + 1, s.z() + 2);
        }
        chest(random, 45, 5, 21 * side, loot(false));
        gate();
        for (int s : new int[] {-1, 1}) grunt(52, s * 4);
        soldier(ModEntities.ZEPHYR.get(), 31, 13, -8 * side);
        soldier(ModEntities.ZEPHYR.get(), 30, 13, 9 * side);
        soldier(ModEntities.STORMHAWK.get(), 30, 18, 0);
    }

    /** Where a larger island is in the way, it is cut down far below the bridges. */
    private void clear() {
        columns(1, -HALF - 14, LONG + 13, HALF + 14, (x, z) -> {
            double away = box(x, z, 0, LONG - 1, HALF);
            if (edge(x, z) <= 14 && x > 44 || edge(x, z) <= 1 || away > 14) return;
            int top = (int) Math.round(-9 + 2 * Math.sin(x * 0.3) * Math.sin(z * 0.27) + Math.max(0, away) * 1.6);
            boolean cut = !get(x, top + 1, z).isAir();
            for (int y = top + 1; y <= 36; y++) if (!get(x, y, z).isAir()) set(x, y, z, Blocks.AIR);
            if (cut && get(x, top, z).isSolid()) set(x, top, z, grass());
        });
    }

    private void whirlwind() {
        round(30, 0, -26, 1, 10, (x, y, z) -> {
            double r = Math.hypot(x - 30, z), wide = 1.5 + (y + 26) * 0.27, arm = Mth.frac(Math.atan2(z, x - 30) / (2 * Math.PI) * 3 - y * 0.11 + r * 0.08);
            return Math.abs(r - wide) < 0.9 && arm < 0.45 ? arm < 0.16 ? Blocks.PURPLE_STAINED_GLASS : arm < 0.3 ? Blocks.LIGHT_GRAY_STAINED_GLASS : ModBlocks.STORM_CLOUD.get() : null;
        });
    }

    private void island(Spot s, int i) {
        int deep = (int) (s.r() * 1.5);
        round(s.x(), s.z(), s.y() - deep, s.y() + 6, s.r() + 1, (x, y, z) -> {
            double d = Math.hypot(x - s.x(), z - s.z());
            int down = s.y() - y;
            if (down < 0) return d < s.r() ? Blocks.AIR : null;
            double wide = s.r() * Math.pow(1 - down / (deep + 1.0), 0.75) + roll(x, 0, z) * 0.008 - 0.3;
            if (down == 0 ? d >= s.r() : d > wide) return null;
            return down == 0 ? roll(x >> 1, 2, z >> 1) < 20 ? look().floor() : grass() : down < 3 ? soil() : roll(x, y, z) < 12 ? Blocks.AMETHYST_BLOCK : ModBlocks.GALESTONE.get();
        });
        for (int k = 0; k < 3; k++) { // clouds around it
            double a = i + k * 2.1;
            int cx = s.x() + (int) Math.round(Math.cos(a) * (s.r() + 3)), cz = s.z() + (int) Math.round(Math.sin(a) * (s.r() + 3)), cy = s.y() - 7 - k;
            round(cx, cz, cy, cy + 1, 3.4, (x, y, z) -> Math.hypot(x - cx, z - cz) < 3.4 - (y - cy) ? ModBlocks.CLOUD.get() : null);
        }
    }

    /** Its hat leans over as if the wind had never stopped. */
    private void crookedHut(int cx, int cz, int door) {
        round(cx, cz, 1, 5, 5.2, (x, y, z) -> {
            double d = Math.hypot(x - cx, z - cz);
            if (d <= 4) return Blocks.AIR;
            if ((z - cz) * door > 0 && Math.abs(x - cx) <= 1 && y <= 4) return Blocks.AIR;
            return y == 3 && (x == cx || z == cz) ? look().glass() : y == 1 ? look().trim() : masonry(x, y, z);
        });
        round(cx, cz, 6, 19, 9, (x, y, z) -> {
            double up = y - 6, lean = up < 4 ? 0 : (up - 4) * 0.45, wide = up < 1 ? 6.8 : 5.2 * (1 - up / 13.5);
            double d = Math.hypot(x - cx - lean, z - cz);
            return d >= wide + 0.3 || up > 0 && up < 9 && d < wide - 1.4 ? null : up == 1 ? Blocks.GOLD_BLOCK : look().roof();
        });
        set(cx, 6, cz, look().light());
    }

    private void cauldron(Spot s) {
        set(s.x(), s.y() + 1, s.z(), look().fire());
        for (int k = 0; k < 5; k++) {
            double a = k * 1.257 + 0.6;
            int x = s.x() + (int) Math.round(Math.cos(a) * 2.6), z = s.z() + (int) Math.round(Math.sin(a) * 2.6);
            if (k % 2 == 0) fill(x, s.y() + 1, z, x, s.y() + 1 + k, z, look().trim());
        }
        set(s.x() - 2, s.y() + 1, s.z() - 2, Blocks.CAULDRON);
    }

    private void gate() {
        for (int s : new int[] {-1, 1}) {
            beam(LONG - 2, 0, s * 4, LONG - 3, 9, s * 5, 0, look().pillar());
            beam(LONG - 3, 9, s * 5, LONG - 2, 12, s * 1, 0, look().pillar());
            set(LONG - 2, 8, s * 3, look().light());
        }
        fill(LONG - 2, 12, -1, LONG - 2, 12, 1, look().pillar());
    }
}
