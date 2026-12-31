package com.veilrealms.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.BiPredicate;

/**
 * Cells joined by passages, the same for the same seed. Every cell can be reached, and a few extra passages make loops,
 * so that nobody has to walk back all the way. With wrap the last column lies next to the first: a round maze.
 */
final class Maze {
    final int width, height;
    /** Open towards the next column / the next row. */
    final boolean[][] east, south;
    private final boolean wrap;
    private final int[][] far;

    Maze(int width, int height, boolean wrap, long seed, int startX, int startY, double loops) {
        this.width = width;
        this.height = height;
        this.wrap = wrap;
        east = new boolean[width][height];
        south = new boolean[width][height];
        Random random = new Random(seed);
        boolean[][] seen = new boolean[width][height];
        ArrayDeque<int[]> trail = new ArrayDeque<>();
        trail.push(new int[] {startX, startY});
        seen[startX][startY] = true;
        while (!trail.isEmpty()) {
            int[] c = trail.peek();
            List<int[]> next = around(c[0], c[1]);
            next.removeIf(n -> seen[n[0]][n[1]]);
            if (next.isEmpty()) {
                trail.pop();
                continue;
            }
            int[] n = next.get(random.nextInt(next.size()));
            open(c, n[2]);
            seen[n[0]][n[1]] = true;
            trail.push(n);
        }
        for (int x = 0; x < width; x++) for (int y = 0; y < height; y++) for (int[] n : around(x, y)) if (n[2] < 2 && random.nextDouble() < loops) open(new int[] {x, y}, n[2]);

        far = new int[width][height];
        for (int[] column : far) Arrays.fill(column, -1);
        far[startX][startY] = 0;
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] {startX, startY});
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            for (int[] n : around(c[0], c[1])) if (isOpen(c[0], c[1], n[2]) && far[n[0]][n[1]] < 0) {
                far[n[0]][n[1]] = far[c[0]][c[1]] + 1;
                queue.add(n);
            }
        }
    }

    /** Neighbours as x, y, direction: 0 east, 1 south, 2 west, 3 north. */
    private List<int[]> around(int x, int y) {
        List<int[]> list = new ArrayList<>();
        if (wrap || x < width - 1) list.add(new int[] {(x + 1) % width, y, 0});
        if (y < height - 1) list.add(new int[] {x, y + 1, 1});
        if (wrap || x > 0) list.add(new int[] {(x + width - 1) % width, y, 2});
        if (y > 0) list.add(new int[] {x, y - 1, 3});
        return list;
    }

    private void open(int[] c, int direction) {
        switch (direction) {
            case 0 -> east[c[0]][c[1]] = true;
            case 1 -> south[c[0]][c[1]] = true;
            case 2 -> east[(c[0] + width - 1) % width][c[1]] = true;
            default -> south[c[0]][c[1] - 1] = true;
        }
    }

    boolean isOpen(int x, int y, int direction) {
        return switch (direction) {
            case 0 -> east[x][y];
            case 1 -> south[x][y];
            case 2 -> east[(x + width - 1) % width][y];
            default -> south[x][y - 1];
        };
    }

    private int doors(int x, int y) {
        return (int) around(x, y).stream().filter(n -> isOpen(x, y, n[2])).count();
    }

    /** The best places to hide something: dead ends first, those far from the start before the others. */
    List<int[]> hidden(int count, BiPredicate<Integer, Integer> allowed) {
        List<int[]> cells = new ArrayList<>();
        for (int x = 0; x < width; x++) for (int y = 0; y < height; y++) if (far[x][y] > 1 && allowed.test(x, y)) cells.add(new int[] {x, y});
        cells.sort(Comparator.<int[]>comparingInt(c -> doors(c[0], c[1]) == 1 ? 0 : 1).thenComparingInt(c -> -far[c[0]][c[1]]).thenComparingInt(c -> c[0] * 100 + c[1]));
        return cells.subList(0, Math.min(count, cells.size()));
    }
}