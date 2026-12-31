package com.veilrealms.world;

import com.mojang.serialization.MapCodec;
import com.veilrealms.registry.ModWorldgen;
import com.veilrealms.world.CryptPiece.Kind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

/**
 * An underground maze of 4x3 rooms below a ruined tower. A random spanning tree connects the rooms,
 * so everything is reachable. The sigil lies in the room farthest from the stairs, and the
 * sealed gate at the east edge leads to the boss arena.
 */
public class HollowCryptStructure extends Structure {
    public static final MapCodec<HollowCryptStructure> CODEC = simpleCodec(HollowCryptStructure::new);

    static final int COLUMNS = 4, ROWS = 3;
    private static final int START = index(0, 1), GATE = index(3, 1);
    private static final int MAX_FLOOR_Y = 24, MIN_SURFACE = 50, MAX_SURFACE = 110, LOWEST_FLOOR = -40;

    public HollowCryptStructure(StructureSettings settings) {
        super(settings);
    }

    static int index(int column, int row) {
        return row * COLUMNS + column;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMinBlockX(), z = context.chunkPos().getMinBlockZ();
        int center = CryptPiece.SIZE / 2;
        int surface = context.chunkGenerator().getFirstOccupiedHeight(x + center, z + center + CryptPiece.SIZE,
                Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        if (surface < Math.max(MIN_SURFACE, context.chunkGenerator().getSeaLevel() + 1) || surface > MAX_SURFACE) return Optional.empty();
        // one turn of the stairs is 8 blocks, so the depth must be a multiple of 8
        int floor = surface - 8 * ((surface - MAX_FLOOR_Y + 7) / 8), highest = highestFloor(context, x + COLUMNS * CryptPiece.SIZE, z + CryptPiece.SIZE + center - CryptPiece.ARENA_SIZE / 2);
        while (floor > highest) floor -= 8;
        if (floor < LOWEST_FLOOR) return Optional.empty();
        BlockPos origin = new BlockPos(x, floor, z);
        int depth = surface - floor;
        return Optional.of(new GenerationStub(new BlockPos(x + center, surface, z + center + CryptPiece.SIZE),
                builder -> addPieces(builder, origin, depth, context.random())));
    }

    /** The King's hall is as high as a hill: it needs rock above its dome, also below valleys and lakes. */
    private static int highestFloor(GenerationContext context, int x, int z) {
        int lowest = Integer.MAX_VALUE;
        for (int dx = 0; dx < CryptPiece.ARENA_SIZE; dx += 15) for (int dz = 0; dz < CryptPiece.ARENA_SIZE; dz += 15) {
            lowest = Math.min(lowest, context.chunkGenerator().getFirstOccupiedHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()));
        }
        return lowest - CryptPiece.ARENA_HEIGHT - 3;
    }

    static void addPieces(StructurePiecesBuilder builder, BlockPos origin, int depth, RandomSource random) {
        int[] doors = carveMaze(random);
        Kind[] kinds = assignRooms(doors, random);
        for (int i = 0; i < doors.length; i++) {
            BlockPos corner = origin.offset(i % COLUMNS * CryptPiece.SIZE, 0, i / COLUMNS * CryptPiece.SIZE);
            builder.addPiece(new CryptPiece(kinds[i], corner, doors[i], kinds[i] == Kind.START ? depth : 0));
        }
        BlockPos arena = origin.offset(COLUMNS * CryptPiece.SIZE, 0, CryptPiece.SIZE + CryptPiece.SIZE / 2 - CryptPiece.ARENA_SIZE / 2);
        builder.addPiece(new CryptPiece(Kind.ARENA, arena, 0, 0));
    }

    /** Bit (1 << direction.get2DDataValue()) set = open doorway on that side. */
    static int[] carveMaze(RandomSource random) {
        int[] doors = new int[COLUMNS * ROWS];
        boolean[] seen = new boolean[doors.length];
        ArrayDeque<Integer> stack = new ArrayDeque<>(List.of(START));
        seen[START] = true;
        while (!stack.isEmpty()) {
            int cell = stack.peek();
            List<Direction> options = new ArrayList<>();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int next = neighbor(cell, d);
                if (next >= 0 && !seen[next]) options.add(d);
            }
            if (options.isEmpty()) {
                stack.pop();
                continue;
            }
            Direction d = Util.getRandom(options, random);
            int next = neighbor(cell, d);
            open(doors, cell, d);
            seen[next] = true;
            stack.push(next);
        }
        for (int i = 0; i < 2; i++) { // a few loops, so the maze is not all dead ends
            int cell = random.nextInt(doors.length);
            Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            if (neighbor(cell, d) >= 0) open(doors, cell, d);
        }
        return doors;
    }

    private static void open(int[] doors, int cell, Direction d) {
        doors[cell] |= 1 << d.get2DDataValue();
        doors[neighbor(cell, d)] |= 1 << d.getOpposite().get2DDataValue();
    }

    static int neighbor(int cell, Direction d) {
        int c = cell % COLUMNS + d.getStepX(), r = cell / COLUMNS + d.getStepZ();
        return c < 0 || r < 0 || c >= COLUMNS || r >= ROWS ? -1 : index(c, r);
    }

    static int[] distances(int[] doors) {
        int[] distance = new int[doors.length];
        Arrays.fill(distance, -1);
        distance[START] = 0;
        ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(START));
        while (!queue.isEmpty()) {
            int cell = queue.poll();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int next = neighbor(cell, d);
                if ((doors[cell] & 1 << d.get2DDataValue()) != 0 && distance[next] < 0) {
                    distance[next] = distance[cell] + 1;
                    queue.add(next);
                }
            }
        }
        return distance;
    }

    static Kind[] assignRooms(int[] doors, RandomSource random) {
        int[] distance = distances(doors);
        int sigil = -1;
        for (int i = 0; i < doors.length; i++) {
            if (i != START && i != GATE && (sigil < 0 || distance[i] > distance[sigil])) sigil = i;
        }
        List<Kind> pool = new ArrayList<>(List.of(Kind.SPAWNER, Kind.SPAWNER, Kind.TREASURE, Kind.LIBRARY, Kind.PIT, Kind.PIT, Kind.HALL, Kind.HALL, Kind.SHRINE));
        Util.shuffle(pool, random);
        Kind[] kinds = new Kind[doors.length];
        for (int i = 0, n = 0; i < kinds.length; i++) {
            kinds[i] = i == START ? Kind.START : i == GATE ? Kind.GATE : i == sigil ? Kind.SIGIL : pool.get(n++);
        }
        return kinds;
    }

    @Override
    public StructureType<?> type() {
        return ModWorldgen.HOLLOW_CRYPT.get();
    }
}