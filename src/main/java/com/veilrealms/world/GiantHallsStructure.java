package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.veilrealms.registry.ModWorldgen;
import com.veilrealms.world.GiantHallPiece.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

/**
 * The home of the stone giant: an open stairwell leads down to a maze of 4x3 giant-sized rooms and on to a round hall.
 * The maze itself is the one of the {@link HollowCryptStructure}. The structure starts at the stairwell.
 */
public class GiantHallsStructure extends Structure {
    public static final MapCodec<GiantHallsStructure> CODEC = simpleCodec(GiantHallsStructure::new);
    private static final int COLUMNS = HollowCryptStructure.COLUMNS, ROWS = HollowCryptStructure.ROWS, SIZE = GiantHallPiece.SIZE;
    private static final int START = HollowCryptStructure.index(0, 1), GATE = HollowCryptStructure.index(COLUMNS - 1, 1);
    private static final int MIN_FLIGHTS = 3, MAX_FLIGHTS = 7, LOWEST_FLOOR = -44;

    public GiantHallsStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        BlockPos middle = new BlockPos(context.chunkPos().getMiddleBlockX(), 0, context.chunkPos().getMiddleBlockZ());
        int first = context.random().nextInt(4);
        for (int i = 0; i < 4; i++) {
            int turn = (first + i) % 4;
            BlockPos corner = BuiltPiece.toWorld(middle, turn, -SIZE / 2, 0, -SIZE - SIZE / 2);
            int highestFloor = highestFloor(context, corner, turn);
            for (int flights = MIN_FLIGHTS; flights <= MAX_FLIGHTS; flights++) {
                int[] exit = GiantHallPiece.WELL.at(flights - 1, GiantHallPiece.WELL.rise() + GiantHallPiece.WELL.width() + 3, 1);
                BlockPos door = BuiltPiece.toWorld(corner, turn, exit[0], 0, SIZE + exit[1]);
                int surface = CavernStructure.height(context, door.getX(), door.getZ()), floor = surface - flights * GiantHallPiece.WELL.rise();
                if (surface <= context.chunkGenerator().getSeaLevel() || floor > highestFloor || floor < LOWEST_FLOOR) continue;
                int count = flights;
                return Optional.of(new GenerationStub(middle.atY(surface), builder -> addPieces(builder, corner.atY(floor), turn, count, context.random())));
            }
        }
        return Optional.empty();
    }

    /** Every room needs rock above its ceiling. */
    private static int highestFloor(GenerationContext context, BlockPos corner, int turn) {
        int highest = Integer.MAX_VALUE;
        for (int x = SIZE; x <= COLUMNS * SIZE + GiantHallPiece.ARENA_SIZE; x += 10) for (int z = 0; z <= ROWS * SIZE; z += 10) {
            BlockPos p = BuiltPiece.toWorld(corner, turn, x, 0, z);
            int room = x > COLUMNS * SIZE - 10 ? GiantHallPiece.ARENA_HEIGHT : GiantHallPiece.HEIGHT;
            highest = Math.min(highest, CavernStructure.height(context, p.getX(), p.getZ()) - room - 3);
        }
        return highest;
    }

    private static void addPieces(StructurePiecesBuilder builder, BlockPos corner, int turn, int flights, RandomSource random) {
        int[] doors = HollowCryptStructure.carveMaze(random);
        int[] distance = HollowCryptStructure.distances(doors);
        int bedroom = -1;
        for (int i = 0; i < doors.length; i++) if (i != START && i != GATE && (bedroom < 0 || distance[i] > distance[bedroom])) bedroom = i;
        List<Kind> pool = new ArrayList<>(List.of(Kind.TABLE, Kind.FORGE, Kind.STATUES, Kind.STATUES, Kind.CHASM, Kind.CHASM, Kind.NEST, Kind.NEST, Kind.PILLARS));
        Util.shuffle(pool, random);
        for (int i = 0, n = 0; i < doors.length; i++) {
            Kind kind = i == START ? Kind.START : i == GATE ? Kind.GATE : i == bedroom ? Kind.BEDROOM : pool.get(n++);
            BlockPos origin = BuiltPiece.toWorld(corner, turn, i % COLUMNS * SIZE, 0, i / COLUMNS * SIZE);
            builder.addPiece(new GiantHallPiece(kind, origin, turn, doors[i], kind == Kind.START ? flights : 0));
        }
        BlockPos arena = BuiltPiece.toWorld(corner, turn, COLUMNS * SIZE, 0, SIZE + SIZE / 2 - GiantHallPiece.ARENA_SIZE / 2);
        builder.addPiece(new GiantHallPiece(Kind.ARENA, arena, turn, 0, 0));
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.GIANT_HALLS.get();
    }
}
