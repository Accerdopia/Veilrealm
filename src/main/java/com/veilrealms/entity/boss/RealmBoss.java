package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MoonBolt;
import com.veilrealms.realm.Realm;
import com.veilrealms.realm.SkyIslands;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What every boss shares: awakening, boss bar, three phases (split at 2/3 and 1/3 health), cooldowns,
 * a telegraphed wind-up, returning home, and credit for the kill. A boss adds {@link #fight}.
 * Fights are made for one to five players: health, damage and servants grow with everybody who joins.
 */
public abstract class RealmBoss extends Monster {
    private static final EntityDataAccessor<Boolean> CASTING = SynchedEntityData.defineId(RealmBoss.class, EntityDataSerializers.BOOLEAN);
    private static final int AWAKEN_TICKS = 50;
    private static final int RESET_AFTER = 200;
    private static final double LEASH = 40.0;
    private static final double CREDIT_RANGE = 64.0;
    private static final int MAX_PARTY = 5, SWITCH_TARGET = 160;
    private static final double PARTY_RANGE = 48.0, HEALTH_PER_PLAYER = 0.6, DAMAGE_PER_PLAYER = 0.1;
    /** On top of the numbers in the code of the single skills. */
    private static final float SKILL_DAMAGE = 1.3F;
    /** The last boss of a realm hits harder than the four before it, and attacks more often. */
    private static final float FINAL_DAMAGE = 1.2F, FINAL_PAUSE = 0.85F;
    /** The final bosses of the four realms are equally hard: the same health over all lives, the same armour, and about the same damage (test finalsEqual). */
    public static final int FINAL_HEALTH = 1800, FINAL_ARMOR = 8;
    private static final ResourceLocation PARTY = Veilrealms.id("party");

    private final ServerBossEvent bossBar;
    private final boolean finalBoss;
    private final int[] cooldowns = {60, 80, 100, 120, 140, 160, 180, 200};
    @Nullable
    private BlockPos home;
    private int awakening;
    private int phase = 1;
    /** The most players seen in this fight. It never shrinks before the fight is reset. */
    private int party = 1;
    private int windup;
    private int idleTicks;
    /** Whom it fought last. The goals forget everybody who is farther away than the follow range, even inside a great arena. */
    @Nullable
    private LivingEntity lastFoe;
    private boolean acting;

    protected RealmBoss(EntityType<? extends RealmBoss> type, Level level, int xp) {
        super(type, level);
        xpReward = xp;
        finalBoss = java.util.Arrays.stream(Realm.values()).anyMatch(r -> r.finalBoss().type().get() == type);
        bossBar = new ServerBossEvent(type.getDescription(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_6);
        setPersistenceRequired();
    }

    // ---------------------------------------------------------------- for the individual bosses
    /** Runs every tick while there is a target and nothing is being wound up. */
    protected abstract void fight(ServerLevel level, LivingEntity target, double distance);

    /** Every tick of a wind-up: show the player what is coming. */
    protected void telegraph(ServerLevel level) {}

    /** The wind-up is over: do the attack. */
    protected void release(ServerLevel level) {}

    protected void enterPhase(ServerLevel level, int phase) {}

    /** Every tick once awake, whatever else is going on: auras, timers, marks. */
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {}

    /** For moves that last several ticks. While this returns true the boss does nothing else. */
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        return false;
    }

    /** Every tick of the awakening, down to 0. */
    protected void emerge(ServerLevel level, int ticksLeft) {}

    /** The fight was abandoned: undo everything the fight changed. */
    protected void onReset(ServerLevel level) {}

    /** Casters override this and keep their distance instead. */
    protected boolean usesMelee() {
        return true;
    }

    /** Asked all the time, unlike {@link #usesMelee}: false while a boss is out of reach. */
    protected boolean mayMelee() {
        return true;
    }

    /** Another name above the health bar and the head, or its own again with null. */
    protected final void rename(@Nullable Component name) {
        setCustomName(name);
        bossBar.setName(name == null ? getType().getDescription() : name);
    }

    /** True once per cooldown. Check range and sight first, because a true answer restarts the cooldown. */
    protected final boolean ready(int slot, int cooldown) {
        if (cooldowns[slot] > 0) return false;
        cooldowns[slot] = Math.round(cooldown * pause());
        return true;
    }

    protected final void setCooldown(int slot, int ticks) {
        cooldowns[slot] = ticks;
    }

    /** How long its pauses between two uses of a skill are, compared with the numbers in the code. */
    protected float pause() {
        return finalBoss ? FINAL_PAUSE : 1;
    }

    public final boolean isFinalBoss() {
        return finalBoss;
    }

    // ---------------------------------------------------------------- group size
    /** How many times its health a boss has against so many players. */
    public static double partyHealth(int players) {
        return 1 + HEALTH_PER_PLAYER * (players - 1);
    }

    public final int party() {
        return party;
    }

    /** How many times the health of a fight against a single player. */
    protected final float healthFactor() {
        return (float) partyHealth(party);
    }

    /** Damage of a skill for this group. Not for skills that take a share of the victim's health or have an exact value. */
    protected final float skill(float damage) {
        return (float) (damage * SKILL_DAMAGE * might() * (1 + DAMAGE_PER_PLAYER * (party - 1)));
    }

    /** Keeps the share of health that is left. */
    private void setParty(int players) {
        party = players;
        float share = getHealth() / getMaxHealth();
        getAttribute(Attributes.MAX_HEALTH).addOrReplacePermanentModifier(new AttributeModifier(PARTY, HEALTH_PER_PLAYER * (party - 1), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        getAttribute(Attributes.ATTACK_DAMAGE).addOrReplacePermanentModifier(new AttributeModifier(PARTY, DAMAGE_PER_PLAYER * (party - 1), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        setHealth(getMaxHealth() * share);
    }

    private void countPlayers(ServerLevel level) {
        int players = 0;
        for (ServerPlayer player : level.players()) if (player.isAlive() && player.gameMode.isSurvival() && distanceTo(player) < Math.max(PARTY_RANGE, arena())) players++;
        if (Math.min(players, MAX_PARTY) > party) setParty(Math.min(players, MAX_PARTY));
    }

    protected final void restartPhases() {
        phase = 1;
        updateBarColor();
    }

    /** Players who can be fought, plus the current target, within the radius. */
    protected final List<LivingEntity> foes(ServerLevel level, double radius) {
        List<LivingEntity> foes = new ArrayList<>(level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius), p -> p.isAlive() && !p.isCreative() && !p.isSpectator()));
        LivingEntity target = getTarget();
        if (target != null && target.isAlive() && !foes.contains(target)) foes.add(target);
        foes.removeIf(e -> distanceTo(e) > radius);
        return foes;
    }

    /** The nearest place to stand at x/z, searched from a little above y downwards. */
    protected static Vec3 ground(ServerLevel level, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y) + 4, Mth.floor(z));
        for (int i = 0; i < 12; i++, p.move(Direction.DOWN)) {
            BlockPos below = p.below();
            if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() && !level.getBlockState(below).getCollisionShape(level, below).isEmpty()) return Vec3.atBottomCenterOf(p);
        }
        return new Vec3(x, y, z);
    }

    protected static void circle(ServerLevel level, ParticleOptions particle, Vec3 center, double radius, int points) {
        double turn = level.random.nextDouble();
        for (int i = 0; i < points; i++) {
            double a = (i + turn) * 2 * Math.PI / points;
            level.sendParticles(particle, center.x + Math.cos(a) * radius, center.y + 0.15, center.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    protected final void startWindup(int ticks) {
        windup = ticks;
        getNavigation().stop();
    }

    protected final void ring(ServerLevel level, ParticleOptions particle, double radius) {
        for (int i = 0; i < 10; i++) {
            double a = (i + random.nextDouble()) * Math.PI / 5;
            level.sendParticles(particle, getX() + Math.cos(a) * radius, getY() + 0.15, getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    /** Hits players standing on the ground within the radius. Jumping over it avoids the damage. */
    protected final void shockwave(ServerLevel level, double radius, float damage) {
        for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 2, radius))) {
            if (distanceTo(player) > radius || !player.onGround()) continue;
            if (player.hurt(damageSources().mobAttack(this), skill(damage))) {
                player.push(0, 0.6, 0);
                player.hurtMarked = true;
            }
        }
        level.sendParticles(ModParticles.BLAST.get(), getX(), getY() + 0.3, getZ(), 14, radius / 2, 0.1, radius / 2, 0);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.7F);
    }

    protected final void bolt(ServerLevel level, Vec3 direction, float damage, float speed) {
        MoonBolt bolt = new MoonBolt(level, this, skill(damage));
        bolt.shoot(direction.x, direction.y, direction.z, speed, 0.0F);
        level.addFreshEntity(bolt);
    }

    /** A fan of bolts, spread degrees apart, centred on the target. */
    protected final void volley(ServerLevel level, LivingEntity target, int bolts, double spread, float damage, float speed) {
        Vec3 aim = target.getEyePosition().subtract(0, 0.3, 0).subtract(getEyePosition());
        for (int i = 0; i < bolts; i++) bolt(level, aim.yRot((float) Math.toRadians((i - (bolts - 1) / 2.0) * spread)), damage, speed);
        playSound(SoundEvents.EVOKER_CAST_SPELL, 1.5F, 0.8F);
    }

    protected final void summon(ServerLevel level, EntityType<? extends Mob> type, int each) {
        int count = each + party - 1;
        for (int i = 0; i < count; i++) {
            Mob servant = type.create(level);
            if (servant == null) continue;
            double a = (i + random.nextDouble() * 0.5) * 2 * Math.PI / count;
            BlockPos spot = BlockPos.containing(getX() + Math.cos(a) * 3, getY(), getZ() + Math.sin(a) * 3);
            if (!level.getBlockState(spot).getCollisionShape(level, spot).isEmpty()) spot = blockPosition();
            servant.moveTo(spot, getYRot(), 0);
            servant.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), MobSpawnType.MOB_SUMMONED, null);
            servant.setTarget(getTarget());
            level.addFreshEntity(servant);
            level.sendParticles(ModParticles.SMOKE.get(), spot.getX() + 0.5, spot.getY() + 1, spot.getZ() + 0.5, 20, 0.3, 0.6, 0.3, 0.02);
        }
    }

    protected final boolean blinkTo(ServerLevel level, Vec3 to) {
        Vec3 from = position();
        if (!randomTeleport(to.x, to.y, to.z, false)) return false;
        level.sendParticles(ModParticles.DUSK.get(), from.x, from.y + 1.5, from.z, 50, 0.5, 1.2, 0.5, 0.1);
        level.sendParticles(ModParticles.DUSK.get(), getX(), getY() + 1.5, getZ(), 50, 0.5, 1.2, 0.5, 0.1);
        playSound(SoundEvents.ENDERMAN_TELEPORT, 1.5F, 0.6F);
        return true;
    }

    // ---------------------------------------------------------------- shared behaviour
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if (usesMelee()) {
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
                @Override
                public boolean canUse() {
                    return !isBusy() && mayMelee() && super.canUse();
                }

                @Override
                public boolean canContinueToUse() {
                    return !isBusy() && mayMelee() && super.canContinueToUse();
                }

                /** Paths of mobs wider than a block end too early: walk the last steps straight, or a target that stands still is never reached. */
                @Override
                public void tick() {
                    super.tick();
                    LivingEntity target = getTarget();
                    if (target != null && getNavigation().isDone() && distanceTo(target) < 3 + getBbWidth() && !isWithinMeleeAttackRange(target) && hasLineOfSight(target)) {
                        getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
                    }
                }
            });
        }
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CASTING, false);
    }

    public void beginAwakening(BlockPos home) {
        this.home = home;
        this.awakening = AWAKEN_TICKS;
    }

    /** Beaten in its game: it stands there and prepares nothing. */
    protected boolean isHelpless() {
        return false;
    }

    public final boolean isCasting() {
        return entityData.get(CASTING);
    }

    public final int phase() {
        return phase;
    }

    @Nullable
    protected final BlockPos home() {
        return home;
    }

    private boolean isBusy() {
        return awakening > 0 || windup > 0 || acting;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        bossBar.setProgress(getHealth() / getMaxHealth());
        entityData.set(CASTING, isBusy() && !isHelpless());
        if (tickCount % 20 == 1) countPlayers(level);
        if (home != null && level.dimension() == Realm.SKY.dimension && getY() < SkyIslands.CLOUD_SEA) blinkTo(level, Vec3.atBottomCenterOf(home)); // fell off an island

        if (awakening > 0) {
            awakening--;
            getNavigation().stop();
            emerge(level, awakening);
            level.sendParticles(ModParticles.DUSK.get(), getX(), getY() + 1.5, getZ(), 6, 0.6, 1.2, 0.6, 0.05);
            return;
        }
        keepFoe();
        upkeep(level, getTarget());
        if (windup > 0) {
            telegraph(level);
            if (--windup == 0) release(level);
            return;
        }

        acting = act(level, getTarget());
        if (acting) {
            getNavigation().stop();
            return;
        }

        int newPhase = phaseAt(getHealth() / getMaxHealth());
        if (newPhase > phase) {
            phase = newPhase;
            updateBarColor();
            playSound(SoundEvents.WITHER_AMBIENT, 2.0F, 0.6F);
            enterPhase(level, phase);
        }

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            if (++idleTicks > RESET_AFTER) resetFight(level);
            return;
        }
        idleTicks = 0;
        if (party > 1 && tickCount % SWITCH_TARGET == 0) { // nobody gets to hide behind one friend
            List<LivingEntity> foes = foes(level, 24);
            if (!foes.isEmpty()) setTarget(target = foes.get(random.nextInt(foes.size())));
        }
        for (int i = 0; i < cooldowns.length; i++) if (cooldowns[i] > 0) cooldowns[i]--;
        if (home != null && position().distanceTo(Vec3.atBottomCenterOf(home)) > Math.max(LEASH, arena() - 8)) blinkTo(level, Vec3.atBottomCenterOf(home));
        else fight(level, target, distanceTo(target));
    }

    /** How far from the altar somebody is still part of the fight. */
    protected double arena() {
        return 48;
    }

    private void keepFoe() {
        if (home == null) return;
        LivingEntity target = getTarget();
        if (target != null && target.isAlive()) {
            if (inArena(target)) lastFoe = target;
            else setTarget(null);
        } else if (lastFoe != null) {
            if (lastFoe.isAlive() && !lastFoe.isRemoved() && canAttack(lastFoe) && inArena(lastFoe)) setTarget(lastFoe);
            else lastFoe = null;
        }
    }

    /** Whether an animal with riders keeps away from here: those fights are fought on foot. */
    public boolean scares(net.minecraft.world.entity.Entity mount) {
        if (!isAlive()) return false;
        if (home != null && mount.position().distanceTo(Vec3.atBottomCenterOf(home)) < arena()) return true;
        return getTarget() instanceof Player && distanceTo(mount) < 40;
    }

    private boolean inArena(LivingEntity foe) {
        return foe.level() == level() && foe.position().distanceTo(Vec3.atBottomCenterOf(home)) < arena();
    }

    /** Nobody left to fight: heal up and go home. */
    private void resetFight(ServerLevel level) {
        idleTicks = 0;
        lastFoe = null;
        restartPhases();
        onReset(level);
        setParty(1);
        setHealth(getMaxHealth());
        if (home != null && !blockPosition().closerThan(home, 3)) blinkTo(level, Vec3.atBottomCenterOf(home));
    }

    private void updateBarColor() {
        bossBar.setColor(barColor(phase));
    }

    /** Which phase belongs to this share of its health. */
    protected int phaseAt(float share) {
        return share > 2 / 3F ? 1 : share > 1 / 3F ? 2 : 3;
    }

    /** The colour tells the client which phase it is. */
    protected BossEvent.BossBarColor barColor(int phase) {
        return phase == 1 ? BossEvent.BossBarColor.PURPLE : phase == 2 ? BossEvent.BossBarColor.BLUE : BossEvent.BossBarColor.RED;
    }

    protected final void showBar(boolean visible) {
        bossBar.setVisible(visible);
    }

    /** How much harder its skills hit than those of a lesser boss. */
    protected float might() {
        return finalBoss ? FINAL_DAMAGE : 1;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide && dead) {
            for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(Math.max(CREDIT_RANGE, 2 * arena())))) {
                // whoever beats a realm for the first time hears where the way goes on
                if (finalBoss && !BossProgress.hasDefeated(player, getType())) player.sendSystemMessage(Component.translatable("message.veilrealms.next." + net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath()).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
                BossProgress.credit(player, getType());
            }
        }
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return awakening > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
        forget(player);
    }

    /** This player does not see the boss any more: bars of mini-games go as well. */
    protected void forget(ServerPlayer player) {}

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", phase);
        tag.putInt("Party", party);
        tag.putInt("Awakening", awakening);
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        phase = Math.max(1, tag.getInt("Phase"));
        party = Math.max(1, tag.getInt("Party"));
        awakening = tag.getInt("Awakening");
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        updateBarColor();
    }
}