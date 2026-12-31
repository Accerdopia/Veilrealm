package com.veilrealms.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Vech's: a graveyard above, and below it a crypt of five times five rooms that is different at every place. */
final class CryptPlan extends FortPlan {
    private static final int CELLS = 5, CELL = 11, DEEP = 12;
    private Rooms rooms;

    CryptPlan(FortPiece b) {
        super(b);
    }

    @Override
    boolean wild() {
        return true;
    }

    @Override
    int[][] wards() {
        return rooms().wards.stream().map(c -> new int[] {middleX(c), -DEEP, middleZ(c), middleX(c) - 3, middleZ(c)}).toArray(int[][]::new);
    }

    @Override
    void build(RandomSource random) {
        lift = -DEEP;
        paint(0, 0, -HALF, LONG - 1, 0, HALF, this::paving);
        maze(random);
        lift = 0;
        // down behind the gate, and up again in front of the arena
        for (int i = 0; i <= 11; i++) {
            stairs(LONG - 1 - i, -i);
            stairs(i, -i);
        }
        tomb(46, LONG - 1, true);
        tomb(1, 12, false);
        graveyard(random);
    }

    private void stairs(int x, int y) {
        paint(x, 1 - DEEP, -5, x, -1, 5, (a, h, z) -> Math.abs(z) > 2 ? masonry(a, h, z) : h < y ? masonry(a, h, z) : h == y ? look().tile() : Blocks.AIR);
        paint(x, 0, -2, x, 0, 2, (a, h, z) -> y == 0 ? look().tile() : Blocks.AIR);
    }

    /** The house over the stairs. One of its ends is open. */
    private void tomb(int x0, int x1, boolean gate) {
        paint(x0, 1, -5, x1, 13, 5, (x, y, z) -> {
            int off = Math.abs(z);
            boolean back = gate ? x == x0 : x == x1;
            if (y > 6) return y - 7 <= 6 - off ? off == 0 && y == 13 ? look().fence() : look().roof() : null;
            if (off <= 2 && !back) return Blocks.AIR;
            if (off == 5) return Math.floorMod(x - x0, 3) == 0 ? look().pillar() : null;
            return y == 6 ? look().trim() : y == 3 && Math.floorMod(x, 4) == 0 && !back ? look().light() : masonry(x, y, z);
        });
    }

    private void graveyard(RandomSource random) {
        // a fence of iron with posts
        paint(0, 1, -HALF, LONG - 1, 4, HALF, (x, y, z) -> {
            boolean rim = Math.abs(z) == HALF || (x == 0 || x == LONG - 1) && Math.abs(z) > 5;
            if (!rim) return null;
            boolean post = Math.floorMod(Math.abs(z) == HALF ? x : z, 6) == 0;
            return post ? y == 4 ? look().light() : look().fence() : y == 1 ? masonry(x, y, z) : y < 4 ? Blocks.IRON_BARS : null;
        });
        for (int x = 4; x < LONG - 3; x += 5) for (int z = -25; z <= 25; z += 5) {
            if (Math.abs(z) < 8 && (x < 15 || x > 43) || Math.hypot(x - 29, z) < 11 || roll(x, 9, z) < 22) continue;
            grave(x, z, roll(x, 8, z));
        }
        mausoleum(random);
        for (int s : new int[] {-1, 1}) {
            deadTree(41, s * 17);
            deadTree(15, s * 14);
            deadTree(29, s * 24);
            grunt(40, s * 12);
            grunt(18, s * 20);
            shooter(24, 1, s * 14);
        }
        chest(random, 50, 1, side * 23, loot(false));
    }

    private void grave(int x, int z, int kind) {
        fill(x, 0, z, x + 2, 0, z, soil());
        if (kind < 40) {
            fill(x, 1, z, x, 2, z, look().pillar());
            set(x, 3, z, Blocks.DEEPSLATE_TILE_SLAB);
        } else if (kind < 70) { // a cross
            fill(x, 1, z, x, 4, z, look().fence());
            fill(x, 3, z - 1, x, 3, z + 1, look().fence());
        } else if (kind < 88) { // a stone coffin
            fill(x, 1, z, x + 2, 1, z, look().trim());
            fill(x, 2, z, x + 2, 2, z, Blocks.DEEPSLATE_TILE_SLAB);
        } else fill(x, 0, z, x + 2, 0, z, Blocks.SOUL_SAND);
    }

    private void deadTree(int x, int z) {
        beam(x, 0, z, x + 1, 9, z, 0.5, Blocks.DARK_OAK_WOOD);
        beam(x + 1, 6, z, x + 5, 11, z + 3, 0, Blocks.DARK_OAK_WOOD);
        beam(x, 7, z, x - 4, 12, z - 2, 0, Blocks.DARK_OAK_WOOD);
        beam(x + 1, 9, z, x + 2, 14, z - 3, 0, Blocks.DARK_OAK_WOOD);
        set(x + 5, 10, z + 3, look().light());
    }

    /** In the middle: closed on all sides but one, with a spire that shows the way from afar. */
    private void mausoleum(RandomSource random) {
        paint(22, 1, -7, 36, 34, 7, (x, y, z) -> {
            int d = Math.max(Math.abs(x - 29), Math.abs(z)), e = Math.min(Math.abs(x - 29), Math.abs(z));
            if (y == 1) return look().trim();
            if (y <= 10) {
                if (d < 5) return Blocks.AIR;
                if (d == 5) return z == side * 5 && e < 2 && y < 6 ? Blocks.AIR : e < 2 && y > 3 && y < 9 ? look().glass() : masonry(x, y, z);
                return d == 7 && e == 7 || d == 7 && e == 2 ? look().pillar() : null;
            }
            if (y <= 12) return d <= 7 ? y == 11 ? look().trim() : look().roof() : null;
            double wide = 6 * Math.pow(1 - (y - 13) / 21.0, 1.3);
            return d <= wide ? look().roof() : e >= 6 && d == 6 && y < 17 ? look().fence() : null;
        });
        spawner(look().grunt(), 29, 2, 0);
        chest(random, 29, 2, -side * 4, loot(false));
        for (int s : new int[] {-1, 1}) set(29 + s * 4, 2, -side * 4, look().light());
    }

    // ---------------------------------------------------------------- the crypt    /** Which cells are joined. Always the same for one place, however often its chunks ask. */
    private final class Rooms {
        /** Doors towards +x and towards +z. */
        final boolean[] east = new boolean[CELLS * CELLS], south = new boolean[CELLS * CELLS];
        final int[] far = new int[CELLS * CELLS];
        final List<Integer> wards = new ArrayList<>(), others = new ArrayList<>();

        Rooms() {
            RandomSource random = RandomSource.create(Mth.getSeed(b.origin.getX(), 77, b.origin.getZ()));
            boolean[] seen = new boolean[CELLS * CELLS];
            ArrayDeque<Integer> path = new ArrayDeque<>(List.of(ENTRY - CELLS)); // the stairs lead straight on, and so do the ones that go up again
            seen[ENTRY] = seen[EXIT] = seen[ENTRY - CELLS] = true;
            join(ENTRY, ENTRY - CELLS);
            join(EXIT, EXIT + CELLS);
            while (!path.isEmpty()) {
                int c = path.peek();
                List<Integer> next = beside(c).stream().filter(n -> !seen[n]).toList();
                if (next.isEmpty()) {
                    path.pop();
                    continue;
                }
                int n = next.get(random.nextInt(next.size()));
                join(c, n);
                seen[n] = true;
                path.push(n);
            }
            for (int i = 0; i < 2; i++) { // two ways around
                int c = random.nextInt(CELLS * CELLS);
                List<Integer> next = beside(c).stream().filter(n -> n != EXIT && n != ENTRY).toList();
                if (c != EXIT && c != ENTRY) join(c, next.get(random.nextInt(next.size())));
            }
            Arrays.fill(far, -1);
            far[ENTRY] = 0;
            ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(ENTRY));
            while (!queue.isEmpty()) {
                int c = queue.poll();
                for (int n : beside(c)) if (far[n] < 0 && joined(c, n)) {
                    far[n] = far[c] + 1;
                    queue.add(n);
                }
            }
            for (int c = 0; c < CELLS * CELLS; c++) if (c != ENTRY && c != EXIT) others.add(c);
            others.sort(Comparator.comparingInt((Integer c) -> -far[c]).thenComparingInt(c -> c));
            wards.add(others.remove(0));
            while (wards.size() < 3) { // the others as far as possible from the first ones as well
                int best = others.stream().max(Comparator.comparingInt((Integer c) -> Math.min(far[c], 3 * wards.stream().mapToInt(w -> Math.abs(w / CELLS - c / CELLS) + Math.abs(w % CELLS - c % CELLS)).min().orElse(0))).thenComparingInt(c -> c)).orElseThrow();
                wards.add(best);
                others.remove((Integer) best);
            }
        }

        private List<Integer> beside(int c) {
            List<Integer> next = new ArrayList<>();
            if (c / CELLS > 0) next.add(c - CELLS);
            if (c / CELLS < CELLS - 1) next.add(c + CELLS);
            if (c % CELLS > 0) next.add(c - 1);
            if (c % CELLS < CELLS - 1) next.add(c + 1);
            return next;
        }

        private void join(int a, int b) {
            if (Math.abs(a - b) == CELLS) east[Math.min(a, b)] = true;
            else south[Math.min(a, b)] = true;
        }

        private boolean joined(int a, int b) {
            return Math.abs(a - b) == CELLS ? east[Math.min(a, b)] : south[Math.min(a, b)];
        }
    }

    /** A cell's number is its place along x times five plus its place along z. */
    private static final int ENTRY = (CELLS - 1) * CELLS + CELLS / 2, EXIT = CELLS / 2, ROOF = 9;

    private Rooms rooms() {
        if (rooms == null) rooms = new Rooms();
        return rooms;
    }

    private static int middleX(int cell) {
        return 7 + cell / CELLS * CELL;
    }

    private static int middleZ(int cell) {
        return (cell % CELLS - CELLS / 2) * CELL;
    }

    private void maze(RandomSource random) {
        Rooms r = rooms();
        paint(0, 1, -HALF, LONG - 1, ROOF + 2, HALF, (x, y, z) -> { // walls lie at x = 1, 12, 23 ... and z = -27, -16, -5 ...
            boolean edge = x < 2 || x > LONG - 3 || Math.abs(z) >= HALF - 1;
            int gx = Math.floorMod(x - 1, CELL), gz = Math.floorMod(z + HALF - 1, CELL);
            if (y > ROOF) return y == ROOF + 1 ? (x + z & 7) == 0 ? look().trim() : look().roof() : edge && Math.floorMod(x + z, 3) != 0 ? look().wall() : null;
            if (y == ROOF) return Math.max(Math.abs(gx - 6), Math.abs(gz - 6)) < 2 ? look().light() : look().trim();
            if (edge) return y == 5 && Math.floorMod(x + z, 6) == 0 ? look().glass() : masonry(x, y, z);
            boolean post = (gx <= 1 || gx >= CELL - 1) && (gz <= 1 || gz >= CELL - 1);
            return post ? look().pillar() : gx == 0 || gz == 0 ? y == 1 ? look().trim() : masonry(x, y, z) : Blocks.AIR;
        });
        for (int c = 0; c < CELLS * CELLS; c++) {
            int x = middleX(c), z = middleZ(c);
            if (r.east[c]) doorway(x + 5, z - 2, x + 5, z + 2, true);
            if (r.south[c]) doorway(x - 2, z + 6, x + 2, z + 6, false);
        }
        for (int i = 0; i < r.others.size(); i++) room(random, r.others.get(i), i);
        for (int c : r.wards) {
            int x = middleX(c), z = middleZ(c);
            grunt(x + 3, z + 3);
            grunt(x + 3, z - 3);
        }
        chest(random, middleX(r.wards.get(0)) - 4, 1, middleZ(r.wards.get(0)) + 3, loot(true));
    }

    private void room(RandomSource random, int c, int i) {
        int x = middleX(c), z = middleZ(c);
        switch (i % 5) {
            case 0 -> {
                spawner(look().grunt(), x, 1, z);
                chest(random, x + 4, 1, z + 4 - 1, loot(false));
            }
            case 1 -> {
                fill(x, 1, z, x, ROOF - 1, z, look().pillar());
                fill(x - 1, 1, z - 1, x + 1, 1, z + 1, look().trim());
                fill(x, 1, z, x, 2, z, look().pillar());
                grunt(x + 3, z);
                grunt(x - 3, z);
            }
            case 2 -> { // graves, chests or cages: low walls to hide behind
                for (int s : new int[] {-1, 1}) for (int k = -3; k <= 3; k += 3) fill(x + k, 1, z + s * 3, x + k, 2, z + s * 3, look().fence());
                shooter(x, 1, z);
                grunt(x + 2, z);
            }
            case 3 -> {
                brazier(x, z);
                shooter(x + 3, 1, z + 2);
                shooter(x - 3, 1, z - 2);
            }
            default -> {
                for (int s : new int[] {-1, 1}) lamp(x + s * 3, z + s * 3);
                grunt(x, z);
                grunt(x + 2, z - 2);
            }
        }
    }
}
