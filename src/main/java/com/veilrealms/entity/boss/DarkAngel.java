package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.IceMissile;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Fourth of the Sky Islands. Two wings are enough for most fights; all six mean the end of it. */
public class DarkAngel extends RealmBoss {
    public static final int SPEARS = 40;
    private static final int ORB = 0, WINGS = 1, STEP = 2, SIGIL = 3, SPEAR = 4, GREAT = 5;
    private static final int UNFOLD = 30, SHED = 105, HUSH = 26, GATES = 6;
    private static final int ASCEND = 34, BARRAGE = 200, CONVERGE = 45;
    private static final double GATE_RING = 11, GATE_HEIGHT = 5, FINALE = 13;
    /** Fire, ice, lightning, wind, dark, light. */
    private static final int[] ELEMENTS = {0xFF6A1E, 0x8FE8FF, 0xFFE34A, 0xBFF5D0, 0xA03CFF, 0xFFF8DC};
    private static final EntityDataAccessor<Boolean> SIX_WINGS = SynchedEntityData.defineId(DarkAngel.class, EntityDataSerializers.BOOLEAN), SPREAD = SynchedEntityData.defineId(DarkAngel.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SHIELD = SynchedEntityData.defineId(DarkAngel.class, EntityDataSerializers.INT);

    private enum Move { NONE, ORBS, FALLEN_WINGS, STEP, SPEARS, NOVA, APOCALYPSE, SERAPH }

    private final List<SkyMissile> feathers = new ArrayList<>();
    private final List<MagicCircle> gates = new ArrayList<>();
    private final SanctuaryTrial sanctuaries = new SanctuaryTrial(this);
    private Move move = Move.NONE;
    private int moveTicks, orbs;
    private boolean nova, seraph;
    private Vec3 middle = Vec3.ZERO;

    public DarkAngel(EntityType<? extends DarkAngel> type, Level level) {
        super(type, level, 280);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 950).add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.ARMOR, 7).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 44).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SIX_WINGS, false).define(SPREAD, false).define(SHIELD, SanctuaryTrial.SHRINES);
    }

    // ---------------------------------------------------------------- the shield and the sanctuaries
    public SanctuaryTrial sanctuaries() {
        return sanctuaries;
    }

    /** From 3, whole, to 0, gone. */
    public int shield() {
        return entityData.get(SHIELD);
    }

    boolean inGreatMove() {
        return move == Move.APOCALYPSE || move == Move.SERAPH;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float less = SanctuaryTrial.REDUCTION[sanctuaries.saved()];
        if (less == 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (level() instanceof ServerLevel level && source.getEntity() != null && invulnerableTime <= 10) {
            level.sendParticles(ModParticles.SHADE.get(), getX(), getY() + 1.4, getZ(), 8, 0.9, 1.1, 0.9, 0.1);
            playSound(SoundEvents.SHIELD_BLOCK, 0.8F, 0.7F);
        }
        return super.hurt(source, amount * (1 - less));
    }

    /** No blow brings him into the next phase, or kills him, before the sanctuary of this phase is safe. */
    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        float before = getHealth(), least = sanctuaries.leastHealth();
        super.actuallyHurt(source, amount);
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || getHealth() >= least || before < least && getHealth() >= before) return;
        setHealth(Math.min(before, least));
        if (level() instanceof ServerLevel level && !sanctuaries.isActive()) sanctuaries.tell(level, Component.translatable("message.veilrealms.sanctuary.holds").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    public boolean hasSixWings() {
        return entityData.get(SIX_WINGS);
    }

    public boolean isSpread() {
        return entityData.get(SPREAD);
    }

    @Override
    protected double arena() {
        return 72;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (phase() >= 2 && !sanctuaries.isActive() && distance < 30 && ready(GREAT, 560)) {
            // the Final Seraph only in the last phase, taking turns with the feathers
            seraph = phase() == 3 && !seraph;
            begin(seraph ? Move.SERAPH : Move.APOCALYPSE);
            middle = home() == null ? ground(level, getX(), getY(), getZ()) : Vec3.atBottomCenterOf(home());
            if (seraph) setNoGravity(true);
            playSound(SoundEvents.WITHER_SPAWN, 3, seraph ? 0.5F : 1.2F);
        } else if (distance < 7 && ready(WINGS, 200)) {
            begin(Move.FALLEN_WINGS);
            playSound(SoundEvents.PHANTOM_FLAP, 3, 0.5F);
        } else if (distance < 26 && ready(STEP, 150 - phase() * 15)) {
            shadowStep(level, target);
        } else if (distance < 28 && hasLineOfSight(target) && ready(SPEAR, 170 - phase() * 15)) {
            nova = !nova;
            begin(nova ? Move.SPEARS : Move.NOVA);
            playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 3, 0.6F);
        } else if (distance < 28 && ready(SIGIL, 190 - phase() * 20)) {
            for (LivingEntity foe : foes(level, 30)) {
                MagicCircle.place(level, this, MagicCircle.Kind.SIGIL, ground(level, foe.getX(), foe.getY(), foe.getZ()), 2.8, 26, skill(7));
            }
            swing(InteractionHand.MAIN_HAND);
            playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 2, 0.6F);
        } else if (distance < 26 && hasLineOfSight(target) && ready(ORB, 110 - phase() * 10)) {
            orbs = 3 + random.nextInt(3);
            begin(Move.ORBS);
        }
    }

    private void begin(Move next) {
        move = next;
        moveTicks = 0;
        entityData.set(SPREAD, next != Move.ORBS && next != Move.STEP);
    }

    private void stop() {
        move = Move.NONE;
        entityData.set(SPREAD, false);
        entityData.set(SIX_WINGS, false);
        setNoGravity(false);
        for (SkyMissile f : feathers) f.discard();
        for (MagicCircle g : gates) g.discard();
        feathers.clear();
        gates.clear();
    }

    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (move == Move.NONE) return false;
        if (target == null || !target.isAlive()) {
            stop();
            return false;
        }
        moveTicks++;
        getLookControl().setLookAt(target, 60, 60);
        Ghastanious.face(this, target.position().subtract(position()));
        switch (move) {
            case ORBS -> darkOrbs(level, target);
            case FALLEN_WINGS -> fallenWings(level);
            case STEP -> afterStep(level);
            case SPEARS -> spears(level, target);
            case NOVA -> spearNova(level);
            case APOCALYPSE -> featherApocalypse(level, target);
            case SERAPH -> finalSeraph(level, target);
            default -> {}
        }
        return true;
    }

    Vec3 hands() {
        return getEyePosition().subtract(0, 0.4, 0);
    }

    private static Vec3 aim(Vec3 from, LivingEntity target) {
        return target.getBoundingBox().getCenter().subtract(from);
    }

    static void plumes(ServerLevel level, Vec3 at, int count, double wide, double high, double speed) {
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.BLACK_FEATHER.get())), at.x, at.y, at.z, count, wide, high, wide, speed);
    }

    // ---------------------------------------------------------------- Dark Orb
    private void darkOrbs(ServerLevel level, LivingEntity target) {
        if (moveTicks % 5 != 0) return;
        int n = moveTicks / 5;
        Vec3 from = hands();
        SkyMissile orb = new SkyMissile(this, SkyMissile.Kind.ORB, skill(6), from, aim(from, target), 0.75F);
        if (n % 2 == 0) orb.follow(target, 0.09); // every other one knows where you are
        level.addFreshEntity(orb);
        swing(InteractionHand.MAIN_HAND);
        playSound(SoundEvents.WITHER_SHOOT, 1, 0.8F);
        if (n >= orbs) stop();
    }

    // ---------------------------------------------------------------- Fallen Wings
    private void fallenWings(ServerLevel level) {
        if (moveTicks < 16) {
            circle(level, ModParticles.SHADE.get(), position(), 9 * moveTicks / 16.0, 14);
            return;
        }
        if (moveTicks == 16) {
            plumes(level, position().add(0, 1.4, 0), 160, 2.5, 1, 0.35);
            blast(level, 9.5, 8, 2.0, 0.55);
        }
        if (moveTicks >= 26) stop();
    }

    /** Everybody around is hurt and thrown back. */
    private void blast(ServerLevel level, double radius, float damage, double flat, double up) {
        level.sendParticles(ModParticles.DUSK.get(), getX(), getY() + 1, getZ(), 80, radius / 3, 0.5, radius / 3, 0.25);
        level.sendParticles(ModParticles.BLAST.get(), getX(), getY() + 0.6, getZ(), 8, radius / 3, 0.3, radius / 3, 0);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.7F);
        for (LivingEntity foe : foes(level, radius)) {
            foe.invulnerableTime = 0;
            foe.hurt(damageSources().mobAttack(this), skill(damage));
            Vec3 away = foe.position().subtract(position()).multiply(1, 0, 1).normalize();
            foe.setDeltaMovement(away.x * flat, up, away.z * flat);
            foe.hurtMarked = true;
        }
    }

    // ---------------------------------------------------------------- Shadow Step
    /** Behind the victim in a cloud of black smoke; what stays behind is only an image. The blow follows at once. */
    private void shadowStep(ServerLevel level, LivingEntity target) {
        Vec3 from = position(), look = target.getLookAngle().multiply(1, 0, 1);
        Vec3 behind = target.position().subtract((look.length() < 0.01 ? new Vec3(0, 0, 1) : look.normalize()).scale(2));
        behind = ground(level, behind.x, behind.y, behind.z);
        if (!Ghastanious.stands(level, behind) || !blinkTo(level, behind)) return;
        BossEcho.leave(level, this, from, 0);
        for (Vec3 p : new Vec3[] {from, position()}) level.sendParticles(ModParticles.SMOKE.get(), p.x, p.y + 1.2, p.z, 40, 0.5, 1, 0.5, 0.03);
        begin(Move.STEP);
    }

    private void afterStep(ServerLevel level) {
        ring(level, ModParticles.SMOKE.get(), 4);
        if (moveTicks < 9) return;
        swing(InteractionHand.MAIN_HAND);
        blast(level, 4.5, 8, 0.7, 0.35);
        stop();
    }

    // ---------------------------------------------------------------- Divine Spear
    private void spear(ServerLevel level, Vec3 from, Vec3 way) {
        level.addFreshEntity(new SkyMissile(this, SkyMissile.Kind.SPEAR, skill(6), from, way, 1.5F));
    }

    private void spears(ServerLevel level, LivingEntity target) {
        if (moveTicks < 10 || moveTicks % 5 != 0) return;
        Vec3 from = hands();
        spear(level, from, aim(from, target).add(target.getDeltaMovement().multiply(6, 0, 6)));
        swing(InteractionHand.MAIN_HAND);
        playSound(SoundEvents.TRIDENT_THROW.value(), 2, 0.7F);
        if (moveTicks >= 30) stop();
    }

    /** Forty at once, in every direction. */
    private void spearNova(ServerLevel level) {
        if (moveTicks < 18) {
            ring(level, ModParticles.HOLY.get(), 2.2);
            return;
        }
        for (int i = 0; i < SPEARS; i++) {
            double a = i * 2 * Math.PI / SPEARS;
            spear(level, position().add(0, 1, 0), new Vec3(Math.cos(a), 0, Math.sin(a)));
        }
        playSound(SoundEvents.TRIDENT_THUNDER.value(), 2, 1.5F);
        stop();
    }

    // ---------------------------------------------------------------- Feather Apocalypse
    /** Feathers swarm around everybody, stop for a second, and all of them burst together. */
    private void featherApocalypse(ServerLevel level, LivingEntity target) {
        plumes(level, position().add(0, 1.5, 0), moveTicks < SHED ? 6 : 1, 1.5, 1.2, 0.2);
        if (moveTicks < UNFOLD) return;
        if (moveTicks < SHED) {
            List<LivingEntity> foes = foes(level, 36);
            if (foes.isEmpty()) return;
            LivingEntity foe = foes.get(moveTicks % foes.size());
            double a = random.nextDouble() * 2 * Math.PI;
            Vec3 from = position().add(Math.cos(a) * 1.8, 1 + random.nextDouble() * 2, Math.sin(a) * 1.8), way = aim(from, foe).add(random.nextGaussian() * 3, random.nextGaussian() * 1.5, random.nextGaussian() * 3);
            SkyMissile feather = new SkyMissile(this, SkyMissile.Kind.FEATHER, 0, from, way, 0.34F + random.nextFloat() * 0.12F).follow(foe, 0.12);
            level.addFreshEntity(feather);
            feathers.add(feather);
            if (moveTicks % 6 == 0) playSound(SoundEvents.PHANTOM_FLAP, 1.5F, 1.4F);
            return;
        }
        if (moveTicks == SHED) {
            for (SkyMissile f : feathers) f.halt();
            playSound(SoundEvents.BEACON_DEACTIVATE, 4, 0.5F);
        }
        if (moveTicks < SHED + HUSH) return;
        for (SkyMissile f : feathers) {
            if (f.isRemoved()) continue;
            level.sendParticles(ModParticles.BLAST.get(), f.getX(), f.getY(), f.getZ(), 1, 0, 0, 0, 0);
            plumes(level, f.position(), 3, 0.2, 0.2, 0.15);
        }
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.8F);
        for (LivingEntity foe : foes(level, 60)) {
            Vec3 at = foe.getBoundingBox().getCenter();
            long near = feathers.stream().filter(f -> !f.isRemoved() && f.position().distanceTo(at) < 3.2).count();
            if (near == 0) continue;
            foe.invulnerableTime = 0;
            foe.hurt(ModDamage.of(level, ModDamage.SHADOW, this), skill(Math.min(10, near) * 2));
        }
        stop();
    }

    // ---------------------------------------------------------------- Final Seraph
    /** Six gates of six elements shoot in turn, then all of them fall into the middle, and everything there is gone. */
    private void finalSeraph(ServerLevel level, LivingEntity target) {
        Vec3 way = middle.add(0, 7, 0).subtract(position());
        setDeltaMovement(way.scale(0.12));
        hasImpulse = true;
        entityData.set(SIX_WINGS, true);
        if (moveTicks % 3 == 0) plumes(level, position().add(0, 1.5, 0), 3, 1.6, 1.2, 0.1);
        if (moveTicks == ASCEND) for (int i = 0; i < GATES; i++) {
            double a = i * 2 * Math.PI / GATES;
            gates.add(MagicCircle.place(level, this, MagicCircle.Kind.GATE, middle.add(Math.cos(a) * GATE_RING, GATE_HEIGHT, Math.sin(a) * GATE_RING), 3, 0, 0).lasting(BARRAGE + CONVERGE).tint(ELEMENTS[i]));
            playSound(SoundEvents.BEACON_ACTIVATE, 4, 0.6F + i * 0.12F);
        }
        if (moveTicks > ASCEND + 15 && moveTicks < BARRAGE && moveTicks % 8 == 0) element(level, moveTicks / 8 % GATES);
        if (moveTicks == BARRAGE) {
            for (MagicCircle g : gates) g.setDeltaMovement(middle.add(0, 2, 0).subtract(g.position()).scale(1.0 / CONVERGE));
            MagicCircle.place(level, this, MagicCircle.Kind.SEAL, middle.add(0, 0.05, 0), FINALE, 0, 0).lasting(CONVERGE).tint(0xFF3050); // get out of this
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 6, 0.4F);
        }
        if (moveTicks > BARRAGE) for (MagicCircle g : gates) g.setPos(g.position().add(g.getDeltaMovement()));
        if (moveTicks < BARRAGE + CONVERGE) return;
        level.sendParticles(ModParticles.GREAT_BLAST.get(), middle.x, middle.y + 1.5, middle.z, 14, FINALE / 2.5, 1.5, FINALE / 2.5, 0);
        level.sendParticles(ModParticles.HOLY.get(), middle.x, middle.y + 1, middle.z, 300, 1, 1, 1, 0.9);
        plumes(level, middle.add(0, 1.5, 0), 200, 4, 2, 0.5);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 6, 0.4F);
        for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(FINALE, 7, FINALE), e -> e.isAlive() && MagicCircle.isEnemy(this, e))) {
            double far = Math.hypot(foe.getX() - middle.x, foe.getZ() - middle.z);
            if (far > FINALE) continue;
            foe.invulnerableTime = 0;
            foe.hurt(damageSources().indirectMagic(this, this), skill((float) (24 * (1 - far / (FINALE * 1.6)))));
        }
        stop();
    }

    private void element(ServerLevel level, int i) {
        List<LivingEntity> foes = foes(level, 44);
        if (foes.isEmpty() || i >= gates.size()) return;
        LivingEntity foe = foes.get(random.nextInt(foes.size()));
        Vec3 from = gates.get(i).position(), way = aim(from, foe);
        switch (i) {
            case 0 -> {
                for (int k = -1; k <= 1; k++) level.addFreshEntity(new SkyMissile(this, SkyMissile.Kind.FIREBALL, skill(4), from, way.yRot(k * 0.12F), 1.2F));
            }
            case 1 -> {
                for (int k = -1; k <= 1; k++) level.addFreshEntity(new IceMissile(this, IceMissile.Kind.CRYSTAL, 0.5F, skill(3)).from(from).fly(way.yRot(k * 0.15F), 1.2F));
            }
            case 2 -> MagicCircle.place(level, this, MagicCircle.Kind.THUNDER, ground(level, foe.getX(), foe.getY(), foe.getZ()), 2.4, 18, skill(7));
            case 3 -> MagicCircle.place(level, this, MagicCircle.Kind.TORNADO, ground(level, from.x, middle.y, from.z), 1.5, 6, skill(4)).lasting(90).chase(foe);
            case 4 -> level.addFreshEntity(new SkyMissile(this, SkyMissile.Kind.ORB, skill(6), from, way, 0.7F).follow(foe, 0.1));
            default -> spear(level, from, way);
        }
        playSound(SoundEvents.EVOKER_CAST_SPELL, 2, 0.7F + i * 0.12F);
    }

    // ---------------------------------------------------------------- housekeeping
    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (move == Move.NONE && isNoGravity()) stop(); // the world was saved in the middle of something
        sanctuaries.tick(level, target);
        entityData.set(SHIELD, SanctuaryTrial.SHRINES - sanctuaries.saved());
    }

    @Override
    protected void onReset(ServerLevel level) {
        stop();
        seraph = false;
        sanctuaries.reset();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Sanctuaries", sanctuaries.saved());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        sanctuaries.setSaved(tag.getInt("Sanctuaries"));
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3, 2, 3);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ILLUSIONER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ILLUSIONER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ILLUSIONER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }
}
