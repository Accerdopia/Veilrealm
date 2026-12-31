package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Lord of plague and shadow. Her hits take a share of the victim's current health, so every one of them
 * has an answer: turn around (Shadow Walker), step out of the ring (Pandemic Horror), break the crystals
 * (Realm Expansion), drink milk early (Shadow Assassination). She comes back once, with twice the health.
 */
public class Pandea extends RealmBoss {
    public static final int HEALTH = FINAL_HEALTH / 3, DAMAGE = 15, CRYSTALS = 4;
    private static final double REALM_RADIUS = 20, PANDEMIC_RADIUS = 8;
    private static final int STRIKE_DELAY = 12, MARK_TICKS = 200, CLONES_PER_CAST = 5;
    /** Her skills are weaker in the second life, so her own blows and her shadows are stronger. */
    private static final double REVIVED_BLOW = 1.5, REVIVED_CLONE = 0.4;
    /** What her mark takes of the victim's current health; half of it if it is washed off early. */
    private static final float MARK_SHARE = 0.33F;
    private static final int WALKER = 0, PANDEMIC = 1, CLONE = 2, REALM = 3, ASSASSINATION = 4;

    private final List<RealmCrystal> crystals = new ArrayList<>();
    private final List<ShadowClone> clones = new ArrayList<>();
    private boolean revived;
    @Nullable
    private Vec3 realm;
    @Nullable
    private LivingEntity marked;
    private int markTicks, strike;
    private final MasqueradeTrial masquerade = new MasqueradeTrial(this);
    private final VigilTrial vigil = new VigilTrial(this);

    public Pandea(EntityType<? extends Pandea> type, Level level) {
        super(type, level, 300);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, DAMAGE).add(Attributes.ARMOR, FINAL_ARMOR).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1);
    }

    public boolean isRevived() {
        return revived;
    }

    public boolean isRealmOpen() {
        return realm != null;
    }

    @Override
    protected double arena() {
        return 72;
    }

    // ---------------------------------------------------------------- her two games
    public MasqueradeTrial masquerade() {
        return masquerade;
    }

    public VigilTrial vigil() {
        return vigil;
    }

    @Nullable
    private LordTrial<Pandea> game() {
        return masquerade.isActive() ? masquerade : vigil.isActive() ? vigil : null;
    }

    @Override
    public boolean isHelpless() {
        return masquerade.isExposed() || vigil.isExposed();
    }

    /** Shadow Masquerade at two thirds of her health, The Last Light at one third, and one of them once more in her second life. */
    @Override
    protected void enterPhase(ServerLevel level, int phase) {
        if (revived && phase < 3) return;
        endSkills();
        (phase < 3 || revived && random.nextBoolean() ? masquerade : vigil).begin(level);
    }

    @Override
    public void remove(RemovalReason reason) {
        masquerade.cancel();
        vigil.cancel();
        super.remove(reason);
    }

    /** Skills are half as strong after the resurrection. */
    private float power() {
        return revived ? 0.5F : 1.0F;
    }

    /** Inside her realm every skill comes back twice as fast. */
    private int cooldown(int ticks) {
        return isRealmOpen() ? ticks / 2 : ticks;
    }

    public int maxClones() {
        return revived ? 40 : 20;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        clones.removeIf(c -> !c.isAlive());
        if (phase() >= 2 && !isRealmOpen() && ready(REALM, 900)) {
            openRealm(level);
        } else if (phase() >= 2 && marked == null && ready(ASSASSINATION, cooldown(700))) {
            mark(level);
        } else if (distance < 40 && ready(WALKER, cooldown(180))) {
            Vec3 behind = target.position().subtract(target.getLookAngle().multiply(1, 0, 1).normalize().scale(1.8));
            if (blinkTo(level, behind)) strike = STRIKE_DELAY;
        } else if (clones.size() < maxClones() && ready(CLONE, cooldown(320))) {
            spawnClones(level, target);
        } else if (distance < PANDEMIC_RADIUS && ready(PANDEMIC, cooldown(280))) {
            startWindup(26);
            playSound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1.6F, 0.5F);
        }
    }

    // ---------------------------------------------------------------- Shadow Walker
    /** She is behind you now; the blow lands a moment later. Facing her turns it into an ordinary hit. */
    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        LordTrial<Pandea> game = game();
        if (game != null && game.tick(level, target)) return true;
        if (strike <= 0) return false;
        if (target == null || !target.isAlive()) {
            strike = 0;
            return false;
        }
        getLookControl().setLookAt(target, 180, 90);
        level.sendParticles(ModParticles.DUSK.get(), getX(), getEyeY(), getZ(), 2, 0.3, 0.2, 0.3, 0.01);
        if (--strike > 0) return true;
        swing(InteractionHand.MAIN_HAND);
        if (distanceTo(target) > 3.6 || !hasLineOfSight(target)) return true;
        Vec3 toMe = position().subtract(target.position()).multiply(1, 0, 1).normalize();
        boolean facing = target.getLookAngle().multiply(1, 0, 1).normalize().dot(toMe) > 0.3;
        if (facing) {
            doHurtTarget(target);
            return true;
        }
        float share = target.getHealth() / target.getMaxHealth();
        float damage = share <= 0.3F * power() ? 10000 : target.getHealth() * power() * (share <= 0.5F ? 0.7F : 0.3F);
        target.hurt(ModDamage.of(level, ModDamage.SHADOW, this), damage);
        level.sendParticles(ModParticles.SLASH.get(), target.getX(), target.getY() + 1, target.getZ(), 3, 0.4, 0.3, 0.4, 0);
        playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.5F, 0.6F);
        return true;
    }

    // ---------------------------------------------------------------- Pandemic Horror
    @Override
    protected void telegraph(ServerLevel level) {
        circle(level, ModParticles.VENOM.get(), position(), PANDEMIC_RADIUS, 24);
    }

    @Override
    protected void release(ServerLevel level) {
        for (LivingEntity foe : foes(level, PANDEMIC_RADIUS)) foe.addEffect(new MobEffectInstance(ModEffects.PANDEMIC, 200, revived ? 0 : 1), this);
        level.sendParticles(ModParticles.VENOM.get(), getX(), getY() + 1, getZ(), 150, PANDEMIC_RADIUS / 2, 0.6, PANDEMIC_RADIUS / 2, 0.02);
        playSound(SoundEvents.WARDEN_ROAR, 1.2F, 1.5F);
    }

    // ---------------------------------------------------------------- Shadow Clone
    private void spawnClones(ServerLevel level, LivingEntity target) {
        int count = Math.min(revived ? CLONES_PER_CAST * 2 : CLONES_PER_CAST, maxClones() - clones.size());
        for (int i = 0; i < count; i++) {
            ShadowClone clone = ModEntities.SHADOW_CLONE.get().create(level);
            if (clone == null) return;
            double a = (i + random.nextDouble() * 0.5) * 2 * Math.PI / count;
            Vec3 at = ground(level, getX() + Math.cos(a) * 3, getY(), getZ() + Math.sin(a) * 3);
            clone.moveTo(at.x, at.y, at.z, getYRot(), 0);
            clone.setup(this, HEALTH * (revived ? 0.1 : 0.01), DAMAGE * (revived ? REVIVED_CLONE : 0.7));
            clone.setTarget(target);
            level.addFreshEntity(clone);
            clones.add(clone);
            level.sendParticles(ModParticles.SMOKE.get(), at.x, at.y + 1, at.z, 12, 0.3, 0.6, 0.3, 0.02);
        }
        playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.6F, 0.7F);
    }

    // ---------------------------------------------------------------- Realm Expansion
    private void openRealm(ServerLevel level) {
        realm = position();
        for (int i = 0; i < CRYSTALS; i++) {
            RealmCrystal crystal = ModEntities.REALM_CRYSTAL.get().create(level);
            if (crystal == null) continue;
            double a = Math.PI / 4 + i * Math.PI / 2;
            Vec3 at = ground(level, realm.x + Math.cos(a) * 10, realm.y, realm.z + Math.sin(a) * 10);
            crystal.moveTo(at.x, at.y + 0.6, at.z, 0, 0);
            crystal.setOwner(this);
            level.addFreshEntity(crystal);
            crystals.add(crystal);
        }
        for (LivingEntity foe : foes(level, REALM_RADIUS)) if (foe instanceof Player player) player.displayClientMessage(Component.translatable("message.veilrealms.realm_expansion"), true);
        playSound(SoundEvents.END_PORTAL_SPAWN, 1.0F, 0.6F);
    }

    private void closeRealm() {
        crystals.forEach(RealmCrystal::discard);
        crystals.clear();
        realm = null;
        setCooldown(REALM, 900);
    }

    // ---------------------------------------------------------------- Shadow Assassination
    private void mark(ServerLevel level) {
        List<LivingEntity> foes = foes(level, 32);
        if (foes.isEmpty()) return;
        marked = foes.get(random.nextInt(foes.size()));
        markTicks = MARK_TICKS;
        marked.addEffect(new MobEffectInstance(ModEffects.SHADOW_MARK, MARK_TICKS + 5), this);
        if (marked instanceof Player player) player.displayClientMessage(Component.translatable("message.veilrealms.shadow_mark"), true);
        level.playSound(null, marked.blockPosition(), SoundEvents.BELL_RESONATE, getSoundSource(), 1.5F, 0.6F);
    }

    private void detonate(ServerLevel level, float share) {
        LivingEntity victim = marked;
        marked = null;
        victim.removeEffect(ModEffects.SHADOW_MARK);
        victim.hurt(ModDamage.of(level, ModDamage.SHADOW, this), victim.getHealth() * share * power());
        level.sendParticles(ModParticles.RIPPLE.get(), victim.getX(), victim.getY() + 1, victim.getZ(), 1, 0, 0, 0, 0);
        level.playSound(null, victim.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, getSoundSource(), 1.2F, 1.2F);
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (game() != null) return;
        if (isNoGravity()) setNoGravity(false); // the world was saved in the middle of a game
        if (realm != null) {
            crystals.removeIf(c -> !c.isAlive());
            if (crystals.isEmpty()) {
                playSound(SoundEvents.GLASS_BREAK, 2.0F, 0.5F);
                closeRealm();
            } else if (tickCount % 10 == 0) {
                circle(level, ModParticles.DUSK.get(), realm, REALM_RADIUS, 90);
                for (LivingEntity foe : foes(level, REALM_RADIUS * 2)) if (foe.position().distanceTo(realm) < REALM_RADIUS) foe.addEffect(new MobEffectInstance(ModEffects.SHADOW_REALM, 25), this);
            }
        }
        if (marked != null) {
            if (!marked.isAlive() || marked.level() != level) {
                marked = null;
            } else if (!marked.hasEffect(ModEffects.SHADOW_MARK)) {
                detonate(level, MARK_SHARE / 2);
            } else if (--markTicks <= 0) {
                detonate(level, MARK_SHARE);
            } else if (markTicks % 20 == 0) {
                level.sendParticles(ModParticles.DUSK.get(), marked.getX(), marked.getY() + 2.3, marked.getZ(), 4, 0.1, 0.1, 0.1, 0.01);
                level.playSound(null, marked.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, getSoundSource(), 1.5F, 1.4F - markTicks / 400F);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (masquerade.isPlaying() || vigil.isPlaying()) return false; // out of reach
            if (isHelpless()) amount *= LordTrial.EXPOSED_DAMAGE;
        }
        return super.hurt(source, isRealmOpen() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? amount / 2 : amount);
    }

    // ---------------------------------------------------------------- Pandea's Resurrection
    @Override
    public void die(DamageSource source) {
        if (revived || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level)) {
            super.die(source);
            return;
        }
        revived = true;
        endSkills();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH * 2);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(DAMAGE * REVIVED_BLOW);
        setHealth(getMaxHealth());
        restartPhases();
        beginAwakening(home());
        level.broadcastEntityEvent(this, (byte) 35); // the burst of a totem of undying
        level.sendParticles(ModParticles.DUSK.get(), getX(), getY() + 1, getZ(), 80, 1.5, 1, 1.5, 0.05);
    }

    private void endSkills() {
        masquerade.cancel();
        vigil.cancel();
        if (isRealmOpen()) closeRealm();
        if (marked != null) marked.removeEffect(ModEffects.SHADOW_MARK);
        marked = null;
        strike = 0;
        clones.forEach(ShadowClone::vanish);
        clones.clear();
    }

    @Override
    protected void onReset(ServerLevel level) {
        endSkills();
        revived = false;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(DAMAGE);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Revived", revived);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        revived = tag.getBoolean("Revived");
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
        return 1.3F;
    }

    @Override
    protected void forget(net.minecraft.server.level.ServerPlayer player) {
        masquerade.forget(player);
        vigil.forget(player);
    }
}