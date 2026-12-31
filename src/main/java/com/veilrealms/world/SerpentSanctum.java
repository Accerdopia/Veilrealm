package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The home of the Hydra: a round floor with seven serpents on it, a moat that glows, and around both of them a stone
 * hydra as large as a hill. Its seven necks bend over the arena, venom falls out of three of its mouths, and its two
 * tails close the circle up to the way in, which lies towards local +x. The bowls of fire are there to be used.
 */
final class SerpentSanctum extends SunkenArena {
    static final int FLOOR = 34, MOAT = 42, RIM = 4;
    private static final int NECKS = 7;
    private static final int[] BRIDGES = {60, 120, 240, 300};
    private static final Block[] SERPENTS = {Blocks.LIME_CONCRETE, Blocks.ORANGE_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE};

    SerpentSanctum(FungalLairPiece piece) {
        super(piece);
    }

    /** Behind the moat the ground rises in four steps. */
    static int level(double r) {
        return r < MOAT + 1 ? 0 : Math.min(RIM, 1 + (int) ((r - MOAT - 1) / 3));
    }

    // ---------------------------------------------------------------- the ground
    void column(int x, int z, double r) {
        int top = level(r);
        for (int y = top + 1; y <= 62; y++) if (!b.get(x, y, z).isAir()) b.set(x, y, z, Blocks.AIR);
        boolean moat = r >= FLOOR && r < MOAT && !bridge(x, z);
        for (int y = -1; y < top; y++) b.set(x, y, z, stone(x, y, z));
        if (moat) b.set(x, -1, z, b.roll(x, -1, z) < 14 ? Blocks.VERDANT_FROGLIGHT : b.roll(x, -1, z) < 60 ? Blocks.DARK_PRISMARINE : Blocks.MOSSY_STONE_BRICKS);
        b.foundation(x, -2, z, FungalLairPiece.DEEP - 2, Blocks.STONE_BRICKS);
        b.set(x, top, z, moat ? Blocks.WATER : r < FLOOR ? mosaic(x, z, r) : pave(x, z, r));
    }

    private static boolean bridge(int x, int z) {
        if (x > 0 && Math.abs(z) <= 3) return true;
        for (int degrees : BRIDGES) {
            double c = Math.cos(Math.toRadians(degrees)), s = Math.sin(Math.toRadians(degrees));
            if (x * c + z * s > 0 && Math.abs(x * s - z * c) < 2.3) return true;
        }
        return false;
    }

    private Block stone(int x, int y, int z) {
        int n = b.roll(x, y, z);
        return n < 40 ? Blocks.MOSSY_STONE_BRICKS : n < 70 ? Blocks.STONE_BRICKS : n < 88 ? Blocks.PRISMARINE_BRICKS : Blocks.CRACKED_STONE_BRICKS;
    }

    private Block pave(int x, int z, double r) {
        if (x > 0 && Math.abs(z) <= 3) return Math.abs(z) == 3 ? Blocks.DARK_PRISMARINE : (x + z & 3) == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.PRISMARINE_BRICKS;
        if (r < MOAT) return Blocks.PRISMARINE_BRICKS;
        double step = r < MOAT + 1 ? 0 : Mth.frac((r - MOAT - 1) / 3) * 3;
        if (step < 1 && r < 53) return Blocks.DARK_PRISMARINE; // the edge of a step
        int n = b.roll(x, 0, z);
        return n < 35 ? Blocks.MOSS_BLOCK : n < 70 ? Blocks.MOSSY_STONE_BRICKS : n < 85 ? Blocks.PRISMARINE : Blocks.MOSSY_COBBLESTONE;
    }

    /** Seven serpents creep out of an eye in the middle over a ground of scales. */
    private Block mosaic(int x, int z, double r) {
        double a = Math.atan2(z, x);
        if (r >= FLOOR - 1.2) return Mth.frac(a / (2 * Math.PI) * 36) < 0.5 ? Blocks.DARK_PRISMARINE : Blocks.GOLD_BLOCK;
        if (r >= FLOOR - 2.4) return Blocks.POLISHED_BLACKSTONE;
        if (r < 5) { // the eye
            if (r >= 4) return Blocks.GOLD_BLOCK;
            return Math.abs(z) < 1.5 - Math.abs(x) * 0.36 ? Blocks.BLACK_CONCRETE : r < 2.8 ? Blocks.YELLOW_CONCRETE : Blocks.LIME_CONCRETE;
        }
        for (int k = 0; k < NECKS; k++) {
            double bend = 0.3 * Math.sin((r - 5) * 0.34 + k), side = Math.IEEEremainder(a - k * 2 * Math.PI / NECKS - bend, 2 * Math.PI) * r;
            double head = 1 - Math.pow((r - 26.5) / 3.8, 2), wide = head > 0 ? Math.max(1.5, 3.3 * Math.sqrt(head)) : r > 26 ? -1 : 1.5, in = wide - Math.abs(side);
            if (in <= -1) continue;
            if (in <= 0) return Blocks.BLACK_CONCRETE;
            if (head > 0.5 && Math.abs(Math.abs(side) - 1.5) < 0.6 && Math.abs(r - 27.2) < 0.8) return Blocks.GOLD_BLOCK; // its eyes
            return head <= 0 && Mth.positiveModulo(r, 4) < 1.1 ? Blocks.GOLD_BLOCK : head <= 0 && Math.abs(side) > 0.8 ? Blocks.GREEN_CONCRETE : SERPENTS[k % 3];
        }
        int row = (int) (r / 2.6);
        double across = Mth.frac(a / (2 * Math.PI) * Math.max(6, Math.round((row + 0.5) * 2.6 * 2 * Math.PI / 4.2)) + row * 0.5) - 0.5, down = Mth.frac(r / 2.6);
        return down > 0.95 - across * across * 3.2 ? Blocks.DARK_PRISMARINE : b.roll(x, 0, z) < 50 ? Blocks.PRISMARINE_BRICKS : Blocks.PRISMARINE;
    }

    // ---------------------------------------------------------------- everything on it
    void build(RandomSource random) {
        serpent();
        for (int i = 0; i < 6; i++) bowl(at(30 + i * 60, 25));
        for (int i = 0; i < 12; i++) if (i != 5 && i != 6 && (i * 30 + 15) % 360 != 0) column(at(15 + i * 30, 38), 9 + i * 5 % 9, i);
        for (int i = 0; i < 24; i++) lamp(at(7.5 + i * 15, 45));
        for (int degrees : new int[] {38, 80, -38, -80, 128, -128}) nest(at(degrees, 49));
        gate();
        int[] c = at(149, 46);
        b.chest(random, c[0], ground(c) + 1, c[1], BuiltPiece.LOOT_FUNGAL_HOARD);
        for (int side : new int[] {-1, 1}) {
            c = at(side * 100, 47);
            b.chest(random, c[0], ground(c) + 1, c[1], BuiltPiece.LOOT_FUNGAL);
            b.guard(ModEntities.SPORELING.get(), 46, RIM + 1, side * 6);
            c = at(side * 60, 45.5);
            b.guard(ModEntities.DUSK_BEETLE.get(), c[0], ground(c) + 3, c[1]); // wider than a step of the slope: it drops down
        }
        b.set(0, 1, 0, ModBlocks.SERPENT_IDOL.get());
    }

    private static int ground(int[] p) {
        return level(Math.hypot(p[0], p[1]));
    }

    /** Fire on the floor in a flat ring of stone, low enough to walk over. The hay lets the smoke rise high. */
    private void bowl(int[] p) {
        int x = p[0], z = p[1];
        b.round(x, z, 0, 0, 2.6, (px, y, pz) -> Blocks.POLISHED_BLACKSTONE_BRICKS);
        b.fill(x - 1, 1, z - 1, x + 1, 1, z + 1, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
        b.set(x, 0, z, Blocks.HAY_BLOCK);
        b.set(x, 1, z, Blocks.CAMPFIRE);
    }

    /** A broken column in the moat with a stone snake around it. */
    private void column(int[] p, int high, int n) {
        int x = p[0], z = p[1];
        b.round(x, z, -1, 1, 2.9, this::stone);
        b.round(x, z, 2, high, 1.9, (px, y, pz) -> y > high - 1 - b.roll(px, 3, pz) % 3 ? null : y % 5 == 0 ? Blocks.DARK_PRISMARINE : stone(px, y, pz));
        path(t -> new Vec3(x + Math.cos(t * 11 + n) * 2.5, 2 + t * (high - 1), z + Math.sin(t * 11 + n) * 2.5), high + 27, 1, 0.8, this::scales);
        Vec3 head = new Vec3(x + Math.cos(11 + n) * 2.5, high + 1.5, z + Math.sin(11 + n) * 2.5), way = new Vec3(-x, 0, -z).normalize();
        limb(head, head.add(way.scale(3.5)), 1.4, 0.9, this::scales);
        b.set(x, high - 3, z, Blocks.VERDANT_FROGLIGHT);
    }

    private void lamp(int[] p) {
        int x = p[0], z = p[1], y = ground(p);
        if (x > 0 && Math.abs(z) < 6) return;
        b.set(x, y + 1, z, Blocks.PRISMARINE_BRICKS);
        b.set(x, y + 2, z, Blocks.PRISMARINE_WALL);
        b.set(x, y + 3, z, Blocks.SEA_LANTERN);
    }

    private void nest(int[] p) {
        int x = p[0], z = p[1], y = ground(p);
        b.round(x, z, y, y + 1, 3.6, (px, py, pz) -> py == y ? Blocks.PACKED_MUD : Math.hypot(px - x, pz - z) > 2.5 ? b.roll(px, py, pz) < 60 ? Blocks.MANGROVE_ROOTS : Blocks.HAY_BLOCK : null);
        for (int i = 0; i < 3; i++) {
            int[] e = at(i * 120 + x * 7, 1.4);
            egg(x + e[0], y + 2, z + e[1], 1.3, 1.9 + i * 0.3, 1.3, (px, py, pz) -> b.roll(px, py, pz) < 25 ? Blocks.VERDANT_FROGLIGHT : b.roll(px, py, pz) < 60 ? Blocks.LIME_TERRACOTTA : Blocks.GREEN_GLAZED_TERRACOTTA);
        }
    }

    /** Two fangs as tall as trees. */
    private void gate() {
        for (int side : new int[] {-1, 1}) {
            tube(new Vec3(54, 3, side * 7), new Vec3(60, 25, side * 12), new Vec3(49, 31, side * 3.5), 2.6, 0.5, (x, y, z, up, out) -> b.roll(x, y, z) < 60 ? Blocks.SMOOTH_QUARTZ : b.roll(x, y, z) < 85 ? Blocks.CALCITE : Blocks.BONE_BLOCK);
            b.round(54, side * 7, RIM + 1, RIM + 3, 3.4, this::stone);
        }
    }

    // ---------------------------------------------------------------- the stone hydra
    /** Dark scales on the back, pale plates below. */
    private Block scales(int x, int y, int z, double up, double out) {
        int n = b.roll(x, y, z);
        if (up < -0.45) return Math.floorMod(x + y + z, 3) == 0 ? Blocks.SANDSTONE : n < 70 ? Blocks.LIME_TERRACOTTA : Blocks.MOSS_BLOCK;
        if (Math.floorMod(x * 2 + y * 3 + z * 2, 7) < 2) return n < 70 ? Blocks.DARK_PRISMARINE : Blocks.PRISMARINE_BRICKS;
        return n < 45 ? Blocks.GREEN_TERRACOTTA : n < 70 ? Blocks.GREEN_CONCRETE : n < 88 ? Blocks.MOSSY_COBBLESTONE : Blocks.DARK_PRISMARINE;
    }

    private Block hide(int x, int y, int z) {
        return scales(x, y, z, y < 6 ? -1 : 1, 0);
    }

    private void serpent() {
        egg(-56, 7, 0, 15, 13, 21, this::hide);
        egg(-58, 15, 0, 9, 7, 14, this::hide);
        for (int i = -6; i <= 6; i++) limb(new Vec3(-60, 18 - Math.abs(i), i * 2.4), new Vec3(-66, 27 - Math.abs(i) * 1.4, i * 2.8), 1.7, 0.4, (x, y, z, up, out) -> Blocks.DARK_PRISMARINE); // the crest
        for (int side : new int[] {-1, 1}) {
            // the tail: around the whole arena, up and down a little, and its tip rises beside the way in
            path(t -> {
                double a = Math.toRadians(Mth.lerp(t, 158, 15)) * side, lift = Math.max(0, t - 0.84) * 85;
                return new Vec3(Math.cos(a) * 56, 6.5 + 2.2 * Math.sin(t * 13) * (1 - t) - 2 * t + lift, Math.sin(a) * 56);
            }, 142, 5, 0.8, this::scales);
            for (int i = 0; i < 17; i++) { // spines along it
                double t = i / 20.0, a = Math.toRadians(Mth.lerp(t, 158, 15)) * side, y = 6.5 + 2.2 * Math.sin(t * 13) * (1 - t) - 2 * t, thick = Mth.lerp(t, 5, 0.8);
                Vec3 p = new Vec3(Math.cos(a) * 56, y + thick - 0.6, Math.sin(a) * 56);
                limb(p, p.add(Math.cos(a) * 1.5, 3.4 - t * 2, Math.sin(a) * 1.5), 1.3, 0.3, (x, yy, z, up, out) -> Blocks.DARK_PRISMARINE);
            }
            limb(new Vec3(-48, 8, side * 15), new Vec3(-38, 5, side * 17), 4, 2.6, this::scales); // paws
            for (int claw = -1; claw <= 1; claw++) limb(new Vec3(-37, 5, side * 17 + claw * 2), new Vec3(-34, 3, side * 17 + claw * 2.6), 1, 0.5, (x, y, z, up, out) -> Blocks.SMOOTH_QUARTZ);
        }
        double[][] ends = {{-44, 33, 0}, {-42, 26, 11}, {-37, 34, 22}, {-29, 23, 33}};
        for (int k = -3; k <= 3; k++) {
            int n = Math.abs(k), side = Integer.signum(k);
            Vec3 end = new Vec3(ends[n][0], ends[n][1], ends[n][2] * side);
            tube(new Vec3(-55, 13, k * 4.4), new Vec3(-66 + n * 5, 51 - n * 3 - (n % 2) * 9, end.z * 1.25), end, 4.4, 2.7, this::scales);
            head(end, k);
        }
    }

    /** One of the seven heads, with an open mouth. Venom falls out of every second one of the inner five. */
    private void head(Vec3 e, int k) {
        Vec3 way = new Vec3(-e.x, 0, -e.z * 0.55).normalize(), across = new Vec3(-way.z, 0, way.x);
        egg(e.x, e.y, e.z, 4.6, 3.8, 4.6, this::hide);
        limb(e.add(way.scale(2)).add(0, 0.6, 0), e.add(way.scale(10)).add(0, -1.4, 0), 3.4, 2, (x, y, z, up, out) -> scales(x, y, z, Math.max(up, 0), out));
        limb(e.add(way.scale(1)).add(0, -2.8, 0), e.add(way.scale(8.5)).add(0, -7, 0), 2.4, 1.4, this::scales);
        for (int side : new int[] {-1, 1}) {
            Vec3 eye = e.add(way.scale(3)).add(across.scale(side * 3.1)).add(0, 1.9, 0);
            egg(eye.x, eye.y, eye.z, 1.5, 1.4, 1.5, (x, y, z) -> k % 3 == 0 ? Blocks.VERDANT_FROGLIGHT : k % 3 == 1 || k % 3 == -2 ? Blocks.SHROOMLIGHT : Blocks.SEA_LANTERN);
            limb(e.add(way.scale(-1)).add(across.scale(side * 2.6)).add(0, 2.4, 0), e.add(way.scale(-9)).add(across.scale(side * 5.5)).add(0, 8, 0), 1.5, 0.4, (x, y, z, up, out) -> Blocks.DARK_PRISMARINE);
            Vec3 fang = e.add(way.scale(8.6)).add(across.scale(side * 1.4)).add(0, -2, 0);
            limb(fang, fang.add(0, -3.6, 0), 0.9, 0.4, (x, y, z, up, out) -> Blocks.SMOOTH_QUARTZ);
        }
        if (Math.abs(k) % 2 != 0) return;
        Vec3 fall = e.add(way.scale(6));
        int x = Mth.floor(fall.x), z = Mth.floor(fall.z), top = Mth.floor(e.y) - 4;
        b.round(x, z, 0, top, 1.9, (px, y, pz) -> px == x && pz == z ? Blocks.VERDANT_FROGLIGHT : b.roll(px, 0, pz) % 7 == y % 7 ? Blocks.GREEN_STAINED_GLASS : Blocks.LIME_STAINED_GLASS);
        b.round(x, z, 1, 1, 3.4, (px, y, pz) -> Math.hypot(px - x, pz - z) < 1.9 ? null : b.roll(px, y, pz) < 45 ? Blocks.LIME_STAINED_GLASS : null);
    }
}
