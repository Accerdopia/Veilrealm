package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Finds a wide place without steep hills for one of the lesser bosses of the Fungal Forest, with dry land in front of the way in. */
public class FungalLairStructure extends Structure {
    public static final MapCodec<FungalLairStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i), FungalLairPiece.Kind.CODEC.fieldOf("kind").forGetter(s -> s.kind)).apply(i, FungalLairStructure::new));
    /** The sea ends at 62. */
    private static final int DRY = 63, STEP = 12, MAX_UNEVEN = 14;

    private final FungalLairPiece.Kind kind;

    public FungalLairStructure(StructureSettings settings, FungalLairPiece.Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos chunk = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        FortPiece.Site site = FortPiece.site(chunk, kind.radius, (x, z) -> SkyFloor.at(context, x, z), p -> floor(context, p), DRY, true);
        if (site == null) return Optional.empty();
        BlockPos origin = site.arena().below(kind.rim);
        FortPiece.Theme theme = switch (kind) {
            case THEATRE -> FortPiece.Theme.PHANTOM_THEATRE;
            case MIRE -> FortPiece.Theme.ABYSSAL_MIRE;
            case SANCTUM -> FortPiece.Theme.SERPENT_SANCTUM;
            case CITADEL -> FortPiece.Theme.FORSAKEN_CITADEL;
        };
        return Optional.of(new GenerationStub(origin, builder -> {
            builder.addPiece(new FungalLairPiece(kind, origin, site.turn()));
            builder.addPiece(FortPiece.of(theme, site.arena(), site.turn(), kind.radius));
        }));
    }

    /** Average height of the land, or NONE if it is too uneven for the arena. */
    private int floor(GenerationContext context, BlockPos middle) {
        int reach = kind.radius, sum = 0, count = 0, low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int x = -reach; x <= reach; x += STEP) for (int z = -reach; z <= reach; z += STEP) {
            if (Math.hypot(x, z) > reach) continue;
            int y = SkyFloor.at(context, middle.getX() + x, middle.getZ() + z);
            low = Math.min(low, y);
            high = Math.max(high, y);
            if (high - low > 2 * MAX_UNEVEN) return SkyFloor.NONE;
            sum += y;
            count++;
        }
        int floor = Math.max(DRY + 1, Math.round((float) sum / count));
        return floor - low > MAX_UNEVEN || high - floor > MAX_UNEVEN ? SkyFloor.NONE : floor;
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.FUNGAL_LAIR.get();
    }
}
