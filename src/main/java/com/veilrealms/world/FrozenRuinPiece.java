package com.veilrealms.world;

import com.mojang.serialization.Codec;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** A watchtower of three floors with a ladder, or the fireplace of the giants. The origin is the middle of the ground floor. */
public class FrozenRuinPiece extends BuiltPiece {
    public enum Kind implements StringRepresentable {
        TOWER, CAMP;

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Where the way in meets the ground outside. */
    static final int DOOR = 9;
    private static final int RADIUS = 12, DEEP = 12, STOREY = 7, FLOORS = 3;
    private static final double WALL = 6.6;

    private final Kind kind;

    public FrozenRuinPiece(Kind kind, BlockPos origin, int turn) {
        super(ModWorldgen.FROZEN_RUIN_PIECE.get(), origin, turn, new BoundingBox(-RADIUS, -DEEP, -RADIUS, RADIUS, STOREY * FLOORS + 3, RADIUS));
        this.kind = kind;
    }

    public FrozenRuinPiece(CompoundTag tag) {
        super(ModWorldgen.FROZEN_RUIN_PIECE.get(), tag);
        this.kind = Kind.valueOf(tag.getString("Kind"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        super.addAdditionalSaveData(context, tag);
        tag.putString("Kind", kind.name());
    }

    @Override
    protected Block masonry(int x, int y, int z) {
        int r = roll(x, y, z);
        return r < 25 ? ModBlocks.CRACKED_RIMESTONE_BRICKS.get() : r < 38 ? Blocks.PACKED_ICE : ModBlocks.RIMESTONE_BRICKS.get();
    }

    @Override
    protected void build(RandomSource random) {
        if (kind == Kind.TOWER) tower(random);
        else camp(random);
    }

    private void tower(RandomSource random) {
        int top = STOREY * FLOORS;
        round(0, 0, 0, top + 3, WALL, (x, y, z) -> {
            double r = Math.hypot(x, z);
            boolean floor = y % STOREY == 0 && y <= top;
            if (r < WALL - 1.1) return floor ? masonry(x, y, z) : Blocks.AIR;
            if (y > top) return y == top + 1 && roll(x, y, z) < 60 || y == top + 2 && roll(x, y, z) < 25 ? masonry(x, y, z) : Blocks.AIR; // broken off
            boolean window = (x == 0 || z == 0) && y > STOREY && (y % STOREY == 3 || y % STOREY == 4);
            return window ? Blocks.LIGHT_BLUE_STAINED_GLASS : masonry(x, y, z);
        });
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) if (Math.hypot(x, z) < WALL) foundation(x, -1, z, DEEP - 1, ModBlocks.RIMESTONE_BRICKS.get());
        // the door and a step outside
        fill(5, 1, -1, DOOR, 4, 1, Blocks.AIR);
        masonry(6, 0, -1, DOOR, 0, 1);
        for (int x = 7; x <= DOOR; x++) for (int z = -1; z <= 1; z++) foundation(x, -1, z, 6, ModBlocks.RIMESTONE_BRICKS.get());
        for (int z : new int[] {-2, 2}) set(7, 3, z, ModBlocks.FROST_LAMP.get());
        // the ladder on its pillar
        fill(0, 1, 0, 0, top, 0, ModBlocks.CHISELED_RIMESTONE.get());
        for (int y = 1; y <= top; y++) set(-1, y, 0, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
        for (int f = 0; f < FLOORS; f++) for (int z : new int[] {-3, 3}) set(3, (f + 1) * STOREY, z, ModBlocks.FROST_LAMP.get());

        spawner(ModEntities.RIMEBOUND.get(), 0, STOREY + 1, 4);
        chest(random, 0, 1, -4, LOOT_FROZEN);
        chest(random, 0, STOREY + 1, -4, LOOT_FROZEN);
        chest(random, 0, 2 * STOREY + 1, -4, LOOT_FROZEN);
        set(3, 2 * STOREY + 1, 0, Blocks.LECTERN);
        guard(ModEntities.RIMEBOUND.get(), 3, 1, 2);
        guard(ModEntities.FROST_WRAITH.get(), 3, 2 * STOREY + 1, 3);
        guard(ModEntities.FROST_WRAITH.get(), 3, top + 1, 2);
    }

    private void camp(RandomSource random) {
        round(0, 0, 1, 12, 10.5, (x, y, z) -> Blocks.AIR);
        round(0, 0, 0, 0, 10.5, (x, y, z) -> {
            double r = Math.hypot(x, z);
            return r < 1.8 ? Blocks.SOUL_SAND : r < 3 ? Blocks.COBBLED_DEEPSLATE : roll(x, y, z) < 30 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK;
        });
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) if (Math.hypot(x, z) < 10.5) foundation(x, -1, z, 8, ModBlocks.RIMESTONE.get());
        round(0, 0, 1, 1, 1.8, (x, y, z) -> Blocks.SOUL_FIRE);
        // ribs of something even bigger, bent over the fire place
        for (int side : new int[] {-1, 1}) for (int x = -6; x <= 6; x += 4) for (int i = 0; i <= 10; i++) {
            double a = i / 10.0 * Math.PI / 2;
            set(x, 1 + (int) Math.round(Math.sin(a) * 9), side * (int) Math.round(3 + Math.cos(a) * 6), Blocks.BONE_BLOCK);
        }
        fill(-9, 1, -2, -8, 1, 2, ModBlocks.FROSTPINE_LOG.get()); // a bench for giants
        chest(random, -8, 2, 0, LOOT_FROZEN_HOARD);
        chest(random, 5, 1, 5, LOOT_FROZEN);
        guard(ModEntities.FROST_GIANT.get(), 4, 1, 0);
        guard(ModEntities.FROST_GIANT.get(), -4, 1, 1);
    }
}
