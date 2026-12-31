package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** The Ember Keep, on fairly even ground between the pillars of the cavern, and Jenivia's prison far below it. */
public class EmberKeepStructure extends Structure {
    public static final MapCodec<EmberKeepStructure> CODEC = simpleCodec(EmberKeepStructure::new);
    /** The keep stands a little to the side of its chunk, because nothing may reach further than eight chunks from there. */
    private static final int ASIDE = 20;
    private static final int MAX_SLOPE = 22, MAX_GATE_STEP = 9, HIGHEST_FLOOR = 78;

    public EmberKeepStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos chunk = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ()), best = null;
        int bestTurn = 0, bestGate = MAX_GATE_STEP + 1;
        for (int turn = 0; turn < 4; turn++) {
            BlockPos middle = BuiltPiece.toWorld(chunk, turn, ASIDE, 0, 0), end = BuiltPiece.toWorld(middle, turn, EmberKeepPiece.ROAD_END + 1, 0, 0);
            int ground = CavernFloor.level(context, middle, 40, 10, MAX_SLOPE), outside = CavernFloor.at(context, end.getX(), end.getZ());
            if (ground == CavernFloor.NONE || ground > HIGHEST_FLOOR || outside == CavernFloor.NONE) continue;
            int floor = ExilePiece.FLOOR + Math.round((ground - ExilePiece.FLOOR) / (float) ExilePiece.FLIGHT) * ExilePiece.FLIGHT; // whole flights of stairs
            if (Math.abs(outside - floor) >= Math.abs(bestGate)) continue;
            best = middle.atY(floor);
            bestTurn = turn;
            bestGate = outside - floor;
        }
        if (best == null) return Optional.empty();
        BlockPos origin = best;
        int turn = bestTurn, gate = bestGate, drop = origin.getY() - ExilePiece.FLOOR;
        return Optional.of(new GenerationStub(origin, builder -> {
            builder.addPiece(new EmberKeepPiece(origin, turn, gate));
            builder.addPiece(new ExilePiece(BuiltPiece.toWorld(origin, turn, -ExilePiece.SHAFT, -drop, 0), turn, drop)); // cuts into the keep, so it comes second
        }));
    }
    @Override
    public StructureType<?> type() {
        return ModWorldgen.EMBER_KEEP.get();
    }
}
