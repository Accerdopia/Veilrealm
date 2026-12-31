package com.veilrealms.entity.semi;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.boss.RealmBoss;
import com.veilrealms.magic.Mastery;
import com.veilrealms.magic.Spell;
import com.veilrealms.quest.Quests;
import com.veilrealms.quest.TrialWorld;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The master of a proving ground. Everything a boss has, but smaller, and each has one weakness: a move after which
 * it is dazed and takes twice the damage. It counts who uses which spell against it, for the trials of {@link Mastery}.
 */
public abstract class SemiBoss extends RealmBoss {
    private static final EntityDataAccessor<Boolean> DAZED = SynchedEntityData.defineId(SemiBoss.class, EntityDataSerializers.BOOLEAN);
    private static final double SHARE_RANGE = 64;
    private final Map<UUID, Map<Spell, Integer>> used = new HashMap<>();
    private int dazed;
    /** The move that is running, 0 for none, and for how long. */
    protected int move, moveTicks;
    protected Vec3 way = new Vec3(0, 0, 1);

    protected SemiBoss(EntityType<? extends SemiBoss> type, Level level) {
        super(type, level, 60);
    }

    protected static AttributeSupplier.Builder stats(double health, double damage, double speed, double armor) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ATTACK_DAMAGE, damage).add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ARMOR, armor)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.6);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DAZED, false);
    }

    @Override
    protected double arena() {
        return 34;
    }

    // ---------------------------------------------------------------- moves
    protected final void begin(int next) {
        move = next;
        moveTicks = 0;
        getNavigation().stop();
    }

    /** Every tick of the move that is running. Set {@link #move} to 0 at its end. */
    protected void move(ServerLevel level, @Nullable LivingEntity target) {}

    @Override
    protected final boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (dazed > 0) {
            if (dazed % 5 == 0) level.sendParticles(ModParticles.GOLD.get(), getX(), getY() + getBbHeight() + 0.3, getZ(), 4, 0.4, 0.1, 0.4, 0.05);
            if (--dazed == 0) entityData.set(DAZED, false);
            return true;
        }
        if (move == 0) return false;
        moveTicks++;
        move(level, target);
        return true;
    }

    /** Takes twice the damage and does nothing. */
    protected final void daze(int ticks) {
        move = 0;
        dazed = ticks;
        entityData.set(DAZED, true);
        playSound(SoundEvents.SHIELD_BREAK, 2, 0.6F);
    }

    public final boolean isDazed() {
        return entityData.get(DAZED);
    }

    @Override
    protected boolean isHelpless() {
        return isDazed();
    }

    protected final void face(Vec3 direction) {
        float yaw = (float) (Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    protected final Vec3 towards(LivingEntity foe) {
        Vec3 to = foe.position().subtract(position()).multiply(1, 0, 1);
        return to.length() < 0.1 ? way : to.normalize();
    }

    /** A blow in front of it, 80 degrees to both sides. */
    protected final boolean inFront(LivingEntity foe, double reach) {
        return distanceTo(foe) < reach + foe.getBbWidth() / 2 && towards(foe).dot(way) > 0.17;
    }

    protected final void strike(LivingEntity foe, float damage) {
        foe.invulnerableTime = 0;
        foe.hurt(damageSources().mobAttack(this), skill(damage));
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        // fell off its island
        if (home() != null && getY() < home().getY() - 14) blinkTo(level, Vec3.atBottomCenterOf(home()));
    }

    @Override
    protected void onReset(ServerLevel level) {
        move = 0;
        used.clear();
    }

    /** @param amount already doubled while it is dazed */
    protected void wounded(DamageSource source, float amount) {}

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isDazed()) amount *= 2;
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide) wounded(source, amount);
        return hurt;
    }

    // ---------------------------------------------------------------- trials
    /** Somebody used this spell well during the fight. */
    public final void witness(ServerPlayer player, Spell spell) {
        int count = used.computeIfAbsent(player.getUUID(), k -> new EnumMap<>(Spell.class)).merge(spell, 1, Integer::sum);
        TrialWorld world = TrialWorld.of(getType());
        Mastery next = Mastery.of(player, spell).next();
        if (Mastery.of(player, spell) == Mastery.SUPREME || !next.worlds.contains(world) || Quests.get(player).passed(spell, world)) return;
        int wanted = next.casts(spell);
        count += Quests.get(player).casts(spell, world);
        if (count <= wanted) player.displayClientMessage(Component.translatable(count == wanted ? "message.veilrealms.trial.ready" : "message.veilrealms.trial.count", spell.displayName(), count, wanted, getType().getDescription()), true);
    }

    @Override
    public void die(DamageSource source) {
        boolean first = !dead;
        super.die(source);
        if (!first || !dead || !(level() instanceof ServerLevel level)) return;
        TrialWorld world = TrialWorld.of(getType());
        for (ServerPlayer player : level.players()) {
            if (world != null && !player.isSpectator() && distanceTo(player) < SHARE_RANGE) Quests.won(player, world, used.getOrDefault(player.getUUID(), Map.of()));
        }
    }
}