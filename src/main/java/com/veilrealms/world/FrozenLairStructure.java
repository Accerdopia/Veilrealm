package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Finds an open place between the pillars of the cavern for one of the four lairs. */
public class FrozenLairStructure extends Structure {
    public static final MapCodec<FrozenLairStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i), FrozenLairPiece.Kind.CODEC.fieldOf("kind").forGetter(s -> s.kind)).apply(i, FrozenLairStructure::new));

    private final FrozenLairPiece.Kind kind;

    public FrozenLairStructure(StructureSettings settings, FrozenLairPiece.Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos chunk = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        FortPiece.Site site = FortPiece.site(chunk, kind.radius, (x, z) -> CavernFloor.at(context, x, z), p -> CavernFloor.level(context, p, 40, 10, FrozenLairPiece.SLOPE + 4), context.heightAccessor().getMinBuildHeight(), true);
        if (site == null) return Optional.empty();
        FortPiece.Theme theme = switch (kind) {
            case CANOPY -> FortPiece.Theme.FROZEN_CANOPY;
            case SANCTUM -> FortPiece.Theme.RIME_SANCTUM;
            case HOLLOW -> FortPiece.Theme.YETI_HOLLOW;
            case GRAVES -> FortPiece.Theme.BLOODFROST_GRAVES;
        };
        return Optional.of(new GenerationStub(site.arena(), builder -> {
            builder.addPiece(new FrozenLairPiece(kind, site.arena(), site.turn()));
            builder.addPiece(FortPiece.of(theme, site.arena(), site.turn(), kind.radius));
        }));
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.FROZEN_LAIR.get();
    }
}