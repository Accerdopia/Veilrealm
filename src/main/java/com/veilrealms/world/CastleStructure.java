package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** The Pale Seer's castle. It needs fairly even ground, and its gate faces the side with the easiest way in. */
public class CastleStructure extends Structure {
    public static final MapCodec<CastleStructure> CODEC = simpleCodec(CastleStructure::new);
    private static final int MAX_SLOPE = 15, MAX_GATE_STEP = 8;

    public CastleStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos middle = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, sum = 0, count = 0;
        for (int x = -30; x <= 30; x += 15) for (int z = -30; z <= 30; z += 15) {
            int y = CavernStructure.height(context, middle.getX() + x, middle.getZ() + z);
            low = Math.min(low, y);
            high = Math.max(high, y);
            sum += y;
            count++;
        }
        if (high - low > MAX_SLOPE || low <= context.chunkGenerator().getSeaLevel()) return Optional.empty();
        int floor = Math.round((float) sum / count), turn = -1, gate = MAX_GATE_STEP + 1;
        for (int i = 0; i < 4; i++) {
            BlockPos p = BuiltPiece.toWorld(middle, i, CastlePiece.ROAD_END + 1, 0, 0);
            int step = CavernStructure.height(context, p.getX(), p.getZ()) - floor;
            if (Math.abs(step) < Math.abs(gate)) {
                gate = step;
                turn = i;
            }
        }
        if (turn < 0) return Optional.empty();
        BlockPos origin = middle.atY(floor);
        int way = turn, step = gate;
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new CastlePiece(origin, way, step))));
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.CASTLE.get();
    }
}
