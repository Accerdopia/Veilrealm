package com.veilrealms.block;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModItems;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Unbreakable dungeon door. A Crypt Sigil dissolves every connected seal. */
public class MoonSealBlock extends Block {
    private static final int MAX_CONNECTED = 128;

    public MoonSealBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.CRYPT_SIGIL)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server) {
            stack.consume(1, player);
            dissolve(server, pos);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.veilrealms.sealed"), true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void dissolve(ServerLevel level, BlockPos start) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        for (int n = 0; !queue.isEmpty() && n < MAX_CONNECTED; ) {
            BlockPos p = queue.poll();
            if (!level.getBlockState(p).is(this)) continue;
            level.removeBlock(p, false);
            level.sendParticles(ModParticles.DUSK.get(), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.05);
            n++;
            for (Direction d : Direction.values()) queue.add(p.relative(d));
        }
        level.playSound(null, start, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.6F, 1.4F);
    }
}