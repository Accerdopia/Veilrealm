package com.veilrealms.block;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.realm.SkyIslands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Blows upwards without end. What it does to players stands in {@link SkyIslands#lift}. */
public class GaleVentBlock extends Block {
    public GaleVentBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) return;
        for (int i = 0; i < 4; i++) {
            level.addParticle(random.nextInt(3) == 0 ? ModParticles.MIST.get() : ParticleTypes.WHITE_ASH, pos.getX() + random.nextDouble(), pos.getY() + 1.1 + random.nextInt(SkyIslands.LIFT) * random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0.35, 0);
        }
        if (random.nextInt(24) == 0) level.playLocalSound(pos, SoundEvents.BREEZE_IDLE_AIR, SoundSource.BLOCKS, 0.5F, 0.7F, false);
    }
}
