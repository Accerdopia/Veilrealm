package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** The small places of the Frozen Underworld: watchtowers and the camps of the giants. */
public class FrozenRuinStructure extends Structure {
    public static final MapCodec<FrozenRuinStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i), FrozenRuinPiece.Kind.CODEC.fieldOf("kind").forGetter(s -> s.kind)).apply(i, FrozenRuinStructure::new));
    private static final int MAX_SLOPE = 5;

    private final FrozenRuinPiece.Kind kind;

    public FrozenRuinStructure(StructureSettings settings, FrozenRuinPiece.Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos middle = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        int floor = CavernFloor.level(context, middle, 8, 4, MAX_SLOPE);
        if (floor == CavernFloor.NONE) return Optional.empty();
        int turn = CavernFloor.easiestWay(context, middle, FrozenRuinPiece.DOOR, floor, 1);
        if (turn < 0) return Optional.empty();
        BlockPos origin = middle.atY(floor);
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new FrozenRuinPiece(kind, origin, turn))));
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.FROZEN_RUIN.get();
    }
}
