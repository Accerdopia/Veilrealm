package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Pandea's home needs a wide place without steep hills, and dry land in front of its gate. */
public class BlightedCrownStructure extends Structure {
    public static final MapCodec<BlightedCrownStructure> CODEC = simpleCodec(BlightedCrownStructure::new);
    private static final int REACH = 80, STEP = 16, LOWEST = 64, MAX_FILL = BlightedCrownPiece.DEEP - 4, MAX_DIG = BlightedCrownPiece.CLEAR - 3, MAX_GATE_STEP = 11;

    public BlightedCrownStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos middle = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, sum = 0, count = 0;
        for (int x = -REACH; x <= REACH; x += STEP) for (int z = -REACH; z <= REACH; z += STEP) {
            if (Math.hypot(x, z) > REACH) continue;
            int y = SkyFloor.at(context, middle.getX() + x, middle.getZ() + z);
            low = Math.min(low, y);
            high = Math.max(high, y);
            if (high - low > MAX_FILL + MAX_DIG) return Optional.empty();
            sum += y;
            count++;
        }
        int floor = Math.max(LOWEST, Math.round((float) sum / count));
        if (floor - low > MAX_FILL || high - floor > MAX_DIG) return Optional.empty();
        int best = -1, least = MAX_GATE_STEP + 1, step = 0;
        for (int turn = 0; turn < 4; turn++) {
            BlockPos end = BuiltPiece.toWorld(middle, turn, BlightedCrownPiece.ROAD_END + 1, 0, 0);
            int y = SkyFloor.at(context, end.getX(), end.getZ());
            if (y < LOWEST - 2 || Math.abs(y - floor) >= least) continue;
            least = Math.abs(y - floor);
            best = turn;
            step = y - floor + BlightedCrownPiece.TERRACE;
        }
        if (best < 0) return Optional.empty();
        BlockPos origin = middle.atY(floor - BlightedCrownPiece.TERRACE); // the terrace is level with the land
        int turn = best, gate = step;
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new BlightedCrownPiece(origin, turn, gate))));
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.BLIGHTED_CROWN.get();
    }
}