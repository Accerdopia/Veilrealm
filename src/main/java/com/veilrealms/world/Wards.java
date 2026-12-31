package com.veilrealms.world;

import com.veilrealms.block.WardStoneBlock;
import java.util.List;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;

/** Finds the wards that belong to the same building as an altar or another ward. */
public final class Wards {
    private static Stream<BuiltPiece> pieces(ServerLevel level, BlockPos pos) {
        return level.structureManager().startsForStructure(new ChunkPos(pos), s -> true).stream()
                .filter(start -> start.getPieces().stream().anyMatch(p -> p.getBoundingBox().isInside(pos)))
                .flatMap(start -> start.getPieces().stream()).filter(p -> p instanceof BuiltPiece).map(p -> (BuiltPiece) p);
    }

    public static List<BlockPos> all(ServerLevel level, BlockPos pos) {
        return pieces(level, pos).flatMap(p -> p.wards().stream()).distinct().toList();
    }

    /** Those that are not broken yet. */
    public static List<BlockPos> standing(ServerLevel level, BlockPos pos) {
        return all(level, pos).stream().filter(p -> level.getBlockState(p).getBlock() instanceof WardStoneBlock && !level.getBlockState(p).getValue(WardStoneBlock.BROKEN)).toList();
    }

    @Nullable
    public static EntityType<? extends Mob> keeper(ServerLevel level, BlockPos ward) {
        return pieces(level, ward).filter(p -> p.wards().contains(ward)).map(BuiltPiece::keeperType).findFirst().orElse(null);
    }

    private Wards() {}
}