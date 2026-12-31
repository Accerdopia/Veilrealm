package com.veilrealms.world;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;

/** The Forsaken Knight's: three yards one behind the other, each with its door at the other end, and a keep across the way. */
final class CastlePlan extends FortPlan {
    CastlePlan(FortPiece b) {
        super(b);
    }

    @Override
    int[][] wards() {
        return new int[][] {{47, 0, -side * 19, 44, -side * 19}, {30, 0, 0, 27, 0}, {10, 0, side * 13, 7, side * 13}};
    }
    @Override
    void build(RandomSource random) {
        for (int s : new int[] {-1, 1}) rampart(0, s < 0 ? -HALF : HALF - 2, LONG - 1, s < 0 ? -HALF + 2 : HALF, 11);
        rampart(LONG - 4, -HALF, LONG - 2, HALF, 11);
        rampart(0, -HALF, 2, HALF, 11);
        for (int s : new int[] {-1, 1}) {
            tower(LONG - 1, s * 26, 5.4, 19);
            tower(3, s * 27, 5.4, 22);
            tower(29, s * 26, 3.4, 15);
        }
        gatehouse(14, 5);

        // the first yard: the way on is at one end, a guardhouse with the first ward at the other
        rampart(39, -HALF + 3, 41, HALF - 3, 8);
        doorway(39, side * 16 - 2, 41, side * 16 + 2, true);
        int g = -side * 19;
        paint(42, 1, g - 6, 52, 9, g + 6, (x, y, z) -> {
            boolean edge = x == 42 || x == 52 || Math.abs(z - g) == 6;
            return y > 7 ? y == 8 ? look().roof() : edge && Math.floorMod(x + z, 2) == 0 ? look().trim() : null : edge ? y == 4 && Math.floorMod(x + z, 4) == 0 ? look().glass() : masonry(x, y, z) : Blocks.AIR;
        });
        doorway(46, g + side * 6, 49, g + side * 6, false);
        for (int s : new int[] {-1, 1}) {
            brazier(47, s * 4);
            grunt(49, s * 4);
            shooter(40, 9, s * 6);
        }
        grunt(46, side * 14);
        grunt(50, g + side * 3);
        spawner(look().grunt(), 51, 1, side * 15);
        chest(random, 43, 1, g - 4, loot(false));

        // the second yard: a ring of pillars around the second ward
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(22.5 + i * 45);
            int x = 30 + (int) Math.round(Math.cos(a) * 7), z = (int) Math.round(Math.sin(a) * 7), high = 5 + i * 3 % 5;
            fill(x, 1, z, x, high, z, look().pillar());
            set(x, high + 1, z, i % 2 == 0 ? look().light() : look().trim());
        }
        rampart(19, -HALF + 3, 21, HALF - 3, 8);
        doorway(19, -side * 21 - 2, 21, -side * 21 + 2, true);
        for (int s : new int[] {-1, 1}) {
            grunt(35, s * 12);
            grunt(25, s * 11);
            shooter(20, 9, s * 8);
            brazier(30, s * 16);
        }
        spawner(look().grunt(), 24, 1, side * 20);
        chest(random, 23, 1, side * 23, loot(false));

        // the keep: from the side into the hall, past the last ward, out to the arena
        int kz = 18;
        paint(3, 1, -kz, 18, 14, kz, (x, y, z) -> {
            boolean end = Math.abs(z) == kz, edge = end || x == 3 || x == 18;
            if (y > 12) return y == 13 || edge && Math.floorMod(x + z, 2) == 0 ? y == 13 ? look().roof() : look().trim() : null;
            if (!edge) return Blocks.AIR;
            return !end && y > 5 && y < 11 && Math.floorMod(z, 6) < 2 ? look().glass() : y % 6 == 0 ? look().trim() : masonry(x, y, z);
        });
        for (int k = 0; k < 5; k++) paint(3 + k, 14 + k, -kz + 2 + k, 18 - k, 14 + k, kz - 2 - k, (x, y, z) -> look().roof()); // a steep roof
        doorway(8, -side * kz, 12, -side * kz, false);
        doorway(0, -2, 3, 2, true);
        for (int z = -12; z <= 12; z += 8) for (int x : new int[] {6, 15}) {
            fill(x, 1, z, x, 12, z, look().pillar());
            set(x, 4, z, look().light());
        }
        for (int z = -14; z <= 14; z++) if (Math.abs(z - side * 13) > 2) set(10, 0, z, look().trim());
        for (int x = 3; x <= 5; x++) for (int z = -1; z <= 1; z++) set(x, 0, z, look().trim());
        grunt(8, -side * 8);
        grunt(12, -side * 4);
        grunt(8, side * 6);
        shooter(16, 1, side * 8);
        shooter(16, 1, -side * 14);
        spawner(look().shooter(), 16, 1, side * 16);
        // the treasure behind the last ward
        doorway(9, side * kz, 11, side * kz, false);
        chest(random, 13, 1, side * 22, loot(true));
        chest(random, 15, 1, side * 22, loot(false));
        lamp(17, side * 21);
    }
}
