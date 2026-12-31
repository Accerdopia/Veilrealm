package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.registry.ModDamage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Fourth of the Fungal Forest: the last knight of a kingdom that is gone. Everything he does comes from one great sword. */
public class ForsakenKnight extends RealmBoss {
    public enum Move { NONE, SLASH, DASH, QI, SMASH, KINGDOM, PURSUIT, LEGION, FINAL }

    /** The tick of a move in which the blow falls; the model needs them too. */
    public static final int SLASH_AT = 16, DASH_AT = 10, QI_AT = 10, QI_EVERY = 9, SMASH_AT = 18, KINGDOM_AT = 28, LEGION_AT = 20, FINAL_AT = 170;
    /** The stroke covers 160 degrees. */
    public static final double SLASH_HALF = 80, SLASH_REACH = 7;
    public static final float LAST_HEALTH = 0.3F, AURA = 0.6F;
    private static final int SLASH = 0, DASH = 1, QI = 2, SHIELD = 3, SMASH = 4, KINGDOM = 5, PURSUIT = 6, LEGION = 7;
    private static final int LOCK = 6, SHIELD_TIME = 160, LINE = 19, AIM = 9, MOST_FALLEN = 14, GOLD = 0xFFC93A, RED = 0xFF2A1E;
    private static final double LINE_HALF = 1.7, EXPLOSION = 6.5, MIDDLE_BLAST = 13, CRACKS = 27;
    private static final ResourceLocation FURY = Veilrealms.id("final_stand");
    private static final EntityDataAccessor<Byte> MOVE = SynchedEntityData.defineId(ForsakenKnight.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> SHIELDED = SynchedEntityData.defineId(ForsakenKnight.class, EntityDataSerializers.BOOLEAN), GOLDEN = SynchedEntityData.defineId(ForsakenKnight.class, EntityDataSerializers.BOOLEAN),
            FURIOUS = SynchedEntityData.defineId(ForsakenKnight.class, EntityDataSerializers.BOOLEAN);

    /** A ring that runs over the ground and hurts everybody who does not jump over it. */
    private static final class Wave {
        final Vec3 at;
        final double reach;
        final int life;
        final float damage;
        final Set<Integer> hit = new HashSet<>();
        int ticks;

        Wave(Vec3 at, double reach, int life, float damage) {
            this.at = at;
            this.reach = reach;
            this.life = life;
            this.damage = damage;
        }
    }

    private final List<Wave> waves = new ArrayList<>();
    private final Set<Integer> struck = new HashSet<>();
    private int moveTicks, moveStart, shield, dashes, stepTicks, lastWave, told;
    private Vec3 way = new Vec3(1, 0, 0), from = Vec3.ZERO;
    @Nullable
    private LivingEntity hunted;
    @Nullable
    private MagicCircle mark;

    public ForsakenKnight(EntityType<? extends ForsakenKnight> type, Level level) {
        super(type, level, 300);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1200).add(Attributes.MOVEMENT_SPEED, 0.33)
                .add(Attributes.ATTACK_DAMAGE, 13).add(Attributes.ARMOR, 10).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOVE, (byte) 0).define(SHIELDED, false).define(GOLDEN, false).define(FURIOUS, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (MOVE.equals(key)) moveStart = tickCount;
    }

    public Move move() {
        return Move.values()[entityData.get(MOVE)];
    }

    /** For the model: how long the present move has been going on. */
    public float moveTime(float partialTick) {
        return tickCount - moveStart + partialTick;
    }

    /** The Royal Shield: no magic and no projectile gets through. */
    public boolean isShielded() {
        return entityData.get(SHIELDED);
    }

    /** The golden aura of his last third. */
    public boolean isGolden() {
        return entityData.get(GOLDEN);
    }

    /** After the Final Stand: red sword, more damage, a shockwave with every attack. */
    public boolean isFurious() {
        return entityData.get(FURIOUS);
    }

    @Override
    protected double arena() {
        return 60;
    }

    @Override
    protected float pause() {
        return super.pause() * (isFurious() ? 0.6F : 1);
    }

    private float power(float damage) {
        return skill(damage) * (isFurious() ? 1.35F : 1);
    }

    private void setFurious(boolean furious) {
        entityData.set(FURIOUS, furious);
        getAttribute(Attributes.ATTACK_DAMAGE).removeModifier(FURY);
        getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(FURY);
        if (!furious) return;
        getAttribute(Attributes.ATTACK_DAMAGE).addTransientModifier(new AttributeModifier(FURY, 0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(FURY, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    // ---------------------------------------------------------------- what he does next
    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        boolean sees = hasLineOfSight(target);
        if (!isFurious() && getHealth() <= getMaxHealth() * LAST_HEALTH) {
            begin(Move.FINAL);
            finalStandBegins(level);
        } else if (distance < 40 && ready(SHIELD, isFurious() ? 800 : 480)) {
            shield = SHIELD_TIME;
            level.sendParticles(ModParticles.GOLD.get(), getX(), getY() + 1.5, getZ(), 60, 1.2, 1.4, 1.2, 0.2);
            playSound(SoundEvents.BEACON_ACTIVATE, 3, 1.3F);
        } else if (distance < 40 && ready(LEGION, 620)) {
            begin(Move.LEGION);
            playSound(SoundEvents.RAID_HORN.value(), 6, 0.6F);
        } else if (distance < 36 && ready(PURSUIT, 440)) {
            List<LivingEntity> foes = foes(level, 40);
            hunted = foes.isEmpty() ? target : foes.get(random.nextInt(foes.size()));
            begin(Move.PURSUIT);
            pursuitBegins(level);
        } else if (distance < 14 && ready(KINGDOM, 340)) {
            begin(Move.KINGDOM);
            MagicCircle.place(level, this, MagicCircle.Kind.SEAL, position(), 5.5, KINGDOM_AT, 0).lasting(KINGDOM_AT + 2).tint(color());
            playSound(SoundEvents.TRIDENT_RETURN, 3, 0.5F);
        } else if (distance < SLASH_REACH && ready(SLASH, 90)) {
            begin(Move.SLASH);
        } else if (distance < 18 && sees && ready(SMASH, 170)) {
            begin(Move.SMASH);
        } else if (distance > 4 && distance < 30 && sees && ready(DASH, 130)) {
            begin(Move.DASH);
        } else if (distance > 3 && distance < 34 && sees && ready(QI, 110)) {
            begin(Move.QI);
        }
    }

    private void begin(Move next) {
        entityData.set(MOVE, (byte) next.ordinal());
        moveTicks = stepTicks = 0;
        struck.clear();
    }

    private void stop() {
        begin(Move.NONE);
        if (mark != null) mark.discard();
        mark = null;
        hunted = null;
    }

    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (move() == Move.NONE) return false;
        if (target == null || !target.isAlive()) {
            stop();
            return false;
        }
        moveTicks++;
        switch (move()) {
            case SLASH -> slash(level, target);
            case DASH -> dash(level, target);
            case QI -> swordQi(level, target);
            case SMASH -> groundSmash(level, target);
            case KINGDOM -> kingdomsEnd(level, target);
            case PURSUIT -> pursuit(level);
            case LEGION -> legion(level, target);
            case FINAL -> finalStand(level);
            default -> {}
        }
        return true;
    }

    // ---------------------------------------------------------------- tools
    private int color() {
        return isFurious() ? RED : GOLD;
    }

    private void aim(LivingEntity target) {
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
        if (to.length() > 0.1) way = to.normalize();
        Ghastanious.face(this, way);
        getLookControl().setLookAt(target, 60, 60);
    }

    private void strike(LivingEntity foe, float damage, Vec3 push) {
        foe.invulnerableTime = 0;
        foe.hurt(damageSources().mobAttack(this), power(damage));
        foe.setDeltaMovement(push);
        foe.hurtMarked = true;
    }

    private void blast(ServerLevel level, Vec3 at, double radius, float damage, double up) {
        level.sendParticles(ModParticles.GREAT_BLAST.get(), at.x, at.y + 0.6, at.z, 1 + (int) (radius / 4), radius / 3, 0.3, radius / 3, 0);
        level.sendParticles(ModParticles.MAGMA.get(), at.x, at.y + 0.4, at.z, 30, radius / 3, 0.2, radius / 3, 0);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.6F);
        for (LivingEntity foe : foes(level, 60)) {
            Vec3 away = foe.position().subtract(at);
            if (Math.hypot(away.x, away.z) > radius || Math.abs(away.y) > 5) continue;
            away = away.multiply(1, 0, 1).normalize();
            strike(foe, damage, new Vec3(away.x * 0.9, up, away.z * 0.9));
        }
    }

    private void wave(ServerLevel level, Vec3 at, double reach, float damage) {
        int life = (int) Math.round(reach / 0.8);
        waves.add(new Wave(at, reach, life, damage));
        MagicCircle.place(level, this, MagicCircle.Kind.WAVE, at, reach, 0, 0).lasting(life).tint(color());
        lastWave = tickCount;
    }

    /** What every attack gets on top once he has nothing left to lose. */
    private void aftershock(ServerLevel level) {
        if (!isFurious() || tickCount - lastWave < 12) return;
        wave(level, position(), 9, 6);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.2F);
    }

    // ---------------------------------------------------------------- Executioner's Slash
    private void slash(ServerLevel level, LivingEntity target) {
        if (moveTicks <= LOCK) aim(target);
        if (moveTicks == LOCK) {
            MagicCircle.place(level, this, MagicCircle.Kind.FAN, position(), SLASH_REACH, SLASH_AT - LOCK, 0).lasting(SLASH_AT - LOCK + 3).tint(RED).facing(way);
            playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 2, 0.5F);
        }
        if (moveTicks == SLASH_AT) {
            for (int i = -4; i <= 4; i++) {
                Vec3 p = position().add(way.yRot((float) Math.toRadians(i * 18)).scale(SLASH_REACH * 0.62)).add(0, 1.3, 0);
                level.sendParticles(ModParticles.SLASH.get(), p.x, p.y, p.z, 1, 0, 0, 0, 0);
                level.sendParticles(ModParticles.GOLD.get(), p.x, p.y, p.z, 6, 0.6, 0.3, 0.6, 0.2);
            }
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.4F);
            for (LivingEntity foe : foes(level, SLASH_REACH + 1.5)) {
                Vec3 to = foe.position().subtract(position()).multiply(1, 0, 1);
                if (to.length() > SLASH_REACH + 0.4 || to.length() > 1.2 && to.normalize().dot(way) < Math.cos(Math.toRadians(SLASH_HALF))) continue;
                strike(foe, 16, way.scale(0.9).add(0, 0.35, 0));
            }
            aftershock(level);
        }
        if (moveTicks >= SLASH_AT + 9) stop();
    }

    // ---------------------------------------------------------------- Royal Dash
    /** The line on the ground shows where he will run. */
    private void line(ServerLevel level, Vec3 direction, double length, int delay) {
        MagicCircle.place(level, this, MagicCircle.Kind.LINE, position(), length, delay, 0).lasting(delay + 4).tint(RED).facing(direction);
    }

    private boolean rush(ServerLevel level, float damage) {
        setDeltaMovement(way.x * 1.8, Math.min(0, getDeltaMovement().y), way.z * 1.8);
        hasImpulse = true;
        level.sendParticles(ModParticles.HOLY.get(), getX(), getY() + 1.2, getZ(), 5, 0.4, 0.8, 0.4, 0.03);
        level.sendParticles(isFurious() ? ModParticles.EMBER.get() : ModParticles.GOLD.get(), getX(), getY() + 1, getZ(), 8, 0.5, 0.9, 0.5, 0.05);
        for (LivingEntity foe : foes(level, 3)) if (struck.add(foe.getId())) {
            strike(foe, damage, way.scale(1.2).add(0, 0.4, 0));
            playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 2, 0.6F);
        }
        return horizontalCollision;
    }

    private void halt() {
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
    }

    private void dash(ServerLevel level, LivingEntity target) {
        if (moveTicks <= 3) aim(target);
        if (moveTicks == 3) line(level, way, 17, DASH_AT - 3);
        if (moveTicks < DASH_AT) return;
        if (moveTicks == DASH_AT) playSound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 3, 0.7F);
        boolean wall = moveTicks < DASH_AT + 10 && rush(level, 10);
        if (!wall && moveTicks < DASH_AT + 10) return;
        halt();
        aftershock(level);
        stop();
    }

    // ---------------------------------------------------------------- Sword Qi
    private void swordQi(ServerLevel level, LivingEntity target) {
        aim(target);
        int shots = phase() + (isFurious() ? 1 : 0), since = moveTicks - QI_AT;
        if (since < 0 || since % QI_EVERY != 0) return;
        if (since / QI_EVERY >= shots) {
            stop();
            return;
        }
        Vec3 at = position().add(0, 1.2, 0).add(way.scale(1.2)), to = target.getBoundingBox().getCenter().subtract(at);
        level.addFreshEntity(new SkyMissile(this, SkyMissile.Kind.QI, power(8), at, to, 1.2F));
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.8F);
        playSound(SoundEvents.TRIDENT_THROW.value(), 2, 1.4F);
        aftershock(level);
    }

    // ---------------------------------------------------------------- Ground Smash
    /** One straight shockwave, later three of them. */
    private int lines() {
        return phase() == 1 ? 1 : 3;
    }

    private Vec3 lineWay(int i) {
        return way.yRot((float) Math.toRadians((i - (lines() - 1) / 2.0) * 26));
    }

    private void groundSmash(ServerLevel level, LivingEntity target) {
        if (moveTicks <= LOCK) aim(target);
        if (moveTicks == LOCK) for (int i = 0; i < lines(); i++) line(level, lineWay(i), LINE, SMASH_AT - LOCK);
        if (moveTicks < SMASH_AT) return;
        if (moveTicks == SMASH_AT) {
            playSound(SoundEvents.ANVIL_LAND, 2, 0.5F);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.8F);
            aftershock(level);
        }
        double out = 1.5 + (moveTicks - SMASH_AT) * 1.8;
        if (out > LINE) {
            stop();
            return;
        }
        for (int i = 0; i < lines(); i++) {
            Vec3 p = ground(level, getX() + lineWay(i).x * out, getY(), getZ() + lineWay(i).z * out);
            earth(level, p, 26);
            level.sendParticles(isFurious() ? ModParticles.EMBER.get() : ModParticles.GOLD.get(), p.x, p.y + 0.8, p.z, 12, 0.8, 0.8, 0.8, 0.1);
            for (LivingEntity foe : foes(level, LINE + 3)) {
                if (Math.hypot(foe.getX() - p.x, foe.getZ() - p.z) > LINE_HALF + 0.4 || Math.abs(foe.getY() - p.y) > 2.5 || !struck.add(foe.getId())) continue;
                strike(foe, 12, new Vec3(0, 0.65, 0));
            }
        }
        if (moveTicks % 2 == 0) playSound(SoundEvents.DEEPSLATE_BREAK, 2, 0.5F);
    }

    private static void earth(ServerLevel level, Vec3 at, int count) {
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.3, at.z, count, 0.8, 0.5, 0.8, 0.3);
    }

    // ---------------------------------------------------------------- Kingdom's End
    private void kingdomsEnd(ServerLevel level, LivingEntity target) {
        if (moveTicks < KINGDOM_AT) {
            aim(target);
            circle(level, isFurious() ? ModParticles.EMBER.get() : ModParticles.GOLD.get(), position(), 7 * (1 - moveTicks / (double) KINGDOM_AT) + 0.8, 14);
            return;
        }
        if (moveTicks == KINGDOM_AT) {
            blast(level, position(), 5.5, 14, 0.6);
            earth(level, position(), 80);
            wave(level, position(), 20, 12);
        }
        if (phase() > 1 && moveTicks == KINGDOM_AT + 14) wave(level, position(), 20, 12);
        if (moveTicks >= KINGDOM_AT + 18) stop();
    }

    // ---------------------------------------------------------------- Unrelenting Pursuit
    private void pursuitBegins(ServerLevel level) {
        dashes = isFurious() ? 5 : 3;
        stepTicks = -10; // time to read the warning
        hunted.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120), this);
        if (hunted instanceof Player player) player.displayClientMessage(Component.translatable("message.veilrealms.knight.hunted").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
        mark = MagicCircle.place(level, this, MagicCircle.Kind.SEAL, hunted.position(), 2.2, 0, 0).lasting(200).tint(RED);
        playSound(SoundEvents.WARDEN_ANGRY, 4, 0.7F);
    }

    private void pursuit(ServerLevel level) {
        if (hunted == null || !hunted.isAlive() || dashes > 0 && distanceTo(hunted) > 60) {
            stop();
            return;
        }
        if (mark != null) mark.setPos(hunted.position());
        stepTicks++;
        if (dashes == 0) { // the last dash is over
            if (stepTicks < 14) return;
            blast(level, position(), EXPLOSION, 15, 0.8);
            aftershock(level);
            stop();
            return;
        }
        if (stepTicks <= 3) aim(hunted);
        if (stepTicks == 3) {
            from = position();
            struck.clear();
            line(level, way, Math.min(24, distanceTo(hunted) + 5), AIM - 3);
            playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 2, 0.6F);
        }
        if (stepTicks < AIM) return;
        double length = Math.min(24, hunted.position().subtract(from).multiply(1, 0, 1).dot(way) + 4);
        boolean wall = rush(level, 9);
        if (!wall && stepTicks < AIM + 14 && position().subtract(from).multiply(1, 0, 1).length() < Math.max(5, length)) return;
        halt();
        stepTicks = 0;
        if (--dashes > 0) {
            aftershock(level);
            return;
        }
        MagicCircle.place(level, this, MagicCircle.Kind.BURST, position(), EXPLOSION, 14, 0).tint(RED);
        playSound(SoundEvents.CREEPER_PRIMED, 4, 0.5F);
    }

    // ---------------------------------------------------------------- Legion of the Fallen
    private void legion(ServerLevel level, LivingEntity target) {
        aim(target);
        ring(level, ModParticles.DUSK.get(), 3);
        if (moveTicks == LEGION_AT) {
            List<LivingEntity> foes = foes(level, 40);
            int alive = level.getEntitiesOfClass(FallenKnight.class, getBoundingBox().inflate(80), LivingEntity::isAlive).size(), count = Math.min(MOST_FALLEN - alive, 3 + phase() + 2 * (party() - 1));
            for (int i = 0; i < count; i++) {
                Vec3 middle = (foes.isEmpty() ? this : foes.get(i % foes.size())).position();
                double a = (i + random.nextDouble() * 0.6) * 2 * Math.PI / count, r = 4 + random.nextDouble() * 3;
                Vec3 at = ground(level, middle.x + Math.cos(a) * r, middle.y, middle.z + Math.sin(a) * r);
                MagicCircle.place(level, this, MagicCircle.Kind.SEAL, at, 1.2, 0, 0).lasting(30).tint(0x8FD0FF);
                FallenKnight.call(level, this, at);
            }
            aftershock(level);
        }
        if (moveTicks >= LEGION_AT + 10) stop();
    }

    // ---------------------------------------------------------------- Final Stand
    /** The altar stands in the middle; the ground around it is one block lower. */
    private Vec3 middle(ServerLevel level) {
        return home() == null ? ground(level, getX(), getY(), getZ()) : Vec3.atBottomCenterOf(home().below());
    }

    private void finalStandBegins(ServerLevel level) {
        if (home() != null && position().distanceTo(Vec3.atBottomCenterOf(home())) > 2) blinkTo(level, Vec3.atBottomCenterOf(home()));
        for (LivingEntity foe : foes(level, 60)) if (foe instanceof Player player) player.displayClientMessage(Component.translatable("message.veilrealms.knight.final").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
        playSound(SoundEvents.WITHER_SPAWN, 5, 0.6F);
    }

    private void finalStand(ServerLevel level) {
        Vec3 middle = middle(level);
        level.sendParticles(ModParticles.GOLD.get(), getX(), getY() + 3.5, getZ(), 4, 0.4, 0.8, 0.4, 0.1);
        if (moveTicks == 30) {
            MagicCircle.place(level, this, MagicCircle.Kind.CRACK, middle, CRACKS, 0, 0).lasting(FINAL_AT - 10);
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 6, 0.4F);
            playSound(SoundEvents.DEEPSLATE_BREAK, 6, 0.3F);
        }
        if (moveTicks > 30 && moveTicks < FINAL_AT && moveTicks % 4 == 0) {
            double a = random.nextDouble() * 2 * Math.PI, r = 3 + random.nextDouble() * 22;
            level.sendParticles(ModParticles.MAGMA.get(), middle.x + Math.cos(a) * r, middle.y + 0.2, middle.z + Math.sin(a) * r, 6, 0.6, 0, 0.6, 0);
        }
        if (moveTicks == 45 || moveTicks == 80 || moveTicks == 115) {
            List<LivingEntity> foes = foes(level, 60);
            for (LivingEntity foe : foes) sword(level, foe.position());
            for (int i = 0; i < 6; i++) {
                double a = (i + random.nextDouble()) * Math.PI / 3, r = 6 + random.nextDouble() * 15;
                Vec3 at = middle.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                if (foes.stream().noneMatch(foe -> foe.position().distanceTo(at) < 7.8)) sword(level, at); // nobody stands below two of them
            }
            playSound(SoundEvents.TRIDENT_THUNDER.value(), 5, 0.6F);
        }
        if (moveTicks == FINAL_AT - 40) {
            MagicCircle.place(level, this, MagicCircle.Kind.SEAL, middle.add(0, 0.05, 0), MIDDLE_BLAST, 40, 0).lasting(42).tint(RED); // get out of this
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 6, 0.7F);
        }
        if (moveTicks == FINAL_AT) {
            setFurious(true);
            blast(level, middle, MIDDLE_BLAST, 16, 0.9);
            wave(level, middle, 28, 9);
            playSound(SoundEvents.LIGHTNING_BOLT_THUNDER, 6, 0.5F);
        }
        if (moveTicks >= FINAL_AT + 14) stop();
    }

    private void sword(ServerLevel level, Vec3 at) {
        MagicCircle.place(level, this, MagicCircle.Kind.SWORD, ground(level, at.x, at.y, at.z), 3.6, 34, power(15)).facing(new Vec3(1, 0, 0).yRot(random.nextFloat() * 6.28F));
    }

    // ---------------------------------------------------------------- what always goes on
    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (shield > 0) shield--;
        entityData.set(SHIELDED, shield > 0);
        if (!isGolden() && getHealth() <= getMaxHealth() * LAST_HEALTH) {
            entityData.set(GOLDEN, true);
            level.sendParticles(ModParticles.GOLD.get(), getX(), getY() + 1.5, getZ(), 120, 0.8, 1.2, 0.8, 0.6);
            playSound(SoundEvents.TOTEM_USE, 3, 0.7F);
        }
        List<LivingEntity> foes = waves.isEmpty() ? List.of() : foes(level, 70);
        for (Wave w : waves) {
            double r = w.reach * ++w.ticks / w.life;
            for (LivingEntity foe : foes) {
                double far = Math.hypot(foe.getX() - w.at.x, foe.getZ() - w.at.z);
                if (Math.abs(far - r) > 0.9 || Math.abs(foe.getY() - w.at.y) > 2.2 || !foe.onGround() || !w.hit.add(foe.getId())) continue;
                strike(foe, w.damage, new Vec3(0, 0.5, 0));
            }
        }
        waves.removeIf(w -> w.ticks >= w.life);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (isShielded() && (source.is(ModDamage.IS_MAGIC) || source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile)) {
            if (level() instanceof ServerLevel level && tickCount - told > 10) {
                told = tickCount;
                level.sendParticles(ModParticles.GOLD.get(), getX(), getY() + 1.5, getZ(), 12, 1.2, 1.2, 1.2, 0.1);
                playSound(SoundEvents.SHIELD_BLOCK, 1.5F, 1.2F);
                if (source.getEntity() instanceof Player player) player.displayClientMessage(Component.translatable("message.veilrealms.knight.shield").withStyle(ChatFormatting.GOLD), true);
            }
            return false;
        }
        return super.hurt(source, isGolden() ? amount * (1 - AURA) : amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt && level() instanceof ServerLevel level) aftershock(level);
        return hurt;
    }

    @Override
    protected void onReset(ServerLevel level) {
        stop();
        waves.clear();
        shield = 0;
        entityData.set(SHIELDED, false);
        entityData.set(GOLDEN, false);
        setFurious(false);
        for (FallenKnight servant : level.getEntitiesOfClass(FallenKnight.class, getBoundingBox().inflate(80))) servant.discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Furious", isFurious());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setFurious(tag.getBoolean("Furious"));
        entityData.set(GOLDEN, isFurious());
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4, 3, 4);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.55F;
    }
}