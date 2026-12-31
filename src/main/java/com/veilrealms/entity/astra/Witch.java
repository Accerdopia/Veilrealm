package com.veilrealms.entity.astra;

import com.veilrealms.entity.MagicCircle;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModParticles;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Four Witches, Guardians of the Absolute: a shield, a blade, a mind and a heart. Each of them makes the others better, and
 * together they are the four pillars that hold Astra's power.
 */
public abstract class Witch extends Celestial {
    public enum Order {
        VELGRIA(0x9FB4D8), RAVENNA(0xFF3348), ELYSARA(0x8A6CFF), SERAPHINE(0xFFE49A);

        public final int color;

        Order(int color) {
            this.color = color;
        }

        public EntityType<? extends Witch> type() {
            return switch (this) {
                case VELGRIA -> ModEntities.VELGRIA.get();
                case RAVENNA -> ModEntities.RAVENNA.get();
                case ELYSARA -> ModEntities.ELYSARA.get();
                case SERAPHINE -> ModEntities.SERAPHINE.get();
            };
        }
    }

    /** What protects or drives a witch right now. */
    public enum Ward { DOMINION, WALL, REFLECT, FORTRESS, AEGIS, SACRED, BENEDICTION, BLESSED, FRENZY, MOON, OVERDRIVE, CHANNEL }

    static final double SISTERS = 64;
    private static final EntityDataAccessor<Integer> WARDS = SynchedEntityData.defineId(Witch.class, EntityDataSerializers.INT);
    private final int[] wards = new int[Ward.values().length];
    /** What the Sacred Barrier still holds back. */
    private float sacred;
    private List<Witch> sisters = List.of();
    /** Those who were called together. The last of them calls Astra. */
    @Nullable
    private UUID coven;

    protected Witch(EntityType<? extends Witch> type, Level level) {
        super(type, level, 200);
    }

    static AttributeSupplier.Builder attributes(double health, double damage, double speed, double armor) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.ARMOR, armor).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.STEP_HEIGHT, 1.1);
    }

    public abstract Order order();

    /** Calls all four around this place. */
    public static List<Witch> call(ServerLevel level, Vec3 at) {
        UUID coven = UUID.randomUUID();
        List<Witch> all = new ArrayList<>();
        for (Order order : Order.values()) {
            Witch witch = order.type().create(level);
            if (witch == null) continue;
            Vec3 p = around(at, order.ordinal() * Math.PI / 2 + Math.PI / 4, 6);
            p = ground(level, p.x, p.y, p.z);
            witch.moveTo(p.x, p.y, p.z, 0, 0);
            witch.face(at);
            witch.coven = coven;
            witch.beginAwakening(BlockPos.containing(at));
            level.addFreshEntity(witch);
            all.add(witch);
        }
        return all;
    }

    // ---------------------------------------------------------------- wards
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WARDS, 0);
    }

    public final boolean has(Ward ward) {
        return (entityData.get(WARDS) >> ward.ordinal() & 1) != 0;
    }

    final void ward(Ward ward, int ticks) {
        wards[ward.ordinal()] = ticks;
        int bit = 1 << ward.ordinal(), now = entityData.get(WARDS);
        entityData.set(WARDS, ticks > 0 ? now | bit : now & ~bit);
    }

    final void shield(float amount) {
        sacred = Math.max(sacred, amount);
        ward(Ward.SACRED, 200);
    }

    public final float shieldLeft() {
        return has(Ward.SACRED) ? sacred : 0;
    }

    // ---------------------------------------------------------------- sisters
    /** The other witches of this fight. */
    final List<Witch> sisters() {
        return sisters;
    }

    /** Herself and the others. */
    final List<Witch> all() {
        List<Witch> all = new ArrayList<>(sisters);
        all.add(this);
        return all;
    }

    public final boolean with(Order order) {
        return order() == order || sisters.stream().anyMatch(w -> w.order() == order && w.isAlive());
    }

    @Nullable
    final Witch sister(Order order) {
        return sisters.stream().filter(w -> w.order() == order && w.isAlive()).findFirst().orElse(null);
    }

    @Nullable
    final Witch weakest(float below) {
        return all().stream().filter(w -> w.getHealth() < w.getMaxHealth() * below).min(Comparator.comparingDouble(w -> w.getHealth() / w.getMaxHealth())).orElse(null);
    }

    // ---------------------------------------------------------------- the fight
    @Override
    protected double arena() {
        return 56;
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (tickCount % 10 == 0 || tickCount < 3) {
            sisters = level.getEntitiesOfClass(Witch.class, getBoundingBox().inflate(SISTERS), w -> w != this && w.isAlive());
            if (target == null) for (Witch w : sisters) if (w.getTarget() != null) setTarget(w.getTarget()); // one for all
        }
        for (Ward w : Ward.values()) if (wards[w.ordinal()] > 0 && --wards[w.ordinal()] == 0) ward(w, 0);
        // Eternal Grace; what a shield protects also heals while the Iron Witch stands beside the Sacred one
        if (tickCount % 20 == 0 && order() != Order.SERAPHINE && with(Order.SERAPHINE)) heal(getMaxHealth() * (has(Ward.SACRED) && with(Order.VELGRIA) ? 0.005F : 0.002F) * (has(Ward.BLESSED) ? 1.5F : 1));
        super.upkeep(level, target);
    }

    /** Casters keep this far away, and go sideways when they are there. */
    final void keepAway(ServerLevel level, LivingEntity target, double least, double most) {
        double d = distanceTo(target);
        if (tickCount % 10 != 0) return;
        Vec3 out = way(target.position(), position());
        if (d < least) out = out.scale(4);
        else if (d > most) out = out.scale(-4);
        else out = new Vec3(-out.z, 0, out.x).scale(tickCount / 120 % 2 == 0 ? 4 : -4);
        Vec3 to = position().add(out);
        if (across(to, middle()) > 22) to = position().add(way(position(), middle()).scale(4));
        to = land(level, to.x, to.z);
        getNavigation().moveTo(to.x, to.y, to.z, d < least ? 1.12 : 1);
        getLookControl().setLookAt(target);
    }

    @Override
    protected float might() {
        return 1.1F;
    }

    @Override
    protected void emerge(ServerLevel level, int ticksLeft) {
        if (ticksLeft == 45) mark(level, MagicCircle.Kind.SEAL, land(level, position()), 2.6, 0, 60, order().color);
    }

    // ---------------------------------------------------------------- being hurt
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (has(Ward.AEGIS) || blocks(source)) {
            playSound(SoundEvents.SHIELD_BLOCK, 1.6F, 0.7F);
            return false;
        }
        if (order() != Order.VELGRIA && with(Order.VELGRIA)) amount *= 0.75F; // Eternal Guardian
        if (has(Ward.DOMINION)) amount *= 0.5F;
        if (has(Ward.FORTRESS)) amount *= 0.35F;
        if (has(Ward.BENEDICTION)) amount *= 0.65F;
        if (has(Ward.REFLECT) && source.getEntity() instanceof LivingEntity attacker && attacker != this && invulnerableTime <= 10) {
            attacker.invulnerableTime = 0;
            attacker.hurt(damageSources().thorns(this), Math.min(9, amount * 0.35F));
            playSound(SoundEvents.THORNS_HIT, 1.5F, 0.7F);
        }
        if (has(Ward.SACRED) && sacred > 0 && invulnerableTime <= 10) {
            float held = Math.min(sacred, amount);
            sacred -= held;
            amount -= held;
            if (sacred <= 0) {
                ward(Ward.SACRED, 0);
                playSound(SoundEvents.GLASS_BREAK, 2, 0.8F);
            }
            if (amount <= 0) {
                playSound(SoundEvents.AMETHYST_BLOCK_HIT, 2, 1.2F);
                return false;
            }
        }
        return super.hurt(source, amount);
    }

    boolean blocks(DamageSource source) {
        return false;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !(has(Ward.BENEDICTION) && effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) && super.canBeAffected(effect);
    }

    /** Purification. */
    final boolean purify() {
        List<MobEffectInstance> bad = getActiveEffects().stream().filter(e -> e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL).toList();
        for (MobEffectInstance e : bad) removeEffect(e.getEffect());
        boolean burning = isOnFire();
        clearFire();
        return burning || !bad.isEmpty();
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target instanceof Celestial) && super.canAttack(target);
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return other instanceof Celestial || super.isAlliedTo(other);
    }

    @Override
    protected void onReset(ServerLevel level) {
        super.onReset(level);
        for (Ward w : Ward.values()) ward(w, 0);
    }

    @Override
    public void die(DamageSource source) {
        boolean first = !dead;
        super.die(source);
        if (!first || !dead || !(level() instanceof ServerLevel level)) return;
        level.sendParticles(ModParticles.GREAT_BLAST.get(), getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
        List<Witch> left = level.getEntitiesOfClass(Witch.class, getBoundingBox().inflate(SISTERS), w -> w != this && w.isAlive());
        for (Witch w : left) if (w instanceof Seraphine healer) healer.remember(this);
        tell(level, ChatFormatting.GOLD, "coven.fallen", getDisplayName(), left.size());
        if (coven == null || left.stream().anyMatch(w -> coven.equals(w.coven))) return;
        // the four pillars are down: she comes herself
        if (!level.getEntitiesOfClass(Astra.class, getBoundingBox().inflate(96), LivingEntity::isAlive).isEmpty()) return;
        Astra astra = ModEntities.ASTRA.get().create(level);
        if (astra == null) return;
        Vec3 at = middle();
        astra.moveTo(at.x, at.y, at.z, 0, 0);
        astra.beginAwakening(BlockPos.containing(at));
        level.addFreshEntity(astra);
        tell(level, ChatFormatting.LIGHT_PURPLE, "coven.astra");
    }

    final void join(Witch other) {
        coven = other.coven;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (coven != null) tag.putUUID("Coven", coven);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        coven = tag.hasUUID("Coven") ? tag.getUUID("Coven") : null;
    }
}