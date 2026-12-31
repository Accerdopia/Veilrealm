package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The Icy Monkey's: a village in the tops of giant trees that grow out of a gorge, joined by hanging bridges. */
final class TreetopPlan extends FortPlan {
    TreetopPlan(FortPiece b) {
        super(b);
    }
    private final Spot start = new Spot(54, 0, 0, 5), end = new Spot(3, 0, 0, 5);
    /** The trees one climbs along, from the gate to the arena. */
    private final Spot[] trees = {new Spot(42, 3, -15 * side, 7), new Spot(39, 6, 12 * side, 6), new Spot(27, 9, 21 * side, 6), new Spot(24, 12, 0, 8), new Spot(22, 8, -20 * side, 6), new Spot(10, 4, -12 * side, 7.5)};
    private static final int BOTTOM = -12;
    /** Who waits at the bottom of the gorge. */
    private static final int[][] BELOW = {{36, 2}, {30, 12}, {18, -9}, {30, -14}, {16, 4}, {44, 6}};

    @Override
    boolean wild() {
        return true;
    }

    @Override
    double edge(int x, int z) {
        double wave = 1.5 * Math.sin(Math.atan2(z, x - 28) * 7);
        return Math.min(Math.min(disc(x, z, 21, 0, 27 + wave), disc(x, z, 35, 0, 26 + wave)), box(x, z, 0, LONG - 1, 8));
    }

    @Override
    int[][] wards() {
        return new int[][] {{42, 3, -19 * side, 46, -15 * side}, {28, 12, 0, 20, 0}, {7, 4, -16 * side, 13, -13 * side}};
    }

    @Override
    void build(RandomSource random) {
        columns(0, -HALF, LONG - 1, HALF, this::gorge);
        for (int i = 0; i < trees.length; i++) platform(trees[i], i);
        // others nobody lives in
        int[][] more = {{49, 20}, {33, -5}, {14, 10}, {31, -23}, {47, -24}, {13, 21}};
        for (int[] m : more) tree(m[0], m[1] * side, 8 + (m[0] + 40 + m[1]) % 9);
        BuiltPiece.Paint deck = (x, y, z) -> roll(x, y, z) < 25 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_PLANKS;
        for (int i = 0; i <= trees.length; i++) {
            Spot from = i == 0 ? start : trees[i - 1], to = i == trees.length ? end : trees[i];
            bridge(from, to, 1.5, Math.hypot(from.x() - to.x(), from.z() - to.z()) > 18 ? 1 : 0, deck, Blocks.SPRUCE_FENCE);
        }
        gate();
        chest(random, 25, 10, 24 * side, loot(false));
        chest(random, 24, 9, -23 * side, loot(false));
        chest(random, 37, 7, 15 * side, loot(false));
        chest(random, 21, 13, -5 * side, loot(true));
        chest(random, 33, BOTTOM + 1, 10 * side, loot(false));
        // archers in the trees, the others wait for whoever falls
        for (int i = 1; i < trees.length; i++) {
            shooter(trees[i].x() + 1, trees[i].y() + 1, trees[i].z() + 4 * side);
            grunt(trees[i].x() - 3, trees[i].y() + 1, trees[i].z() + 2 * side);
        }
        for (int[] p : BELOW) grunt(p[0], BOTTOM + 1, p[1] * side);
        spawner(look().grunt(), 27, BOTTOM + 1, 8 * side);
        spawner(look().shooter(), 19, 9, -22 * side);
        spawner(look().grunt(), 18, BOTTOM + 1, -4 * side);
    }

    /** Steep on all sides, but in the middle one can climb out at both ends. */
    private void gorge(int x, int z) {
        double in = -edge(x, z) - 4;
        if (in <= 0 || x > 50 || x < 6) return;
        int deep = (int) Math.max(BOTTOM, -in * 3);
        if (Math.abs(z) <= 2) deep = Math.max(deep, Math.max(x - 50, 6 - x));
        if (deep >= 0) return;
        fill(x, deep + 1, z, x, 0, z, Blocks.AIR);
        set(x, deep, z, roll(x >> 2, 1, z >> 2) < 35 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK);
        if (deep == BOTTOM && Math.abs(z) > 3 && roll(x, 2, z) < 3 && java.util.Arrays.stream(BELOW).noneMatch(p -> Math.abs(p[0] - x) < 2 && Math.abs(p[1] * side - z) < 2)) fill(x, deep + 1, z, x, deep + 1 + roll(x, 3, z) % 4, z, Blocks.PACKED_ICE);
    }

    private void tree(int cx, int cz, int crown) {
        Block log = look().pillar();
        round(cx, cz, BOTTOM, crown + 17, 3.2, (x, y, z) -> Math.hypot(x - cx, z - cz) < (y < BOTTOM + 4 ? 3.2 : y > crown + 8 ? 0.8 : 1.8) ? log : null);
        for (int i = 0; i < 16; i++) { // skirts of needles, one above the other
            int y = crown + 5 + i;
            double wide = (7.5 - i * 0.42) * (1 - (i % 4) * 0.17);
            round(cx, cz, y, y, wide, (x, yy, z) -> Math.hypot(x - cx, z - cz) < 1.9 && yy < crown + 17 ? null : snowy(x, yy, z, crown) ? Blocks.SNOW_BLOCK : ModBlocks.FROSTPINE_LEAVES.get());
        }
    }

    private boolean snowy(int x, int y, int z, int crown) {
        return (y - crown - 5) % 4 == 3 && roll(x, y, z) < 40;
    }

    private void platform(Spot s, int i) {
        tree(s.x(), s.z(), s.y() + 4);
        round(s.x(), s.z(), s.y() - 2, s.y() + 7, s.r(), (x, y, z) -> {
            double d = Math.hypot(x - s.x(), z - s.z());
            if (d < 1.8) return null;
            boolean post = Math.abs(Math.abs(x - s.x()) - Math.abs(z - s.z())) == 0 && d > s.r() - 1.6;
            return switch (y - s.y()) {
                case -2 -> d < 3.4 ? look().trim() : null;
                case -1 -> d < 4.6 || post ? look().trim() : null;
                case 0 -> d > s.r() - 1 ? look().worn() : look().trim();
                case 1 -> post ? look().pillar() : d > s.r() - 1 ? Blocks.SPRUCE_FENCE : Blocks.AIR;
                case 7 -> d < s.r() - 0.8 ? look().roof() : null; // giants stand below it
                default -> post ? y - s.y() == 6 ? look().light() : look().pillar() : Blocks.AIR;
            };
        });
        // nests hang below the higher ones
        if (i > 1) round(s.x() + 3, s.z() - 3, s.y() - 7, s.y() - 4, 2.2, (x, y, z) -> y == s.y() - 7 ? look().light() : look().worn());
    }

    /** Two leaning trunks with a face of ice between them. */
    private void gate() {
        for (int s : new int[] {-1, 1}) {
            beam(LONG - 2, 0, s * 7, LONG - 2, 14, s * 2, 1, look().pillar());
            beam(LONG - 2, 9, s * 4, LONG - 2, 17, s * 9, 0.5, look().worn());
            set(LONG - 1, 5, s * 7, look().light());
        }
        paint(LONG - 3, 9, -3, LONG - 1, 14, 3, (x, y, z) -> y == 12 && Math.abs(z) == 2 ? look().light() : Math.hypot(z, (y - 11.5) * 1.2) < 3.4 ? look().glass() : null);
    }
}
