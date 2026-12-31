package com.veilrealms.world;

import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The Seer's castle: a walled yard around one tall tower. Stairs climb along the tower's inner walls, three turrets
 * hang from its landings, and the fight takes place below the glass dome at the top.
 * The origin is the middle of the yard floor; the gate lies towards local +x.
 */
public class CastlePiece extends BuiltPiece {
    static final int ROAD_END = 38;
    private static final int YARD = 29, CORNER = 28, DEEP = 18;
    private static final Stairwell WELL = new Stairwell(-10, -10, 21, 4);
    private static final int FLIGHTS = 5, TOP = FLIGHTS * 13, DOME = TOP + 5, WIDE = 22;
    private static final double CROWN = WIDE + 0.5;

    /** Height of the ground at the end of the road, relative to the yard. */
    private final int gate;

    public CastlePiece(BlockPos origin, int turn, int gate) {
        super(ModWorldgen.CASTLE_PIECE.get(), origin, turn, new BoundingBox(-36, -DEEP, -36, ROAD_END, DOME + WIDE + 9, 36));
        this.gate = gate;
    }

    public CastlePiece(CompoundTag tag) {
        super(ModWorldgen.CASTLE_PIECE.get(), tag);
        this.gate = tag.getInt("Gate");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putInt("Gate", gate);
    }

    // ---------------------------------------------------------------- helpers

    private void cone(int cx, int cz, int y, double radius, double slope) {
        for (int i = 0; radius - i * slope > 0; i++) round(cx, cz, y + i, y + i, radius - i * slope, (a, b, c) -> roll(a, b, c) < 15 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES);
    }

    // ---------------------------------------------------------------- building
    @Override
    protected void build(RandomSource random) {
        yard();
        curtainWall(random);
        tower();
        for (int i = 0; i < 3; i++) turret(random, i);
        crown();
        contents(random);
    }

    private void yard() {
        fill(-YARD, 1, -YARD, YARD, 28, YARD, Blocks.AIR);
        // paved all over: on soil, trees would grow here later
        paint(-YARD, 0, -YARD, YARD, 0, YARD, (x, y, z) -> {
            if (Math.abs(z) <= 2 && x > 0) return roll(x, y, z) < 20 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES;
            int r = roll(x, y, z);
            return r < 12 ? Blocks.GRAVEL : r < 20 ? Blocks.COBBLED_DEEPSLATE : masonry(x, y, z);
        });
        for (int x = -YARD; x <= YARD; x++) for (int z = -YARD; z <= YARD; z++) foundation(x, -1, z, DEEP - 1, ModBlocks.MOONSTONE_BRICKS.get());
        for (int x = -20; x <= 20; x += 8) for (int z : new int[] {-20, 20}) {
            for (int[] p : new int[][] {{x, z}, {z, x}}) {
                if (Math.abs(p[1]) < 4 && p[0] > 0) continue;
                masonry(p[0], 1, p[1], p[0], 1, p[1]);
                fill(p[0], 2, p[1], p[0], 3, p[1], ModBlocks.MOONSTONE_BRICK_WALL.get());
                set(p[0], 4, p[1], ModBlocks.MOON_LAMP.get());
            }
        }
    }

    private void curtainWall(RandomSource random) {
        paint(-YARD, 1, -YARD, YARD, 10, YARD, (x, y, z) -> {
            int out = Math.max(Math.abs(x), Math.abs(z));
            if (out < YARD - 2) return null;
            if (y <= 8) return y == 8 ? Blocks.POLISHED_DEEPSLATE : masonry(x, y, z);
            return out == YARD && Math.floorMod(x + z, 4) < 2 ? masonry(x, y, z) : null;
        });
        for (int cx : new int[] {-CORNER, CORNER}) for (int cz : new int[] {-CORNER, CORNER}) {
            for (int x = cx - 6; x <= cx + 6; x++) for (int z = cz - 6; z <= cz + 6; z++) if (Math.hypot(x - cx, z - cz) < 5.6) foundation(x, -1, z, DEEP - 1, ModBlocks.MOONSTONE_BRICKS.get());
            round(cx, cz, 0, 16, 5.6, (x, y, z) -> y > 0 && y != 7 && y < 16 && Math.hypot(x - cx, z - cz) < 4.4 ? Blocks.AIR : masonry(x, y, z));
            round(cx, cz, 10, 12, 5.6, (x, y, z) -> (x == cx || z == cz) && Math.hypot(x - cx, z - cz) >= 4.4 ? Blocks.LIGHT_BLUE_STAINED_GLASS : null);
            cone(cx, cz, 17, 6.8, 0.6);
            // the door opens towards the yard, diagonally
            paint(-26, 1, -26, 26, 3, 26, (x, y, z) -> x * cx > 0 && z * cz > 0 && Math.min(Math.abs(x), Math.abs(z)) >= 22 && Math.abs(Math.abs(x) - Math.abs(z)) <= 1 ? Blocks.AIR : null);
            set(cx, 7, cz, ModBlocks.MOON_LAMP.get());
        }
        chest(random, -CORNER - 2, 1, -CORNER, LOOT_COMMON);
        chest(random, CORNER + 2, 1, -CORNER, LOOT_COMMON);
        // gatehouse and the road down (or up) to the ground outside
        for (int z : new int[] {-7, 7}) {
            round(CORNER, z, 0, 14, 4.2, this::masonry);
            for (int x = CORNER - 4; x <= CORNER + 4; x++) for (int dz = -4; dz <= 4; dz++) if (Math.hypot(x - CORNER, dz) < 4.2) foundation(x, -1, z + dz, DEEP - 1, ModBlocks.MOONSTONE_BRICKS.get());
            cone(CORNER, z, 15, 5.2, 0.6);
        }
        masonry(CORNER - 1, 6, -3, CORNER + 1, 11, 3);
        for (int z = -3; z <= 3; z += 2) masonry(CORNER + 1, 12, z, CORNER + 1, 12, z);
        fill(YARD - 3, 1, -2, YARD + 3, 5, 2, Blocks.AIR);
        for (int x = YARD + 1; x <= ROAD_END; x++) {
            int y = Math.round(gate * (x - YARD) / (float) (ROAD_END - YARD));
            for (int z = -3; z <= 3; z++) {
                if (Math.abs(z) == 3 && x <= YARD + 4) continue; // the gate towers stand here
                set(x, y, z, Math.abs(z) == 3 ? ModBlocks.MOONSTONE_BRICKS.get() : Blocks.DEEPSLATE_TILES);
                foundation(x, y - 1, z, DEEP + y - 1, ModBlocks.MOONSTONE_BRICKS.get());
                fill(x, y + 1, z, x, y + (Math.abs(z) == 3 ? 8 : 6), z, Blocks.AIR);
            }
        }
        for (int z : new int[] {-3, 3}) set(CORNER + 2, 7, z, ModBlocks.MOON_LAMP.get());
    }

    private void tower() {
        paint(-12, 0, -12, 12, TOP - 2, 12, (x, y, z) -> {
            int ax = Math.abs(x), az = Math.abs(z), out = Math.max(ax, az);
            if (out == 12) return ax >= 10 && az >= 10 ? masonry(x, y, z) : y > 0 && y % 13 == 0 ? Blocks.POLISHED_DEEPSLATE : null; // buttresses and ledges
            if (out == 11) return Math.min(ax, az) % 5 == 3 && y % 13 >= 5 && y % 13 <= 8 ? Blocks.LIGHT_BLUE_STAINED_GLASS : masonry(x, y, z);
            if (y > 0) return Blocks.AIR;
            return (ax + az) % 4 < 2 ? Blocks.POLISHED_DEEPSLATE : ModBlocks.MOONSTONE_BRICKS.get();
        });
        fill(10, 1, -1, 12, 4, 1, Blocks.AIR);
        for (int z : new int[] {-2, 2}) set(12, 3, z, ModBlocks.MOON_LAMP.get());
        stairs(WELL, FLIGHTS, ModBlocks.MOONSTONE_BRICK_STAIRS.get(), ModBlocks.MOONSTONE_BRICK_WALL.get());
        // chandeliers on one long chain
        fill(0, 12, 0, 0, TOP - 2, 0, Blocks.CHAIN);
        for (int y = 12; y < TOP - 6; y += 13) {
            int level = y;
            paint(-2, y, -2, 2, y, 2, (x, py, z) -> Math.abs(x) + Math.abs(z) == 2 && (x == 0 || z == 0) ? ModBlocks.MOON_LAMP.get() : Math.abs(x) + Math.abs(z) < 2 ? Blocks.POLISHED_DEEPSLATE : null);
            set(0, level - 1, 0, ModBlocks.MOON_LAMP.get());
        }
    }

    /** Two rooms, one above the other, hanging from the landing at the end of a flight. */
    private void turret(RandomSource random, int flight) {
        int base = (flight + 1) * WELL.rise(), wall = WELL.rise() + WELL.width();
        int[] c = WELL.at(flight, wall + 11, 1);
        int cx = c[0], cz = c[1];
        for (int i = 1; i <= 7; i++) round(cx, cz, base - i, base - i, 6.4 - i * 0.85, this::masonry);
        round(cx, cz, base, base + 13, 6.4, (x, y, z) -> {
            boolean shell = Math.hypot(x - cx, z - cz) >= 5.3;
            int h = y - base;
            if (shell) return (x == cx || z == cz) && (h == 3 || h == 4 || h == 9 || h == 10) ? Blocks.LIGHT_BLUE_STAINED_GLASS : masonry(x, y, z);
            return h == 0 || h == 6 || h >= 12 ? masonry(x, y, z) : Blocks.AIR;
        });
        cone(cx, cz, base + 14, 7.4, 0.62);
        // the bridge and both doors
        for (int s = wall; s <= wall + 6; s++) for (int w = -1; w <= 3; w++) {
            int[] p = WELL.at(flight, s, w);
            boolean side = w == -1 || w == 3;
            if (s > wall && s < wall + 6) masonry(p[0], base - 1, p[1], p[0], base, p[1]);
            if (!side) {
                set(p[0], base, p[1], Blocks.POLISHED_DEEPSLATE);
                fill(p[0], base + 1, p[1], p[0], base + 3, p[1], Blocks.AIR);
            } else if (s > wall + 1 && s < wall + 5) {
                set(p[0], base + 1, p[1], ModBlocks.MOONSTONE_BRICK_WALL.get());
            }
        }
        fill(cx, base + 1, cz, cx, base + 6, cz, ModBlocks.CHISELED_MOONSTONE.get());
        for (int y = base + 1; y <= base + 6; y++) set(cx + 1, y, cz, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
        set(cx, base + 12, cz, ModBlocks.MOON_LAMP.get());
        for (int x : new int[] {-3, 3}) for (int z : new int[] {-3, 3}) set(cx + x, base + 6, cz + z, ModBlocks.MOON_LAMP.get());
        switch (flight) {
            case 0 -> { // library
                round(cx, cz, base + 7, base + 9, 5.3, (x, y, z) -> Math.hypot(x - cx, z - cz) >= 4.2 && x != cx && z != cz ? roll(x, y, z) < 10 ? Blocks.COBWEB : Blocks.BOOKSHELF : null);
                set(cx - 2, base + 7, cz, Blocks.LECTERN);
                chest(random, cx, base + 7, cz + 2, LOOT_LIBRARY);
                guard(ModEntities.SHADE.get(), cx - 2, base + 7, cz - 2);
                guard(ModEntities.SHADE.get(), cx + 3, base + 1, cz + 2);
            }
            case 1 -> { // guard room
                spawner(EntityType.SKELETON, cx - 2, base + 7, cz);
                chest(random, cx, base + 7, cz + 3, LOOT_COMMON);
                chest(random, cx, base + 7, cz - 3, LOOT_COMMON);
            }
            default -> { // treasury
                chest(random, cx, base + 7, cz + 3, LOOT_HOARD);
                chest(random, cx, base + 7, cz - 3, LOOT_LIBRARY);
                guard(ModEntities.GRAVEBOUND_KNIGHT.get(), cx - 2, base + 7, cz);
                guard(ModEntities.GRAVEBOUND_KNIGHT.get(), cx + 3, base + 1, cz + 2);
            }
        }
    }

    /** The round hall at the top, wider than the tower that carries it. */
    private void crown() {
        for (int i = 0; i < 10; i++) round(0, 0, TOP - 11 + i, TOP - 11 + i, CROWN - 10 + i, (x, y, z) -> Math.max(Math.abs(x), Math.abs(z)) > 11 ? masonry(x, y, z) : null);
        round(0, 0, TOP - 1, TOP, CROWN, (x, y, z) -> {
            if (inStairs(x, z)) return null;
            double r = Math.hypot(x, z);
            if (y < TOP) return masonry(x, y, z);
            return r < 2.6 ? ModBlocks.CHISELED_MOONSTONE.get() : Math.abs(r - 6) < 0.6 || Math.abs(r - 17) < 0.6 ? Blocks.CRYING_OBSIDIAN : r < 6 ? Blocks.POLISHED_DEEPSLATE : masonry(x, y, z);
        });
        round(0, 0, TOP + 1, DOME + WIDE + 1, CROWN, (x, y, z) -> {
            double r = Math.hypot(x, z), d = y <= DOME ? r : Math.sqrt(r * r + (y - DOME) * (y - DOME));
            if (d >= CROWN) return null;
            if (d < CROWN - 1.2) return Blocks.AIR;
            boolean rib = Math.min(Math.abs(x), Math.abs(z)) == 0 || Math.abs(Math.abs(x) - Math.abs(z)) <= 1;
            if (y <= DOME) return !rib && y > TOP + 1 && y < DOME ? Blocks.LIGHT_BLUE_STAINED_GLASS : masonry(x, y, z);
            return rib || y > DOME + WIDE - 2 ? ModBlocks.MOONSTONE_BRICKS.get() : Blocks.LIGHT_BLUE_STAINED_GLASS;
        });
        for (int i = 0; i < 8; i++) {
            double a = (i + 0.5) * Math.PI / 4;
            set((int) Math.round(Math.cos(a) * (CROWN - 1.9)), DOME, (int) Math.round(Math.sin(a) * (CROWN - 1.9)), ModBlocks.MOON_LAMP.get());
        }
        // a railing around the stairs, or the fight would end on them
        for (int s = 7; s < WELL.rise(); s++) for (int w = 0; w < WELL.width(); w++) {
            if (s > 7 && w < WELL.width() - 1) continue;
            int[] p = WELL.at(FLIGHTS - 1, s, w);
            set(p[0], TOP + 1, p[1], ModBlocks.MOONSTONE_BRICK_WALL.get());
        }
        // shelves along the wall, away from the stairs
        round(0, 0, TOP + 1, TOP + 3, CROWN - 1.2, (x, y, z) -> Math.hypot(x, z) >= CROWN - 2.5 && (x > 2 || z > 2) && Math.abs(x) > 2 && Math.abs(z) > 2 ? Blocks.BOOKSHELF : null);
        fill(0, DOME + WIDE - 7, 0, 0, DOME + WIDE - 1, 0, Blocks.CHAIN);
        set(0, DOME + WIDE - 8, 0, ModBlocks.MOON_LAMP.get());
        fill(0, DOME + WIDE + 1, 0, 0, DOME + WIDE + 5, 0, ModBlocks.MOONSTONE_BRICK_WALL.get());
        set(0, DOME + WIDE + 6, 0, ModBlocks.MOON_LAMP.get());
        set(0, TOP + 1, 0, ModBlocks.SEEING_STONE.get());
    }

    /** Where the last flight comes up through the floor. */
    private static boolean inStairs(int x, int z) {
        for (int s = 8; s < WELL.rise(); s++) for (int w = 0; w < WELL.width() - 1; w++) {
            int[] p = WELL.at(FLIGHTS - 1, s, w);
            if (p[0] == x && p[1] == z) return true;
        }
        return false;
    }

    private void contents(RandomSource random) {
        round(0, 0, 1, 1, 2.3, (x, y, z) -> ModBlocks.MOONSTONE_BRICK_SLAB.get());
        spawner(ModEntities.SHADE.get(), 0, 1, 0);
        chest(random, 9, 1, 9, LOOT_COMMON);
        guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 6, 1, 4);
        guard(ModEntities.GRAVEBOUND_KNIGHT.get(), 6, 1, -4);
        for (int f = 0; f < 3; f++) {
            int[] p = WELL.at(f, WELL.rise() + 1, 1);
            guard(ModEntities.SHADE.get(), p[0], (f + 1) * WELL.rise() + 1, p[1]);
        }
        guard(ModEntities.SHADE.get(), 18, 1, 12);
        guard(ModEntities.SHADE.get(), -18, 1, -12);
    }
}
