package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * One room of the giant's halls. Local coordinates start at the room's corner: y 0 is the floor block and
 * y {@link #HEIGHT} the ceiling. Everything in here was made for somebody four blocks tall.
 */
public class GiantHallPiece extends BuiltPiece {
    static final int SIZE = 17, HEIGHT = 12, ARENA_SIZE = 51, ARENA_HEIGHT = 23;
    static final Stairwell WELL = new Stairwell(1, 1, SIZE - 2, 3);
    private static final int CHASM_DEPTH = 7, PAVILION = 11, APRON = 6, MID = SIZE / 2, LAST = SIZE - 1;

    public enum Kind { START, GATE, BEDROOM, TABLE, FORGE, STATUES, CHASM, NEST, PILLARS, ARENA }

    private final Kind kind;
    /** Bit (1 << direction.get2DDataValue()) set = open doorway on that side, in local directions. */
    private final int doors;
    /** START only: flights of stairs up to the surface. */
    private final int flights;

    public GiantHallPiece(Kind kind, BlockPos origin, int turn, int doors, int flights) {
        super(ModWorldgen.GIANT_HALL_PIECE.get(), origin, turn, bounds(kind, flights));
        this.kind = kind;
        this.doors = doors;
        this.flights = flights;
    }

    public GiantHallPiece(CompoundTag tag) {
        super(ModWorldgen.GIANT_HALL_PIECE.get(), tag);
        this.kind = Kind.valueOf(tag.getString("Kind"));
        this.doors = tag.getInt("Doors");
        this.flights = tag.getInt("Flights");
    }

    private static BoundingBox bounds(Kind kind, int flights) {
        return switch (kind) {
            case ARENA -> new BoundingBox(0, 0, 0, ARENA_SIZE - 1, ARENA_HEIGHT, ARENA_SIZE - 1);
            case START -> new BoundingBox(-APRON, 0, -APRON, LAST + APRON, flights * WELL.rise() + PAVILION, LAST + APRON);
            case CHASM -> new BoundingBox(0, -CHASM_DEPTH, 0, LAST, HEIGHT, LAST);
            default -> new BoundingBox(0, 0, 0, LAST, HEIGHT, LAST);
        };
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Kind", kind.name());
        tag.putInt("Doors", doors);
        tag.putInt("Flights", flights);
    }

    @Override
    protected Block masonry(int x, int y, int z) {
        int r = roll(x, y, z);
        return r < 14 ? Blocks.POLISHED_TUFF : r < 22 ? Blocks.CRACKED_DEEPSLATE_BRICKS : r < 27 ? Blocks.MOSSY_STONE_BRICKS : Blocks.TUFF_BRICKS;
    }

    // ---------------------------------------------------------------- building
    @Override
    protected void build(RandomSource random) {
        if (kind == Kind.ARENA) {
            arena();
            return;
        }
        shell();
        switch (kind) {
            case START -> start();
            case GATE -> gate(random);
            case BEDROOM -> bedroom(random);
            case TABLE -> table(random);
            case FORGE -> forge(random);
            case STATUES -> statues(random);
            case CHASM -> chasm();
            case NEST -> nest(random);
            case PILLARS -> {
                for (int x : new int[] {4, 11}) for (int z : new int[] {4, 11}) pillar(x, z, HEIGHT - 1);
                chest(random, 1, 1, 15, LOOT_COMMON);
                guard(ModEntities.GRAVEBOUND_KNIGHT.get(), MID, 1, 4);
                guard(ModEntities.SHADE.get(), MID, 1, 12);
            }
            default -> { }
        }
    }

    private void shell() {
        masonry(0, 0, 0, LAST, HEIGHT, LAST);
        fill(1, 1, 1, LAST - 1, HEIGHT - 1, LAST - 1, Blocks.AIR);
        paint(1, 0, 1, LAST - 1, 0, LAST - 1, (x, y, z) -> x % 4 == 0 || z % 4 == 0 ? Blocks.DEEPSLATE_TILES : null); // slabs four blocks wide
        for (int x : new int[] {4, 12}) for (int z : new int[] {4, 12}) set(x, HEIGHT, z, ModBlocks.MOON_LAMP.get());
        for (int x : new int[] {1, 15}) for (int z : new int[] {1, 15}) set(x, 5, z, ModBlocks.MOON_LAMP.get());
        for (Direction d : Direction.Plane.HORIZONTAL) if ((doors & 1 << d.get2DDataValue()) != 0) doorway(d);
    }

    private void doorway(Direction d) {
        switch (d) {
            case NORTH -> fill(MID - 2, 1, 0, MID + 2, 7, 0, Blocks.AIR);
            case SOUTH -> fill(MID - 2, 1, LAST, MID + 2, 7, LAST, Blocks.AIR);
            case WEST -> fill(0, 1, MID - 2, 0, 7, MID + 2, Blocks.AIR);
            default -> fill(LAST, 1, MID - 2, LAST, 7, MID + 2, Blocks.AIR);
        }
    }

    /** Two blocks thick. */
    private void pillar(int x, int z, int top) {
        paint(x, 1, z, x + 1, top, z + 1, (px, y, pz) -> y == 1 || y == top || y % 5 == 0 ? Blocks.CHISELED_TUFF_BRICKS : Blocks.POLISHED_TUFF);
    }

    /** An open shaft with stairs along its walls, below a ring of standing stones. */
    private void start() {
        int top = flights * WELL.rise();
        paint(0, HEIGHT, 0, LAST, top, LAST, (x, y, z) -> x == 0 || x == LAST || z == 0 || z == LAST ? y % 9 == 5 && (x == MID || z == MID) ? ModBlocks.MOON_LAMP.get() : masonry(x, y, z) : Blocks.AIR);
        fill(0, top + 1, 0, LAST, top + PAVILION, LAST, Blocks.AIR);
        stairs(WELL, flights, Blocks.TUFF_BRICK_STAIRS, null);
        // parapet, corner stones and the beams across them
        paint(0, top + 1, 0, LAST, top + 1, LAST, (x, y, z) -> x == 0 || x == LAST || z == 0 || z == LAST ? masonry(x, y, z) : null);
        for (int x : new int[] {-1, LAST - 1}) for (int z : new int[] {-1, LAST - 1}) {
            // outside of the shaft, so that no landing is blocked
            int px = x < 0 ? -2 : LAST + 1, pz = z < 0 ? -2 : LAST + 1;
            masonry(px, top - 2, pz, px + 1, top + 8, pz + 1);
            for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) foundation(px + dx, top - 3, pz + dz, 12, Blocks.TUFF_BRICKS);
            set(px, top + 4, pz, ModBlocks.MOON_LAMP.get());
            set(px + 1, top + 4, pz + 1, ModBlocks.MOON_LAMP.get());
        }
        paint(-2, top + 9, -2, LAST + 2, top + 10, LAST + 2, (x, y, z) -> {
            boolean beam = x < 0 || x > LAST || z < 0 || z > LAST;
            return beam && !(roll(x / 3, 1, z / 3) < 14) ? masonry(x, y, z) : null;
        });
        // the way out continues in the direction of the last flight
        for (int s = WELL.rise() + WELL.width(); s < WELL.rise() + WELL.width() + APRON; s++) for (int w = 0; w < WELL.width(); w++) {
            int[] p = WELL.at(flights - 1, s, w);
            masonry(p[0], top, p[1], p[0], top, p[1]);
            foundation(p[0], top - 1, p[1], 12, Blocks.TUFF_BRICKS);
            fill(p[0], top + 1, p[1], p[0], top + 5, p[1], Blocks.AIR);
        }
    }

    private void gate(RandomSource random) {
        doorway(Direction.EAST);
        for (int z : new int[] {4, 11}) pillar(12, z, HEIGHT - 1);
        // two stone fists hold the lintel
        for (int z : new int[] {4, 11}) {
            fill(13, 6, z, 15, 9, z + 1, Blocks.POLISHED_TUFF);
            set(12, 5, z, ModBlocks.MOON_LAMP.get());
        }
        chest(random, 1, 1, 1, LOOT_COMMON);
        guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 10, 1, MID - 2);
        guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 10, 1, MID + 2);
    }

    /** The room farthest from the stairs: a bed for a giant, with his savings on the night table. */
    private void bedroom(RandomSource random) {
        int head = (doors & 1 << Direction.NORTH.get2DDataValue()) != 0 ? 4 : 1; // not in front of the door
        fill(5, 1, head + 1, 10, 2, 13, Blocks.POLISHED_BLACKSTONE);
        fill(5, 3, head + 1, 10, 3, head + 4, Blocks.WHITE_WOOL);
        fill(5, 3, head + 5, 10, 3, 13, Blocks.CYAN_WOOL);
        fill(6, 4, head + 2, 9, 4, head + 3, Blocks.WHITE_WOOL);
        fill(5, 1, head, 10, 6, head, Blocks.POLISHED_TUFF);
        fill(12, 1, 2, 14, 3, 4, Blocks.POLISHED_BLACKSTONE);
        set(13, 4, 2, ModBlocks.MOON_LAMP.get());
        chest(random, 13, 4, 3, LOOT_HOARD);
        for (int y = 1; y <= 3; y++) set(13, y, 5, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 3, 1, 12);
        guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 13, 1, 12);
        guard(ModEntities.SHADE.get(), 3, 1, 5);
    }

    /** A table as high as a house. */
    private void table(RandomSource random) {
        for (int x : new int[] {5, 11}) for (int z : new int[] {5, 11}) fill(x, 1, z, x, 4, z, Blocks.POLISHED_BLACKSTONE);
        fill(4, 5, 4, 12, 5, 12, Blocks.POLISHED_BLACKSTONE);
        for (int y = 1; y <= 5; y++) set(4, y, 3, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        for (int y = 1; y <= 4; y++) set(4, y, 4, Blocks.POLISHED_BLACKSTONE);
        // a plate and a mug
        paint(8, 6, 8, 11, 6, 11, (x, y, z) -> x == 8 || x == 11 || z == 8 || z == 11 ? Blocks.QUARTZ_SLAB : null);
        chest(random, 9, 6, 9, LOOT_TREASURE);
        paint(5, 6, 9, 7, 8, 11, (x, y, z) -> x == 6 && z == 10 && y > 6 ? Blocks.WATER : Blocks.TUFF_BRICKS);
        guard(ModEntities.SHADE.get(), MID, 1, MID);
        guard(ModEntities.SHADE.get(), 10, 6, 6);
        // a stool
        fill(1, 1, 7, 2, 2, 9, Blocks.POLISHED_BLACKSTONE);
    }

    private void forge(RandomSource random) {
        // the hearth: magma behind a low wall
        fill(5, 1, 13, 11, 1, 15, Blocks.TUFF_BRICKS);
        fill(6, 1, 14, 10, 1, 15, Blocks.MAGMA_BLOCK);
        for (int x : new int[] {5, 11}) fill(x, 2, 14, x, 6, 15, Blocks.TUFF_BRICKS);
        fill(5, 7, 13, 11, HEIGHT - 1, 15, Blocks.TUFF_BRICKS);
        // the anvil
        fill(6, 1, 6, 9, 1, 9, Blocks.POLISHED_DEEPSLATE);
        fill(7, 2, 7, 8, 2, 8, Blocks.POLISHED_DEEPSLATE);
        fill(5, 3, 6, 10, 3, 9, Blocks.POLISHED_DEEPSLATE);
        set(1, 1, 3, Blocks.BLAST_FURNACE);
        set(1, 1, 13, Blocks.SMITHING_TABLE);
        chest(random, 1, 1, 14, LOOT_COMMON);
        chest(random, 15, 1, 2, LOOT_COMMON);
        guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 12, 1, 5);
    }

    /** Giants that never woke up. */
    private void statues(RandomSource random) {
        for (int i = 0; i < 4; i++) {
            int x = i % 2 == 0 ? 2 : 11, z = i < 2 ? 2 : 13;
            boolean broken = roll(i, 7, i) < 40;
            fill(x, 1, z, x, 3, z + 1, Blocks.POLISHED_TUFF);
            fill(x + 3, 1, z, x + 3, 3, z + 1, Blocks.POLISHED_TUFF);
            fill(x, 4, z, x + 3, 6, z + 1, Blocks.TUFF_BRICKS);
            if (broken) continue;
            fill(x + 1, 7, z, x + 2, 8, z + 1, Blocks.CHISELED_TUFF_BRICKS);
            if (roll(i, 8, i) < 60) set(x + 1, 7, z == 2 ? z + 1 : z, ModBlocks.MOON_LAMP.get());
        }
        chest(random, 15, 1, 7, LOOT_COMMON);
        guard(ModEntities.SHADE.get(), MID, 1, 5);
        guard(ModEntities.SHADE.get(), MID, 1, 11);
    }

    /** Bridges over a deep hole. Two ladders lead back up. */
    private void chasm() {
        masonry(0, -CHASM_DEPTH, 0, LAST, -1, LAST);
        fill(1, 1 - CHASM_DEPTH, 1, LAST - 1, 0, LAST - 1, Blocks.AIR);
        paint(1, 1 - CHASM_DEPTH, 1, LAST - 1, 1 - CHASM_DEPTH, LAST - 1, (x, y, z) -> roll(x, y, z) < 25 && x > 3 && x < 13 ? Blocks.POINTED_DRIPSTONE : null);
        // a cross of bridges, two or three blocks wide where stones have fallen out
        paint(1, -1, 1, LAST - 1, 0, LAST - 1, (x, y, z) -> {
            int off = Math.min(Math.abs(x - MID), Math.abs(z - MID));
            return off == 0 || off == 1 && roll(x, 0, z) < 75 || Math.max(Math.abs(x - MID), Math.abs(z - MID)) <= 2 ? masonry(x, y, z) : null;
        });
        for (int y = 1 - CHASM_DEPTH; y <= 0; y++) {
            set(1, y, MID - 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
            set(LAST - 1, y, MID + 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
        }
        masonry(1, 0, MID - 1, 1, 0, MID + 1);
        masonry(LAST - 1, 0, MID - 1, LAST - 1, 0, MID + 1);
        set(MID, 0, MID, ModBlocks.MOON_LAMP.get());
    }

    private void nest(RandomSource random) {
        paint(5, 1, 5, 11, 3, 11, (x, y, z) -> Math.max(Math.abs(x - MID), Math.abs(z - MID)) <= 4 - y ? masonry(x, y, z) : null);
        spawner(ModEntities.SHADE.get(), MID, 4, MID);
        chest(random, 2, 1, 2, LOOT_COMMON);
        chest(random, 14, 1, 14, LOOT_COMMON);
    }

    private void arena() {
        int end = ARENA_SIZE - 1, mid = ARENA_SIZE / 2;
        paint(0, 0, 0, end, ARENA_HEIGHT, end, (x, y, z) -> {
            double r = Math.hypot(x - mid, z - mid);
            // a round hall below a flat dome
            boolean open = y > 0 && r < 24 && y < ARENA_HEIGHT - Math.max(0, r - 10) * 0.55;
            if (open) return Blocks.AIR;
            if (r > 26) return null;
            if (y == 0 && r < 24) return Math.abs(r - 8) < 0.6 || Math.abs(r - 18) < 0.6 ? Blocks.CHISELED_TUFF_BRICKS : r < 8 ? Blocks.POLISHED_DEEPSLATE : roll(x, y, z) < 25 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES;
            return masonry(x, y, z);
        });
        fill(0, 1, mid - 2, 3, 7, mid + 2, Blocks.AIR);
        masonry(0, 0, mid - 2, 3, 0, mid + 2);
        for (int i = 0; i < 12; i++) {
            double a = (i + 0.5) * Math.PI / 6;
            int x = mid + (int) Math.round(Math.cos(a) * 20), z = mid + (int) Math.round(Math.sin(a) * 20);
            boolean broken = roll(i, 3, i) < 25;
            masonry(x - 1, 1, z - 1, x + 1, broken ? 5 + roll(i, 4, i) % 4 : 17, z + 1);
            for (int[] e : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                set(x + e[0], 4, z + e[1], ModBlocks.MOON_LAMP.get());
                if (!broken) set(x + e[0], 11, z + e[1], ModBlocks.MOON_LAMP.get());
            }
        }
        for (int i = 0; i < 6; i++) set(mid + (int) Math.round(Math.cos(i * Math.PI / 3) * 6), ARENA_HEIGHT, mid + (int) Math.round(Math.sin(i * Math.PI / 3) * 6), ModBlocks.MOON_LAMP.get());
        set(mid, 0, mid, Blocks.CHISELED_DEEPSLATE);
        set(mid, 1, mid, ModBlocks.COLOSSUS_HEARTSTONE.get());
    }
}
