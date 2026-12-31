package com.veilrealms.block;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.Veilrealms;
import com.veilrealms.world.Wards;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** One of the three stones that keep a boss's altar asleep. It breaks when its keeper dies, and in no other way. */
@EventBusSubscriber(modid = Veilrealms.MODID)
public class WardStoneBlock extends Block {
    public static final BooleanProperty BROKEN = BooleanProperty.create("broken");
    private static final String KEEPER = "VeilWard";
    /** Farther away than this, a keeper counts as lost. */
    private static final double LOST = 48, HEARD = 160;

    public WardStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BROKEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BROKEN);
    }

    // ---------------------------------------------------------------- the keeper
    /** @param world where to add it, which is only a part of the level while the world is being made */
    @Nullable
    public static Mob callKeeper(ServerLevelAccessor world, ServerLevel level, @Nullable EntityType<? extends Mob> type, BlockPos at, BlockPos ward) {
        Mob mob = type == null ? null : type.create(level);
        if (mob == null) return null;
        mob.setPersistenceRequired();
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        mob.finalizeSpawn(world, world.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        double health = mob.getAttributeBaseValue(Attributes.MAX_HEALTH);
        stronger(mob, Attributes.MAX_HEALTH, Math.max(2, 170 / health)); // the weak ones among them become as tough as the others
        stronger(mob, Attributes.ATTACK_DAMAGE, 1.35);
        stronger(mob, Attributes.FOLLOW_RANGE, 1.25);
        stronger(mob, Attributes.SCALE, 1.18);
        mob.setHealth(mob.getMaxHealth());
        mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, net.minecraft.world.effect.MobEffectInstance.INFINITE_DURATION, 0, false, false));
        mob.setCustomName(Component.translatable("entity.veilrealms.ward_keeper").withStyle(ChatFormatting.LIGHT_PURPLE));
        mob.getPersistentData().putLong(KEEPER, ward.asLong());
        world.addFreshEntityWithPassengers(mob);
        return mob;
    }

    private static void stronger(Mob mob, Holder<Attribute> attribute, double times) {
        var value = mob.getAttribute(attribute);
        if (value != null) value.addOrReplacePermanentModifier(new AttributeModifier(ResourceLocation.fromNamespaceAndPath(Veilrealms.MODID, "ward_keeper"), times - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    public static boolean isKeeper(Mob mob, BlockPos ward) {
        return mob.isAlive() && mob.getPersistentData().contains(KEEPER) && mob.getPersistentData().getLong(KEEPER) == ward.asLong();
    }

    /** While nobody is there they stay near their ward. */
    @SubscribeEvent
    static void onJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Mob mob && mob.getPersistentData().contains(KEEPER)) mob.restrictTo(BlockPos.of(mob.getPersistentData().getLong(KEEPER)), 9);
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob.level() instanceof ServerLevel level) || !mob.getPersistentData().contains(KEEPER)) return;
        BlockPos ward = BlockPos.of(mob.getPersistentData().getLong(KEEPER));
        BlockState state = level.getBlockState(ward);
        if (state.getBlock() instanceof WardStoneBlock && !state.getValue(BROKEN)) shatter(level, ward, state);
    }

    private static void shatter(ServerLevel level, BlockPos ward, BlockState state) {
        level.setBlockAndUpdate(ward, state.setValue(BROKEN, true));
        double x = ward.getX() + 0.5, y = ward.getY() + 0.5, z = ward.getZ() + 0.5;
        level.sendParticles(ModParticles.DUSK.get(), x, y, z, 160, 0.4, 0.6, 0.4, 0.5);
        level.sendParticles(ModParticles.HOLY.get(), x, y, z, 60, 0.3, 0.3, 0.3, 0.25);
        level.playSound(null, ward, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 4, 0.5F);
        level.playSound(null, ward, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 4, 0.7F);
        int left = Wards.standing(level, ward).size();
        Component text = left == 0 ? Component.translatable("message.veilrealms.ward.all").withStyle(ChatFormatting.GOLD) : Component.translatable("message.veilrealms.ward.broken", left).withStyle(ChatFormatting.LIGHT_PURPLE);
        for (Player player : level.players()) if (player.distanceToSqr(x, y, z) < HEARD * HEARD) player.displayClientMessage(text, false);
    }

    // ---------------------------------------------------------------- touching it
    /** Tells where its keeper is. If the keeper is gone for good, for example after peaceful days, a new one comes. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            Component text;
            List<Mob> keepers = level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(LOST), m -> isKeeper(m, pos));
            if (state.getValue(BROKEN)) text = Component.translatable("message.veilrealms.ward.done");
            else if (level.getDifficulty() == Difficulty.PEACEFUL) text = Component.translatable("message.veilrealms.altar_peaceful");
            else if (!keepers.isEmpty()) text = Component.translatable("message.veilrealms.ward.guarded", Math.round(keepers.get(0).distanceTo(player)));
            else {
                BlockPos at = BlockPos.containing(player.position());
                Mob mob = callKeeper(server, server, Wards.keeper(server, pos), at.relative(player.getDirection().getOpposite(), 2), pos);
                if (mob != null && !server.noCollision(mob)) mob.moveTo(player.getX(), player.getY(), player.getZ());
                text = Component.translatable("message.veilrealms.ward.called");
                level.playSound(null, pos, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.BLOCKS, 2, 0.7F);
            }
            player.displayClientMessage(text, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A thin column of light, so that it can be found from afar. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(BROKEN)) return;
        for (int i = 0; i < 3; i++) level.addParticle(ModParticles.SHADE.get(), pos.getX() + random.nextDouble() * 2 - 0.5, pos.getY() + random.nextDouble() * 1.5, pos.getZ() + random.nextDouble() * 2 - 0.5, 0, 0.2, 0);
        level.addParticle(ModParticles.HOLY.get(), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0, 0.12 + random.nextDouble() * 0.1, 0);
    }
}