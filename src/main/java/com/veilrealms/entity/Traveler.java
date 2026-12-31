package com.veilrealms.entity;

import com.veilrealms.quest.Quest;
import com.veilrealms.quest.Quests;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModParticles;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * Somebody who is stranded in a world. Talk to them and three waves of enemies come: everybody who is there when the
 * last one falls has helped. After that they ask for something to be brought. They cannot die, only be beaten down, and
 * then one may try again.
 */
public class Traveler extends PathfinderMob {
    private static final EntityDataAccessor<Integer> WORLD = SynchedEntityData.defineId(Traveler.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> AFRAID = SynchedEntityData.defineId(Traveler.class, EntityDataSerializers.BOOLEAN);
    public static final int WAVES = 3;
    private static final int PAUSE = 70, SHOW_FOES = 400, CALL_BACK = 1000, LONELY = 200;
    private static final double NEAR = 48, FAR = 34;
    private static final String[] HELD = {"dandelion", "torch", "writable_book", "stick", "filled_map", "iron_axe", "bowl"};

    private final ServerBossEvent bar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
    private final List<Mob> foes = new ArrayList<>();
    /** The wave that is on, 0 while nobody attacks. The pause runs before each wave. */
    private int wave, pause, clock, alone;

    public Traveler(EntityType<? extends Traveler> type, Level level) {
        super(type, level);
        bar.setVisible(false);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 6);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WORLD, 0);
        builder.define(AFRAID, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 9, 1));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    // ---------------------------------------------------------------- who it is
    public TrialWorld world() {
        return TrialWorld.values()[entityData.get(WORLD)];
    }

    public Traveler of(TrialWorld world) {
        entityData.set(WORLD, world.ordinal());
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health(world));
        setHealth(getMaxHealth());
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(HELD[world.ordinal()]))));
        return this;
    }

    /** Measured, not guessed: without any help all of them hold out for about half a minute to a minute. */
    private static int health(TrialWorld world) {
        return switch (world) {
            case OVERWORLD, END -> 100;
            case MOONLIT, SKY -> 130;
            case NETHER, FUNGAL -> 160;
            case FROZEN -> 180;
        };
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data) {
        TrialWorld here = TrialWorld.of(level.getLevel());
        of(here == null ? TrialWorld.OVERWORLD : here);
        setPersistenceRequired();
        return data;
    }

    @Override
    protected Component getTypeName() {
        return world().travelerName();
    }

    public boolean isAfraid() {
        return entityData.get(AFRAID);
    }

    public int wave() {
        return wave;
    }

    /** Those who attack at the moment. */
    public List<Mob> foes() {
        return List.copyOf(foes);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("World", world().getSerializedName());
    }

    /** A siege does not go on after the game was closed. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        for (TrialWorld w : TrialWorld.values()) if (w.getSerializedName().equals(tag.getString("World"))) entityData.set(WORLD, w.ordinal());
    }

    // ---------------------------------------------------------------- talking
    private void say(Player player, Component text) {
        player.sendSystemMessage(Component.translatable("message.veilrealms.traveler.say", getTypeName(), text));
    }

    private Component line(String key) {
        return Component.translatable("traveler.veilrealms." + world().getSerializedName() + "." + key);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !isAlive()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server && !player.isSpectator()) talk(server);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void talk(ServerPlayer player) {
        getLookControl().setLookAt(player);
        Quests quests = Quests.get(player);
        Quest rescue = Quest.of(world(), "rescue"), bring = Quest.of(world(), "bring");
        if (wave > 0) say(player, Component.translatable("traveler.veilrealms.busy"));
        else if (!quests.done(rescue)) {
            if (level().getDifficulty() == Difficulty.PEACEFUL) {
                player.displayClientMessage(Component.translatable("message.veilrealms.altar_peaceful"), true);
                return;
            }
            say(player, line("help"));
            begin();
        } else if (!quests.done(bring)) {
            if (Quests.handIn(player, bring)) {
                say(player, line("gift"));
                playSound(SoundEvents.VILLAGER_YES, 1, 1);
                ((ServerLevel) level()).sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.2, getZ(), 16, 0.5, 0.7, 0.5, 0);
                return;
            }
            say(player, line("bring"));
            say(player, Component.translatable("traveler.veilrealms.wants", bring.count(), bring.item().getDescription()));
        } else say(player, Component.translatable("traveler.veilrealms.done"));
        playSound(wave > 0 ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_AMBIENT, 1, 1);
    }

    // ---------------------------------------------------------------- the siege
    private void begin() {
        wave = 1;
        pause = PAUSE;
        alone = 0;
        setHealth(getMaxHealth());
        entityData.set(AFRAID, true);
        bar.setVisible(true);
    }

    private void end() {
        wave = 0;
        for (Mob foe : foes) if (foe.isAlive()) {
            if (level() instanceof ServerLevel level) level.sendParticles(ModParticles.SMOKE.get(), foe.getX(), foe.getY() + 1, foe.getZ(), 12, 0.4, 0.6, 0.4, 0.02);
            foe.discard();
        }
        foes.clear();
        entityData.set(AFRAID, false);
        bar.setVisible(false);
        bar.removeAllPlayers();
    }

    private static List<EntityType<? extends Mob>> attackers(TrialWorld world, int wave) {
        var shade = ModEntities.SHADE.get();
        var knight = ModEntities.GRAVEBOUND_KNIGHT.get();
        var rime = ModEntities.RIMEBOUND.get();
        var zephyr = ModEntities.ZEPHYR.get();
        var spore = ModEntities.SPORELING.get();
        var beetle = ModEntities.DUSK_BEETLE.get();
        return switch (world) {
            case OVERWORLD -> switch (wave) { // husks, because zombies would burn by day
                case 1 -> List.of(EntityType.HUSK, EntityType.HUSK, EntityType.HUSK);
                case 2 -> List.of(EntityType.HUSK, EntityType.PILLAGER, EntityType.HUSK, EntityType.PILLAGER);
                default -> List.of(EntityType.VINDICATOR, EntityType.PILLAGER, EntityType.HUSK, EntityType.VINDICATOR);
            };
            case NETHER -> switch (wave) {
                case 1 -> List.of(EntityType.WITHER_SKELETON, EntityType.WITHER_SKELETON, EntityType.WITHER_SKELETON);
                case 2 -> List.of(EntityType.WITHER_SKELETON, EntityType.BLAZE, EntityType.WITHER_SKELETON, EntityType.BLAZE);
                default -> List.of(EntityType.WITHER_SKELETON, EntityType.BLAZE, EntityType.WITHER_SKELETON, EntityType.BLAZE, EntityType.WITHER_SKELETON);
            };
            case END -> switch (wave) {
                case 1 -> List.of(EntityType.ENDERMITE, EntityType.ENDERMITE, EntityType.ENDERMITE, EntityType.ENDERMITE, EntityType.ENDERMITE);
                case 2 -> List.of(EntityType.ENDERMAN, EntityType.ENDERMITE, EntityType.ENDERMAN, EntityType.ENDERMITE);
                default -> List.of(EntityType.ENDERMAN, EntityType.ENDERMAN, EntityType.ENDERMITE, EntityType.ENDERMAN, EntityType.ENDERMITE);
            };
            case MOONLIT -> switch (wave) {
                case 1 -> List.of(shade, shade, shade, shade);
                case 2 -> List.of(shade, knight, shade, knight);
                default -> List.of(knight, knight, shade, knight, shade);
            };
            case FROZEN -> switch (wave) {
                case 1 -> List.of(rime, rime, rime, rime);
                case 2 -> List.of(rime, ModEntities.FROST_WRAITH.get(), rime, ModEntities.FROST_WRAITH.get());
                default -> List.of(rime, ModEntities.FROST_WRAITH.get(), rime, ModEntities.FROST_GIANT.get());
            };
            case SKY -> switch (wave) {
                case 1 -> List.of(ModEntities.STORMHAWK.get(), zephyr, ModEntities.STORMHAWK.get()); // the wind alone hurts nobody
                case 2 -> List.of(ModEntities.STORMHAWK.get(), ModEntities.STORMHAWK.get(), zephyr, ModEntities.STORMHAWK.get());
                default -> List.of(ModEntities.TEMPLE_SENTINEL.get(), zephyr, ModEntities.STORMHAWK.get(), ModEntities.TEMPLE_SENTINEL.get());
            };
            case FUNGAL -> switch (wave) {
                case 1 -> List.of(spore, spore, spore, spore, spore);
                case 2 -> List.of(beetle, spore, spore, beetle, spore);
                default -> List.of(ModEntities.MYCONID.get(), beetle, spore, beetle, spore);
            };
        };
    }

    private List<ServerPlayer> helpers(ServerLevel level) {
        return level.getPlayers(p -> p.isAlive() && !p.isSpectator() && distanceTo(p) < NEAR);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (wave == 0) {
            if (tickCount % 20 == 0) heal(4);
            return;
        }
        List<ServerPlayer> helpers = helpers(level);
        if (helpers.isEmpty()) {
            if (++alone > LONELY) end();
            return;
        }
        alone = 0;
        if (level.getDifficulty() == Difficulty.PEACEFUL) { // the enemies vanish: that is no victory
            end();
            return;
        }
        if (tickCount % 10 == 0) {
            for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!helpers.contains(p)) bar.removePlayer(p);
            helpers.forEach(bar::addPlayer);
        }
        bar.setName(Component.translatable("bar.veilrealms.siege", getTypeName(), wave, WAVES));
        bar.setProgress(getHealth() / getMaxHealth());
        bar.setColor(getHealth() < getMaxHealth() * 0.35F ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.GREEN);
        foes.removeIf(m -> !m.isAlive());
        if (pause > 0) {
            if (--pause == 0) call(level, helpers.size());
        } else if (!foes.isEmpty()) steer(level);
        else if (wave < WAVES) {
            wave++;
            pause = PAUSE;
        } else {
            end();
            setHealth(getMaxHealth());
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.2, getZ(), 30, 0.8, 0.9, 0.8, 0);
            playSound(SoundEvents.VILLAGER_CELEBRATE, 1.4F, 1);
            for (ServerPlayer player : helpers) {
                say(player, line("thanks"));
                Quests.rescued(player, world());
            }
        }
    }

    private void call(ServerLevel level, int players) {
        clock = 0;
        List<EntityType<? extends Mob>> types = attackers(world(), wave);
        for (int i = 0; i < types.size() + (players - 1) * 2; i++) {
            Mob foe = types.get(i % types.size()).create(level);
            if (foe == null) continue;
            place(level, foe);
            foe.finalizeSpawn(level, level.getCurrentDifficultyAt(foe.blockPosition()), MobSpawnType.EVENT, null);
            foe.setTarget(this);
            level.addFreshEntityWithPassengers(foe);
            level.sendParticles(ModParticles.SMOKE.get(), foe.getX(), foe.getY() + 0.8, foe.getZ(), 16, 0.4, 0.7, 0.4, 0.02);
            foes.add(foe);
        }
        playSound(SoundEvents.RAID_HORN.value(), 32, 1);
    }

    /** Every second one goes for the traveler and leaves them only for somebody who strikes it; the others may choose. */
    private void steer(ServerLevel level) {
        clock++;
        for (int i = 0; i < foes.size(); i++) {
            Mob foe = foes.get(i);
            LivingEntity target = foe.getTarget();
            boolean angry = foe.getLastHurtByMob() instanceof Player && foe.tickCount - foe.getLastHurtByMobTimestamp() < 100;
            if (clock % 20 == i % 20 && (target == null || !target.isAlive() || foe.getId() % 2 == 0 && !angry)) foe.setTarget(this);
            if (clock == SHOW_FOES) foe.addEffect(new MobEffectInstance(MobEffects.GLOWING, MobEffectInstance.INFINITE_DURATION));
            if (clock % 100 == 0 && (foe.distanceTo(this) > FAR || clock % CALL_BACK == 0)) place(level, foe); // lost, or stuck somewhere
        }
    }

    /** Puts it on solid ground some steps away. */
    private void place(ServerLevel level, Mob foe) {
        RandomSource random = getRandom();
        for (int i = 0; i < 60; i++) {
            double a = random.nextDouble() * 2 * Math.PI, r = i < 40 ? 9 + random.nextDouble() * 5 : 4 + random.nextDouble() * 4;
            BlockPos column = BlockPos.containing(getX() + Math.cos(a) * r, getY(), getZ() + Math.sin(a) * r);
            for (int y = 4; y >= -6; y--) {
                BlockPos p = column.above(y);
                if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP) || !level.getFluidState(p).isEmpty()) continue;
                foe.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, (float) Math.toDegrees(a) + 90, 0);
                if (level.noCollision(foe)) return;
            }
        }
        foe.moveTo(getX(), getY(), getZ(), 0, 0);
    }

    // ---------------------------------------------------------------- being hurt
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && (wave == 0 || !(source.getEntity() instanceof Mob))) return false;
        return super.hurt(source, amount);
    }

    /** Beaten down, but not dead: the enemies are gone, and one can talk to them again. */
    @Override
    public void die(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level)) {
            end();
            super.die(source);
            return;
        }
        setHealth(1);
        for (ServerPlayer player : helpers(level)) player.sendSystemMessage(Component.translatable("message.veilrealms.traveler.down", getTypeName()));
        playSound(SoundEvents.VILLAGER_DEATH, 1, 1);
        end();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && wave > 0) end();
        super.remove(reason);
    }

    // ---------------------------------------------------------------- staying here
    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {}

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }
}