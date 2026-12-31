package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The home of the Forsaken Knight: an arena sunk into terraces of dark stone, black towers with red windows around it,
 * red arches that curl through everything, and behind it all a horned knight as tall as a mountain who holds up a red ring.
 * The way in lies towards local +x, the statue sits at the opposite end.
 */
final class ForsakenCitadel extends SunkenArena {
    /** Radius of the round floor, height of the outermost terrace above it, height of the whole. */
    static final int FLOOR = 27, RIM = 6, HIGH = 97;
    private static final int X = -58, SPOKES = 8;

    ForsakenCitadel(FungalLairPiece piece) {
        super(piece);
    }

    /** Height of the ground so far from the altar: seven steps that anybody can walk up. */
    static int level(double r) {
        return r < FLOOR + 2 ? 0 : Math.min(RIM, 1 + (int) ((r - FLOOR - 2) / 3));
    }

    // ---------------------------------------------------------------- the ground
    void column(int x, int z, double r) {
        int top = level(r);
        for (int y = top + 1; y <= 62; y++) if (!b.get(x, y, z).isAir()) b.set(x, y, z, Blocks.AIR);
        for (int y = -1; y < top; y++) b.set(x, y, z, stone(x, y, z));
        b.foundation(x, -2, z, FungalLairPiece.DEEP - 2, Blocks.DEEPSLATE_BRICKS);
        b.set(x, top, z, r < FLOOR ? mosaic(x, z, r) : pave(x, z, r));
    }

    private Block stone(int x, int y, int z) {
        int n = b.roll(x, y, z);
        return n < 45 ? Blocks.DEEPSLATE_BRICKS : n < 75 ? Blocks.POLISHED_BLACKSTONE_BRICKS : n < 90 ? Blocks.DEEPSLATE_TILES : Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS;
    }

    /** Blocks beside the nearest of the spokes. */
    private static double beside(int x, int z, double r) {
        double part = Mth.frac(Math.atan2(z, x) / (2 * Math.PI) * SPOKES + 0.5) - 0.5;
        return Math.abs(part) * r * 2 * Math.PI / SPOKES;
    }

    private Block pave(int x, int z, double r) {
        if (x > 0 && Math.abs(z) <= 3) return Math.abs(z) == 3 ? Blocks.GILDED_BLACKSTONE : (x + z & 3) == 0 ? Blocks.NETHER_BRICKS : Blocks.RED_NETHER_BRICKS;
        if (beside(x, z, r) < 1.4 && r < 48) return beside(x, z, r) < 0.7 ? Blocks.RED_NETHER_BRICKS : Blocks.POLISHED_BLACKSTONE;
        double step = r < FLOOR + 2 ? 1 : Mth.frac((r - FLOOR - 2) / 3) * 3;
        if (step < 1 && r < 48) return Blocks.POLISHED_BLACKSTONE_BRICKS; // the edge of a terrace
        int n = b.roll(x, 0, z);
        return n < 40 ? Blocks.DEEPSLATE_TILES : n < 70 ? Blocks.POLISHED_DEEPSLATE : n < 92 ? Blocks.COBBLED_DEEPSLATE : Blocks.GRAY_CONCRETE;
    }

    /** White petals and golden ornaments between eight spokes, in a rim of red and white. */
    private Block mosaic(int x, int z, double r) {
        if (r >= FLOOR - 1.2) return Mth.frac(Math.atan2(z, x) / (2 * Math.PI) * 44) < 0.5 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE;
        if (r >= FLOOR - 2.4) return Blocks.POLISHED_BLACKSTONE;
        if (r >= FLOOR - 4) return Blocks.POLISHED_ANDESITE;
        if (r < 4.2) return r < 1.5 ? Blocks.CHISELED_POLISHED_BLACKSTONE : r < 2.6 ? Blocks.GOLD_BLOCK : r < 3.4 ? Blocks.POLISHED_BLACKSTONE : Blocks.RED_CONCRETE;
        double across = beside(x, z, r);
        if (across < 0.75) return (int) r % 3 == 0 ? Blocks.RED_CONCRETE : Blocks.GOLD_BLOCK;
        double part = Mth.frac(Math.atan2(z, x) / (2 * Math.PI) * SPOKES) - 0.5, side = part * r * 2 * Math.PI / SPOKES; // from the middle between two spokes
        double f = (r - 5) / 17, petal = f > 0 && f < 1 ? 5.2 * Math.pow(Math.sin(Math.PI * Math.pow(f, 0.8)), 0.8) : -1, in = petal - Math.abs(side);
        // two scrolls in every petal, and a drop between them
        double scroll = Math.hypot(Math.abs(side) - 2.4, r - 14), drop = Math.hypot(side * 1.6, (r - 18.5) * 0.7);
        if (scroll < 2.5 && scroll > 1.3 || drop < 1.4) return Blocks.ORANGE_TERRACOTTA;
        if (scroll < 0.8) return Blocks.GOLD_BLOCK;
        if (in > 0) return in < 1 ? Blocks.LIGHT_GRAY_CONCRETE : in < 2 ? Blocks.CALCITE : Blocks.SMOOTH_QUARTZ;
        return in > -1 ? Blocks.YELLOW_TERRACOTTA : (x + z & 1) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.STONE;
    }

    // ---------------------------------------------------------------- everything on it
    void build(RandomSource random) {
        statue();
        for (int side : new int[] {-1, 1}) {
            tower(57, side * 11, 4, 25);
            for (int y = RIM + 1; y <= RIM + 4; y++) b.set(52, y, side * 5, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
            b.set(52, RIM + 5, side * 5, Blocks.LANTERN);
        }
        gate();
        int[][] towers = {{-34, 50, 5, 46}, {-35, -50, 5, 42}, {10, -58, 4, 36}, {34, -48, 3, 28}, {30, 52, 4, 38}, {-12, 59, 3, 30}, {-52, -35, 3, 33}, {47, 37, 2, 20}, {50, -31, 2, 18}, {-12, -58, 2, 24}};
        for (int[] t : towers) tower(t[0], t[1], t[2], t[3]);
        viaduct(63, 99);
        viaduct(-79, -57);
        ribbons();
        for (int degrees : new int[] {78, -70, 137, -112, 27, -22}) claw(degrees, 30 + Math.floorMod(degrees, 13));
        for (int i = 0; i < 16; i++) fire(at(11.25 + i * 22.5, 36), 4);
        for (int i = 0; i < 8; i++) fire(at(22.5 + i * 45, 50), 7);
        for (int i = 0; i < 32; i++) pinnacle(at(5.6 + i * 11.25, 42), 4 + i * 5 % 6);
        b.chest(random, -38, level(38) + 1, 0, BuiltPiece.LOOT_FUNGAL_HOARD);
        for (int side : new int[] {-1, 1}) {
            b.chest(random, -4, RIM + 1, side * 51, BuiltPiece.LOOT_FUNGAL);
            b.guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 48, RIM + 1, side * 7);
            b.guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 2, RIM + 1, side * 50);
        }
        b.set(0, 1, 0, ModBlocks.FORSAKEN_ALTAR.get());
    }

    private static int groundAt(int x, int z) {
        return level(Math.hypot(x, z));
    }

    /** A bowl of fire on a pillar. */
    private void fire(int[] p, int high) {
        int x = p[0], z = p[1], y = groundAt(x, z), top = y + high;
        b.fill(x - 1, y + 1, z - 1, x + 1, y + 1, z + 1, Blocks.POLISHED_BLACKSTONE_BRICKS);
        b.fill(x, y + 2, z, x, top - 1, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        b.fill(x - 1, top, z - 1, x + 1, top, z + 1, Blocks.POLISHED_BLACKSTONE);
        b.paint(x - 1, top + 1, z - 1, x + 1, top + 4, z + 1, (px, py, pz) -> {
            int off = Math.abs(px - x) + Math.abs(pz - z), up = py - top;
            return off == 0 ? up == 4 ? Blocks.ORANGE_STAINED_GLASS : Blocks.SHROOMLIGHT : off == 1 && up <= 2 - b.roll(px, 0, pz) % 2 ? up == 1 ? Blocks.SHROOMLIGHT : Blocks.ORANGE_STAINED_GLASS : null;
        });
    }

    private void pinnacle(int[] p, int high) {
        int x = p[0], z = p[1], y = groundAt(x, z);
        if (x > 0 && Math.abs(z) < 7) return;
        b.fill(x, y + 1, z, x, y + 2, z, Blocks.CHISELED_POLISHED_BLACKSTONE);
        b.fill(x, y + 3, z, x, y + high, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        b.set(x, y + high + 1, z, high % 2 == 0 ? Blocks.LANTERN : Blocks.LIGHTNING_ROD);
    }

    /** Three storeys, each a little narrower than the one below, windows with red light behind them, a spire and small spires at the corners. */
    private void tower(int cx, int cz, int half, int high) {
        int base = RIM;
        for (int x = Math.max(cx - half - 1, b.part.minX()); x <= Math.min(cx + half + 1, b.part.maxX()); x++) for (int z = Math.max(cz - half - 1, b.part.minZ()); z <= Math.min(cz + half + 1, b.part.maxZ()); z++) b.foundation(x, base, z, FungalLairPiece.DEEP + base - 2, Blocks.DEEPSLATE_BRICKS);
        for (int storey = 0; storey < 3; storey++) {
            int h = Math.max(1, half - storey), low = base + 1 + high * storey / 3, top = base + high * (storey + 1) / 3;
            boolean foot = storey == 0;
            b.paint(cx - h - 1, low, cz - h - 1, cx + h + 1, top, cz + h + 1, (x, y, z) -> {
                int ax = Math.abs(x - cx), az = Math.abs(z - cz), max = Math.max(ax, az), min = Math.min(ax, az);
                boolean ledge = y == top || y == low + 1 && foot;
                if (max > h) return min == max && y > low + 2 && h > 1 ? Blocks.POLISHED_BLACKSTONE_BRICK_WALL : ledge ? Blocks.POLISHED_BLACKSTONE_BRICKS : min == h && y < top ? Blocks.POLISHED_BLACKSTONE : null;
                int up = (y - low) % 10;
                boolean window = min < h && (h < 3 ? min == 0 : min % 2 == h % 2 && min < h - 1 || h == 3 && min <= 1 && min % 2 == 0) && up > 2 && up < 8 && y < top - 1;
                if (max == h) return window ? Blocks.RED_STAINED_GLASS : min == h ? Blocks.POLISHED_BLACKSTONE : tile(x, y, z);
                return max == h - 1 && window ? up == 3 ? Blocks.SHROOMLIGHT : Blocks.MAGMA_BLOCK : null;
            });
            for (int dx : new int[] {-1, 1}) for (int dz : new int[] {-1, 1}) { // small spires
                int x = cx + dx * h, z = cz + dz * h;
                b.fill(x, top + 1, z, x, top + 3, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
                b.fill(x, top + 4, z, x, top + 6 + storey, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
                b.set(x, top + 7 + storey, z, Blocks.LIGHTNING_ROD);
            }
        }
        int h = Math.max(1, half - 2), top = base + high, spire = 8 + half * 3;
        b.paint(cx - h, top + 1, cz - h, cx + h, top + spire, cz + h, (x, y, z) -> {
            double wide = (h + 0.6) * (1 - (y - top) / (double) spire);
            int off = Math.max(Math.abs(x - cx), Math.abs(z - cz));
            return off <= wide ? (y - top) % 5 == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_TILES : null;
        });
        b.fill(cx, top + spire, cz, cx, top + spire + 3, cz, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        b.set(cx, top + spire + 4, cz, Blocks.LIGHTNING_ROD);
    }

    private Block tile(int x, int y, int z) {
        int n = b.roll(x, y, z);
        return n < 50 ? Blocks.POLISHED_BLACKSTONE_BRICKS : n < 75 ? Blocks.DEEPSLATE_TILES : n < 90 ? Blocks.BLACKSTONE : Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS;
    }

    private void gate() {
        b.paint(55, RIM + 9, -6, 59, RIM + 22, 6, (x, y, z) -> {
            double arch = RIM + 15 - z * z / 6.0;
            if (y < arch) return null;
            boolean edge = Math.abs(x - 57) == 2;
            if (y > RIM + 20) return edge && (z & 1) == 0 && y == RIM + 21 ? Blocks.POLISHED_BLACKSTONE_BRICK_WALL : null;
            return edge ? y < arch + 1.3 ? Blocks.RED_NETHER_BRICKS : y == RIM + 20 ? Blocks.POLISHED_BLACKSTONE : null : tile(x, y, z);
        });
        egg(59, RIM + 18, 0, 1.4, 2.2, 2.2, (x, y, z) -> Blocks.SHROOMLIGHT);
    }

    /** A bridge on tall arches between two towers. */
    private void viaduct(int from, int to) {
        int deck = RIM + 17;
        b.paint(-64, RIM + 1, -64, 64, deck + 1, 64, (x, y, z) -> {
            double r = Math.hypot(x, z);
            if (r < 56 || r > 60) return null;
            double degrees = Math.toDegrees(Math.atan2(z, x));
            if (degrees < from || degrees > to) return null;
            double bay = Mth.frac((degrees - from) / 9) * 9 - 4.5, room = deck - 2 - bay * bay * 0.55;
            boolean rail = r < 57 || r > 59;
            if (y == deck + 1) return rail ? Blocks.POLISHED_BLACKSTONE_BRICK_WALL : null;
            if (y == deck) return Blocks.POLISHED_BLACKSTONE_BRICKS;
            return y > room || Math.abs(bay) > 3.7 ? tile(x, y, z) : null;
        });
    }

    // ---------------------------------------------------------------- red
    /** Bright red on top, dark below. */
    private Block blood(int x, int y, int z, double up, double out) {
        int n = b.roll(x, y, z);
        return up > 0.2 ? n < 85 ? Blocks.RED_CONCRETE : Blocks.RED_NETHER_BRICKS : up > -0.4 ? n < 45 ? Blocks.RED_NETHER_BRICKS : n < 75 ? Blocks.NETHER_WART_BLOCK : Blocks.RED_CONCRETE : n < 60 ? Blocks.NETHER_BRICKS : Blocks.BLACKSTONE;
    }

    private void ribbons() {
        tube(new Vec3(54, 4, -48), new Vec3(16, 74, -72), new Vec3(-18, 4, -46), 3.6, 1.7, this::blood);
        tube(new Vec3(-22, 4, 62), new Vec3(6, 66, 76), new Vec3(40, 4, 43), 3.2, 1.4, this::blood);
        tube(new Vec3(62, 4, 28), new Vec3(52, 56, 50), new Vec3(18, 30, 57), 2.8, 1.2, this::blood);
        tube(new Vec3(-35, 40, -46), new Vec3(-14, 40, -30), new Vec3(-3, 1, -30), 1.9, 0.9, this::blood);
        tube(new Vec3(-30, 34, 46), new Vec3(-22, 44, 24), new Vec3(-20, 1, 24), 1.9, 0.9, this::blood);
        // one winds up around the greatest tower
        path(t -> new Vec3(-34 + Math.cos(t * 13) * (9.5 - 3 * t), 7 + t * 46, 50 + Math.sin(t * 13) * (9.5 - 3 * t)), 115, 1.9, 0.8, this::blood);
        path(t -> new Vec3(10 + Math.cos(-t * 10) * (8 - 2 * t), 7 + t * 34, -58 + Math.sin(-t * 10) * (8 - 2 * t)), 78, 1.5, 0.7, this::blood);
    }

    /** A black claw that grows out of the outermost terrace and bends over the arena; its back is red. */
    private void claw(int degrees, int high) {
        double c = Math.cos(Math.toRadians(degrees)), s = Math.sin(Math.toRadians(degrees));
        tube(new Vec3(c * 62, 2, s * 62), new Vec3(c * 66, high * 0.9, s * 66), new Vec3(c * 43, high + 6, s * 43), 5, 0.6,
                (x, y, z, up, out) -> out + up * 0.4 > 0.72 ? b.roll(x, y, z) < 70 ? Blocks.RED_NETHER_BRICKS : Blocks.RED_CONCRETE : b.roll(x, y, z) < 60 ? Blocks.BLACKSTONE : Blocks.DEEPSLATE_TILES);
    }

    // ---------------------------------------------------------------- the statue
    /** Plates of dark metal: every fifth layer is lighter. */
    private Block plate(int x, int y, int z) {
        int n = b.roll(x, y, z), line = Math.floorMod(y + Math.abs(z) / 3, 6);
        return line < 2 ? n < 70 ? Blocks.POLISHED_DEEPSLATE : Blocks.GRAY_CONCRETE : n < 45 ? Blocks.POLISHED_BLACKSTONE : n < 80 ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS;
    }

    private Block plate(int x, int y, int z, double up, double out) {
        return up > 0.6 ? Blocks.POLISHED_DEEPSLATE : plate(x, y, z);
    }

    private Block horn(int x, int y, int z, double up, double out) {
        return Math.floorMod(x + y * 2 + Math.abs(z), 9) < 2 ? Blocks.NETHER_BRICKS : b.roll(x, y, z) < 60 ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE;
    }

    private void statue() {
        // the robe, in deep folds, with a red sash in front
        b.paint(X - 19, 2, -19, X + 19, 36, 19, (x, y, z) -> {
            double t = Mth.clamp((y - RIM) / 30.0, 0, 1), d = Math.hypot((x - X) * 1.12, z), a = Math.atan2(z, x - X), r = 17.5 - 9.5 * Math.pow(t, 0.8) + Math.cos(a * 10) * 1.2 * (1 - t * 0.5);
            if (d >= r) return null;
            return Math.abs(a) < 0.16 + 0.1 * t ? b.roll(x, y, z) < 70 ? Blocks.RED_NETHER_BRICKS : Blocks.RED_CONCRETE : Math.cos(a * 10) < -0.5 ? Blocks.BLACKSTONE : plate(x, y, z);
        });
        egg(X, 37, 0, 7.5, 7, 9.5, this::plate);
        b.paint(X - 9, 35, -10, X + 9, 37, 10, (x, y, z) -> Math.hypot((x - X) * 1.25, z) < 10 ? y == 36 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE : null); // the belt
        egg(X, 48, 0, 8.5, 10.5, 13, this::plate);
        for (int side : new int[] {-1, 1}) {
            egg(X + 5, 50, side * 5.8, 5.5, 5.5, 5.8, (x, y, z) -> y > 52 ? Blocks.POLISHED_DEEPSLATE : plate(x, y, z));
            limb(new Vec3(X + 8, 44, side * 2), new Vec3(X + 4, 37, side * 7), 1.6, 1.2, (x, y, z, up, out) -> Blocks.POLISHED_DEEPSLATE);
            egg(X, 54, side * 16, 8, 6.5, 7.5, this::plate);
            // the shoulder plates end in long spikes
            limb(new Vec3(X, 56, side * 16), new Vec3(X - 3, 68, side * 33), 4.4, 0.5, this::plate);
            limb(new Vec3(X + 1, 53, side * 18), new Vec3(X, 57, side * 34), 3.8, 0.5, this::plate);
            limb(new Vec3(X + 3, 55, side * 13), new Vec3(X + 9, 62, side * 20), 2.6, 0.4, this::plate);
            tube(new Vec3(X, 70, side * 4), new Vec3(X - 12, 86, side * 26), new Vec3(X + 9, 95, side * 11), 3.5, 0.6, this::horn);
        }
        egg(X + 9, 45, 0, 1.8, 3.6, 2, (x, y, z) -> Blocks.SHROOMLIGHT); // his heart
        limb(new Vec3(X, 56, 0), new Vec3(X + 2, 62, 0), 5.5, 4.5, this::plate);
        egg(X + 2, 66, 0, 7, 8, 6.2, this::plate);
        limb(new Vec3(X + 5, 64, 0), new Vec3(X + 14, 58, 0), 4.6, 1.6, this::plate); // the visor, long like a muzzle
        limb(new Vec3(X - 6, 73, 0), new Vec3(X + 11, 69, 0), 3.2, 1.8, this::plate); // and the ridge above it
        b.paint(X + 4, 65, -6, X + 11, 68, 6, (x, y, z) -> {
            int side = Math.abs(z);
            double dx = (x - X - 2) / 7.9, dy = (y - 66) / 8.6, dz = z / 7.0, d = dx * dx + dy * dy + dz * dz;
            return side >= 2 && side <= 6 && y == 65 + side / 3 && d < 1.12 ? d > 0.8 ? Blocks.RED_STAINED_GLASS : Blocks.SHROOMLIGHT : null;
        });
        // one hand rests on a sword, the other one holds up the ring
        tube(new Vec3(X, 53, -17), new Vec3(X + 1, 36, -33), new Vec3(X + 13, 39, -17), 5, 3.4, this::plate);
        b.paint(X + 12, 5, -21, X + 14, 33, -13, (x, y, z) -> {
            int side = Math.abs(z + 17);
            return side <= Math.min(3, (y - 3) / 2) && (x == X + 13 || side < 2) ? side == 0 ? y % 4 == 0 ? Blocks.SHROOMLIGHT : Blocks.RED_NETHER_BRICKS : side == 3 ? Blocks.POLISHED_DEEPSLATE : Blocks.GRAY_CONCRETE : null;
        });
        b.fill(X + 12, 34, -25, X + 14, 35, -9, Blocks.GILDED_BLACKSTONE);
        b.fill(X + 13, 36, -17, X + 13, 44, -17, Blocks.NETHER_BRICKS);
        egg(X + 13, 45, -17, 2.2, 2.2, 2.2, (x, y, z) -> Blocks.GOLD_BLOCK);
        egg(X + 13, 39, -17, 3.6, 3, 3.6, this::plate);
        tube(new Vec3(X, 53, 17), new Vec3(X + 5, 38, 38), new Vec3(X + 11, 62, 36), 5, 3.2, this::plate);
        egg(X + 11, 64, 36, 3.6, 4, 3.8, this::plate);
        ring(X + 11, 79, 36, 13);
    }

    private void ring(int cx, int cy, int cz, int radius) {
        b.paint(cx - 1, cy - radius - 3, cz - radius - 3, cx + 1, cy + radius + 3, cz + radius + 3, (x, y, z) -> {
            double u = Math.abs(z - cz), v = y - cy, d = Math.hypot(u, v);
            if (d > radius - 1.6 && d < radius + 0.4) return b.roll(x, y, z) < 25 ? Blocks.SHROOMLIGHT : Blocks.RED_CONCRETE;
            if (x != cx) return null;
            if (d >= radius) return Math.abs(u - Math.abs(v)) < 0.8 && d < radius + 3.5 ? Blocks.RED_NETHER_BRICKS : null; // four points
            boolean hole = Math.pow((u - 5) / 2.2, 2) + Math.pow((v + 1) / 5.5, 2) < 1 || v > 5 && u < (v - 4) * 0.8 || v < -7 && u < 2;
            return hole ? null : Math.floorMod(y, 2) == 0 ? Blocks.LIGHT_GRAY_STAINED_GLASS : Blocks.WHITE_STAINED_GLASS;
        });
    }
}