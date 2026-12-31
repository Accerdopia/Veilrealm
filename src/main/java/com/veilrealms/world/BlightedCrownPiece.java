package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Pandea's court: a round black plaza around a ring of green light, gardens cut by winding paths, a crown of tall arches
 * around everything, and her cathedral at local -x. The gate is at local +x. The origin is the middle of the ring's floor;
 * the land around it is two blocks higher.
 */
public class BlightedCrownPiece extends BuiltPiece {
    static final int ROAD_END = 90, DEEP = 24, CLEAR = 30, TERRACE = 2;
    private static final int EDGE = 85, TOP = 80, ROAD = ROAD_END - 76, PODIUM = 7;
    private static final double PLAZA = 82, ARCADE = 76, ARCADE_OUT = 79.6;

    /** How much higher than the ring the land in front of the gate is. */
    private final int gate;

    public BlightedCrownPiece(BlockPos origin, int turn, int gate) {
        super(ModWorldgen.BLIGHTED_CROWN_PIECE.get(), origin, turn, new BoundingBox(-EDGE, -DEEP, -EDGE, ROAD_END, TOP, EDGE));
        this.gate = gate;
    }

    public BlightedCrownPiece(CompoundTag tag) {
        super(ModWorldgen.BLIGHTED_CROWN_PIECE.get(), tag);
        this.gate = tag.getInt("Gate");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putInt("Gate", gate);
    }

    @Override
    protected Block masonry(int x, int y, int z) {
        int r = roll(x, y, z);
        return r < 18 ? Blocks.CRACKED_DEEPSLATE_BRICKS : r < 36 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_BRICKS;
    }

    private Block lime(int x, int y, int z) {
        int r = roll(x, y, z);
        return r < 45 ? Blocks.LIME_CONCRETE : r < 80 ? ModBlocks.MIRECAP.get() : Blocks.VERDANT_FROGLIGHT;
    }

    private Block teal(int x, int y, int z) {
        return roll(x, y, z) < 30 ? Blocks.WARPED_PLANKS : Blocks.WAXED_OXIDIZED_CUT_COPPER;
    }

    /** x, height of the floor and z of the three wards, then x and z of their keepers. */
    private static final int[][] WARDS = {{0, TERRACE, 65, 3, 60}, {0, TERRACE, -65, 3, -60}, {-66, PODIUM, 0, -60, 0}};

    @Override
    public java.util.List<net.minecraft.core.BlockPos> wards() {
        return java.util.Arrays.stream(WARDS).map(w -> at(w[0], w[1] + 3, w[2])).toList();
    }

    @Override
    public EntityType<? extends net.minecraft.world.entity.Mob> keeperType() {
        return ModEntities.MYCONID.get();
    }

    @Override
    protected void build(RandomSource random) {
        for (int x = Math.max(-EDGE, part.minX()); x <= Math.min(EDGE, part.maxX()); x++) for (int z = Math.max(-EDGE, part.minZ()); z <= Math.min(EDGE, part.maxZ()); z++) {
            double r = Math.hypot(x, z);
            if (r < PLAZA) ground(x, z, r, Math.atan2(z, x));
        }
        for (int i = 0; i < 24; i++) post(i);
        for (int i = 0; i < 8; i++) lantern((int) Math.round(Math.cos((i + 0.5) * Math.PI / 4) * 25), (int) Math.round(Math.sin((i + 0.5) * Math.PI / 4) * 25));
        for (int side : new int[] {-1, 1}) {
            pillar(33, side * 33);
            pillar(-33, side * 33);
            arch(0, side * 44, false, 5, 7);
            arch(-38, side * 20, true, 4, 7);
            torch(-44, side * 25);
            for (int degrees : new int[] {22, 67, 112}) spire(ring(42, degrees * side, true), ring(42, degrees * side, false), TERRACE + 1, 1, 13 + degrees % 5, ModBlocks.GLOWCAP.get());
            int[] far = {24, 40, 62, 80, 101, 122};
            for (int i = 0; i < far.length; i++) spire(ring(69, far[i] * side, true), ring(69, far[i] * side, false), TERRACE + 1, 2, 20 + i * 7 % 12,
                    i % 3 == 0 ? Blocks.OCHRE_FROGLIGHT : i % 3 == 1 ? ModBlocks.MIRECAP.get() : Blocks.CRYING_OBSIDIAN);
            mushroom(68, side * 68, 38);
            mushroom(-68, side * 68, 46);
        }
        arch(44, 0, true, 5, 7);
        arch(77, 0, true, 7, 9);
        cathedral(random);
        road();
        chest(random, 0, TERRACE + 1, 72, LOOT_FUNGAL);
        chest(random, 0, TERRACE + 1, -72, LOOT_FUNGAL);
        for (int side : new int[] {-1, 1}) {
            guard(ModEntities.DUSK_BEETLE.get(), 58, TERRACE + 1, side * 7);
            guard(ModEntities.DUSK_BEETLE.get(), 4, TERRACE + 1, side * 59);
        }
        set(0, 1, 0, ModBlocks.PLAGUE_ALTAR.get());
        for (int[] w : WARDS) wardStand(w[0], w[1], w[2], w[3], w[4], Blocks.CRYING_OBSIDIAN, ModBlocks.SPORE_LAMP.get());
        for (int s : new int[] {-1, 1}) {
            for (int far : new int[] {50, 62, 71}) {
                guard(ModEntities.MYCONID.get(), far, TERRACE + 1, s * 3);
                guard(ModEntities.DUSK_BEETLE.get(), -3, TERRACE + 1, s * far);
                guard(far == 62 ? EntityType.WITCH : EntityType.BOGGED, s * 3, TERRACE + 1, far - 4);
                guard(far == 62 ? EntityType.WITCH : EntityType.BOGGED, s * 3, TERRACE + 1, 4 - far);
            }
            guard(EntityType.BOGGED, -58, PODIUM + 1, s * 5);
            guard(ModEntities.MYCONID.get(), -70, PODIUM + 1, s * 7);
            guard(EntityType.WITCH, -40, TERRACE + 1, s * 9);
        }
        spawner(ModEntities.DUSK_BEETLE.get(), 5, TERRACE + 1, 68);
        spawner(ModEntities.DUSK_BEETLE.get(), 5, TERRACE + 1, -68);
        spawner(EntityType.BOGGED, 66, TERRACE + 1, 5);
    }

    private static int ring(double r, int degrees, boolean x) {
        return (int) Math.round((x ? Math.cos(Math.toRadians(degrees)) : Math.sin(Math.toRadians(degrees))) * r);
    }

    // ---------------------------------------------------------------- the ground
    private void ground(int x, int z, double r, double a) {
        int high = r < 36 ? 0 : r < 38.5 ? 1 : TERRACE;
        foundation(x, -1, z, DEEP - 1, Blocks.DEEPSLATE_BRICKS);
        for (int y = high + 1; y <= CLEAR; y++) if (!get(x, y, z).isAir()) set(x, y, z, Blocks.AIR);
        for (int y = 0; y < high; y++) set(x, y, z, masonry(x, y, z));
        if (r < 34) {
            Block tile = court(x, z, r, a);
            set(x, 0, z, tile);
            if (tile == Blocks.WARPED_NYLIUM && roll(x, 1, z) < 75) set(x, 1, z, Blocks.WARPED_ROOTS);
        } else if (r < 44) {
            set(x, high, z, r < 38.5 ? Blocks.DEEPSLATE_TILES : pave(x, z, r, a));
        } else {
            garden(x, z, r, a);
        }
        if (r >= ARCADE && r < ARCADE_OUT) arcade(x, z, a);
    }

    /** The bright line at 20 is as wide as her expanded realm: outside of it nobody is slowed. */
    private Block court(int x, int z, double r, double a) {
        double turn = Math.abs(Mth.frac(a / (2 * Math.PI) * 4 + 0.5) - 0.5) * 2 * Math.PI / 4; // away from the nearest axis
        double along = Math.cos(turn) * r, side = Math.sin(turn) * r, diagonal = Math.abs(along - side) / Math.sqrt(2);
        if (r < 1.6) return Blocks.CHISELED_DEEPSLATE;
        if (r < 3.2) return Blocks.POLISHED_BLACKSTONE;
        if (r < 4.8 + 0.7 * Math.cos(a * 8)) return teal(x, 0, z);
        if (along > 4 && along < 12 && side < 0.5 + (1 - Math.abs(along - 7) / 5) * 1.6) return along < 7.5 ? lime(x, 0, z) : Blocks.LIME_CONCRETE;
        if (diagonal < 0.8 && r < 18.2) return r > 12.6 && r < 17 ? Blocks.OCHRE_FROGLIGHT : teal(x, 0, z);
        if (r > 13 && r < 16.6) return r < 13.8 && roll(x, 0, z) < 50 ? Blocks.POLISHED_BLACKSTONE_BRICKS : lime(x, 0, z);
        if (Math.abs(r - 20) < 0.55) return Blocks.WAXED_OXIDIZED_CUT_COPPER;
        double flower = Math.hypot(along - 27, side); // four mosaics where the ways come in
        if (flower < 4.2) {
            double b = Math.atan2(side, along - 27);
            return flower < 1.2 ? Blocks.OCHRE_FROGLIGHT : flower < 2.4 + 1.5 * Math.cos(b * 4) ? lime(x, 0, z) : teal(x, 0, z);
        }
        if (r > 28.6 && r < 31.6 && Math.abs(turn - Math.PI / 8) * r < 4.6) return Blocks.WARPED_NYLIUM;
        if (r > 21.5 && r < 23.6 && side > 1.5 && side < 5) return lime(x, 0, z);
        return pave(x, z, r, a);
    }

    private Block pave(int x, int z, double r, double a) {
        int band = Mth.floor(r / 3), stone = Mth.floor(a / (2 * Math.PI) * 32 + band * 0.5);
        if (r % 12 < 0.9) return Blocks.POLISHED_BLACKSTONE_BRICKS;
        int q = roll(x, 0, z);
        return q < 10 ? Blocks.COBBLED_DEEPSLATE : (band + stone & 1) == 0 ? Blocks.DEEPSLATE_TILES : q < 30 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE;
    }

    /** Beds between paths that wind outwards, with a kerb around each and a strip of light in the middle. */
    private void garden(int x, int z, double r, double a) {
        boolean way = Math.abs(z) < 5.5 && x > 0 || Math.abs(x) < 5.5 || x < -34 && Math.abs(z) < 30;
        double wind = Mth.frac(a / (2 * Math.PI) * 8 + (r - 44) / 46), width = 2 * Math.PI * r / 8;
        double inside = Math.min(Math.min(wind, 1 - wind) * width - 3.2, r < 59 ? Math.min(r - 47, 57 - r) : Math.min(r - 61, 73.5 - r));
        if (way) inside = -1;
        else inside = Math.min(inside, Math.min(Math.min(Math.abs(z), x > 0 ? 99 : Math.abs(x)) - 6, Math.hypot(Math.abs(x) - 33, Math.abs(z) - 33) - 6));
        if (inside <= 0) {
            set(x, TERRACE, z, r > ARCADE - 1 ? Blocks.POLISHED_BLACKSTONE_BRICKS : r > 58 && r < 60 ? Blocks.DEEPSLATE_TILES : pave(x, z, r, a));
        } else if (inside < 1.3) {
            set(x, TERRACE, z, masonry(x, TERRACE, z));
            set(x, TERRACE + 1, z, roll(x, 3, z) < 20 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_TILES);
        } else if (Math.abs(wind - 0.5) * width < 0.8 && inside > 1.8) {
            set(x, TERRACE, z, lime(x, TERRACE, z));
        } else {
            boolean grown = roll(x >> 2, 5, z >> 2) < 42;
            set(x, TERRACE, z, grown ? Blocks.WARPED_NYLIUM : roll(x, 2, z) < 25 ? Blocks.GRAY_CONCRETE : Blocks.CYAN_TERRACOTTA);
            if (grown && roll(x, 3, z) < 55) set(x, TERRACE + 1, z, roll(x, 4, z) < 12 ? ModBlocks.GLOWSHROOM.get() : Blocks.WARPED_ROOTS);
        }
    }

    /** Low in front, so that the light of the ring can be seen from far away, and as high as a tower behind the cathedral. */
    private void arcade(int x, int z, double a) {
        if (x > 0 && Math.abs(z) < 11 || x < -60 && Math.abs(z) < 19) return;
        int top = TERRACE + 15 + (int) Math.round((1 - Math.cos(a)) * 9);
        double u = Mth.frac(a / (2 * Math.PI) * 36), v = (u - 0.3) / 0.7; // the post, then the opening
        double open = v <= 0 ? 0 : top - 4 - 6 * Math.abs(2 * v - 1);
        for (int y = TERRACE + 1; y <= top + 1; y++) {
            if (y < open) continue;
            if (y == top + 1 && (Mth.floor(u * 8) & 1) == 0) continue;
            boolean light = v <= 0 && y > 4 && y < 9 && Math.abs(u - 0.15) < 0.05;
            set(x, y, z, light ? lime(x, y, z) : y == top - 1 ? Blocks.DEEPSLATE_TILES : masonry(x, y, z));
        }
    }

    // ---------------------------------------------------------------- what stands on it
    /** Low white posts: something to hide behind, not more. */
    private void post(int i) {
        double a = (i + 0.5) * Math.PI / 12;
        int x = (int) Math.round(Math.cos(a) * 33.2), z = (int) Math.round(Math.sin(a) * 33.2), high = 1 + i * 5 % 3;
        fill(x, 1, z, x + 1, high, z + 1, Blocks.POLISHED_DIORITE);
        fill(x, high + 1, z, x + 1, high + 1, z + 1, Blocks.SMOOTH_QUARTZ);
    }

    /** A cage of white stone around a light. */
    private void lantern(int cx, int cz) {
        paint(cx - 2, 1, cz - 2, cx + 2, 10, cz + 2, (x, y, z) -> {
            int dx = Math.abs(x - cx), dz = Math.abs(z - cz), d = Math.max(dx, dz), e = Math.min(dx, dz);
            if (y == 1 || y == 8) return Blocks.POLISHED_DIORITE;
            if (y == 9) return d < 2 ? Blocks.SMOOTH_QUARTZ : e == 2 ? Blocks.DIORITE_WALL : null;
            if (y == 10) return d == 0 ? Blocks.CHISELED_QUARTZ_BLOCK : null;
            if (d < 2) return Blocks.OCHRE_FROGLIGHT;
            return e == 2 ? Blocks.POLISHED_DIORITE : e == 0 ? Blocks.QUARTZ_PILLAR : y == 2 || y == 7 ? Blocks.CALCITE : Blocks.WHITE_STAINED_GLASS;
        });
    }

    /** Tapers from half its height on; a ledge with four pinnacles where that begins. */
    private void spire(int cx, int cz, int y0, int half, int high, Block glow) {
        int ledge = (int) (high * 0.55);
        paint(cx - half - 1, y0, cz - half - 1, cx + half + 1, y0 + high, cz + half + 1, (x, y, z) -> {
            int dx = Math.abs(x - cx), dz = Math.abs(z - cz), d = Math.max(dx, dz), e = Math.min(dx, dz), t = y - y0;
            if (d == 0 && t >= high - 2) return Blocks.DEEPSLATE_BRICK_WALL;
            double wide = t < ledge ? half : half * (1 - (t - ledge) / (high - 1.0 - ledge));
            if (d <= wide + 0.3) return d == half && e == 0 && t > 2 && t < ledge - 1 && t % 6 > 1 ? glow : masonry(x, y, z);
            if (t == 0 || t == ledge) return Blocks.DEEPSLATE_TILES;
            return e == half + 1 && t > ledge && t < ledge + 4 || t == 1 && e == half + 1 ? Blocks.DEEPSLATE_BRICK_WALL : null;
        });
    }

    private void pillar(int cx, int cz) {
        int top = TERRACE + 24, sx = Integer.signum(cx), sz = Integer.signum(cz);
        paint(cx - 4, TERRACE + 1, cz - 4, cx + 4, top, cz + 4, (x, y, z) -> {
            int dx = Math.abs(x - cx), dz = Math.abs(z - cz), d = Math.max(dx, dz), e = Math.min(dx, dz);
            if (y < TERRACE + 4 || y > top - 2) return d <= 4 ? Blocks.DEEPSLATE_TILES : null;
            if (d <= 3) return e == 3 ? Blocks.POLISHED_BLACKSTONE_BRICKS : dx == 3 && dz % 2 == 1 || dz == 3 && dx % 2 == 1 ? Blocks.POLISHED_DEEPSLATE : masonry(x, y, z);
            // a banner on the two sides that face the ring
            boolean banner = x - cx == -4 * sx && dz <= 1 || z - cz == -4 * sz && dx <= 1;
            int side = Math.min(dx == 4 ? dz : dx, 1);
            if (!banner || y < TERRACE + 8 + side * 2) return null;
            return side == 0 && y > TERRACE + 11 && y < TERRACE + 17 ? Blocks.OCHRE_FROGLIGHT : y % 7 == 0 ? Blocks.WARPED_PLANKS : Blocks.CYAN_WOOL;
        });
        spire(cx, cz, top + 1, 2, 15, ModBlocks.MIRECAP.get());
        for (int px : new int[] {-3, 3}) for (int pz : new int[] {-3, 3}) fill(cx + px, top + 1, cz + pz, cx + px, top + 4, cz + pz, Blocks.DEEPSLATE_BRICK_WALL);
    }

    /** A pointed arch of old copper. Stands across the way along z, or along x. */
    private void arch(int cx, int cz, boolean acrossX, int half, int legs) {
        for (int d = -half; d <= half; d++) {
            int off = Math.abs(d), top = TERRACE + legs + (int) Math.round((half - off) * 1.25);
            for (int k = 0; k <= 1; k++) {
                int x = acrossX ? cx + k : cx + d, z = acrossX ? cz + d : cz + k;
                for (int y = TERRACE + 1; y <= top + 1; y++) {
                    boolean stone = off >= half - 1 ? y <= top : y >= top - 1 && y <= top || y == top + 1 && off == 0;
                    if (stone) set(x, y, z, off == half ? Blocks.DARK_PRISMARINE : teal(x, y, z));
                    else if (y <= top) set(x, y, z, Blocks.AIR);
                }
                if (off < half - 1) set(x, TERRACE, z, lime(x, TERRACE, z));
            }
        }
        set(cx, TERRACE + legs + (int) Math.round(half * 1.25) - 2, cz, ModBlocks.SPORE_LAMP.get());
        for (int side : new int[] {-1, 1}) spire(acrossX ? cx : cx + side * (half + 2), acrossX ? cz + side * (half + 2) : cz, TERRACE + 1, 1, legs + half + 5, ModBlocks.GLOWCAP.get());
    }

    /** A column as high as the cathedral's roof with a green fire on top. */
    private void torch(int cx, int cz) {
        int top = TERRACE + 28;
        round(cx, cz, TERRACE, TERRACE, 4.4, this::lime);
        round(cx, cz, TERRACE + 1, top, 2.3, (x, y, z) -> y % 9 == 0 ? Blocks.CHISELED_DEEPSLATE : Math.abs(x - cx) == 2 || Math.abs(z - cz) == 2 ? Blocks.POLISHED_DEEPSLATE : masonry(x, y, z));
        round(cx, cz, top + 1, top + 2, 3.6, (x, y, z) -> Blocks.DEEPSLATE_TILES);
        paint(cx - 4, top + 3, cz - 4, cx + 4, top + 14, cz + 4, (x, y, z) -> {
            double t = (y - top - 3) / 11.0, wide = 3 * (1 - t) * (0.75 + 0.5 * Math.sin(t * 7 + 0.6)) + 0.5;
            double d = Math.hypot(x - cx - Math.sin(t * 5) * 0.9, z - cz - Math.cos(t * 4) * 0.6);
            return d > wide ? null : d < wide * 0.55 ? Blocks.OCHRE_FROGLIGHT : roll(x, y, z) < 60 ? Blocks.VERDANT_FROGLIGHT : Blocks.LIME_CONCRETE;
        });
    }

    /** Taller than any that grow by themselves: they look over the arches from outside. */
    private void mushroom(int cx, int cz, int high) {
        round(cx, cz, -DEEP + 2, high, 5, (x, y, z) -> {
            double wide = 3.2 + 1.6 * Math.max(0, 1 - y / 12.0);
            return Math.hypot(x - cx, z - cz) < wide ? ModBlocks.FUNGAL_STEM.get() : null;
        });
        round(cx, cz, high, high + 12, 16.8, (x, y, z) -> {
            double d = Math.hypot(x - cx, z - cz) / 16.6, h = (y - high) / 11.5, out = d * d + h * h;
            if (out > 1) return null;
            if (y == high) return d > 0.9 ? ModBlocks.BLIGHTCAP.get() : Mth.frac(Math.atan2(z - cz, x - cx) / (2 * Math.PI) * 30) < 0.4 ? ModBlocks.CAP_GILLS.get() : ModBlocks.MIRECAP.get();
            return d * d * 1.25 + h * h * 1.4 < 0.8 ? null : ModBlocks.BLIGHTCAP.get();
        });
    }

    // ---------------------------------------------------------------- the cathedral
    private void cathedral(RandomSource random) {
        int floor = PODIUM;
        paint(-78, 0, -18, -47, floor, 18, (x, y, z) -> y == floor && Math.abs(z) < 11 && x < -51 ? Math.abs(z) < 2 ? Blocks.PURPLE_CONCRETE : (x + z & 1) == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES
                : y == 5 && (x == -47 || Math.abs(z) == 18) && Math.floorMod(x + z, 5) < 3 ? lime(x, y, z) : masonry(x, y, z));
        for (int k = 1; k <= 9; k++) { // the way up
            int x = -38 - k, y = TERRACE + (int) Math.round(k * 5 / 9.0);
            fill(x, y + 1, -6, x, y + 8, 6, Blocks.AIR);
            paint(x, TERRACE, -6, x, y, 6, (a, b, c) -> Math.abs(c) == 6 ? Blocks.POLISHED_DIORITE : b == y ? Blocks.DEEPSLATE_TILES : masonry(a, b, c));
        }
        // the nave
        paint(-76, floor + 1, -12, -50, 30, 12, (x, y, z) -> {
            boolean end = x >= -51 || x <= -75, wall = end || Math.abs(z) >= 11, window = !end && Math.floorMod(x, 6) < 3 && y > 11 && y < 23 - Math.abs(Math.floorMod(x, 6) - 1) * 2;
            if (y >= 29) return masonry(x, y, z);
            if (!wall) return Math.abs(z) == 7 && Math.floorMod(x, 6) == 4 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.AIR;
            return window ? Math.floorMod(x, 6) == 1 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS : masonry(x, y, z);
        });
        paint(-76, 31, -13, -50, 50, 13, (x, y, z) -> y <= 31 + (13 - Math.abs(z)) * 1.4 ? Math.abs(z) == 0 && y > 47 ? Blocks.DEEPSLATE_BRICK_WALL : Blocks.DEEPSLATE_TILES : null);
        for (int side : new int[] {-1, 1}) for (int x : new int[] {-56, -62, -68, -74}) {
            paint(x, floor + 1, side < 0 ? -17 : 13, x + 1, 27, side < 0 ? -13 : 17, (a, y, z) -> y <= 27 - (Math.abs(z) - 13) * 3 ? masonry(a, y, z) : null);
            if (x > -70) paint(x - 3, floor + 3, side * 13, x - 3, 24, side * 13, (a, y, z) -> Math.floorMod(y, 6) == 0 ? Blocks.DEEPSLATE_TILES : lime(a, y, z));
        }
        // the front: a gable with a round window above the purple gate
        paint(-49, floor + 1, -13, -48, 56, 13, (x, y, z) -> {
            int side = Math.abs(z);
            double edge = 32 + (13 - side) * 1.75;
            if (y > edge) return null;
            if (side <= 2 && y <= floor + 6 - side) return Blocks.AIR;
            if (side <= 4 && y <= floor + 10 - side) return x == -48 && (side == 4 || y >= floor + 9 - side) ? Blocks.CRYING_OBSIDIAN : side == 3 ? Blocks.PURPLE_CONCRETE : Blocks.MAGENTA_STAINED_GLASS;
            double round = Math.hypot(z, y - 26);
            if (round < 4.6) return round < 1.2 ? Blocks.OCHRE_FROGLIGHT : round > 3.6 ? teal(x, y, z) : Mth.frac(Math.atan2(y - 26, z) / (2 * Math.PI) * 8) < 0.25 ? Blocks.DEEPSLATE_TILES : Blocks.MAGENTA_STAINED_GLASS;
            if (x == -48 && y > edge - 1.7 && (side & 1) == 0) return Blocks.OCHRE_FROGLIGHT;
            if (x == -48 && (side == 7 || side == 10) && y > 11 && y < 30 && y % 6 != 0) return side == 7 ? Blocks.PURPLE_STAINED_GLASS : lime(x, y, z);
            return masonry(x, y, z);
        });
        fill(-51, floor + 1, -2, -50, floor + 4, 2, Blocks.AIR); // the gate goes through the wall behind it
        paint(-51, 23, -2, -50, 29, 2, (x, y, z) -> Math.hypot(z, y - 26) < 2.6 ? Blocks.PEARLESCENT_FROGLIGHT : null);
        for (int side : new int[] {-1, 1}) spire(-52, side * 15, floor + 1, 3, 46, Blocks.CRYING_OBSIDIAN);
        spire(-64, 0, 46, 5, 32, Blocks.OCHRE_FROGLIGHT);
        // inside
        for (int x : new int[] {-56, -63, -70}) {
            fill(x, 21, 0, x, 28, 0, Blocks.CHAIN);
            set(x, 20, 0, Blocks.OCHRE_FROGLIGHT);
        }
        paint(-74, floor + 1, -4, -71, floor + 1, 4, (x, y, z) -> x == -71 || Math.abs(z) == 4 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.PURPLE_CONCRETE);
        for (int side : new int[] {-1, 1}) {
            fill(-74, floor + 1, side * 6, -74, floor + 5, side * 6, Blocks.CHISELED_DEEPSLATE);
            set(-74, floor + 6, side * 6, ModBlocks.SPORE_LAMP.get());
            chest(random, -72, floor + 1, side * 9, LOOT_FUNGAL);
            guard(ModEntities.MYCONID.get(), -62, floor + 1, side * 3);
        }
        chest(random, -73, floor + 2, 0, LOOT_FUNGAL_HOARD);
    }

    /** From the gate to the land outside, never more than one block at a time. */
    private void road() {
        for (int i = 0; i <= ROAD; i++) {
            int x = 76 + i, y = TERRACE + Math.round((gate - TERRACE) * i / (float) ROAD);
            if (i > 2) fill(x, y + 1, -4, x, y + 9, 4, Blocks.AIR);
            paint(x, y, -4, x, y, 4, (a, b, c) -> Math.abs(c) == 4 ? Blocks.POLISHED_BLACKSTONE_BRICKS : c == 0 && a % 4 == 0 ? lime(a, b, c) : pave(a, c, Math.hypot(a, c), 0));
            for (int z = -4; z <= 4; z++) foundation(x, y - 1, z, DEEP - 12, Blocks.DEEPSLATE_BRICKS);
        }
    }
}