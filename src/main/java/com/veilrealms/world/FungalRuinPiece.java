package com.veilrealms.world;

import com.mojang.serialization.Codec;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** The door is at local +x. The origin is the floor in the middle. */
public class FungalRuinPiece extends BuiltPiece {
    public enum Kind implements StringRepresentable {
        /** A square maze around a small courtyard. */
        MAZE(20),
        /** Somebody lived in this mushroom. The bed is still made, and nothing waits inside. */
        HOUSE(8);

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        /** Local x of the first step outside. */
        final int door;

        Kind(int door) {
            this.door = door;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final int CELLS = 9, PITCH = 4, HALF = CELLS * PITCH / 2, LOFT = 8;

    private final Kind kind;
    private Maze maze;

    public FungalRuinPiece(Kind kind, BlockPos origin, int turn) {
        super(ModWorldgen.FUNGAL_RUIN_PIECE.get(), origin, turn, kind == Kind.MAZE ? new BoundingBox(-HALF, -12, -HALF, HALF + 1, 12, HALF) : new BoundingBox(-10, -10, -10, 10, LOFT + 9, 10));
        this.kind = kind;
    }

    public FungalRuinPiece(CompoundTag tag) {
        super(ModWorldgen.FUNGAL_RUIN_PIECE.get(), tag);
        this.kind = Kind.valueOf(tag.getString("Kind"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Kind", kind.name());
    }

    @Override
    protected Block masonry(int x, int y, int z) {
        return roll(x, y, z) < 30 ? ModBlocks.CRACKED_SPORESTONE_BRICKS.get() : ModBlocks.SPORESTONE_BRICKS.get();
    }

    @Override
    protected void build(RandomSource random) {
        if (kind == Kind.MAZE) maze(random);
        else house(random);
    }

    // ---------------------------------------------------------------- the maze
    private static boolean inCourt(int cell) {
        return cell >= 3 && cell <= 5;
    }

    private boolean isWall(int x, int z) {
        int i = (x + HALF) / PITCH, j = (z + HALF) / PITCH;
        boolean onX = (x + HALF) % PITCH == 0, onZ = (z + HALF) % PITCH == 0;
        if (onX && onZ) return !(i > 3 && i < 6 && j > 3 && j < 6);
        if (onX) return i == CELLS ? j != CELLS / 2 : i == 0 || !maze.east[i - 1][j] && !(i > 3 && i < 6 && inCourt(j));
        if (onZ) return j == 0 || j == CELLS || !maze.south[i][j - 1] && !(j > 3 && j < 6 && inCourt(i));
        return false;
    }

    private void maze(RandomSource random) {
        if (maze == null) maze = new Maze(CELLS, CELLS, false, origin.asLong(), CELLS - 1, CELLS / 2, 0.08);
        paint(-HALF, 1, -HALF, HALF, 11, HALF, (x, y, z) -> Blocks.AIR);
        paint(-HALF, 0, -HALF, HALF, 0, HALF, (x, y, z) -> roll(x, y, z) < 38 ? Blocks.MOSS_BLOCK : masonry(x, y, z));
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) foundation(x, -1, z, 11, ModBlocks.SPORESTONE_BRICKS.get());
        paint(-HALF, 1, -HALF, HALF, 5, HALF, (x, y, z) -> {
            if (!isWall(x, z) || y == 5 && roll(x, y, z) > 35) return null;
            int r = roll(x, y, z);
            return r < 34 ? Blocks.MOSS_BLOCK : r < 39 ? ModBlocks.GLOWCAP.get() : masonry(x, y, z);
        });
        for (int side : new int[] {-1, 1}) { // the gate
            fill(HALF, 1, side * 2, HALF, 6, side * 2, ModBlocks.CHISELED_SPORESTONE.get());
            set(HALF, 7, side * 2, ModBlocks.SPORE_LAMP.get());
        }
        for (int x : new int[] {-5, 5}) for (int z : new int[] {-5, 5}) {
            set(x, 1, z, ModBlocks.CHISELED_SPORESTONE.get());
            set(x, 2, z, ModBlocks.SPORE_LAMP.get());
        }
        List<int[]> cells = maze.hidden(5, (i, j) -> !(inCourt(i) && inCourt(j)));
        for (int k = 0; k < cells.size(); k++) {
            int x = cells.get(k)[0] * PITCH - HALF + 2, z = cells.get(k)[1] * PITCH - HALF + 2;
            if (k < 2) chest(random, x, 1, z, LOOT_FUNGAL);
            else guard(ModEntities.SPORELING.get(), x, 1, z);
        }
        chest(random, 0, 1, 0, LOOT_FUNGAL_HOARD);
        guard(ModEntities.MYCONID.get(), 3, 1, 1);
    }

    // ---------------------------------------------------------------- the house
    private void house(RandomSource random) {
        round(0, 0, 1, LOFT - 2, 7.5, (x, y, z) -> Blocks.AIR);
        round(0, 0, 0, 0, 5.6, (x, y, z) -> ModBlocks.FUNGAL_PLANKS.get());
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (Math.hypot(x, z) < 5.6) foundation(x, -1, z, 9, ModBlocks.SPORESTONE_BRICKS.get());
        masonry(6, 0, -1, 8, 0, 1);
        for (int x = 6; x <= 8; x++) for (int z = -1; z <= 1; z++) foundation(x, -1, z, 6, ModBlocks.SPORESTONE_BRICKS.get());
        fill(8, 1, -1, 8, 4, 1, Blocks.AIR);
        round(0, 0, 1, LOFT - 1, 5.6, (x, y, z) -> Math.hypot(x, z) < 3.7 || x > 0 && z == 0 && y < 3 ? Blocks.AIR : x == 0 && (y == 3 || y == 4) ? ModBlocks.CAP_GILLS.get() : ModBlocks.FUNGAL_STEM.get());
        paint(-10, LOFT - 1, -10, 10, LOFT + 8, 10, (x, y, z) -> {
            double r = Math.hypot(x, z), h = y - LOFT;
            if (h < 0) return r > 5.6 && r < 9.3 ? ModBlocks.CAP_GILLS.get() : null;
            if (r * r / 100 + h * h / 66 >= 1) return null;
            if (h == 0) return r < 8.6 ? ModBlocks.FUNGAL_PLANKS.get() : ModBlocks.ROSECAP.get();
            return r * r / 72 + h * h / 42 < 1 ? Blocks.AIR : ModBlocks.ROSECAP.get();
        });
        for (int y = 1; y <= LOFT; y++) set(-3, y, 0, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
        set(0, LOFT - 1, 0, ModBlocks.SPORE_LAMP.get());
        set(0, LOFT + 6, 0, ModBlocks.SPORE_LAMP.get());
        set(2, 1, -2, Blocks.CRAFTING_TABLE);
        set(1, 1, -3, Blocks.FURNACE.defaultBlockState().rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_180));
        set(2, 1, 2, Blocks.CAULDRON);
        chest(random, 0, 1, 3, LOOT_FUNGAL);
        // upstairs
        for (int z = -2; z <= 2; z++) for (int y = 1; y <= 2; y++) set(6, LOFT + y, z, Blocks.BOOKSHELF);
        set(4, LOFT + 1, -4, Blocks.BREWING_STAND);
        set(-2, LOFT + 1, -6, Blocks.POTTED_RED_MUSHROOM);
        set(1, LOFT + 1, 5, Blocks.GREEN_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST).setValue(BedBlock.PART, BedPart.FOOT));
        set(2, LOFT + 1, 5, Blocks.GREEN_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST).setValue(BedBlock.PART, BedPart.HEAD));
        chest(random, 1, LOFT + 1, -6, LOOT_FUNGAL);
    }
}