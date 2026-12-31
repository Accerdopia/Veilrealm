package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** The small places of the Fungal Forest: overgrown mazes, and houses in mushrooms. */
public class FungalRuinStructure extends Structure {
    public static final MapCodec<FungalRuinStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i), FungalRuinPiece.Kind.CODEC.fieldOf("kind").forGetter(s -> s.kind)).apply(i, FungalRuinStructure::new));
    private static final int DRY = 63;

    private final FungalRuinPiece.Kind kind;

    public FungalRuinStructure(StructureSettings settings, FungalRuinPiece.Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos middle = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        boolean maze = kind == FungalRuinPiece.Kind.MAZE;
        int floor = SkyFloor.level(context, middle, maze ? 18 : 6, maze ? 9 : 6, maze ? 9 : 4);
        if (floor == SkyFloor.NONE || floor < DRY) return Optional.empty();
        for (int turn = 0; turn < 4; turn++) {
            BlockPos door = BuiltPiece.toWorld(middle, turn, kind.door, 0, 0);
            int outside = SkyFloor.at(context, door.getX(), door.getZ());
            if (outside < DRY || Math.abs(outside - floor) > 1) continue;
            BlockPos origin = middle.atY(floor);
            int way = turn;
            return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new FungalRuinPiece(kind, origin, way))));
        }
        return Optional.empty();
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.FUNGAL_RUIN.get();
    }
}