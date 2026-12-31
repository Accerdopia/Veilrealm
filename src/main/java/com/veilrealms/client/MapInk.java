package com.veilrealms.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/** Turns a column of blocks into one point of a map, for the small map and the large one. Colours are alpha, blue, green, red. */
final class MapInk {
    private static final int UP = 16, DOWN = 48, ROCK = 0xFF2A1C20, DEEP = 0xFF150E10;

    /** The height of the point painted last, MAX_VALUE inside of rock. */
    static int height;
    /** Whether the point painted last is ground, and not a wall or a depth. */
    static boolean ground;

    /** @param north the height of the point north of this one, or MIN_VALUE: slopes are lighter and darker */
    static int paint(ClientLevel world, LevelChunk chunk, int x, int z, boolean cave, int eye, int north) {
        var at = new BlockPos.MutableBlockPos();
        int low = chunk.getMinBuildHeight(), y = level(chunk, x, z, cave, eye);
        BlockState state = null;
        MapColor color = MapColor.NONE;
        if (y != Integer.MAX_VALUE) for (int stop = cave ? Math.max(low, y - 3) : low; y >= stop; y--) {
            state = chunk.getBlockState(at.set(x, y, z));
            color = state.getMapColor(world, at);
            if (color != MapColor.NONE) break;
        }
        height = y;
        ground = color != MapColor.NONE;
        if (y == Integer.MAX_VALUE) return wall(chunk.getBlockState(at.set(x, eye, z)).getMapColor(world, at));
        if (!ground) return cave ? DEEP : sky(world);
        if (!state.getFluidState().isEmpty() && !state.blocksMotion()) {
            int depth = 0;
            while (depth < 8 && !chunk.getBlockState(at.set(x, y - depth - 1, z)).getFluidState().isEmpty()) depth++;
            return color.calculateRGBColor(depth < 2 ? MapColor.Brightness.HIGH : depth < 5 ? MapColor.Brightness.NORMAL : MapColor.Brightness.LOW);
        }
        return color.calculateRGBColor(north == Integer.MIN_VALUE || north == y ? MapColor.Brightness.NORMAL : y > north ? MapColor.Brightness.HIGH : MapColor.Brightness.LOW);
    }

    static int level(LevelChunk chunk, int x, int z, boolean cave, int eye) {
        return cave ? floor(chunk, eye, new BlockPos.MutableBlockPos(x, 0, z)) : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
    }

    /** The height of the floor on the level of the player; MAX_VALUE inside of rock, below the world where it is too deep. */
    private static int floor(LevelChunk chunk, int eye, BlockPos.MutableBlockPos at) {
        int y = eye;
        if (!free(chunk, at.setY(y))) {
            for (int top = eye + UP; y <= top; y++) if (free(chunk, at.setY(y))) return y - 1;
            return Integer.MAX_VALUE;
        }
        for (int stop = Math.max(chunk.getMinBuildHeight(), eye - DOWN); y >= stop; y--) if (!free(chunk, at.setY(y))) return y;
        return chunk.getMinBuildHeight() - 1;
    }

    private static boolean free(LevelChunk chunk, BlockPos at) {
        BlockState state = chunk.getBlockState(at);
        return state.isAir() || !state.blocksMotion() && state.getFluidState().isEmpty();
    }

    /** Rock, walls and trunks: a shadow of their own colour. */
    private static int wall(MapColor color) {
        if (color == MapColor.NONE) return ROCK;
        int c = color.calculateRGBColor(MapColor.Brightness.LOWEST);
        return 0xFF000000 | (c >> 1 & 0x7F7F7F);
    }

    /** Nothing below: the open sky between islands. */
    private static int sky(ClientLevel world) {
        return world.dimension() == net.minecraft.world.level.Level.END ? 0xFF24161C : 0xFFD6B08C;
    }

    private MapInk() {}
}
