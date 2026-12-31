package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
/** What one boss's fortress looks like. No two bosses share one; what they do share is in here. */
abstract class FortPlan {
    protected static final int LONG = FortPiece.LONG, HALF = FortPiece.HALF;

    /** A place that bridges lead to: the height of its floor and how wide it is. */
    protected record Spot(int x, int y, int z, double r) {}

    protected interface Column {
        void at(int x, int z);
    }

    protected final FortPiece b;
    protected final FortPiece.Theme theme;
    /** 1 or -1: which way the road turns first. */
    protected final int side;
    /** Added to every height, for what lies below the ground. */
    protected int lift;

    FortPlan(FortPiece b) {
        this.b = b;
        this.theme = b.theme;
        this.side = b.side;
    }

    /** x, height of the floor and z of the three wards, then x and z of their keepers. */
    abstract int[][] wards();

    abstract void build(RandomSource random);

    /** How far a place is from its outline; below zero inside. */
    double edge(int x, int z) {
        return box(x, z, 0, LONG - 1, HALF);
    }

    /** Stands on natural ground instead of a floor of stone. */
    boolean wild() {
        return false;
    }

    // ---------------------------------------------------------------- outlines
    /** Towards the arena it has no edge. */
    protected static double box(int x, int z, int x0, int x1, int half) {
        double dx = Math.max(x0 == 0 ? -99 : x0 - x, x - x1), dz = Math.abs(z) - half;
        return dx > 0 && dz > 0 ? Math.hypot(dx, dz) : Math.max(dx, dz);
    }

    protected static double disc(int x, int z, double cx, double cz, double r) {
        return Math.hypot(x - cx, z - cz) - r;
    }

    // ---------------------------------------------------------------- building
    protected final FortPiece.Look look() { return b.look(); }

    protected final Block masonry(int x, int y, int z) { return b.masonry(x, y, z); }

    protected final Block paving(int x, int y, int z) { return b.paving(x, y, z); }

    protected final int roll(int x, int y, int z) { return b.roll(x, y, z); }

    protected final Block grass() { return b.grass(); }

    protected final Block soil() { return b.soil(); }

    protected final ResourceKey<LootTable> loot(boolean hoard) { return b.loot(hoard); }

    protected final BlockState get(int x, int y, int z) { return b.get(x, y + lift, z); }

    protected final void set(int x, int y, int z, Block block) { b.set(x, y + lift, z, block); }

    protected final void set(int x, int y, int z, BlockState state) { b.set(x, y + lift, z, state); }

    protected final void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        b.fill(Math.min(x0, x1), y0 + lift, Math.min(z0, z1), Math.max(x0, x1), y1 + lift, Math.max(z0, z1), block);
    }

    protected final void paint(int x0, int y0, int z0, int x1, int y1, int z1, BuiltPiece.Paint paint) {
        int up = lift;
        b.paint(x0, y0 + up, z0, x1, y1 + up, z1, (x, y, z) -> paint.at(x, y - up, z));
    }

    protected final void round(int cx, int cz, int y0, int y1, double radius, BuiltPiece.Paint paint) {
        int up = lift;
        b.round(cx, cz, y0 + up, y1 + up, radius, (x, y, z) -> paint.at(x, y - up, z));
    }

    protected final void chest(RandomSource random, int x, int y, int z, ResourceKey<LootTable> table) { b.chest(random, x, y + lift, z, table); }

    protected final void spawner(EntityType<?> type, int x, int y, int z) { b.spawner(type, x, y + lift, z); }

    protected final void soldier(EntityType<? extends Mob> type, int x, int y, int z) { b.soldier(type, x, y + lift, z); }

    protected final void grunt(int x, int z) { grunt(x, 1, z); }

    protected final void grunt(int x, int y, int z) { soldier(look().grunt(), x, y, z); }

    protected final void shooter(int x, int y, int z) { soldier(look().shooter(), x, y, z); }

    /** Everything in this box that belongs to the chunk being built, column by column. */
    protected final void columns(int x0, int z0, int x1, int z1, Column column) {
        for (int x = Math.max(x0, b.part.minX()); x <= Math.min(x1, b.part.maxX()); x++)
            for (int z = Math.max(z0, b.part.minZ()); z <= Math.min(z1, b.part.maxZ()); z++) column.at(x, z);
    }

    protected final void bridge(Spot from, Spot to, double half, double sag, BuiltPiece.Paint deck, Block rail) {
        double far = Math.hypot(to.x - from.x, to.z - from.z), ux = (to.x - from.x) / far, uz = (to.z - from.z) / far;
        double start = from.r - 1, length = far - start - (to.r - 1);
        columns(Math.min(from.x, to.x) - 4, Math.min(from.z, to.z) - 4, Math.max(from.x, to.x) + 4, Math.max(from.z, to.z) + 4, (x, z) -> {
            double t = ((x - from.x) * ux + (z - from.z) * uz - start) / length, off = Math.abs((x - from.x) * uz - (z - from.z) * ux);
            if (t < 0 || t > 1 || off > half + 1) return;
            int y = (int) Math.round(from.y + (to.y - from.y) * t - sag * Math.sin(Math.PI * t));
            set(x, y, z, deck.at(x, y, z));
            fill(x, y + 1, z, x, y + 4, z, Blocks.AIR);
            if (off > half && rail != null) set(x, y + 1, z, rail);
        });
    }

    /** A log or bone that stands crooked: thick points along a line. */
    protected final void beam(double x0, double y0, double z0, double x1, double y1, double z1, double thick, Block block) {
        double length = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0));
        for (double t = 0; t <= 1; t += 0.7 / Math.max(1, length)) {
            double x = x0 + (x1 - x0) * t, y = y0 + (y1 - y0) * t, z = z0 + (z1 - z0) * t;
            fill((int) Math.round(x - thick), (int) Math.round(y - thick), (int) Math.round(z - thick), (int) Math.round(x + thick), (int) Math.round(y + thick), (int) Math.round(z + thick), block);
        }
    }
    // ---------------------------------------------------------------- parts
    /** A thick wall with a trim and merlons on top. */
    protected final void rampart(int x0, int z0, int x1, int z1, int high) {
        paint(x0, 1, z0, x1, high + 1, z1, (x, y, z) -> {
            if (y > high) return (x == x0 || x == x1 || z == z0 || z == z1) && Math.floorMod(x + z, 3) != 0 ? look().wall() : null;
            return y == high ? look().trim() : masonry(x, y, z);
        });
    }

    /** Cuts a way through a wall: five high, with a pointed arch. */
    protected final void doorway(int x0, int z0, int x1, int z1, boolean alongX) {
        paint(x0, 1, z0, x1, 6, z1, (x, y, z) -> {
            int off = alongX ? Math.min(z - z0, z1 - z) : Math.min(x - x0, x1 - x);
            return y <= 4 + Math.min(2, off) ? Blocks.AIR : null;
        });
    }

    protected final void tower(int cx, int cz, double r, int high) {
        tower(cx, cz, r, 1, high);
    }

    /** What stands beside the walls goes on down to the land there. */
    protected final void tower(int cx, int cz, double r, int low, int high) {
        if (low == 1) round(cx, cz, -8, 0, r, (x, y, z) -> x >= LONG || Math.abs(z) > HALF ? masonry(x, y, z) : null);
        round(cx, cz, low, high, r, (x, y, z) -> {
            double in = r - Math.hypot(x - cx, z - cz);
            boolean slit = (x == cx || z == cz) && y % 7 > 3 && y > 7;
            return in < 1.3 && slit ? look().glass() : in < 2.4 && in >= 1.3 && slit ? look().light() : y % 9 == 0 || y == high ? look().trim() : masonry(x, y, z);
        });
        roof(cx, cz, r, high);
    }

    /** The top of a tower tells from afar whose fortress it is. */
    protected final void roof(int cx, int cz, double r, int y0) {
        switch (theme) {
            case RIME_SANCTUM, BLOODFROST_GRAVES, FORSAKEN_CITADEL, STORM_ROOST -> // a sharp spire
                    round(cx, cz, y0 + 1, y0 + 13, r + 1, (x, y, z) -> Math.hypot(x - cx, z - cz) < (r + 1) * (1 - (y - y0 - 1) / 12.5) + 0.35 ? y == y0 + 1 ? look().trim() : look().roof() : null);
            case TEMPEST_COVEN -> round(cx, cz, y0 + 1, y0 + 12, r + 4, (x, y, z) -> { // a witch's hat with a bent point
                double up = y - y0 - 1, lean = up < 5 ? 0 : (up - 5) * 0.5, wide = up < 1 ? r + 2.6 : (r + 0.6) * (1 - up / 12.5);
                return Math.hypot(x - cx - lean, z - cz) < wide + 0.3 ? up == 1 ? Blocks.GOLD_BLOCK : look().roof() : null;
            });
            case ABYSSAL_MIRE -> round(cx, cz, y0 + 1, y0 + 5, r + 3.2, (x, y, z) -> { // a mushroom
                double d = Math.hypot(x - cx, z - cz) / (r + 3), up = (y - y0 - 1) / 4.6;
                return d * d + up * up < 1 ? y == y0 + 1 && d < 0.8 ? ModBlocks.CAP_GILLS.get() : look().roof() : null;
            });
            case FALLEN_CATHEDRAL, PHANTOM_THEATRE -> round(cx, cz, y0 + 1, y0 + 10, r + 1, (x, y, z) -> { // a dome with a point
                double d = Math.hypot(x - cx, z - cz) / (r + 0.8), up = (y - y0 - 1) / 5.6;
                return x == cx && z == cz ? y > y0 + 8 ? look().light() : look().trim() : d * d + up * up < 1 ? Math.floorMod(x - z, 4) == 0 ? look().trim() : look().roof() : null;
            });
            default -> { // merlons, and fire between them
                round(cx, cz, y0 + 1, y0 + 2, r, (x, y, z) -> r - Math.hypot(x - cx, z - cz) < 1.2 && (y == y0 + 1 || Math.floorMod(x + z, 2) == 0) ? look().wall() : null);
                set(cx, y0 + 1, cz, look().fire());
            }
        }
    }

    protected final void lamp(int x, int z) {
        set(x, 1, z, look().trim());
        fill(x, 2, z, x, 3, z, look().fence());
        set(x, 4, z, look().light());
    }

    protected final void brazier(int x, int z) {
        fill(x - 1, 1, z - 1, x + 1, 1, z + 1, look().trim());
        set(x, 2, z, look().fire());
    }

    /** The great gate at the end of the road, with a tower at each side. */
    protected final void gatehouse(int high, int thick) {
        paint(LONG - thick, 1, -7, LONG - 1, high, 7, (x, y, z) -> y == high ? look().trim() : masonry(x, y, z));
        for (int s : new int[] {-1, 1}) tower(LONG + 1, s * 8, 4.4, high + 5);
        paint(LONG - thick, 1, -3, LONG - 1, 8, 3, (x, y, z) -> y <= 8 - Math.max(0, Math.abs(z) - 1) ? Blocks.AIR : null);
        paint(LONG - 2, 6, -3, LONG - 2, 8, 3, (x, y, z) -> z % 2 == 0 ? Blocks.IRON_BARS : null); // a portcullis that nobody lets down any more
        fill(LONG - 1, high - 4, -1, LONG - 1, high - 2, 1, look().glass());
        for (int s : new int[] {-1, 1}) set(LONG, 9, s * 2, look().light());
    }

    protected final void hut(int cx, int cz, int doorZ) {
        round(cx, cz, 1, 5, 6, (x, y, z) -> Math.hypot(x - cx, z - cz) > 4.9 ? y == 3 && roll(x, y, z) < 25 ? look().glass() : masonry(x, y, z) : Blocks.AIR);
        round(cx, cz, 6, 15, 8, (x, y, z) -> {
            double d = Math.hypot(x - cx, z - cz), wide = 7.4 * (1 - (y - 6) / 9.0);
            return d < wide && (d > wide - 1.9 || y > 13) ? (x + z & 3) == 0 ? look().trim() : look().roof() : null;
        });
        paint(cx - 2, 1, Math.min(cz + doorZ * 4, cz + doorZ * 6), cx + 1, 4, Math.max(cz + doorZ * 4, cz + doorZ * 6), (x, y, z) -> Blocks.AIR);
        for (int s : new int[] {-1, 1}) set(cx + s * 4, 1, cz - doorZ, look().light());
    }
}
