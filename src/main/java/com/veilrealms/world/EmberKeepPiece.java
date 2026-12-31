package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The fortress that guards Jenivia's prison: frozen on the outside, burning inside. A ring of eight rooms surrounds a
 * round courtyard, where the stairs down to her begin (see {@link ExilePiece}). The gate (local +x) leads into room 0,
 * the only door of the courtyard is in room 4 on the far side, so both ways around pass three rooms.
 * The origin is the middle of the courtyard floor.
 */
public class EmberKeepPiece extends BuiltPiece {
    static final int ROAD_END = 54;
    private static final int DEEP = 24, ROOF = 9, SKY = 32, TOWER_AT = 41;
    private static final double ARENA = 24.5, INNER = 27.5, OUTER = 38.5, WALL = 41.5, MIDDLE = 33;

    /** Height of the ground at the end of the road, relative to the keep. */
    private final int gate;

    public EmberKeepPiece(BlockPos origin, int turn, int gate) {
        super(ModWorldgen.EMBER_KEEP_PIECE.get(), origin, turn, new BoundingBox(-48, -DEEP, -48, ROAD_END, SKY, 48));
        this.gate = gate;
    }

    public EmberKeepPiece(CompoundTag tag) {
        super(ModWorldgen.EMBER_KEEP_PIECE.get(), tag);
        this.gate = tag.getInt("Gate");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putInt("Gate", gate);
    }

    // ---------------------------------------------------------------- shapes
    private static double degrees(int x, int z) {
        return Math.toDegrees(Math.atan2(z, x));
    }

    /** Distance to the nearest of the eight walls between the rooms. */
    private static double toDivider(int x, int z) {
        double a = degrees(x, z), wall = Math.round((a - 22.5) / 45) * 45 + 22.5;
        return Math.abs(Math.hypot(x, z) * Math.sin(Math.toRadians(a - wall)));
    }

    /** Local x and z of a point in the ring of rooms. */
    private static int[] ring(double degrees, double radius) {
        double a = Math.toRadians(degrees);
        return new int[] {(int) Math.round(Math.cos(a) * radius), (int) Math.round(Math.sin(a) * radius)};
    }

    /** The burning inside. */
    @Override
    protected Block masonry(int x, int y, int z) {
        int r = roll(x, y, z);
        return r < 15 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : r < 21 ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS;
    }

    /** The frozen outside. */
    private Block rime(int x, int y, int z) {
        int r = roll(x, y, z);
        return r < 16 ? ModBlocks.CRACKED_RIMESTONE_BRICKS.get() : r < 28 ? Blocks.PACKED_ICE : ModBlocks.RIMESTONE_BRICKS.get();
    }

    // ---------------------------------------------------------------- building
    /** x, height of the floor and z of the three wards, then x and z of their keepers. */
    private static final int[][] WARDS = {{-29, 0, 20, -20, 27}, {-21, 0, -21, -26, -17}, {8, 0, -29, 3, -29}};

    @Override
    public java.util.List<net.minecraft.core.BlockPos> wards() {
        return java.util.Arrays.stream(WARDS).map(w -> at(w[0], w[1] + 3, w[2])).toList();
    }

    @Override
    public EntityType<? extends net.minecraft.world.entity.Mob> keeperType() {
        return ModEntities.FROST_GIANT.get();
    }

    @Override
    protected void build(RandomSource random) {
        int out = (int) Math.ceil(WALL) + 1;
        round(0, 0, 0, SKY, WALL + 1, (x, y, z) -> shell(x, y, z, Math.hypot(x, z)));
        for (int x = -out; x <= out; x++) for (int z = -out; z <= out; z++) if (Math.hypot(x, z) < WALL) foundation(x, -1, z, DEEP - 1, ModBlocks.RIMESTONE_BRICKS.get());
        towers();
        road();
        lights();
        rooms(random);
    }

    private Block shell(int x, int y, int z, double r) {
        if (r >= WALL) return y > 0 ? Blocks.AIR : null;
        if (y == 0) return r < ARENA ? arenaFloor(x, z, r) : r < INNER || r >= OUTER ? rime(x, y, z) : roll(x, 0, z) < 7 ? Blocks.MAGMA_BLOCK : masonry(x, y, z);
        if (r < ARENA) return Blocks.AIR;
        boolean battlement = Math.floorMod((int) Math.round(degrees(x, z) * r / 57.3), 4) < 2;
        if (r < INNER) {
            if (x < 0 && Math.abs(z) <= 2 && y <= 6) return Blocks.AIR; // the arena door
            // embers glow through the wall of the arena
            boolean window = Math.abs(Math.floorMod((int) Math.round(degrees(x, z) * 10), 150) - 75) < 26 && y >= 4 && y <= 8;
            if (window && r < ARENA + 1) return Blocks.ORANGE_STAINED_GLASS;
            if (window && r < ARENA + 2) return Blocks.SHROOMLIGHT;
            return y <= 12 ? masonry(x, y, z) : y == 13 && battlement ? masonry(x, y, z) : Blocks.AIR;
        }
        if (r < OUTER) {
            if (y == ROOF) return masonry(x, y, z);
            if (y > ROOF) return Blocks.AIR;
            boolean door = Math.abs(r - MIDDLE) < 1.8 && y <= 4;
            return toDivider(x, z) < 1 && !door ? masonry(x, y, z) : Blocks.AIR;
        }
        if (x > 0 && Math.abs(z) <= 2 && y <= 5) return Blocks.AIR; // the gate
        if (r < OUTER + 1 && y <= ROOF) return masonry(x, y, z); // seen from the rooms
        return y <= 13 ? rime(x, y, z) : y == 14 && battlement ? rime(x, y, z) : Blocks.AIR;
    }

    private Block arenaFloor(int x, int z, double r) {
        if (r < 3) return Blocks.CHISELED_POLISHED_BLACKSTONE;
        // glowing cracks: a ring and eight rays
        if (Math.abs(r - 17) < 0.6 || r > 9 && r < 16.5 && toDivider(x, z) < 0.7) return Blocks.MAGMA_BLOCK;
        if (Math.abs(r - 8) < 0.6 || r > ARENA - 1.5) return Blocks.GILDED_BLACKSTONE;
        return masonry(x, 0, z);
    }

    private void towers() {
        for (int i = 0; i < 8; i++) {
            int[] c = ring(22.5 + i * 45, TOWER_AT);
            for (int x = c[0] - 5; x <= c[0] + 5; x++) for (int z = c[1] - 5; z <= c[1] + 5; z++) {
                if (Math.hypot(x - c[0], z - c[1]) < 4.6 && Math.hypot(x, z) >= WALL) foundation(x, -1, z, DEEP - 1, ModBlocks.RIMESTONE_BRICKS.get());
            }
            round(c[0], c[1], 0, 19, 4.6, (x, y, z) -> Math.hypot(x, z) >= OUTER ? y == 17 && (x == c[0] || z == c[1]) ? ModBlocks.FROST_LAMP.get() : rime(x, y, z) : null);
            for (int k = 0; 5.8 - k * 0.55 > 0; k++) round(c[0], c[1], 20 + k, 20 + k, 5.8 - k * 0.55, (x, y, z) -> roll(x, y, z) < 40 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE);
        }
    }

    /** From the gate down (or up) to the ground outside. */
    private void road() {
        int from = (int) WALL;
        for (int x = from; x <= ROAD_END; x++) {
            int y = Math.round(gate * (x - from) / (float) (ROAD_END - from));
            for (int z = -3; z <= 3; z++) {
                set(x, y, z, Math.abs(z) == 3 ? ModBlocks.CHISELED_RIMESTONE.get() : rime(x, y, z));
                foundation(x, y - 1, z, DEEP + y - 1, ModBlocks.RIMESTONE_BRICKS.get());
                if (x > from || Math.abs(z) <= 2) fill(x, y + 1, z, x, y + 7, z, Blocks.AIR);
            }
            if (x > from + 1 && (x - from) % 4 == 0) for (int z : new int[] {-3, 3}) {
                set(x, y + 1, z, ModBlocks.RIMESTONE_BRICK_WALL.get());
                set(x, y + 2, z, ModBlocks.FROST_LAMP.get());
            }
        }
    }

    private void lights() {
        for (int i = 0; i < 24; i++) {
            if (i % 3 == 1) continue; // here stand the dividers
            int[] p = ring(i * 15 + 7.5, MIDDLE);
            set(p[0], ROOF, p[1], Blocks.SHROOMLIGHT);
        }
        for (int i = 0; i < 16; i++) {
            int[] p = ring(i * 22.5 + 11.25, 26);
            set(p[0], 13, p[1], Blocks.CAMPFIRE);
        }
    }

    // ---------------------------------------------------------------- contents
    private void rooms(RandomSource random) {
        for (int[] w : WARDS) wardStand(w[0], w[1], w[2], w[3], w[4], Blocks.GILDED_BLACKSTONE, ModBlocks.FROST_LAMP.get());
        for (int angle : new int[] {28, 62, 72, 118, 152, 172, 188, 208, 242, 256, 298, 332}) {
            int[] p = ring(angle, 31), q = ring(angle, 35);
            guard(angle % 4 == 0 ? ModEntities.RIMEBOUND.get() : EntityType.WITHER_SKELETON, p[0], 1, p[1]);
            if (angle % 3 != 0) guard(ModEntities.FROST_WRAITH.get(), q[0], 1, q[1]);
        }
        for (int i = 0; i < 6; i++) guard(EntityType.WITHER_SKELETON, ring(i * 60 + 30, 20)[0], 1, ring(i * 60 + 30, 20)[1]);
        // the jailers in the courtyard
        guard(ModEntities.FROST_GIANT.get(), 16, 1, 0);
        guard(ModEntities.RIMEBOUND.get(), 0, 1, 16);
        guard(ModEntities.RIMEBOUND.get(), 0, 1, -16);
        // 0: behind the gate
        guard(ModEntities.RIMEBOUND.get(), 33, 1, 5);
        guard(ModEntities.RIMEBOUND.get(), 33, 1, -5);
        // 1 and 7: barracks
        for (int side : new int[] {1, 7}) {
            int[] c = ring(side * 45, 34), a = ring(side * 45 + 10, 37), b = ring(side * 45 - 10, 37);
            spawner(ModEntities.RIMEBOUND.get(), c[0], 1, c[1]);
            chest(random, a[0], 1, a[1], LOOT_FROZEN);
            set(b[0], 1, b[1], Blocks.BARREL);
            set(b[0], 2, b[1], Blocks.BARREL);
        }
        // 2: the forge
        int[] c = ring(90, 33);
        round(c[0], c[1], 0, 0, 2.3, (x, y, z) -> Blocks.LAVA);
        round(c[0], c[1], -1, -1, 3.3, this::masonry);
        for (int[] p : new int[][] {ring(79, 36), ring(101, 36)}) set(p[0], 1, p[1], Blocks.BLAST_FURNACE);
        int[] anvil = ring(97, 30), box = ring(90, 37);
        set(anvil[0], 1, anvil[1], Blocks.ANVIL);
        chest(random, box[0], 1, box[1], LOOT_FROZEN);
        guard(EntityType.BLAZE, c[0] + 4, 2, c[1]);
        // 6: the hoard, and the giant who sleeps on it
        c = ring(270, 33);
        round(c[0], c[1], 1, 1, 3.4, (x, y, z) -> roll(x, y, z) < 25 ? Blocks.GOLD_BLOCK : roll(x, y, z) < 60 ? Blocks.RAW_GOLD_BLOCK : null);
        int[] hoard = ring(262, 36), second = ring(278, 36);
        chest(random, hoard[0], 1, hoard[1], LOOT_FROZEN_HOARD);
        chest(random, second[0], 1, second[1], LOOT_FROZEN);
        guard(ModEntities.FROST_GIANT.get(), c[0], 2, c[1]);
        // 3 and 5: fire on one side, ghosts on the other
        c = ring(135, 33);
        spawner(EntityType.BLAZE, c[0], 1, c[1]);
        int[] books = ring(225, 37);
        for (int i = -4; i <= 4; i++) {
            int[] p = ring(225 + i * 3, 37.4);
            if (Math.abs(i) > 0) for (int y = 1; y <= 3; y++) set(p[0], y, p[1], Blocks.BOOKSHELF);
        }
        chest(random, books[0], 1, books[1], LOOT_LIBRARY);
        guard(ModEntities.FROST_WRAITH.get(), ring(218, 33)[0], 1, ring(218, 33)[1]);
        guard(ModEntities.FROST_WRAITH.get(), ring(232, 33)[0], 1, ring(232, 33)[1]);
        // 4: a last chance to get ready
        int[] ready = ring(170, 36), brewing = ring(190, 36);
        chest(random, ready[0], 1, ready[1], LOOT_FROZEN);
        set(brewing[0], 1, brewing[1], Blocks.BREWING_STAND);
    }
}
