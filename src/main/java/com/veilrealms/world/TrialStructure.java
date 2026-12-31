package com.veilrealms.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.Veilrealms;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/** Finds an open and fairly even place for the proving ground of its world, or for the camp of its traveler. */
public class TrialStructure extends Structure {
    public static final MapCodec<TrialStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i), TrialWorld.CODEC.fieldOf("world").forGetter(s -> s.world), Codec.BOOL.optionalFieldOf("camp", false).forGetter(s -> s.camp)).apply(i, TrialStructure::new));
    private static final int NONE = Integer.MIN_VALUE, STEP = 7, TRIES = 9, APART = 14, MAX_UNEVEN = 8, CRYPT = 9;

    private final TrialWorld world;
    private final boolean camp;

    public TrialStructure(StructureSettings settings, TrialWorld world, boolean camp) {
        super(settings);
        this.world = world;
        this.camp = camp;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos chunk = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        if (world == TrialWorld.MOONLIT && cryptNear(context)) return Optional.empty();
        for (int i = 0; i < TRIES; i++) {
            BlockPos middle = chunk.offset((i + 4) % 9 % 3 * APART - APART, 0, (i + 4) % 9 / 3 * APART - APART);
            int y = floor(context, middle);
            if (y == NONE) continue;
            BlockPos origin = middle.atY(y);
            return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(camp ? new CampPiece(world, origin, context.random().nextInt(4)) : new TrialPiece(world, origin, context.random().nextInt(4)))));
        }
        return Optional.empty();
    }

    /** A structure set can keep away from only one other, and for the court that is the lairs. */
    private static boolean cryptNear(GenerationContext context) {
        var crypts = context.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(Veilrealms.id("hollow_crypt"));
        if (crypts == null || !(crypts.placement() instanceof RandomSpreadStructurePlacement grid)) return false;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            ChunkPos crypt = grid.getPotentialStructureChunk(context.seed(), context.chunkPos().x + x * CRYPT, context.chunkPos().z + z * CRYPT);
            if (crypt.getChessboardDistance(context.chunkPos()) < CRYPT) return true;
        }
        return false;
    }

    private int floor(GenerationContext context, BlockPos middle) {
        return switch (world) {
            case NETHER -> cave(context, middle);
            case FROZEN -> none(CavernFloor.level(context, middle, 2 * STEP, STEP, MAX_UNEVEN), CavernFloor.NONE);
            case OVERWORLD, MOONLIT, FUNGAL -> {
                int y = none(SkyFloor.level(context, middle, 2 * STEP, STEP, MAX_UNEVEN), SkyFloor.NONE);
                yield y < context.chunkGenerator().getSeaLevel() + 1 ? NONE : y;
            }
            default -> none(SkyFloor.level(context, middle, 2 * STEP, STEP, MAX_UNEVEN), SkyFloor.NONE);
        };
    }

    private static int none(int y, int marker) {
        return y == marker ? NONE : y;
    }

    /** A high open cave above the lava. */
    private static int cave(GenerationContext context, BlockPos middle) {
        int floor = open(context, middle.getX(), middle.getZ());
        if (floor == NONE) return NONE;
        for (int i = 0; i < 4; i++) {
            int y = open(context, middle.getX() + (i % 2 * 2 - 1) * 9, middle.getZ() + (i / 2 * 2 - 1) * 9);
            if (y == NONE || Math.abs(y - floor) > 9) return NONE;
        }
        return floor;
    }

    private static int open(GenerationContext context, int x, int z) {
        NoiseColumn column = context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState());
        int air = 0;
        for (int y = 112; y > 34; y--) {
            if (column.getBlock(y).isAir()) air++;
            else if (air >= 12 && column.getBlock(y).getFluidState().isEmpty()) return y;
            else air = 0;
        }
        return NONE;
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.TRIAL.get();
    }
}