package com.veilrealms.entity;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.boss.HellThrall;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEntities;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A sign on the ground (or in the air) that does something after a while. The bosses of the Sky Islands attack with these. Never saved. */
public class MagicCircle extends Entity {
    public enum Kind {
        /** One stroke of lightning. */
        THUNDER(0xFFE066, 16),
        /** A pillar of light that burns everything in it. */
        JUDGEMENT(0xFFF3C0, 80),
        /** A curse that bursts and lingers. */
        SIGIL(0xA04BFF, 16),
        /** Ground under current. */
        FIELD(0x8FB4FF, 80),
        /** Burning ground. */
        FIRE(0xFF7A2A, 60),
        /** Servants climb out of the ground, one after the other. */
        SUMMON(0xFF3B1E, 1200),
        /** A burning rock comes down on it. */
        METEOR(0xFF5A1E, 22),
        /** Only the look of a bomb: Ghastanious himself decides who is hit, so that nobody is hit twice where two of them meet. */
        BOMB(0xFF2A1E, 18),
        /** A square of the floor that breaks and is lava for a while. */
        TILE(0xFF3A1E, 80),
        /** Only looks: flat, or facing whoever looks at it. */
        SEAL(0xFFFFFF, 0), GATE(0xFFFFFF, 0),
        /** Wanders after its victim and throws it off its feet. */
        TORNADO(0xD6DCF2, 160),
        /** A giant playing card falls on it and bursts. */
        CARD(0xC070FF, 16),
        /** A tear in the world, or something below the ground: bursts, and that is all. */
        BURST(0xB44BFF, 16),
        /** A pool of poison. */
        TOXIC(0x7BD83A, 140),
        /** Only looks: a whirlpool. */
        WHIRL(0x1E6A70, 0),
        /** Only looks: the part of the ground that a stroke will cover, 160 degrees of it, and the way of a dash or a shockwave. */
        FAN(0xFF2A1E, 0), LINE(0xFF2A1E, 0),
        /** Only looks: where a breath will go. */
        CONE(0xFF2A1E, 0),
        /** Only looks: the ground tears open. */
        CRACK(0xFF2A1E, 0),
        /** Only looks: a wall of light that runs outwards until its life is over. */
        WAVE(0xFFC93A, 0),
        /** A sword as tall as a tower falls on it. */
        SWORD(0xFF2A1E, 22),
        /** A star comes down on it. */
        STARFALL(0x9FC8FF, 18),
        /** Starlight runs together here and bursts. */
        ANNIHILATION(0xB48CFF, 28),
        /** Ground that weighs more and pulls everybody to its middle. */
        GRAVITY(0x7A5CFF, 110),
        /** Only looks: whoever stands in this light is safe. */
        HAVEN(0xFFF3C8, 0),
        /** A pillar as wide as a house. */
        VERDICT(0xFFE6A0, 34),
        /** Only looks: what is inside will be blown away. */
        NOVA(0x9FC8FF, 14);

        public final int color;
        /** How long it lasts after the delay, unless told otherwise. */
        final int life;

        Kind(int color, int life) {
            this.color = color;
            this.life = life;
        }
    }

    /** More servants than this wait below the ground until others are gone, or the game would grind to a halt. */
    private static final int MOST_THRALLS = 100;
    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(MagicCircle.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(MagicCircle.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DELAY = SynchedEntityData.defineId(MagicCircle.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(MagicCircle.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TINT = SynchedEntityData.defineId(MagicCircle.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> TURN = SynchedEntityData.defineId(MagicCircle.class, EntityDataSerializers.FLOAT);

    @Nullable
    private LivingEntity owner, chased;
    private float damage;
    private int servants;

    public MagicCircle(EntityType<? extends MagicCircle> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Puts one down. Nothing happens to anybody before the delay is over. */
    public static MagicCircle place(ServerLevel level, LivingEntity owner, Kind kind, Vec3 at, double radius, int delay, float damage) {
        MagicCircle circle = new MagicCircle(ModEntities.MAGIC_CIRCLE.get(), level);
        circle.owner = owner;
        circle.damage = damage;
        circle.entityData.set(KIND, (byte) kind.ordinal());
        circle.entityData.set(RADIUS, (float) radius);
        circle.entityData.set(DELAY, delay);
        circle.entityData.set(LIFE, delay + kind.life);
        circle.entityData.set(TINT, kind.color);
        circle.setPos(at.x, at.y, at.z);
        level.addFreshEntity(circle);
        return circle;
    }

    public MagicCircle lasting(int ticks) {
        entityData.set(LIFE, ticks);
        return this;
    }

    public MagicCircle tint(int color) {
        entityData.set(TINT, color);
        return this;
    }

    public MagicCircle facing(Vec3 way) {
        entityData.set(TURN, (float) Math.atan2(way.x, way.z));
        return this;
    }

    /** The angle of its way, from south towards east. */
    public float turn() {
        return entityData.get(TURN);
    }

    public MagicCircle chase(LivingEntity victim) {
        chased = victim;
        return this;
    }

    public MagicCircle servants(int count) {
        servants = count;
        return this;
    }

    public Kind kind() {
        return Kind.values()[entityData.get(KIND)];
    }

    public float radius() {
        return entityData.get(RADIUS);
    }

    public int delay() {
        return entityData.get(DELAY);
    }

    public int life() {
        return entityData.get(LIFE);
    }

    public int color() {
        return entityData.get(TINT);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0).define(RADIUS, 1F).define(DELAY, 0).define(LIFE, 20).define(TINT, 0xFFFFFF).define(TURN, 0F);
    }

    // ---------------------------------------------------------------- what it does
    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (owner == null || !owner.isAlive() || tickCount > life()) {
            discard();
            return;
        }
        int active = tickCount - delay();
        if (active < 0) return;
        switch (kind()) {
            case THUNDER -> {
                if (active == 0) thunder(level);
            }
            case JUDGEMENT -> {
                if (active == 0) playSound(SoundEvents.BEACON_ACTIVATE, 4, 1.6F);
                if (active % 10 == 0) playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.5F, 1.8F);
                level.sendParticles(ModParticles.HOLY.get(), getX(), getY() + 1, getZ(), 12, radius() / 2, 2, radius() / 2, 0.05);
                if (active % 5 == 0) hurt(victims(level, radius(), 14), damageSources().indirectMagic(this, owner));
            }
            case SIGIL -> {
                if (active == 0) sigil(level);
            }
            case FIELD -> {
                if (active % 4 == 0) level.sendParticles(ModParticles.VOLT.get(), getX(), getY() + 0.3, getZ(), 3, radius() / 2, 0.2, radius() / 2, 0.1);
                if (active % 10 == 0) hurt(victims(level, radius(), 1.5), lightning());
            }
            case FIRE -> {
                if (active % 3 == 0) level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 0.2, getZ(), 3, radius() / 2, 0.15, radius() / 2, 0.02);
                if (active % 10 != 0) return;
                List<LivingEntity> victims = victims(level, radius(), 1.5);
                hurt(victims, owner instanceof Player ? damageSources().indirectMagic(this, owner) : ModDamage.of(level, ModDamage.HELLFIRE, owner));
                for (LivingEntity e : victims) e.igniteForSeconds(2);
            }
            case SUMMON -> summon(level, active);
            case METEOR -> {
                if (active == 0) meteor(level);
            }
            case BOMB -> {
                if (active != 0) return;
                level.sendParticles(ModParticles.GREAT_BLAST.get(), getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
                level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 0.5, getZ(), 25, radius() / 2, 0.5, radius() / 2, 0.1);
            }
            case TILE -> {
                if (active == 0) {
                    playSound(SoundEvents.DEEPSLATE_BREAK, 2, 0.5F);
                    level.sendParticles(ModParticles.SMOKE.get(), getX(), getY() + 0.2, getZ(), 10, radius() / 2, 0.1, radius() / 2, 0.03);
                }
                if (active % 8 == 0) level.sendParticles(ModParticles.MAGMA.get(), getX(), getY() + 0.2, getZ(), 2, radius() / 2, 0, radius() / 2, 0);
                if (active % 10 != 0) return;
                double r = radius();
                List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, new AABB(getX() - r, getY() - 1, getZ() - r, getX() + r, getY() + 1.2, getZ() + r), e -> e != owner && e.isAlive() && isEnemy(owner, e));
                hurt(victims, ModDamage.of(level, ModDamage.HELLFIRE, owner));
                for (LivingEntity e : victims) e.igniteForSeconds(3);
            }
            case CARD, BURST -> {
                if (active == 0) blast(level);
            }
            case SWORD -> {
                if (active != 0) return;
                level.sendParticles(ModParticles.GREAT_BLAST.get(), getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
                level.sendParticles(ModParticles.MAGMA.get(), getX(), getY() + 0.3, getZ(), 20, radius() / 2, 0.1, radius() / 2, 0);
                playSound(SoundEvents.ANVIL_LAND, 1.6F, 0.4F);
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.6F, 0.8F);
                hurt(victims(level, radius(), 6), damageSources().mobAttack(owner));
            }
            case TOXIC -> {
                if (active % 6 == 0) level.sendParticles(ModParticles.VENOM.get(), getX(), getY() + 0.3, getZ(), 3, radius() / 2, 0.15, radius() / 2, 0.01);
                if (active % 10 != 0) return;
                List<LivingEntity> victims = victims(level, radius(), 1.6);
                hurt(victims, ModDamage.of(level, ModDamage.SHADOW, owner));
                for (LivingEntity e : victims) e.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0), owner);
            }
            case WHIRL -> {
                double a = active * 0.35, r = radius() * (1 - active % 40 / 40.0);
                for (int i = 0; i < 4; i++) level.sendParticles(ParticleTypes.SPLASH, getX() + Math.cos(a + i * Math.PI / 2) * r, getY() + 0.2, getZ() + Math.sin(a + i * Math.PI / 2) * r, 3, 0.3, 0.1, 0.3, 0.1);
            }
            case STARFALL, ANNIHILATION, VERDICT -> {
                if (active == 0) starlight(level);
            }
            case GRAVITY -> gravity(level, active);
            case TORNADO -> tornado(level, active);
            default -> {}
        }
    }

    /** Whoever this is meant for: the owner's enemies, but never one boss for another. */
    private List<LivingEntity> victims(ServerLevel level, double radius, double height) {
        AABB box = new AABB(getX() - radius, getY() - 1.5, getZ() - radius, getX() + radius, getY() + height, getZ() + radius);
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> e != owner && e.isAlive() && Math.hypot(e.getX() - getX(), e.getZ() - getZ()) < radius + 0.3 && isEnemy(owner, e));
    }

    public static boolean isEnemy(@Nullable LivingEntity owner, LivingEntity e) {
        if (owner instanceof Player) return e instanceof Enemy;
        return e instanceof Player player ? !player.isCreative() && !player.isSpectator() : owner instanceof Mob mob && mob.getTarget() == e;
    }

    private void hurt(List<LivingEntity> victims, DamageSource source) {
        if (damage <= 0) return; // only a sign
        for (LivingEntity e : victims) {
            e.invulnerableTime = 0;
            e.hurt(source, damage);
        }
    }

    private DamageSource lightning() {
        return level().damageSources().source(DamageTypes.LIGHTNING_BOLT, this, owner);
    }

    public static void flash(ServerLevel level, Vec3 at) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(at);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    private void thunder(ServerLevel level) {
        flash(level, position());
        level.sendParticles(ModParticles.VOLT.get(), getX(), getY() + 0.5, getZ(), 40, radius() / 2, 0.6, radius() / 2, 0.4);
        hurt(victims(level, radius(), 4), lightning());
    }

    private void sigil(ServerLevel level) {
        level.sendParticles(ModParticles.BLAST.get(), getX(), getY() + 0.6, getZ(), 4, radius() / 3, 0.3, radius() / 3, 0);
        level.sendParticles(ModParticles.SHADE.get(), getX(), getY() + 0.8, getZ(), 50, radius() / 2, 0.8, radius() / 2, 0.3);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 1.3F);
        List<LivingEntity> victims = victims(level, radius(), 3);
        hurt(victims, ModDamage.of(level, ModDamage.SHADOW, owner));
        for (LivingEntity e : victims) e.addEffect(new MobEffectInstance(MobEffects.WITHER, 120, 1), owner);
    }

    private void blast(ServerLevel level) {
        boolean card = kind() == Kind.CARD;
        level.sendParticles(ModParticles.BLAST.get(), getX(), getY() + 0.6, getZ(), card ? 2 : 5, radius() / 3, 0.3, radius() / 3, 0);
        level.sendParticles(card ? ModParticles.SHADE.get() : ModParticles.DUSK.get(), getX(), getY() + 0.6, getZ(), 30, radius() / 2, 0.6, radius() / 2, 0.2);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), card ? 0.9F : 1.6F, card ? 1.7F : 1.1F);
        hurt(victims(level, radius(), 3), ModDamage.of(level, ModDamage.SHADOW, owner));
    }

    private void starlight(ServerLevel level) {
        boolean small = kind() == Kind.STARFALL;
        level.sendParticles(ModParticles.FLARE.get(), getX(), getY() + 0.6, getZ(), small ? 2 : 8, radius() / 3, 0.3, radius() / 3, 0);
        level.sendParticles(ModParticles.DUSK.get(), getX(), getY() + 0.8, getZ(), small ? 10 : 40, radius() / 2, 0.6, radius() / 2, 0.15);
        playSound(small ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.GENERIC_EXPLODE.value(), small ? 1.4F : 2.5F, small ? 0.6F : 1.2F);
        if (!small) playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.4F, kind() == Kind.VERDICT ? 0.5F : 1.3F);
        List<LivingEntity> victims = victims(level, radius(), kind() == Kind.VERDICT ? 24 : 4);
        hurt(victims, damageSources().indirectMagic(this, owner));
        if (kind() == Kind.ANNIHILATION) for (LivingEntity e : victims) {
            e.setDeltaMovement(e.getDeltaMovement().x, 0.55, e.getDeltaMovement().z);
            e.hurtMarked = true;
        }
    }

    /** Far out a sprint still gets away. */
    private void gravity(ServerLevel level, int active) {
        if (active % 24 == 0) playSound(SoundEvents.PORTAL_AMBIENT, 2, 0.5F);
        List<LivingEntity> victims = victims(level, radius(), 5);
        if (active % 2 == 0) for (LivingEntity e : victims) {
            Vec3 in = position().subtract(e.position()).multiply(1, 0, 1);
            double far = in.length(), pull = Math.min(far * 0.3, 0.12 + 0.12 * (1 - far / radius()));
            if (far < 0.05 || owner instanceof Player && e instanceof com.veilrealms.entity.boss.RealmBoss) continue;
            in = in.scale(pull / far);
            e.setDeltaMovement(in.x, Math.min(e.getDeltaMovement().y, e.onGround() ? 0 : -0.25), in.z);
            e.hurtMarked = true;
        }
        if (active % 10 != 0) return;
        hurt(victims, damageSources().indirectMagic(this, owner));
        for (LivingEntity e : victims) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 1, false, false), owner);
    }

    private void meteor(ServerLevel level) {
        level.sendParticles(ModParticles.GREAT_BLAST.get(), getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ModParticles.MAGMA.get(), getX(), getY() + 0.5, getZ(), 25, radius() / 2, 0.4, radius() / 2, 0);
        level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 0.5, getZ(), 40, radius() / 3, 0.4, radius() / 3, 0.15);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.5F, 0.6F);
        List<LivingEntity> victims = victims(level, radius(), 4);
        hurt(victims, damageSources().explosion(this, owner));
        for (LivingEntity e : victims) e.igniteForSeconds(4);
    }

    private void summon(ServerLevel level, int active) {
        level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 0.1, getZ(), 2, radius() / 2, 0.05, radius() / 2, 0.02);
        if (active % 8 != 0) return;
        if (servants <= 0) {
            if (life() > tickCount + 20) lasting(tickCount + 20);
            return;
        }
        if (level.getEntitiesOfClass(HellThrall.class, getBoundingBox().inflate(80), LivingEntity::isAlive).size() >= MOST_THRALLS) return;
        servants--;
        double a = random.nextDouble() * 2 * Math.PI, r = random.nextDouble() * radius() * 0.6;
        HellThrall.rise(level, owner, position().add(Math.cos(a) * r, 0, Math.sin(a) * r));
    }

    private void tornado(ServerLevel level, int active) {
        if (chased != null && chased.isAlive()) {
            Vec3 way = chased.position().subtract(position()).multiply(1, 0, 1);
            Vec3 speed = getDeltaMovement().add(way.normalize().scale(0.02));
            if (speed.length() > 0.24) speed = speed.normalize().scale(0.24);
            setDeltaMovement(speed);
        }
        Vec3 next = position().add(getDeltaMovement());
        double climb = Math.max(-0.3, Math.min(0.5, chased == null ? 0 : chased.onGround() ? chased.getY() - getY() : 0));
        setPos(next.x, next.y + climb, next.z);
        if (active % 20 == 0) playSound(SoundEvents.BREEZE_IDLE_GROUND, 2, 0.6F);
        if (active % 3 == 0) level.sendParticles(ModParticles.MIST.get(), getX(), getY() + 0.2, getZ(), 2, radius() / 2, 0.1, radius() / 2, 0.08);
        for (LivingEntity e : victims(level, radius(), 6)) {
            Vec3 away = owner == null ? Vec3.ZERO : e.position().subtract(owner.position()).multiply(1, 0, 1).normalize();
            if (!(owner instanceof Player && e instanceof com.veilrealms.entity.boss.RealmBoss)) { // a player cannot throw a boss around
                e.setDeltaMovement(away.x * 1.1, 0.62, away.z * 1.1);
                e.hurtMarked = true;
            }
            if (e.invulnerableTime <= 10) e.hurt(damageSources().indirectMagic(this, owner), damage);
        }
    }

    // ---------------------------------------------------------------- housekeeping
    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    /** The beams and storms are far larger than the hitbox. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160 * 160;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        double r = radius() + 1;
        return new AABB(getX() - r, getY() - 1, getZ() - r, getX() + r, getY() + 40, getZ() + r);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
