package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.registry.ModDamage;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * Third of the Fungal Forest. Every head fights for itself and can be cut off, but two grow out of the stump
 * unless somebody burns it in time. Fire comes from the bowls in its temple: whoever stands near one carries it on the weapon.
 */
public class Hydra extends RealmBoss {
    public enum Move { NONE, RISE, TAIL, DIVE, WRATH }

    public enum State { GONE, ALIVE, STUMP, BURNED }

    /** What a head breathes. Heads next to each other are different. */
    public enum Element {
        VENOM(0x7FE03A), EMBER(0xFF7A2A), FROST(0x8FE4FF);

        public final int color;

        Element(int color) {
            this.color = color;
        }
    }

    private enum Act { IDLE, BITE, BREATH, SPIT }

    public static final int MOST = 7, REGROW = 160, STUNNED = LordTrial.EXPOSED, EMBER_TIME = 240;
    /** The ticks of a move that the model needs too. */
    public static final int TAIL_AT = 18, DIVE_DOWN = 24, DIVE_UP = 88, WRATH_AT = 40;
    public static final double CONE_HALF = 26, WRATH_REACH = 22;
    private static final int FIRST = 3, BITE_AT = 18, BREATH_AT = 20, BREATH_END = 60, WRATH_TURN = 126, WRATH_BACK = 142, WRATH_END = 226, DRY = 160;
    private static final int TAIL = 0, DIVE = 1, WRATH = 2;
    private static final double DEEP = 7.5, BITE_RADIUS = 2.4, BITE_REACH = 15, BREATH_REACH = 15, TAIL_REACH = 10, RISE_RADIUS = 6.5, SWEEP = 22, BOWL = 3;
    /** Health of one head for a single player, and how much of a blow against the body every living head takes away. */
    private static final float HEAD_HEALTH = 60, SCALES = 0.08F;
    /** Where the heads are while nothing happens: to the side, up, forwards. */
    private static final double[][] REST = {{0, 5.4, 4.6}, {-3.4, 4.7, 4}, {3.4, 4.7, 4}, {-6, 3.8, 2.6}, {6, 3.8, 2.6}, {-2, 7.2, 3}, {2, 7.2, 3}};

    private static final EntityDataAccessor<Byte> MOVE = SynchedEntityData.defineId(Hydra.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> UNDER = SynchedEntityData.defineId(Hydra.class, EntityDataSerializers.BOOLEAN), HELPLESS = SynchedEntityData.defineId(Hydra.class, EntityDataSerializers.BOOLEAN);
    private static final int BREATHING = 4, OPEN = 8, SWELLING = 16;
    private static final List<EntityDataAccessor<Byte>> FLAGS = java.util.stream.IntStream.range(0, MOST).mapToObj(i -> SynchedEntityData.defineId(Hydra.class, EntityDataSerializers.BYTE)).toList();
    private static final List<EntityDataAccessor<Vector3f>> AT = java.util.stream.IntStream.range(0, MOST).mapToObj(i -> SynchedEntityData.defineId(Hydra.class, EntityDataSerializers.VECTOR3)).toList();
    private static final List<EntityDataAccessor<Vector3f>> LOOK = java.util.stream.IntStream.range(0, MOST).mapToObj(i -> SynchedEntityData.defineId(Hydra.class, EntityDataSerializers.VECTOR3)).toList();

    /** What the server knows about one head. */
    private static final class Head {
        final int slot;
        float health;
        int regrow, ticks;
        Act act = Act.IDLE;
        @Nullable
        LivingEntity victim;
        Vec3 aim = Vec3.ZERO, way = new Vec3(0, 0, 1);
        /** Seen from the feet of the Hydra. */
        Vec3 at = new Vec3(0, 2, 0), look = new Vec3(0, 2, 5);

        Head(int slot) {
            this.slot = slot;
        }
    }

    private final Head[] heads = new Head[MOST];
    private final HydraHead[] parts = new HydraHead[MOST];
    /** Only for the client: where heads and jaws were in the last two ticks. */
    private final Vec3[] atBefore = new Vec3[MOST], atNow = new Vec3[MOST], lookBefore = new Vec3[MOST], lookNow = new Vec3[MOST];
    private final float[] jawBefore = new float[MOST], jawNow = new float[MOST];

    private final Map<UUID, Integer> embers = new HashMap<>();
    private final Map<Integer, Integer> scorched = new HashMap<>();
    private int moveTicks, moveStart, stun, pause = 40, dry, told = -100;
    private boolean viaHead, furious;
    private double spoke;
    private int[] spokes = {};
    private Vec3 way = new Vec3(0, 0, 1), below = Vec3.ZERO;
    @Nullable
    private MagicCircle mark;

    public Hydra(EntityType<? extends Hydra> type, Level level) {
        super(type, level, 280);
        for (int i = 0; i < MOST; i++) {
            heads[i] = new Head(i);
            heads[i].health = HEAD_HEALTH;
            parts[i] = new HydraHead(this, i);
        }
        setId(ENTITY_COUNTER.getAndAdd(MOST + 1) + 1); // the parts need the numbers after its own
        if (!level.isClientSide) for (int i = 0; i < FIRST; i++) set(i, State.ALIVE);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1150).add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 13).add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (parts != null) for (int i = 0; i < parts.length; i++) if (parts[i] != null) parts[i].setId(id + i + 1);
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return parts;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOVE, (byte) 0).define(UNDER, false).define(HELPLESS, false);
        for (int i = 0; i < MOST; i++) builder.define(FLAGS.get(i), (byte) 0).define(AT.get(i), new Vector3f(0, 2, 0)).define(LOOK.get(i), new Vector3f(0, 2, 5));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (MOVE.equals(key)) moveStart = tickCount;
    }

    // ---------------------------------------------------------------- what everybody may ask
    public Move move() {
        return Move.values()[entityData.get(MOVE)];
    }

    public float moveTime(float partialTick) {
        return tickCount - moveStart + partialTick;
    }

    public State state(int slot) {
        return State.values()[entityData.get(FLAGS.get(slot)) & 3];
    }

    public static Element element(int slot) {
        return Element.values()[slot % 3];
    }

    public boolean isBreathing(int slot) {
        return (entityData.get(FLAGS.get(slot)) & BREATHING) != 0;
    }

    /** A stump that will not wait much longer. */
    public boolean isSwelling(int slot) {
        return (entityData.get(FLAGS.get(slot)) & SWELLING) != 0;
    }

    public int count(State state) {
        int n = 0;
        for (int i = 0; i < MOST; i++) if (state(i) == state) n++;
        return n;
    }

    public HydraHead head(int slot) {
        return parts[slot];
    }

    /** Deep in the ground: nobody can hurt it there. */
    public boolean isUnder() {
        return entityData.get(UNDER);
    }

    @Override
    public boolean isHelpless() {
        return entityData.get(HELPLESS);
    }

    /** True while this one's weapon burns. */
    public boolean carriesFire(LivingEntity who) {
        return embers.getOrDefault(who.getUUID(), 0) > tickCount;
    }

    /** During the Wrath: the angle of the first breath, and how many there are. */
    public double spokeAngle() {
        return spoke;
    }

    public int spokeCount() {
        return spokes.length;
    }

    /** A place beside the body: to the side, up and forwards. */
    public static Vec3 local(float yaw, double side, double up, double forward) {
        double a = Math.toRadians(yaw), s = Math.sin(a), c = Math.cos(a);
        return new Vec3(-s * forward - c * side, up, c * forward - s * side);
    }

    public static Vec3 rest(int slot, float yaw, double time) {
        double[] r = REST[slot];
        return local(yaw, r[0] + Math.sin(time * 0.045 + slot * 1.7) * 0.45, r[1] + Math.sin(time * 0.06 + slot * 2.3) * 0.35, r[2] + Math.cos(time * 0.05 + slot) * 0.3);
    }

    /** How deep it is in the ground. */
    public double sunk(float time) {
        return switch (move()) {
            case RISE -> DEEP * (1 - smooth(time / 44));
            case DIVE -> time < DIVE_DOWN ? DEEP * smooth(time / DIVE_DOWN) : time < DIVE_UP ? DEEP : DEEP * (1 - smooth((time - DIVE_UP) / 12));
            default -> 0;
        };
    }

    private static double smooth(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public Vec3 headAt(int slot, float partialTick) {
        return atNow[slot] == null ? new Vec3(entityData.get(AT.get(slot))) : atBefore[slot].lerp(atNow[slot], partialTick);
    }

    public Vec3 headLook(int slot, float partialTick) {
        return lookNow[slot] == null ? new Vec3(entityData.get(LOOK.get(slot))) : lookBefore[slot].lerp(lookNow[slot], partialTick);
    }

    public float jaw(int slot, float partialTick) {
        return Mth.lerp(partialTick, jawBefore[slot], jawNow[slot]);
    }

    @Override
    protected double arena() {
        return 54;
    }

    // ---------------------------------------------------------------- heads that come and go
    private void set(int slot, State state) {
        entityData.set(FLAGS.get(slot), (byte) state.ordinal());
        heads[slot].act = Act.IDLE;
        heads[slot].ticks = 0;
    }

    private void flags(ServerLevel level) {
        for (Head h : heads) {
            State state = state(h.slot);
            boolean wrath = move() == Move.WRATH && state == State.ALIVE && blows();
            boolean breath = wrath || h.act == Act.BREATH && h.ticks >= BREATH_AT && h.ticks < BREATH_END;
            boolean open = breath || h.act == Act.BITE && h.ticks > 5 && h.ticks < BITE_AT || h.act == Act.SPIT || h.act == Act.BREATH || move() == Move.WRATH;
            entityData.set(FLAGS.get(h.slot), (byte) (state.ordinal() | (breath ? BREATHING : 0) | (open ? OPEN : 0) | (state == State.STUMP && h.regrow < 50 ? SWELLING : 0)));
            if (breath && tickCount % 6 == 0) level.playSound(null, getX() + h.at.x, getY() + h.at.y, getZ() + h.at.z, SoundEvents.BLAZE_SHOOT, getSoundSource(), 1, element(h.slot) == Element.FROST ? 1.6F : 0.6F);
        }
    }

    private int most() {
        return 4 + phase();
    }

    private int free() {
        for (int i = 0; i < MOST; i++) if (state(i) == State.GONE) return i;
        return -1;
    }

    private void grow(ServerLevel level, int slot) {
        set(slot, State.ALIVE);
        heads[slot].health = HEAD_HEALTH * healthFactor();
        Vec3 at = position().add(heads[slot].at);
        level.sendParticles(ModParticles.VENOM.get(), at.x, at.y, at.z, 40, 0.6, 0.6, 0.6, 0.2);
        playSound(SoundEvents.SLIME_BLOCK_BREAK, 3, 0.5F);
        playSound(SoundEvents.RAVAGER_ROAR, 2, 1.3F);
    }

    /** A blow that met a head or a stump. All of it hurts the Hydra too. */
    boolean hurtHead(int slot, DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel level) || isUnder() || !isAlive()) return false;
        if (state(slot) == State.STUMP && isFire(source)) {
            burn(level, slot);
            struck(source, amount);
            return true;
        }
        float before = getHealth();
        boolean hurt = struck(source, amount);
        if (!hurt || !isAlive()) return hurt;
        if (state(slot) == State.STUMP) tell(source.getEntity(), "message.veilrealms.hydra.fire", ChatFormatting.GOLD);
        else if (state(slot) == State.ALIVE && (heads[slot].health -= before - getHealth()) <= 0) cut(level, slot);
        return hurt;
    }

    private boolean struck(DamageSource source, float amount) {
        viaHead = true;
        try {
            return hurt(source, amount);
        } finally {
            viaHead = false;
        }
    }

    private boolean isFire(DamageSource source) {
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(ModDamage.HELLFIRE) || source.getDirectEntity() != null && source.getDirectEntity().isOnFire()) return true;
        if (source.getEntity() instanceof LivingEntity who && carriesFire(who)) return true;
        var weapon = source.getWeaponItem();
        return weapon != null && EnchantmentHelper.getItemEnchantmentLevel(level().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.FIRE_ASPECT), weapon) > 0;
    }

    private void cut(ServerLevel level, int slot) {
        Vec3 at = position().add(heads[slot].at);
        set(slot, State.STUMP);
        heads[slot].regrow = REGROW;
        level.sendParticles(ModParticles.BLAST.get(), at.x, at.y, at.z, 3, 0.4, 0.4, 0.4, 0);
        level.sendParticles(ModParticles.VENOM.get(), at.x, at.y, at.z, 60, 0.7, 0.7, 0.7, 0.3);
        playSound(SoundEvents.SLIME_SQUISH, 3, 0.5F);
        playSound(SoundEvents.RAVAGER_HURT, 3, 0.6F);
        tellAll(level, Component.translatable("message.veilrealms.hydra.cut", REGROW / 20).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
    }

    private void burn(ServerLevel level, int slot) {
        Vec3 at = position().add(heads[slot].at);
        set(slot, State.BURNED);
        level.sendParticles(ModParticles.MAGMA.get(), at.x, at.y, at.z, 25, 0.4, 0.4, 0.4, 0);
        level.sendParticles(ModParticles.EMBER.get(), at.x, at.y, at.z, 60, 0.4, 0.4, 0.4, 0.15);
        level.sendParticles(ModParticles.SMOKE.get(), at.x, at.y, at.z, 30, 0.4, 0.5, 0.4, 0.05);
        playSound(SoundEvents.FIRE_EXTINGUISH, 3, 0.6F);
        stun(level, "message.veilrealms.hydra.burned");
    }

    /** All heads hang down: every blow counts twice for a moment. */
    private void stun(ServerLevel level, String message) {
        stun = STUNNED;
        for (Head h : heads) h.act = Act.IDLE;
        if (move() != Move.NONE) stop();
        playSound(SoundEvents.RAVAGER_STUNNED, 4, 0.6F);
        tellAll(level, Component.translatable(message, String.format(java.util.Locale.ROOT, "%.1f", STUNNED / 20F)).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
    }

    private void tellAll(ServerLevel level, Component text) {
        for (LivingEntity foe : foes(level, 60)) if (foe instanceof Player player) player.displayClientMessage(text, true);
        told = tickCount;
    }

    private void tell(@Nullable Entity who, String message, ChatFormatting color) {
        if (!(who instanceof Player player) || tickCount - told < 25) return;
        told = tickCount;
        player.displayClientMessage(Component.translatable(message).withStyle(color), true);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (isUnder()) return false;
        if (stun > 0) amount *= LordTrial.EXPOSED_DAMAGE;
        else if (!viaHead) amount *= 1 - SCALES * count(State.ALIVE);
        return super.hurt(source, amount);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
    }

    // ---------------------------------------------------------------- what always goes on
    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (stun > 0) stun--;
        entityData.set(HELPLESS, stun > 0);
        carryFire(level);
        if (move() != Move.DIVE) for (Head h : heads) {
            if (state(h.slot) != State.STUMP || --h.regrow > 0) continue;
            grow(level, h.slot);
            int second = free();
            if (second < 0 || count(State.ALIVE) >= most()) continue;
            heads[second].at = h.at;
            grow(level, second);
            if (count(State.ALIVE) > FIRST) tellAll(level, Component.translatable("message.veilrealms.hydra.two").withStyle(ChatFormatting.RED));
        }
        // not even fire keeps all of them away for ever
        dry = count(State.ALIVE) + count(State.STUMP) == 0 ? dry + 1 : 0;
        if (dry > DRY) regrowth(level, FIRST);
        if (target == null || !target.isAlive()) for (Head h : heads) h.act = Act.IDLE;
        else for (Head h : heads) if (h.act != Act.IDLE) act(level, h);
        flags(level);
    }

    /** Burned heads come back until there are so many. */
    private void regrowth(ServerLevel level, int count) {
        for (int i = 0; i < MOST; i++) if (state(i) == State.BURNED) set(i, State.GONE);
        for (int next = free(); next >= 0 && count(State.ALIVE) + count(State.STUMP) < count; next = free()) grow(level, next);
    }

    /** Near a fire a weapon begins to burn, and it goes on burning for a while. */
    private void carryFire(ServerLevel level) {
        for (LivingEntity foe : foes(level, arena())) {
            if (tickCount % 5 == 0 && isNearFire(level, foe)) {
                boolean had = carriesFire(foe);
                embers.put(foe.getUUID(), tickCount + EMBER_TIME);
                if (!had) {
                    level.playSound(null, foe.blockPosition(), SoundEvents.FIRECHARGE_USE, foe.getSoundSource(), 1, 1.2F);
                    if (foe instanceof Player player) player.displayClientMessage(Component.translatable("message.veilrealms.hydra.ember", EMBER_TIME / 20).withStyle(ChatFormatting.GOLD), true);
                }
            }
            if (carriesFire(foe) && tickCount % 2 == 0) {
                Vec3 hand = foe.position().add(local(foe.getYRot(), foe.getBbWidth() * 0.7, foe.getBbHeight() * 0.55, 0.5));
                level.sendParticles(ModParticles.EMBER.get(), hand.x, hand.y, hand.z, 2, 0.08, 0.2, 0.08, 0.01);
            }
        }
        embers.values().removeIf(until -> until <= tickCount);
    }

    private static boolean isNearFire(ServerLevel level, LivingEntity who) {
        for (BlockPos p : BlockPos.betweenClosed(who.blockPosition().offset(-3, -1, -3), who.blockPosition().offset(3, 2, 3))) {
            BlockState state = level.getBlockState(p);
            if ((state.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(state)) && who.position().distanceTo(Vec3.atBottomCenterOf(p)) < BOWL) return true;
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) follow();
        else moveHeads();
    }

    private void follow() {
        for (int i = 0; i < MOST; i++) {
            Vec3 at = new Vec3(entityData.get(AT.get(i))), look = new Vec3(entityData.get(LOOK.get(i)));
            atBefore[i] = atNow[i] == null ? at : atNow[i];
            lookBefore[i] = lookNow[i] == null ? look : lookNow[i];
            atNow[i] = at;
            lookNow[i] = look;
            jawBefore[i] = jawNow[i];
            jawNow[i] = Mth.approach(jawNow[i], (entityData.get(FLAGS.get(i)) & OPEN) != 0 ? 1 : 0, 0.2F);
            parts[i].follow(position().add(at));
            if (!isBreathing(i)) continue;
            Vec3 dir = look.subtract(at).normalize(), mouth = position().add(at).add(dir.scale(1.3));
            ParticleOptions particle = switch (element(i)) {
                case VENOM -> ModParticles.VENOM.get();
                case EMBER -> ModParticles.EMBER.get();
                case FROST -> ModParticles.FROST.get();
            };
            for (int k = 0; k < 7; k++) {
                double speed = 0.5 + random.nextDouble() * 0.7, spread = 0.09;
                level().addParticle(particle, true, mouth.x, mouth.y, mouth.z, dir.x * speed + random.nextGaussian() * spread, dir.y * speed + random.nextGaussian() * spread, dir.z * speed + random.nextGaussian() * spread);
            }
        }
    }

    /** Every head goes where its present business wants it. */
    private void moveHeads() {
        LivingEntity target = getTarget();
        double sunk = sunk(moveTime(0));
        float yaw = yBodyRot;
        for (Head h : heads) {
            double[] r = REST[h.slot];
            double fast = 0.16;
            Vec3 goal, look;
            switch (state(h.slot)) {
                case ALIVE -> {
                    goal = rest(h.slot, yaw, tickCount);
                    LivingEntity prey = h.victim != null && h.victim.isAlive() ? h.victim : target;
                    look = prey == null ? goal.add(local(yaw, 0, -1, 8)) : prey.getEyePosition().subtract(position());
                    if (stun > 0 || !isAlive()) {
                        goal = local(yaw, r[0] * 0.95, 1.1, 4.6 + (h.slot % 2) * 0.5);
                        look = goal.add(local(yaw, 0, -1.2, 5));
                        fast = 0.22;
                    } else if (move() == Move.WRATH && spokeOf(h.slot) >= 0) {
                        Vec3 out = spokeWay(spokeOf(h.slot));
                        goal = out.scale(3.4).add(0, 2, 0);
                        look = out.scale(WRATH_REACH).add(0, 0.8, 0);
                        fast = 0.3;
                    } else if (h.act == Act.BITE) {
                        if (h.ticks < BITE_AT - 3) goal = goal.add(local(yaw, 0, 1.4, -1.6));
                        else goal = h.aim.subtract(position()).add(0, 0.8, 0);
                        if (h.ticks > 4) look = h.ticks < BITE_AT - 3 ? h.aim.subtract(position()) : goal.add(h.way.x * 4, -1.2, h.way.z * 4);
                        fast = h.ticks < BITE_AT - 3 ? 0.3 : 0.62;
                    } else if (h.act == Act.BREATH && h.ticks > 2) {
                        goal = h.way.scale(4.4).add(0, 2.3, 0);
                        look = breathWay(h).scale(BREATH_REACH + 3).add(0, 0.7, 0);
                        fast = 0.3;
                    }
                }
                case STUMP -> {
                    goal = local(yaw, r[0] * 0.72, 2.1 + Math.sin(tickCount * 0.5 + h.slot) * (h.regrow < 50 ? 0.25 : 0.08), 3.9 - Math.abs(r[0]) * 0.12);
                    look = goal.scale(1.6);
                }
                case BURNED -> {
                    goal = local(yaw, r[0] * 0.6, 1.5, 3.2);
                    look = goal.scale(1.5);
                }
                default -> {
                    goal = local(yaw, r[0] * 0.3, 2, 1.4);
                    look = goal.scale(1.5);
                }
            }
            h.at = h.at.lerp(goal, fast);
            h.look = h.look.lerp(look, Math.max(0.35, fast));
            Vec3 at = h.at.add(0, -sunk, 0);
            entityData.set(AT.get(h.slot), at.toVector3f());
            entityData.set(LOOK.get(h.slot), h.look.add(0, -sunk, 0).toVector3f());
            parts[h.slot].follow(position().add(at));
        }
    }

    // ---------------------------------------------------------------- what single heads do
    private void begin(Head h, Act act, LivingEntity victim) {
        h.act = act;
        h.ticks = 0;
        h.victim = victim;
    }

    /** One more head takes something up, unless enough of them are busy. */
    private void command(ServerLevel level, LivingEntity target) {
        if (--pause > 0) return;
        int busy = (int) Arrays.stream(heads).filter(h -> h.act != Act.IDLE).count();
        List<Head> idle = Arrays.stream(heads).filter(h -> state(h.slot) == State.ALIVE && h.act == Act.IDLE).toList();
        if (idle.isEmpty() || busy >= (phase() == 3 ? 3 : 2) + (party() - 1) / 2) return;
        pause = 34 - phase() * 7;
        Head h = idle.get(random.nextInt(idle.size()));
        List<LivingEntity> foes = foes(level, 40);
        LivingEntity victim = foes.isEmpty() ? target : foes.get(random.nextInt(foes.size()));
        double distance = distanceTo(victim);
        boolean breathes = Arrays.stream(heads).anyMatch(o -> o.act == Act.BREATH);
        int dice = random.nextInt(100);
        if (distance < BITE_REACH && (dice < 50 || breathes && dice < 65)) begin(h, Act.BITE, victim);
        else if (distance < BREATH_REACH + 2 && !breathes && dice < 78) {
            begin(h, Act.BREATH, victim);
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 1.6F, 1.4F);
        } else begin(h, Act.SPIT, victim);
    }

    private void act(ServerLevel level, Head h) {
        if (h.victim == null || !h.victim.isAlive() || state(h.slot) != State.ALIVE) {
            h.act = Act.IDLE;
            return;
        }
        h.ticks++;
        switch (h.act) {
            case BITE -> bite(level, h);
            case BREATH -> breathe(level, h);
            case SPIT -> spit(level, h);
            default -> {}
        }
    }

    /** Rears, marks the ground, comes down on it, and needs a moment to get its teeth out again. */
    private void bite(ServerLevel level, Head h) {
        if (h.ticks == 4) {
            Vec3 to = h.victim.position().subtract(position()).multiply(1, 0, 1);
            h.way = to.length() < 0.1 ? new Vec3(1, 0, 0) : to.normalize();
            Vec3 at = position().add(h.way.scale(Mth.clamp(to.length(), 3, BITE_REACH)));
            h.aim = ground(level, at.x, h.victim.getY(), at.z);
            MagicCircle.place(level, this, MagicCircle.Kind.SEAL, h.aim, BITE_RADIUS, BITE_AT - 4, 0).lasting(BITE_AT - 2).tint(element(h.slot).color);
        }
        if (h.ticks == BITE_AT) {
            level.sendParticles(ModParticles.GOLD.get(), h.aim.x, h.aim.y + 0.5, h.aim.z, 25, 1, 0.4, 1, 0.3);
            earth(level, h.aim, 40);
            playSound(SoundEvents.RAVAGER_ATTACK, 3, 0.7F);
            for (LivingEntity foe : foes(level, 40)) {
                if (Math.hypot(foe.getX() - h.aim.x, foe.getZ() - h.aim.z) > BITE_RADIUS + 0.3 || Math.abs(foe.getY() - h.aim.y) > 3) continue;
                strike(foe, 12, h.way.scale(0.5).add(0, 0.35, 0));
                afflict(foe, element(h.slot));
            }
        }
        if (h.ticks > BITE_AT + 34) h.act = Act.IDLE; // until then it is easy to reach
    }

    /** Where it blows just now: to one side of the cone, then to the other. */
    private static Vec3 breathWay(Head h) {
        double t = Mth.clamp((h.ticks - BREATH_AT) / (double) (BREATH_END - BREATH_AT), 0, 1);
        return h.way.yRot((float) Math.toRadians(SWEEP * Math.sin(t * 2 * Math.PI)));
    }

    private void breathe(ServerLevel level, Head h) {
        if (h.ticks == 3) {
            Vec3 to = h.victim.position().subtract(position()).multiply(1, 0, 1);
            h.way = to.length() < 0.1 ? new Vec3(1, 0, 0) : to.normalize();
            h.aim = ground(level, getX() + h.way.x * 3, getY(), getZ() + h.way.z * 3);
            MagicCircle.place(level, this, MagicCircle.Kind.CONE, h.aim, BREATH_REACH, BREATH_AT - 3, 0).lasting(BREATH_END).tint(element(h.slot).color).facing(h.way);
        }
        if (h.ticks < BREATH_AT) return;
        if (h.ticks >= BREATH_END) {
            h.act = Act.IDLE;
            return;
        }
        Vec3 blow = breathWay(h);
        for (LivingEntity foe : foes(level, BREATH_REACH + 8)) if (isIn(foe, h.aim, blow, 0, BREATH_REACH, 1.3)) scorch(level, foe, element(h.slot), 4);
        if (element(h.slot) != Element.FROST && (h.ticks - BREATH_AT) % 14 == 10) {
            Vec3 at = h.aim.add(blow.scale(6 + random.nextDouble() * 6));
            MagicCircle.place(level, this, element(h.slot) == Element.VENOM ? MagicCircle.Kind.TOXIC : MagicCircle.Kind.FIRE, ground(level, at.x, at.y, at.z), 1.9, 12, skill(2)).lasting(110);
        }
    }

    private static boolean isIn(LivingEntity foe, Vec3 from, Vec3 way, double near, double far, double half) {
        double dx = foe.getX() - from.x, dz = foe.getZ() - from.z, along = dx * way.x + dz * way.z, beside = Math.abs(dx * way.z - dz * way.x);
        return along > near && along < far && beside < half + foe.getBbWidth() / 2 && Math.abs(foe.getY() - from.y) < 3.2;
    }

    /** Two times a second, however many breaths meet. */
    private void scorch(ServerLevel level, LivingEntity foe, Element element, float damage) {
        if (tickCount - scorched.getOrDefault(foe.getId(), -100) < 10) return;
        scorched.put(foe.getId(), tickCount);
        foe.invulnerableTime = 0;
        foe.hurt(element == Element.EMBER ? ModDamage.of(level, ModDamage.HELLFIRE, this) : damageSources().indirectMagic(this, this), skill(damage));
        afflict(foe, element);
    }

    private void afflict(LivingEntity foe, Element element) {
        switch (element) {
            case VENOM -> foe.addEffect(new MobEffectInstance(MobEffects.POISON, 70, 0), this);
            case EMBER -> foe.igniteForSeconds(3);
            case FROST -> {
                foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1), this);
                foe.setTicksFrozen(Math.min(foe.getTicksRequiredToFreeze() + 30, foe.getTicksFrozen() + 60));
            }
        }
    }

    private void spit(ServerLevel level, Head h) {
        int since = h.ticks - 12;
        if (since < 0 || since % 8 != 0) return;
        if (since / 8 >= 1 + phase()) {
            h.act = Act.IDLE;
            return;
        }
        Vec3 dir = h.look.subtract(h.at).normalize(), mouth = position().add(h.at).add(dir.scale(1.2)), to = h.victim.getBoundingBox().getCenter().subtract(mouth);
        SkyMissile.Kind kind = switch (element(h.slot)) {
            case VENOM -> SkyMissile.Kind.VENOM;
            case EMBER -> SkyMissile.Kind.FIREBALL;
            case FROST -> SkyMissile.Kind.FROST;
        };
        level.addFreshEntity(new SkyMissile(this, kind, skill(6), mouth, to, 1.05F));
        level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.LLAMA_SPIT, getSoundSource(), 3, 0.6F);
    }

    // ---------------------------------------------------------------- what the whole Hydra does
    @Override
    protected boolean usesMelee() {
        return false;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.removeAllGoals(goal -> goal instanceof FloatGoal); // it stands in water that reaches to our knees
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (stun > 0) return;
        turn(target.position().subtract(position()), 5);
        int alive = count(State.ALIVE);
        if (alive > 1 && phase() == 3 && (furious || ready(WRATH, 760))) {
            if (furious) setCooldown(WRATH, 760);
            furious = false;
            begin(Move.WRATH);
            wrathBegins(level);
        } else if (distance < 9 && ready(TAIL, alive == 0 ? 60 : 170)) begin(Move.TAIL);
        else if ((distance > 20 || phase() > 1) && distance < 60 && ready(DIVE, 440)) {
            begin(Move.DIVE);
            for (Head h : heads) h.act = Act.IDLE;
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 4, 0.7F);
        } else {
            boolean leaves = home() != null && position().distanceTo(Vec3.atBottomCenterOf(home())) > 20 && target.position().distanceTo(Vec3.atBottomCenterOf(home())) > 20;
            if (distance > 8 && !leaves) getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1);
            command(level, target);
        }
    }

    private void begin(Move next) {
        entityData.set(MOVE, (byte) next.ordinal());
        moveTicks = 0;
    }

    private void stop() {
        begin(Move.NONE);
        entityData.set(UNDER, false);
        if (mark != null) mark.discard();
        mark = null;
        spokes = new int[0];
    }

    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (move() == Move.NONE) return false;
        if (target == null || !target.isAlive()) {
            stop();
            return false;
        }
        moveTicks++;
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        switch (move()) {
            case TAIL -> tail(level, target);
            case DIVE -> dive(level, target);
            case WRATH -> wrath(level);
            default -> stop();
        }
        return true;
    }

    private void turn(Vec3 to, float most) {
        if (to.horizontalDistance() < 0.1) return;
        float wanted = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), yaw = getYRot() + Mth.clamp(Mth.wrapDegrees(wanted - getYRot()), -most, most);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void strike(LivingEntity foe, float damage, Vec3 push) {
        foe.invulnerableTime = 0;
        foe.hurt(damageSources().mobAttack(this), skill(damage));
        foe.setDeltaMovement(push);
        foe.hurtMarked = true;
    }

    private static void earth(ServerLevel level, Vec3 at, int count) {
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.3, at.z, count, 1.2, 0.4, 1.2, 0.3);
    }

    /** Turns its back on whoever is nearest and sweeps everybody there off their feet. */
    private void tail(ServerLevel level, LivingEntity target) {
        if (moveTicks == 1) {
            LivingEntity near = foes(level, TAIL_REACH).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(target);
            Vec3 to = near.position().subtract(position()).multiply(1, 0, 1);
            way = to.length() < 0.1 ? new Vec3(1, 0, 0) : to.normalize();
            MagicCircle.place(level, this, MagicCircle.Kind.FAN, position(), TAIL_REACH, TAIL_AT - 1, 0).lasting(TAIL_AT + 3).facing(way);
            for (Head h : heads) h.act = Act.IDLE;
        }
        if (moveTicks < TAIL_AT) turn(way.scale(-1), 16);
        if (moveTicks == TAIL_AT) {
            for (int i = -3; i <= 3; i++) {
                Vec3 p = position().add(way.yRot((float) Math.toRadians(i * 24)).scale(7)).add(0, 0.8, 0);
                level.sendParticles(ModParticles.SLASH.get(), p.x, p.y, p.z, 2, 0.4, 0.2, 0.4, 0);
                earth(level, p.subtract(0, 0.8, 0), 14);
            }
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 4, 0.3F);
            playSound(SoundEvents.RAVAGER_STEP, 4, 0.5F);
            for (LivingEntity foe : foes(level, TAIL_REACH + 1)) {
                Vec3 to = foe.position().subtract(position()).multiply(1, 0, 1);
                if (to.length() > TAIL_REACH + 0.4 || to.length() > 2.6 && to.normalize().dot(way) < Math.cos(Math.toRadians(80))) continue;
                strike(foe, 11, way.scale(1.5).add(0, 0.5, 0));
            }
        }
        if (moveTicks > TAIL_AT + 14) stop();
    }

    /** Down into the ground, below its prey, and up through it. */
    private void dive(ServerLevel level, LivingEntity target) {
        if (moveTicks < DIVE_DOWN) {
            earth(level, position(), 20);
            return;
        }
        if (moveTicks == DIVE_DOWN) {
            entityData.set(UNDER, true);
            List<LivingEntity> foes = foes(level, 50);
            LivingEntity prey = foes.isEmpty() ? target : foes.get(random.nextInt(foes.size()));
            setTarget(prey);
            below = position();
            mark = MagicCircle.place(level, this, MagicCircle.Kind.WHIRL, below, 4, 0, 0).lasting(DIVE_UP);
        }
        if (moveTicks < DIVE_UP - 26) {
            Vec3 to = target.position().subtract(below).multiply(1, 0, 1);
            below = below.add(to.length() < 0.8 ? to : to.normalize().scale(0.8));
            Vec3 at = ground(level, below.x, target.getY(), below.z);
            if (mark != null) mark.setPos(at);
            if (moveTicks % 2 == 0) earth(level, at, 12);
            if (moveTicks % 8 == 0) level.playSound(null, at.x, at.y, at.z, SoundEvents.RAVAGER_STEP, getSoundSource(), 2, 0.5F);
            return;
        }
        if (moveTicks == DIVE_UP - 26) {
            if (home() != null) { // never into the altar or into the walls
                Vec3 middle = Vec3.atBottomCenterOf(home()), out = below.subtract(middle).multiply(1, 0, 1);
                if (out.length() < 5) out = (out.length() < 0.1 ? new Vec3(1, 0, 0) : out.normalize()).scale(5);
                if (out.length() > 23) out = out.normalize().scale(23);
                below = middle.add(out);
            }
            below = ground(level, below.x, target.getY(), below.z);
            if (mark != null) mark.setPos(below);
            MagicCircle.place(level, this, MagicCircle.Kind.BURST, below, RISE_RADIUS, 26, skill(13)).tint(0xFF2A1E);
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 5, 0.6F);
        }
        if (moveTicks == DIVE_UP) {
            setPos(below);
            entityData.set(UNDER, false);
            if (mark != null) mark.discard();
            earth(level, below, 160);
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 5, 0.8F);
            for (LivingEntity foe : foes(level, RISE_RADIUS + 1)) {
                Vec3 away = foe.position().subtract(below).multiply(1, 0, 1);
                away = away.length() < 0.1 ? new Vec3(1, 0, 0) : away.normalize();
                foe.setDeltaMovement(away.x * 0.9, 0.85, away.z * 0.9);
                foe.hurtMarked = true;
            }
        }
        if (moveTicks > DIVE_UP + 14) stop();
    }

    // ---------------------------------------------------------------- Wrath of the Hydra
    private boolean blows() {
        return moveTicks >= WRATH_AT && moveTicks < WRATH_TURN || moveTicks >= WRATH_BACK && moveTicks < WRATH_END;
    }

    private int spokeOf(int slot) {
        for (int i = 0; i < spokes.length; i++) if (spokes[i] == slot) return i;
        return -1;
    }

    private Vec3 spokeWay(int i) {
        double a = spoke + i * 2 * Math.PI / spokes.length;
        return new Vec3(Math.cos(a), 0, Math.sin(a));
    }

    private void wrathBegins(ServerLevel level) {
        for (Head h : heads) h.act = Act.IDLE;
        spokes = Arrays.stream(heads).filter(h -> state(h.slot) == State.ALIVE).mapToInt(h -> h.slot).toArray();
        spoke = random.nextDouble() * 6.28;
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 6, 0.5F);
        tellAll(level, Component.translatable("message.veilrealms.hydra.wrath").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
    }

    /** All heads breathe at once and turn like the spokes of a wheel. Where a head is cut off, there is a gap. */
    private void wrath(ServerLevel level) {
        if (moveTicks == 8 || moveTicks == WRATH_TURN) for (int i = 0; i < spokes.length; i++) {
            if (state(spokes[i]) != State.ALIVE) continue;
            int delay = moveTicks == 8 ? WRATH_AT - 8 : WRATH_BACK - WRATH_TURN;
            MagicCircle.place(level, this, MagicCircle.Kind.LINE, position(), WRATH_REACH, delay, 0).lasting(delay + 2).tint(element(spokes[i]).color).facing(spokeWay(i));
        }
        if (moveTicks == WRATH_TURN) playSound(SoundEvents.ENDER_DRAGON_GROWL, 5, 0.8F);
        if (blows()) {
            spoke += Math.toRadians(spokes.length > 5 ? 1.3 : 1.6) * (moveTicks < WRATH_TURN ? 1 : -1);
            for (LivingEntity foe : foes(level, 4)) { // nobody hides below its body
                Vec3 out = foe.position().subtract(position()).multiply(1, 0, 1);
                if (out.length() > 2.7 || tickCount - scorched.getOrDefault(foe.getId(), -100) < 10) continue;
                scorched.put(foe.getId(), tickCount);
                strike(foe, 6, (out.length() < 0.1 ? new Vec3(1, 0, 0) : out.normalize()).scale(0.7).add(0, 0.25, 0));
            }
            for (LivingEntity foe : foes(level, WRATH_REACH + 2)) for (int i = 0; i < spokes.length; i++) {
                if (state(spokes[i]) == State.ALIVE && isIn(foe, position(), spokeWay(i), 1.6, WRATH_REACH, 1.2)) scorch(level, foe, element(spokes[i]), 6);
            }
        }
        if (moveTicks < WRATH_END && count(State.ALIVE) > 0) return;
        stun(level, "message.veilrealms.hydra.tired");
    }

    // ---------------------------------------------------------------- beginning and end
    @Override
    protected void emerge(ServerLevel level, int ticksLeft) {
        if (move() != Move.RISE) begin(Move.RISE);
        earth(level, position(), 25);
        if (ticksLeft == 25) playSound(SoundEvents.ENDER_DRAGON_GROWL, 6, 0.7F);
        if (ticksLeft == 0) begin(Move.NONE);
    }

    @Override
    protected void enterPhase(ServerLevel level, int phase) {
        regrowth(level, FIRST + phase - 1);
        furious = phase == 3;
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 6, 0.6F);
        ring(level, ModParticles.VENOM.get(), 5);
        for (LivingEntity foe : foes(level, 9)) {
            Vec3 away = foe.position().subtract(position()).multiply(1, 0, 1).normalize();
            foe.setDeltaMovement(away.x * 1.2, 0.4, away.z * 1.2);
            foe.hurtMarked = true;
        }
    }

    @Override
    protected void onReset(ServerLevel level) {
        stop();
        stun = 0;
        furious = false;
        embers.clear();
        for (int i = 0; i < MOST; i++) {
            set(i, i < FIRST ? State.ALIVE : State.GONE);
            heads[i].health = HEAD_HEALTH;
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putIntArray("Heads", java.util.stream.IntStream.range(0, MOST).map(i -> state(i).ordinal()).toArray());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int[] saved = tag.getIntArray("Heads");
        for (int i = 0; i < Math.min(MOST, saved.length); i++) {
            set(i, State.values()[Mth.clamp(saved[i], 0, 3)]);
            heads[i].health = HEAD_HEALTH * healthFactor();
            heads[i].regrow = REGROW;
        }
    }

    // ---------------------------------------------------------------- the body
    @Override
    public boolean isPickable() {
        return !isUnder() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected boolean isAffectedByFluids() {
        return false;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(WRATH_REACH, 8, WRATH_REACH);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.RAVAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDER_DRAGON_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }
}
