package com.veilrealms.block;

import com.veilrealms.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Grass that grows without sunlight: only a solid or wet block on top kills it. */
public class LunarGrassBlock extends Block {
    public LunarGrassBlock(Properties properties) {
        super(properties);
    }

    private static boolean covered(ServerLevel level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above());
        return above.isSolidRender(level, pos.above()) || !above.getFluidState().isEmpty();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.isAreaLoaded(pos, 3)) return;
        if (covered(level, pos)) {
            level.setBlockAndUpdate(pos, ModBlocks.LUNAR_DIRT.get().defaultBlockState());
            return;
        }
        for (int i = 0; i < 3; i++) {
            BlockPos target = pos.offset(random.nextInt(3) - 1, random.nextInt(5) - 3, random.nextInt(3) - 1);
            if (level.getBlockState(target).is(ModBlocks.LUNAR_DIRT) && !covered(level, target)) {
                level.setBlockAndUpdate(target, state);
            }
        }
    }
}