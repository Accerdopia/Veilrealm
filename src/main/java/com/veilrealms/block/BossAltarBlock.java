package com.veilrealms.block;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.boss.RealmBoss;
import com.veilrealms.realm.Realm;
import com.veilrealms.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Touch it to wake its boss, feed it a moonsilver block to fight again. It stays silent while the player still has
 * to beat others first: all of them for a realm's final boss, the earlier ones in a realm with a fixed order.
 */
public class BossAltarBlock extends Block {
    public static final BooleanProperty SPENT = BooleanProperty.create("spent");
    private final Realm realm;
    private final int boss;

    public BossAltarBlock(Realm realm, int boss, Properties properties) {
        super(properties);
        this.realm = realm;
        this.boss = boss;
        registerDefaultState(defaultBlockState().setValue(SPENT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SPENT);
    }

    private EntityType<? extends RealmBoss> bossType() {
        return realm.bosses.get(boss).type().get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!state.getValue(SPENT) || !stack.is(ModBlocks.MOONSILVER_BLOCK.asItem())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            stack.consume(1, player);
            level.setBlockAndUpdate(pos, state.setValue(SPENT, false));
            level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.0F, 0.7F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            List<Realm.Boss> remaining = player.getAbilities().instabuild ? List.of() : realm.before(player, boss);
            List<BlockPos> wards = player.getAbilities().instabuild || !remaining.isEmpty() || state.getValue(SPENT) ? List.of() : com.veilrealms.world.Wards.standing(server, pos);
            if (state.getValue(SPENT)) {
                player.displayClientMessage(Component.translatable("message.veilrealms.altar_spent"), true);
            } else if (level.getDifficulty() == Difficulty.PEACEFUL) {
                player.displayClientMessage(Component.translatable("message.veilrealms.altar_peaceful"), true);
            } else if (!remaining.isEmpty()) {
                player.displayClientMessage(Component.translatable("message.veilrealms.altar_locked",
                        ComponentUtils.formatList(remaining, b -> b.type().get().getDescription())), false);
            } else if (!wards.isEmpty()) {
                BlockPos near = wards.stream().min(java.util.Comparator.comparingDouble(w -> w.distSqr(pos))).orElseThrow();
                player.displayClientMessage(Component.translatable("message.veilrealms.altar_warded", wards.size(), (int) Math.sqrt(near.distSqr(pos)),
                        Component.translatable("message.veilrealms.direction." + net.minecraft.core.Direction.getNearest(near.getX() - pos.getX(), 0, near.getZ() - pos.getZ()).getName())), false);
            } else if (level.getEntities(bossType(), new AABB(pos).inflate(40), e -> true).isEmpty()) {
                awaken(server, pos, state);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public void awaken(ServerLevel level, BlockPos pos, BlockState state) {
        RealmBoss entity = bossType().create(level);
        if (entity == null) return;
        entity.moveTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 90.0F, 0.0F);
        entity.beginAwakening(pos.above());
        level.addFreshEntity(entity);
        level.setBlockAndUpdate(pos, state.setValue(SPENT, true));
        level.playSound(null, pos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.8F, 0.8F);
        level.sendParticles(ModParticles.DUSK.get(), pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 120, 0.8, 1.2, 0.8, 0.2);
    }
}