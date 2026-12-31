package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Finds an island for one of the four lairs. Its middle has to be land; what is missing at the edges is built. */
public class SkyLairStructure extends Structure {
    public static final MapCodec<SkyLairStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i), SkyLairPiece.Kind.CODEC.fieldOf("kind").forGetter(s -> s.kind)).apply(i, SkyLairStructure::new));
    private static final int LOWEST = 50;

    private final SkyLairPiece.Kind kind;

    public SkyLairStructure(StructureSettings settings, SkyLairPiece.Kind kind) {
        super(settings);
        this.kind = kind;
    }

    /** The road of the fortress has to end on an island; the fortress itself may hang in the air. */
    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos chunk = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        FortPiece.Site site = FortPiece.site(chunk, kind.radius, (x, z) -> SkyFloor.at(context, x, z), p -> floor(context, p), LOWEST - 20, false);
        if (site == null) return Optional.empty();
        FortPiece.Theme theme = switch (kind) {
            case COVEN -> FortPiece.Theme.TEMPEST_COVEN;
            case CRATER -> FortPiece.Theme.INFERNO_CRATER;
            case ROOST -> FortPiece.Theme.STORM_ROOST;
            case CATHEDRAL -> FortPiece.Theme.FALLEN_CATHEDRAL;
        };
        return Optional.of(new GenerationStub(site.arena(), builder -> {
            builder.addPiece(new SkyLairPiece(kind, site.arena(), site.turn()));
            builder.addPiece(FortPiece.of(theme, site.arena(), site.turn(), kind.radius));
        }));
    }

    private static int floor(GenerationContext context, BlockPos middle) {
        int floor = SkyFloor.level(context, middle, 12, 6, 16);
        return floor < LOWEST || floor + SkyLairPiece.HIGH >= context.heightAccessor().getMaxBuildHeight() ? SkyFloor.NONE : floor;
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.SKY_LAIR.get();
    }
}