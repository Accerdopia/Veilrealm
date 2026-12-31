package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEffects;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Second of the Fungal Forest. It swims through the ground as if it were water: half of it shows while it circles its
 * prey, nothing at all while it dives. It hunts one player at a time, and in the end it drowns the whole arena.
 */
public class ShadowShark extends RealmBoss {
    public enum Move { NONE, DIVE, RUSH, BITE, PULL, BELOW, WHIRL, APEX, STRANDED }

    public static final int MARKED = 240, APEX_TIME = 470;
    /** How far the water of the Apex Predator stands above the ground, and how wide its last blow is. */
    public static final double FLOOD = 1.15, APEX_RADIUS = 10, WHIRL_RADIUS = 18;
    private static final int DIVE = 0, RUSH = 1, SPLASH = 2, MARK = 3, CURRENT = 4, BELOW = 5;
    private static final int AIM = 16, DASH = 24, LURK = 28, WARN = 20, FINAL_WARN = 48, STRANDED_TIME = 70, BELOW_BURST = 80, WHIRL_TIME = 130, FINALE = 400;
    private static final double SWIM = 0.75, DEEP = 6, YARD = 36;
    private static final float MARK_BONUS = 1.25F, APEX_BONUS = 1.3F;
    private static final EntityDataAccessor<Byte> MOVE = SynchedEntityData.defineId(ShadowShark.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> FLOODED = SynchedEntityData.defineId(ShadowShark.class, EntityDataSerializers.FLOAT);
    /** There is no water. */
    private static final float DRY = -1000;

    private final List<SharkFin> fins = new ArrayList<>();
    private final Set<Integer> rammed = new HashSet<>();
    @Nullable
    private LivingEntity marked;
    private int ticks, rushes, biteWait = 40, whirlWait = 300, apexWait, markTicks;
    private Vec3 spot = Vec3.ZERO, dash = Vec3.ZERO;
    private double angle;
    private int turn = 1;
    private boolean leaping;

    public ShadowShark(EntityType<? extends ShadowShark> type, Level level) {
        super(type, level, 240);
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1100).add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 11).add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOVE, (byte) 0).define(FLOODED, DRY);
    }

    public Move move() {
        return Move.values()[entityData.get(MOVE)];
    }

    public boolean isApex() {
        return entityData.get(FLOODED) != DRY;
    }

    /** The height of the water while the Apex Predator hunts. */
    public float flood() {
        return entityData.get(FLOODED);
    }

    @Nullable
    public LivingEntity marked() {
        return marked;
    }

    public List<SharkFin> fins() {
        return fins;
    }

    @Override
    protected boolean usesMelee() {
        return false;
    }

    /** It hardly ever lets go of its prey: otherwise it would be easier than the Magician before it. */
    @Override
    protected float pause() {
        return 0.65F;
    }

    @Override
    protected double arena() {
        return 52;
    }

    @Override
    protected boolean isHelpless() {
        return move() == Move.STRANDED;
    }

    // ---------------------------------------------------------------- damage
    /** Harder against the marked one, and harder while it is the Apex Predator. */
    float bite(LivingEntity victim, float damage) {
        return skill(damage) * (victim == marked ? MARK_BONUS : 1) * (isApex() ? APEX_BONUS : 1);
    }

    private void strike(ServerLevel level, LivingEntity victim, float damage) {
        victim.invulnerableTime = 0;
        victim.hurt(ModDamage.of(level, ModDamage.SHADOW, this), bite(victim, damage));
    }

    private static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    // ---------------------------------------------------------------- the ground is its water
    /** Where the ground or the water ends at this place, near the height of the arena. */
    Vec3 surface(ServerLevel level, double x, double z) {
        LivingEntity near = prey();
        double y = home() != null ? home().getY() : near != null ? near.getY() : getY() + 2;
        Vec3 at = ground(level, x, y, z);
        BlockPos.MutableBlockPos p = BlockPos.containing(at).mutable();
        double top = at.y;
        for (int i = 0; i < 6 && !level.getFluidState(p).isEmpty(); i++) {
            top = p.getY() + 0.9;
            p.move(0, 1, 0);
        }
        return new Vec3(x, isApex() ? flood() - 0.1 : top, z);
    }

    /** One tick of swimming towards a place, so many blocks below the surface. */
    private void swim(ServerLevel level, Vec3 to, double speed, double depth) {
        Vec3 way = to.subtract(position()).multiply(1, 0, 1), v = getDeltaMovement().multiply(1, 0, 1);
        double far = way.length();
        v = v.lerp(far < 0.05 ? Vec3.ZERO : way.scale(Math.min(1, speed / far)), 0.16);
        float up = (float) Mth.clamp((surface(level, getX() + v.x, getZ() + v.z).y - depth - getY()) * 0.3, -0.6, 0.6);
        setDeltaMovement(v.x, up, v.z);
        face(v);
        if (depth < 2 && v.length() > 0.08 && tickCount % 2 == 0) level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + depth + 0.1, getZ(), 6, 0.9, 0.05, 0.9, 0.1);
    }

    private void face(Vec3 way) {
        if (way.horizontalDistanceSqr() < 1.0E-4) return;
        float yaw = Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 24);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** Exactly as fast as told: no friction, no current, no walls. */
    @Override
    public void travel(Vec3 input) {
        if (!level().isClientSide && !isNoAi()) setPos(position().add(getDeltaMovement()));
        calculateEntityAnimation(false);
    }

    // ---------------------------------------------------------------- whom it hunts
    @Nullable
    private LivingEntity prey() {
        return marked != null && marked.isAlive() && !marked.isRemoved() ? marked : getTarget();
    }

    /** Predator Sense: it knows who is the weakest. Predator's Mark: and then it wants nobody else. */
    private void mark(ServerLevel level) {
        LivingEntity weakest = foes(level, 48).stream().min(Comparator.comparingDouble(e -> e.getHealth() / e.getMaxHealth())).orElse(null);
        if (weakest == null) return;
        marked = weakest;
        markTicks = MARKED;
        setTarget(weakest);
        weakest.addEffect(new MobEffectInstance(ModEffects.PREDATOR_MARK, MARKED), this);
        circle(level, ModParticles.DUSK.get(), position().add(0, 1, 0), 3, 24);
        circle(level, ModParticles.DUSK.get(), weakest.position().add(0, 0.2, 0), 1.4, 24);
        playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3, 1.4F);
        weakest.playSound(SoundEvents.WARDEN_HEARTBEAT, 3, 0.8F);
        tell(level, Component.translatable("message.veilrealms.shark.marked", weakest.getDisplayName()).withStyle(ChatFormatting.DARK_AQUA));
    }

    private void unmark() {
        if (marked != null) marked.removeEffect(ModEffects.PREDATOR_MARK);
        marked = null;
        markTicks = 0;
    }

    private void tell(ServerLevel level, Component text) {
        for (ServerPlayer player : level.players()) if (player.distanceTo(this) < 64) player.displayClientMessage(text, true);
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        fins.removeIf(Entity::isRemoved);
        if (markTicks > 0) {
            if (--markTicks == 0 || marked == null || !marked.isAlive() || marked.isRemoved()) unmark();
            else {
                if (getTarget() != marked) setTarget(marked);
                double a = markTicks * 0.3;
                for (int i = 0; i < 2; i++) level.sendParticles(ModParticles.DUSK.get(), marked.getX() + Math.cos(a + i * Math.PI) * 0.5, marked.getY() + marked.getBbHeight() + 0.7, marked.getZ() + Math.sin(a + i * Math.PI) * 0.5, 1, 0, 0, 0, 0);
            }
        }
        if (target != null) return;
        if (move() != Move.NONE) finish();
        swim(level, home() != null ? Vec3.atBottomCenterOf(home()) : position(), 0.2, SWIM); // it would never stop by itself
    }

    // ---------------------------------------------------------------- what it does next
    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (biteWait > 0) biteWait--;
        if (whirlWait > 0) whirlWait--;
        if (apexWait > 0) apexWait--;
        double far = flat(target.position(), position());
        if (phase() >= 3 && apexWait <= 0) start(Move.APEX);
        else if (far < 4.6 && biteWait <= 0) start(Move.BITE);
        else if (markTicks <= 0 && ready(MARK, 400)) mark(level);
        else if (phase() >= 2 && whirlWait <= 0) start(Move.WHIRL);
        else if (phase() >= 2 && ready(BELOW, 420)) start(Move.BELOW);
        else if (ready(RUSH, 170 - phase() * 20)) {
            rushes = phase();
            start(Move.RUSH);
        } else if (ready(DIVE, 210 - phase() * 25)) start(Move.DIVE);
        else if (ready(SPLASH, 230 - phase() * 20)) splash(level);
        else if (far < 15 && far > 4 && ready(CURRENT, 280)) start(Move.PULL);
        else circleAround(level, target);
    }

    /** Around the prey in a ring that gets narrower, until it is close enough for a bite. */
    private void circleAround(ServerLevel level, LivingEntity target) {
        if (tickCount % 160 == 0 && random.nextBoolean()) turn = -turn;
        angle += turn * 0.05;
        double r = 3.4 + 5 * Math.min(1, biteWait / 40.0);
        swim(level, inYard(target.position().add(Math.cos(angle) * r, 0, Math.sin(angle) * r)), 0.42 + phase() * 0.03, SWIM);
    }

    private Vec3 inYard(Vec3 goal) {
        if (home() == null) return goal;
        Vec3 middle = Vec3.atBottomCenterOf(home()), out = goal.subtract(middle).multiply(1, 0, 1);
        return out.length() > YARD ? middle.add(out.normalize().scale(YARD)).add(0, goal.y - middle.y, 0) : goal;
    }

    private void start(Move move) {
        entityData.set(MOVE, (byte) move.ordinal());
        ticks = 0;
        leaping = false;
        rammed.clear();
    }

    private void finish() {
        if (move() == Move.APEX) entityData.set(FLOODED, DRY);
        fins.forEach(Entity::discard);
        fins.clear();
        start(Move.NONE);
    }

    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        LivingEntity prey = prey();
        if (move() == Move.NONE) return false;
        if (prey == null) {
            finish();
            return false;
        }
        ticks++;
        switch (move()) {
            case DIVE -> {
                if (dive(level, prey, ticks, LURK, WARN, 2.8, 9)) finish();
            }
            case RUSH -> {
                if (rush(level, prey, ticks) && --rushes > 0) again();
                else if (ticks > AIM + DASH) finish();
            }
            case BITE -> abyssalBite(level, prey);
            case PULL -> pull(level, prey);
            case BELOW -> below(level, prey);
            case WHIRL -> whirl(level);
            case APEX -> apex(level, prey);
            case STRANDED -> {
                swim(level, position(), 0, 0.15);
                if (ticks % 8 == 0) level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.5, getZ(), 12, 1, 0.3, 1, 0.1);
                if (ticks >= STRANDED_TIME) finish();
            }
            default -> {}
        }
        return move() != Move.NONE;
    }

    private void again() {
        ticks = 0;
        rammed.clear();
    }

    // ---------------------------------------------------------------- Shadow Dive
    /** Down, along below the prey, a dark circle where it will come up, and out. True when it is back in the water. */
    private boolean dive(ServerLevel level, LivingEntity prey, int t, int lurk, int warn, double radius, float damage) {
        if (t == 1) playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 2.5F, 0.6F);
        if (t < lurk) {
            swim(level, prey.position(), 0.7, DEEP);
            if (t > 12 && t % 3 == 0) {
                Vec3 at = surface(level, getX(), getZ());
                level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y + 0.1, at.z, 5, 0.6, 0.05, 0.6, 0.02);
            }
            return false;
        }
        if (t == lurk) {
            spot = surface(level, prey.getX() + prey.getKnownMovement().x * 6, prey.getZ() + prey.getKnownMovement().z * 6);
            MagicCircle.place(level, this, MagicCircle.Kind.SEAL, spot.add(0, 0.08, 0), radius, 0, 0).lasting(warn + 4).tint(isApex() ? 0xC22A3A : 0x2FA8A0);
            playSound(SoundEvents.WARDEN_HEARTBEAT, 4, 1);
        }
        if (t < lurk + warn) {
            swim(level, spot, 1, DEEP);
            return false;
        }
        if (t == lurk + warn) burst(level, spot, radius, damage);
        return leap(level);
    }

    /** Out of the ground, with everybody in the circle thrown into the air. */
    private void burst(ServerLevel level, Vec3 at, double radius, float damage) {
        setPos(at.x, at.y - 2.5, at.z);
        setDeltaMovement(0, 0.95, 0);
        leaping = true;
        for (LivingEntity foe : foes(level, 48)) {
            if (flat(foe.position(), at) > radius + 0.4 || Math.abs(foe.getY() - at.y) > 4) continue;
            strike(level, foe, damage);
            foe.setDeltaMovement(foe.getKnownMovement().x, 0.85, foe.getKnownMovement().z);
            foe.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.5, at.z, 160, radius / 2, 0.8, radius / 2, 0.5);
        level.sendParticles(ModParticles.BLAST.get(), at.x, at.y + 0.5, at.z, (int) (radius * 2), radius / 2, 0.3, radius / 2, 0);
        level.sendParticles(ModParticles.DUSK.get(), at.x, at.y + 0.5, at.z, 50, radius / 3, 0.6, radius / 3, 0.15);
        playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 4, 0.5F);
        playSound(SoundEvents.RAVAGER_ROAR, 3, 0.7F);
    }

    private boolean leap(ServerLevel level) {
        if (!leaping) return true;
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.x, v.y - 0.075, v.z);
        double down = surface(level, getX(), getZ()).y - SWIM;
        if (v.y < 0 && getY() + v.y <= down) {
            setDeltaMovement(Vec3.ZERO);
            setPos(getX(), down, getZ());
            leaping = false;
            level.sendParticles(ParticleTypes.SPLASH, getX(), down + 1, getZ(), 60, 1.2, 0.3, 1.2, 0.3);
            playSound(SoundEvents.GENERIC_SPLASH, 2.5F, 0.6F);
        }
        return !leaping;
    }

    // ---------------------------------------------------------------- Shark Rush
    /** Aims, then goes straight through whoever stands in the way. True in the tick in which a rush is over. */
    private boolean rush(ServerLevel level, LivingEntity prey, int t) {
        int aim = isApex() ? AIM - 4 : AIM;
        if (t < aim) {
            Vec3 way = prey.position().subtract(position());
            swim(level, position(), 0, SWIM);
            face(way);
            Vec3 to = way.multiply(1, 0, 1).normalize();
            if (t % 2 == 0) for (int i = 2; i < 18; i += 2) {
                Vec3 at = surface(level, getX() + to.x * i, getZ() + to.z * i);
                level.sendParticles(ModParticles.DUSK.get(), at.x, at.y + 0.2, at.z, 1, 0.1, 0, 0.1, 0);
            }
            if (t == 1) playSound(SoundEvents.RAVAGER_STUNNED, 3, 0.6F);
            return false;
        }
        if (t == aim) {
            dash = prey.position().add(prey.getKnownMovement().multiply(5, 0, 5)).subtract(position()).multiply(1, 0, 1).normalize().scale(isApex() ? 1.5 : 1.2);
            playSound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 3, 0.7F);
        }
        Vec3 next = position().add(dash.scale(2));
        boolean over = t >= aim + DASH - 1 || inYard(next) != next;
        if (inYard(next) != next) dash = dash.scale(0.5);
        double up = Mth.clamp((surface(level, next.x, next.z).y - SWIM + 0.35 - getY()) * 0.4, -0.6, 0.6);
        setDeltaMovement(dash.x, up, dash.z);
        face(dash);
        level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 1, getZ(), 24, 1, 0.3, 1, 0.3);
        level.sendParticles(ModParticles.DUSK.get(), getX(), getY() + 1, getZ(), 4, 0.8, 0.4, 0.8, 0.02);
        for (LivingEntity foe : foes(level, 8)) {
            if (!foe.getBoundingBox().intersects(getBoundingBox().inflate(0.7).move(dash.scale(0.5))) || !rammed.add(foe.getId())) continue;
            strike(level, foe, 8);
            foe.setDeltaMovement(dash.x * 0.9, 0.5, dash.z * 0.9);
            foe.hurtMarked = true;
            playSound(SoundEvents.RAVAGER_ATTACK, 2.5F, 0.7F);
        }
        return over;
    }

    // ---------------------------------------------------------------- Abyssal Bite, Toxic Splash, Dark Current
    private void abyssalBite(ServerLevel level, LivingEntity prey) {
        Vec3 way = prey.position().subtract(position()).multiply(1, 0, 1);
        if (ticks < 12) {
            swim(level, position(), 0, SWIM - 0.3);
            face(way);
            if (ticks == 1) playSound(SoundEvents.WARDEN_ANGRY, 2.5F, 1.3F);
            return;
        }
        if (ticks == 12) {
            Vec3 look = Vec3.directionFromRotation(0, getYRot());
            for (LivingEntity foe : foes(level, 7)) {
                Vec3 to = foe.position().subtract(position()).multiply(1, 0, 1);
                if (to.length() > 5.4 || to.length() > 1 && to.normalize().dot(look) < 0.45) continue;
                strike(level, foe, 12);
                foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
                level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, foe.getX(), foe.getY() + 1, foe.getZ(), 12, 0.3, 0.4, 0.3, 0.2);
            }
            setDeltaMovement(look.scale(0.7));
            playSound(SoundEvents.EVOKER_FANGS_ATTACK, 3, 0.5F);
        }
        setDeltaMovement(getDeltaMovement().scale(0.8));
        if (ticks < 24) return;
        biteWait = 60 - phase() * 8;
        finish();
    }

    /** The tail throws the swamp at everybody. */
    private void splash(ServerLevel level) {
        for (LivingEntity foe : foes(level, 40)) for (int i = 0; i < 2 + phase(); i++) {
            double a = random.nextDouble() * 2 * Math.PI, r = i == 0 ? 0 : 2.5 + random.nextDouble() * 5;
            Vec3 at = surface(level, foe.getX() + Math.cos(a) * r, foe.getZ() + Math.sin(a) * r);
            MagicCircle.place(level, this, MagicCircle.Kind.TOXIC, at.add(0, 0.05, 0), 2.4, 22, skill(1.6F));
            level.sendParticles(ModParticles.VENOM.get(), at.x, at.y + 3, at.z, 14, 0.8, 1.6, 0.8, 0.02);
        }
        level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 1.5, getZ(), 90, 1.4, 0.6, 1.4, 0.5);
        playSound(SoundEvents.SLIME_ATTACK, 3, 0.4F);
        playSound(SoundEvents.GENERIC_SPLASH, 3, 0.6F);
    }

    private void drag(LivingEntity foe, Vec3 to, double inwards, double around) {
        Vec3 way = to.subtract(foe.position()).multiply(1, 0, 1);
        if (way.length() < 0.4) return;
        Vec3 in = way.normalize();
        // on top of how it really moves: the server does not brake players, and a push every tick would add up
        foe.setDeltaMovement(foe.getKnownMovement().add(in.x * inwards - in.z * around, 0, in.z * inwards + in.x * around));
        foe.hurtMarked = true;
    }

    /** Pulls everybody near towards its teeth. */
    private void pull(ServerLevel level, LivingEntity prey) {
        swim(level, position(), 0, SWIM);
        face(prey.position().subtract(position()));
        if (ticks == 1) playSound(SoundEvents.CONDUIT_ACTIVATE, 4, 0.5F);
        for (LivingEntity foe : foes(level, 17)) drag(foe, position(), 0.085, 0);
        for (int i = 0; i < 6; i++) {
            double a = random.nextDouble() * 2 * Math.PI, r = 16 - ticks % 14;
            Vec3 at = surface(level, getX() + Math.cos(a) * r, getZ() + Math.sin(a) * r);
            level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.2, at.z, 6, 0.4, 0.05, 0.4, 0.1);
            level.sendParticles(ParticleTypes.NAUTILUS, at.x, at.y + 0.8, at.z, 1, 0.2, 0.2, 0.2, 0);
        }
        if (ticks >= 42 || ticks > 12 && flat(prey.position(), position()) < 3) start(Move.BITE);
    }

    // ---------------------------------------------------------------- Death Below
    /** Fins around everybody. Where they stop, something comes out of the ground. */
    private void below(ServerLevel level, LivingEntity prey) {
        if (ticks == 1) {
            playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 2.5F, 0.5F);
            tell(level, Component.translatable("message.veilrealms.shark.below").withStyle(ChatFormatting.DARK_AQUA));
            int each = 2 + phase();
            for (LivingEntity foe : foes(level, 44)) for (int i = 0; i < each; i++) fins.add(SharkFin.place(level, this, foe, false, i * 2 * Math.PI / each));
        }
        if (ticks < BELOW_BURST) {
            swim(level, prey.position(), 0.7, DEEP);
            if (ticks % 20 == 0) playSound(SoundEvents.WARDEN_HEARTBEAT, 4, 0.8F + ticks * 0.006F);
            if (ticks == SharkFin.CIRCLING + 2) for (SharkFin fin : fins) MagicCircle.place(level, this, MagicCircle.Kind.BURST, fin.position().add(0, 0.08, 0), 2.1, BELOW_BURST - ticks, 0).tint(0x2FA8A0);
            return;
        }
        if (ticks == BELOW_BURST) {
            Vec3 at = fins.stream().map(Entity::position).min(Comparator.comparingDouble(p -> flat(p, prey.position()))).orElse(surface(level, prey.getX(), prey.getZ()));
            // whoever stands at a fin is bitten, but only once, no matter how many fins are there
            for (LivingEntity foe : foes(level, 48)) if (fins.stream().anyMatch(f -> flat(f.position(), foe.position()) < 2.4)) {
                strike(level, foe, 10);
                foe.setDeltaMovement(foe.getKnownMovement().x, 0.7, foe.getKnownMovement().z);
                foe.hurtMarked = true;
            }
            fins.forEach(Entity::discard);
            fins.clear();
            burst(level, at, 0, 0); // it is only seen at one of them
        }
        if (leap(level)) finish();
    }

    // ---------------------------------------------------------------- Swamp Devourer
    /** A whirlpool in the middle of the arena. It pulls harder and harder, and its mouth is in the centre. */
    private void whirl(ServerLevel level) {
        if (ticks == 1) {
            spot = home() != null ? surface(level, home().getX() + 0.5, home().getZ() + 0.5) : surface(level, getX(), getZ());
            MagicCircle.place(level, this, MagicCircle.Kind.WHIRL, spot.add(0, 0.12, 0), WHIRL_RADIUS, 0, 0).lasting(WHIRL_TIME + 8);
            tell(level, Component.translatable("message.veilrealms.shark.whirl").withStyle(ChatFormatting.DARK_AQUA));
            playSound(SoundEvents.CONDUIT_ACTIVATE, 5, 0.4F);
        }
        if (ticks < WHIRL_TIME) {
            swim(level, spot, 1, DEEP - 2);
            double strength = Mth.lerp(ticks / (double) WHIRL_TIME, 0.03, 0.085);
            for (LivingEntity foe : foes(level, 48)) {
                double far = flat(foe.position(), spot);
                if (far > WHIRL_RADIUS + 2 || Math.abs(foe.getY() - spot.y) > 4) continue;
                drag(foe, spot, strength, 0.035);
                if (far < 3.4 && ticks % 10 == 0) strike(level, foe, 3);
            }
            if (ticks % 15 == 0) playSound(SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 4, 0.6F);
            return;
        }
        if (ticks == WHIRL_TIME) burst(level, spot, 5, 10);
        if (!leap(level)) return;
        whirlWait = 640;
        finish();
    }

    // ---------------------------------------------------------------- Apex Predator
    /** The arena drowns in the dark. Shadows hunt everybody, the shark rushes again and again, and then it comes up below everything. */
    private void apex(ServerLevel level, LivingEntity prey) {
        int t = ticks;
        if (t == 1) {
            Vec3 floor = surface(level, home() != null ? home().getX() + 3.5 : prey.getX(), home() != null ? home().getZ() + 0.5 : prey.getZ());
            entityData.set(FLOODED, (float) (floor.y + FLOOD));
            tell(level, Component.translatable("message.veilrealms.shark.apex").withStyle(ChatFormatting.DARK_RED));
            playSound(SoundEvents.WARDEN_ROAR, 5, 0.6F);
            playSound(SoundEvents.AMBIENT_UNDERWATER_ENTER, 5, 0.6F);
        }
        if (t < 40) {
            swim(level, prey.position(), 0.5, DEEP);
            return;
        }
        if (t == 40) {
            List<LivingEntity> foes = foes(level, 48);
            for (int i = 0; i < 3 + party() && !foes.isEmpty(); i++) fins.add(SharkFin.place(level, this, foes.get(i % foes.size()), true, i * 1.9));
            again();
            ticks = t;
        }
        if (t < FINALE) {
            int cycle = (t - 40) % 60; // out of the deep, aim, rush, and down again
            if (cycle == 0) rammed.clear();
            if (cycle < 14) swim(level, prey.position().add(Math.cos(t) * 9, 0, Math.sin(t) * 9), 0.7, cycle < 6 ? 3 : SWIM);
            else if (cycle - 13 <= AIM - 4 + DASH) rush(level, prey, cycle - 13);
            else swim(level, prey.position(), 0.6, 3);
            return;
        }
        if (t == FINALE) {
            fins.forEach(Entity::discard);
            fins.clear();
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 5, 0.5F);
        }
        if (dive(level, prey, t - FINALE + 5, 12, FINAL_WARN, APEX_RADIUS, 17)) {
            finish();
            apexWait = 1100;
            start(Move.STRANDED);
        } else if (t > APEX_TIME + 60) finish();
    }

    // ---------------------------------------------------------------- housekeeping
    /** Comes up out of the ground instead of standing on its altar. */
    @Override
    protected void emerge(ServerLevel level, int ticksLeft) {
        if (home() == null) return;
        Vec3 at = Vec3.atBottomCenterOf(home());
        setPos(at.x, at.y - 1 - ticksLeft * 0.09, at.z);
        setDeltaMovement(Vec3.ZERO);
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.3, at.z, 14, 1.4, 0.1, 1.4, 0.2);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypes.FALL)) return false;
        return super.hurt(source, amount);
    }

    @Override
    protected void enterPhase(ServerLevel level, int phase) {
        if (phase == 3) apexWait = 0;
    }

    @Override
    protected void onReset(ServerLevel level) {
        finish();
        unmark();
        apexWait = 0;
        biteWait = 40;
        whirlWait = 300;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            fins.forEach(Entity::discard);
            fins.clear();
            unmark();
        }
        super.remove(reason);
    }

    @Override
    public boolean isInWall() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {}

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected boolean isAffectedByFluids() {
        return false;
    }

    /** Most of it is inside the ground, where it is pitch dark. */
    @Override
    public Vec3 getLightProbePosition(float partialTick) {
        return super.getLightProbePosition(partialTick).add(0, 2, 0);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }
}
