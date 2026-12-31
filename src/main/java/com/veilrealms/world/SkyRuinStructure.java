package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** The small places of the Sky Islands: shrines of the wind, and ships that never came down. */
public class SkyRuinStructure extends Structure {
    public static final MapCodec<SkyRuinStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i), SkyRuinPiece.Kind.CODEC.fieldOf("kind").forGetter(s -> s.kind)).apply(i, SkyRuinStructure::new));

    private final SkyRuinPiece.Kind kind;

    public SkyRuinStructure(StructureSettings settings, SkyRuinPiece.Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos middle = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        int floor = SkyFloor.level(context, middle, kind == SkyRuinPiece.Kind.SHRINE ? 10 : 4, kind == SkyRuinPiece.Kind.SHRINE ? 5 : 4, 5);
        if (floor == SkyFloor.NONE) return Optional.empty();
        if (kind == SkyRuinPiece.Kind.SHIP) for (int x = -16; x <= 16; x += 8) for (int z = -16; z <= 16; z += 8) {
            if (SkyFloor.at(context, middle.getX() + x, middle.getZ() + z) > floor + 7) return Optional.empty(); // it would stick in the hill
        }
        BlockPos origin = middle.atY(floor);
        int turn = context.random().nextInt(4);
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new SkyRuinPiece(kind, origin, turn))));
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.SKY_RUIN.get();
    }
}
