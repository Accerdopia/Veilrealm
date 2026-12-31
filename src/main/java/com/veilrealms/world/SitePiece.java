package com.veilrealms.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/** A place with an even round floor in open land. */
abstract class SitePiece extends BuiltPiece {
    private final int reach, deep;

    protected SitePiece(StructurePieceType type, BlockPos origin, int turn, int reach, int deep, int high) {
        super(type, origin, turn, new BoundingBox(-reach, -deep, -reach, reach, high, reach));
        this.reach = reach;
        this.deep = deep;
    }

    protected SitePiece(StructurePieceType type, CompoundTag tag, int reach, int deep) {
        super(type, tag);
        this.reach = reach;
        this.deep = deep;
    }

    /** An even round floor. Around it the land is cut and filled so that one can walk in from every side. */
    protected final void ground(int radius, int high, Block below, Paint floor) {
        round(0, 0, 1, high, radius, (x, y, z) -> Blocks.AIR);
        paint(-reach, 1, -reach, reach, 12, reach, (x, y, z) -> {
            double d = Math.hypot(x, z);
            return d >= radius && d < radius + 8 && y > d - radius + 1 ? Blocks.AIR : null;
        });
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            double d = Math.hypot(x, z);
            if (d < radius) foundation(x, -1, z, deep - 1, below);
            else if (d < radius + 8) foundation(x, -(int) (d - radius), z, 4, below);
        }
        round(0, 0, 0, 0, radius, floor);
    }

    protected static BlockState log(Block block, Direction.Axis axis) {
        return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    protected static BlockState hanging(Block lantern) {
        return lantern.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    protected static int[] polar(double degrees, double r) {
        double a = Math.toRadians(degrees);
        return new int[] {(int) Math.round(Math.cos(a) * r), (int) Math.round(Math.sin(a) * r)};
    }
}
