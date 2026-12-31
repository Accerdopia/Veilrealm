package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** A big boss cave. The structure starts at the mouth, so that the realm key leads to the way in. */
public class CavernStructure extends Structure {
    public static final MapCodec<CavernStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i), CavernPiece.Theme.CODEC.fieldOf("theme").forGetter(s -> s.theme)).apply(i, CavernStructure::new));
    private static final int MIN_DEPTH = 26, MAX_DEPTH = 42, LOWEST_FLOOR = -40, MAX_LEAD = 7;

    private final CavernPiece.Theme theme;

    public CavernStructure(StructureSettings settings, CavernPiece.Theme theme) {
        super(settings);
        this.theme = theme;
    }

    static int height(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        int surface = height(context, x, z);
        if (surface <= context.chunkGenerator().getSeaLevel()) return Optional.empty();
        int first = context.random().nextInt(4);
        for (int i = 0; i < 4; i++) {
            int turn = (first + i) % 4;
            BlockPos hall = BuiltPiece.toWorld(new BlockPos(x, 0, z), turn, -CavernPiece.MOUTH, 0, 0);
            BlockPos out = BuiltPiece.toWorld(new BlockPos(x, 0, z), turn, CavernPiece.END + 1 - CavernPiece.MOUTH, 0, 0);
            int lead = height(context, out.getX(), out.getZ()) - surface;
            if (Math.abs(lead) > MAX_LEAD) continue;
            // enough rock above the hall on all sides
            int lowest = height(context, hall.getX(), hall.getZ());
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4;
                lowest = Math.min(lowest, height(context, hall.getX() + (int) (Math.cos(a) * CavernPiece.HALL), hall.getZ() + (int) (Math.sin(a) * CavernPiece.HALL)));
            }
            int floor = Math.min(surface - MIN_DEPTH, lowest - CavernPiece.ROOF - 1);
            if (surface - floor > MAX_DEPTH || floor < LOWEST_FLOOR) continue;
            return Optional.of(new GenerationStub(new BlockPos(x, surface, z), builder -> builder.addPiece(new CavernPiece(theme, hall.atY(floor), turn, surface - floor, lead))));
        }
        return Optional.empty();
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.CAVERN.get();
    }
}
