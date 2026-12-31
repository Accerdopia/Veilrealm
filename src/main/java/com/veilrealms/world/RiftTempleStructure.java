package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.veilrealms.registry.ModWorldgen;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** Void's home: an open gap between the islands for the arena, and an even shore for the temple at the other end of the bridge. */
public class RiftTempleStructure extends Structure {
    public static final MapCodec<RiftTempleStructure> CODEC = simpleCodec(RiftTempleStructure::new);
    /** The arena stands to the side of its chunk, because nothing may reach further than seven chunks from there: ponds and mushrooms ask the chunks beside them as well. */
    private static final int ASIDE = 39, SHORTEST = (int) RiftTemplePiece.ARENA + 18, LONGEST = 122, MAX_SLOPE = 7, MAX_GATE_STEP = 9;

    public RiftTempleStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos chunk = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        for (int turn = 0; turn < 4; turn++) {
            BlockPos arena = BuiltPiece.toWorld(chunk, turn, -ASIDE, 0, 0);
            int highest = highestLand(context, arena);
            if (highest == SkyFloor.NONE) continue;
            for (int road = SHORTEST; road <= LONGEST; road += 4) {
                int floor = shore(context, arena, turn, road);
                if (floor == SkyFloor.NONE || highest > floor + RiftTemplePiece.CLEAR) continue;
                BlockPos end = BuiltPiece.toWorld(arena, turn, road + RiftTemplePiece.HALL + RiftTemplePiece.RAMP + 1, 0, 0);
                int outside = SkyFloor.at(context, end.getX(), end.getZ());
                if (outside == SkyFloor.NONE || Math.abs(outside - floor) > MAX_GATE_STEP) continue;
                BlockPos origin = arena.atY(floor);
                int way = turn, length = road, gate = outside - floor;
                return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new RiftTemplePiece(origin, way, length, gate))));
            }
        }
        return Optional.empty();
    }

    /**
     * Nothing below the middle: whoever falls through the arena falls into the clouds, and the wind brings them back. Its rim may
     * bite into the islands around it, as long as it can cut away what stands above its floor.
     * @return the highest land it touches, or NONE if there is too much of it
     */
    private static int highestLand(GenerationContext context, BlockPos arena) {
        int highest = Integer.MIN_VALUE + 1, land = 0, count = 0;
        for (int ring = 0; ring <= 4; ring++) for (int i = 0; i < Math.max(1, ring * 6); i++) {
            double a = i * Math.PI / (3 * Math.max(1, ring)), far = ring * RiftTemplePiece.ARENA / 4;
            int y = SkyFloor.at(context, arena.getX() + (int) (Math.cos(a) * far), arena.getZ() + (int) (Math.sin(a) * far));
            count++;
            if (y == SkyFloor.NONE) continue;
            if (ring < 3 || ++land > 14) return SkyFloor.NONE;
            highest = Math.max(highest, y);
        }
        return highest;
    }
    private static int shore(GenerationContext context, BlockPos arena, int turn, int road) {
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, sum = 0, count = 0;
        for (int x : new int[] {2, 12, RiftTemplePiece.HALL}) for (int z : new int[] {0, -8, 8}) {
            BlockPos p = BuiltPiece.toWorld(arena, turn, road + x, 0, z);
            int y = SkyFloor.at(context, p.getX(), p.getZ());
            if (y == SkyFloor.NONE) return SkyFloor.NONE;
            low = Math.min(low, y);
            high = Math.max(high, y);
            if (high - low > MAX_SLOPE) return SkyFloor.NONE;
            sum += y;
            count++;
        }
        return Math.round((float) sum / count);
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.RIFT_TEMPLE.get();
    }
}
