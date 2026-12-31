package com.veilrealms.block;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.semi.SemiBoss;
import com.veilrealms.quest.Quests;
import com.veilrealms.quest.TrialWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/** The middle of a proving ground. An offering calls the semi-boss of the world it stands in, as often as one likes. */
public class TrialStoneBlock extends Block {
    private static final double NEAR = 48;

    public TrialStoneBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        TrialWorld world = TrialWorld.of(level);
        if (world == null || !stack.is(world.offering())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server) {
            Component refusal = refusal(server, pos, world, player);
            if (refusal == null && !player.getAbilities().instabuild && stack.getCount() < world.price) refusal = wants(world);
            if (refusal != null) player.displayClientMessage(refusal, true);
            else {
                stack.consume(world.price, player);
                call(server, pos, world);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        TrialWorld world = TrialWorld.of(level);
        if (level instanceof ServerLevel server) {
            Component refusal = world == null ? Component.translatable("message.veilrealms.trial.nowhere") : refusal(server, pos, world, player);
            player.displayClientMessage(refusal == null ? wants(world) : refusal, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static Component wants(TrialWorld world) {
        return Component.translatable("message.veilrealms.trial.offering", world.price, world.offering().getDescription(), world.boss.get().getDescription());
    }

    /** Why the stone stays silent, or null. */
    private static Component refusal(ServerLevel level, BlockPos pos, TrialWorld world, Player player) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return Component.translatable("message.veilrealms.altar_peaceful");
        if (!level.getEntitiesOfClass(SemiBoss.class, new AABB(pos).inflate(NEAR), SemiBoss::isAlive).isEmpty()) return Component.translatable("message.veilrealms.trial.awake");
        Quests quests = Quests.get(player);
        if (!player.getAbilities().instabuild && !quests.hasHunted(world)) return Component.translatable("message.veilrealms.trial.hunt", world.hunt - quests.hunted(world), world.displayName());
        return null;
    }

    public static SemiBoss call(ServerLevel level, BlockPos pos, TrialWorld world) {
        SemiBoss boss = world.boss.get().create(level);
        if (boss == null) return null;
        boss.moveTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 90, 0);
        boss.beginAwakening(pos.above());
        level.addFreshEntity(boss);
        level.playSound(null, pos, SoundEvents.TRIAL_SPAWNER_SPAWN_MOB, SoundSource.HOSTILE, 3, 0.5F);
        level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 3, 0.5F);
        level.sendParticles(ParticleTypes.TRIAL_SPAWNER_DETECTED_PLAYER, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 90, 1, 1, 1, 0.1);
        return boss;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(ModParticles.SHADE.get(), pos.getX() + 0.5, pos.getY() + 2.1, pos.getZ() + 0.5, random.nextDouble() * 3 - 1.5, random.nextDouble() - 0.8, random.nextDouble() * 3 - 1.5);
        level.addParticle(ModParticles.HOLY.get(), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0, 0.1 + random.nextDouble() * 0.12, 0);
    }
}