package com.veilrealms.entity.astra;

import com.veilrealms.entity.boss.BossProgress;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModItems;
import com.veilrealms.registry.ModParticles;
import com.veilrealms.Veilrealms;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Astra, above all other bosses: she rules stars, gravity, space and time. Seven phases, and each one is another fight.
 * She has no lair yet and fights wherever she appears; the ground she bends comes back afterwards (see {@link Reality}).
 */
public class Astra extends Celestial {
    public static final float HEALTH = 3000;
    /** How far the arena reaches from its middle. */
    public static final int RADIUS = 26;
    /** Double damage after she was found among her fakes: 3.5 seconds, as for every lord. */
    public static final int FOUND = 70;
    /** The share of her health at which each phase ends. */
    private static final float[] END = {1, 0.85F, 0.65F, 0.5F, 0.5F, 0.25F, 0.05F, 0};
    private static final int[] INTERVAL = {0, 66, 56, 52, 60, 50, 61, 30};
    /** In the last phase no blow takes more than this share of her health. */
    private static final float LAST_BLOW = 0.01F;
    private static final float LEARNS = 0.05F, FORGETS = 0.08F, MOST_RESISTANCE = 0.5F;
    static final ResourceLocation BENT = Veilrealms.id("bent_gravity");

    /** What the sky around the arena looks like. */
    public enum Scene { NONE, SPACE, TORN, CHART, NOVA, THRONE, WHITE, EMPTY, ECLIPSE, BROKEN, FRACTURE, GARDEN }

    private static final EntityDataAccessor<Byte> SCENE = data(EntityDataSerializers.BYTE), SKILL = data(EntityDataSerializers.BYTE), GREAT = data(EntityDataSerializers.BYTE), BARRIER = data(EntityDataSerializers.BYTE), PILLARS = data(EntityDataSerializers.BYTE), STAGE = data(EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> SKILL_START = data(EntityDataSerializers.INT), GREAT_START = data(EntityDataSerializers.INT), FLASH = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> FIELD = data(EntityDataSerializers.FLOAT), GAUGE = data(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> WEAK = data(EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockPos> MIDDLE = data(EntityDataSerializers.BLOCK_POS);

    private static <T> EntityDataAccessor<T> data(net.minecraft.network.syncher.EntityDataSerializer<T> type) {
        return SynchedEntityData.defineId(Astra.class, type);
    }

    final Reality reality = new Reality();
    private final Set<LivingEntity> bent = new HashSet<>();
    /** How used she is to each kind of attack. */
    private final Map<String, Float> resistance = new HashMap<>();
    private final Set<Skill> used = EnumSet.noneOf(Skill.class);
    @Nullable
    private Arts.Great great;
    @Nullable
    private Skill last;
    private Layout layout = null;
    private int next = 40, nextGreat, step, nextFragment = 400, weakFor, phaseTicks;
    private float weakness = 1;
    private double side = 1;
    /** Failed games make the rest of the fight harder. */
    private int wrath;
    private boolean aligned, fated, reborn;

    public Astra(EntityType<? extends Astra> type, Level level) {
        super(type, level, 1200);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.ARMOR, 12).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 96);
    }

    // ---------------------------------------------------------------- what the client sees
    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SCENE, (byte) 0).define(SKILL, (byte) -1).define(GREAT, (byte) -1).define(BARRIER, (byte) 0).define(PILLARS, (byte) 0).define(STAGE, (byte) 1);
        builder.define(SKILL_START, 0).define(GREAT_START, 0).define(FLASH, -1000).define(FIELD, (float) RADIUS).define(GAUGE, 0F).define(WEAK, false).define(MIDDLE, BlockPos.ZERO);
    }

    public Scene scene() {
        return Scene.values()[entityData.get(SCENE)];
    }

    void scene(Scene scene) {
        entityData.set(SCENE, (byte) scene.ordinal());
    }

    /** The middle of the space that is drawn around the players. */
    public BlockPos space() {
        return entityData.get(MIDDLE);
    }

    void space(BlockPos at) {
        entityData.set(MIDDLE, at);
    }

    public float field() {
        return entityData.get(FIELD);
    }

    public float gauge() {
        return entityData.get(GAUGE);
    }

    void gauge(float value) {
        entityData.set(GAUGE, Mth.clamp(value, 0, 1));
    }

    public int stage() {
        return entityData.get(STAGE);
    }

    /** What keeps her from being hurt in the last phase: 0 to 3 walls. */
    public int barrier() {
        return entityData.get(BARRIER);
    }

    void barrier(int walls) {
        entityData.set(BARRIER, (byte) Mth.clamp(walls, 0, 3));
    }

    public boolean isWeak() {
        return entityData.get(WEAK);
    }

    public boolean isTrueForm() {
        return stage() >= 6;
    }

    public boolean hasPillar(Witch.Order order) {
        return (entityData.get(PILLARS) >> order.ordinal() & 1) != 0;
    }

    @Nullable
    public Skill skill() {
        return read(SKILL);
    }

    /** The great one that is going on. */
    @Nullable
    public Skill greatSkill() {
        return read(GREAT);
    }

    @Nullable
    private Skill read(EntityDataAccessor<Byte> data) {
        int i = entityData.get(data);
        return i < 0 ? null : Skill.values()[i];
    }

    public float sinceSkill(float partialTick) {
        return (int) level().getGameTime() - entityData.get(SKILL_START) + partialTick;
    }

    public float sinceGreat(float partialTick) {
        return (int) level().getGameTime() - entityData.get(GREAT_START) + partialTick;
    }

    public float sinceFlash(float partialTick) {
        return (int) level().getGameTime() - entityData.get(FLASH) + partialTick;
    }

    void flash() {
        entityData.set(FLASH, (int) level().getGameTime());
    }

    private void show(Skill skill) {
        used.add(skill);
        int now = (int) level().getGameTime();
        entityData.set(SKILL, (byte) skill.ordinal());
        entityData.set(SKILL_START, now);
        if (!skill.great) return;
        entityData.set(GREAT, (byte) skill.ordinal());
        entityData.set(GREAT_START, now);
    }

    // ---------------------------------------------------------------- her fight as a whole
    @Override
    protected double arena() {
        return 112;
    }

    @Override
    protected boolean usesMelee() {
        return false;
    }

    @Override
    protected float might() {
        return 1.35F * (1 + 0.1F * wrath) * (hasPillar(Witch.Order.RAVENNA) ? 1.2F : 1) * (reborn ? 1.2F : 1) * (performs(Arts.Authority.class) ? 1.25F : 1);
    }

    @Override
    protected int phaseAt(float share) {
        int now = phase();
        if (great != null || share > END[now] + 1.0E-4F) return now;
        boolean may = switch (now) {
            case 4 -> aligned;
            case 6 -> fated && entityData.get(PILLARS) == 0; // while a witch lives, her power cannot be broken
            case 7 -> false;
            default -> true;
        };
        return may ? now + 1 : now;
    }

    @Override
    protected BossEvent.BossBarColor barColor(int phase) {
        return switch (phase) {
            case 1 -> BossEvent.BossBarColor.PURPLE;
            case 2 -> BossEvent.BossBarColor.BLUE;
            case 3 -> BossEvent.BossBarColor.PINK;
            case 4 -> BossEvent.BossBarColor.GREEN;
            case 5 -> BossEvent.BossBarColor.RED;
            case 6 -> BossEvent.BossBarColor.YELLOW;
            default -> BossEvent.BossBarColor.WHITE;
        };
    }

    /** Reality Break: every phase is another place. */
    @Override
    protected void enterPhase(ServerLevel level, int phase) {
        stopActs(level);
        phaseTicks = step = 0;
        next = 50;
        nextGreat = phase == 5 ? 120 : 200;
        entityData.set(FIELD, (float) RADIUS);
        flash();
        playSound(SoundEvents.END_PORTAL_SPAWN, 5, 0.6F);
        playSound(SoundEvents.WARDEN_SONIC_BOOM, 4, 0.5F);
        reveal();
        tell(level, ChatFormatting.LIGHT_PURPLE, "astra.phase" + phase);
        if (phase == 2) perform(new Arts.Field(this));
        if (phase == 7) barrier(3);
    }

    /** The place that belongs to the phase. */
    private void reveal() {
        switch (phase()) {
            case 1 -> scene(Scene.NONE);
            case 2 -> become(Layout.DOMINION, Scene.SPACE);
            case 3 -> become(Layout.DISTORTION, Scene.TORN);
            case 4 -> become(Layout.CHART, Scene.CHART);
            case 5 -> become(Layout.SUPERNOVA, Scene.NOVA);
            case 6 -> become(Layout.THRONE, Scene.THRONE);
            default -> become(Layout.PURE, Scene.WHITE);
        }
    }

    void become(Layout layout, Scene scene) {
        this.layout = layout;
        scene(scene);
        space(home());
        perform(new Arts.Rebirth(this, layout));
    }

    /** What it was before a great skill darkened or broke it. */
    void sceneOfPhase() {
        scene(layout == Layout.EMPTY ? Scene.EMPTY : layout == Layout.GARDEN ? Scene.GARDEN : switch (phase()) {
            case 1 -> Scene.NONE;
            case 2 -> Scene.SPACE;
            case 3 -> Scene.TORN;
            case 4 -> Scene.CHART;
            case 5 -> Scene.NOVA;
            case 6 -> Scene.THRONE;
            default -> Scene.WHITE;
        });
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        entityData.set(STAGE, (byte) phase());
        if (home() != null && scene() != Scene.FRACTURE) space(home());
    }

    @Override
    protected void emerge(ServerLevel level, int ticksLeft) {
        if (ticksLeft == 48) {
            playSound(SoundEvents.BEACON_ACTIVATE, 4, 0.5F);
            mark(level, MagicCircle.Kind.SEAL, middle(), 9, 0, 80, 0xFFE0A0);
        }
        if (ticksLeft % 12 == 0) mark(level, MagicCircle.Kind.STARFALL, land(level, around(middle(), ticksLeft, 6)), 1.6, 10, 26, 0x9FC8FF);
        if (ticksLeft == 1) flash();
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        phaseTicks++;
        if (great != null) return;
        // what a phase has to bring before it can end
        if (phase() == 4 && !aligned) {
            if (phaseTicks > 45) begin(Skill.STAR_ALIGNMENT, level, target);
            else hover(middle().add(0, 6, 0));
            return;
        }
        if (phase() == 7 && !reborn) {
            begin(used.contains(Skill.FINAL_EQUATION) ? Skill.ABSOLUTE_ZERO : used.contains(Skill.STILLNESS) ? Skill.FINAL_EQUATION : Skill.STILLNESS, level, target);
            return;
        }
        if (phase() == 6 && !fated && phaseTicks > 120 && !used.contains(Skill.FRACTURED_DIMENSION)) {
            begin(Skill.FRACTURED_DIMENSION, level, target);
            return;
        }
        glide(level, target);
        face(target.position());
        if (phase() == 5) entityData.set(FIELD, Mth.clampedLerp(RADIUS, 15F, (phaseTicks - 100) / 1500F));
        if (gauge() >= 1) {
            begin(Skill.ASTRAL_OVERFLOW, level, target);
            return;
        }
        if (phase() == 6 && !fated && used.contains(Skill.FRACTURED_DIMENSION)) {
            begin(Skill.OMNIVERSAL_COLLAPSE, level, target);
            return;
        }
        if (phase() >= 5 && --nextGreat <= 0) {
            List<Skill> order = phase() == 5 ? List.of(Skill.CELESTIAL_JUDGMENT, Skill.ETERNAL_ECLIPSE, Skill.GENESIS) : List.of(Skill.ABSOLUTE_AUTHORITY, Skill.CELESTIAL_JUDGMENT, Skill.TEMPORAL_REVERSAL, Skill.GENESIS, Skill.ETERNAL_ECLIPSE);
            Skill skill = order.get(step++ % order.size());
            nextGreat = Math.round((phase() == 5 ? 260 : 220) * haste());
            begin(skill, level, target);
            return;
        }
        if (phase() == 3 && phaseTicks > 200 && (!used.contains(Skill.FALSE_REALITY) || phaseTicks % 900 == 0)) {
            begin(Skill.FALSE_REALITY, level, target);
            return;
        }
        if (tickCount % (phase() > 4 ? 18 : 28) == 0 && !performs(Arts.Rift.class)) spray(level, target);
        if (--next > 0) return;
        next = Math.round(INTERVAL[phase()] * haste());
        for (int i = phase() >= 6 ? 2 : 1; i > 0; i--) begin(choose(), level, target); // two at once in the end
    }

    private float haste() {
        return (hasPillar(Witch.Order.ELYSARA) ? 0.8F : 1) * (1 - 0.08F * Math.min(4, wrath)) * (performs(Arts.Authority.class) ? 0.75F : 1);
    }

    private Skill choose() {
        List<Skill> deck = new ArrayList<>(switch (phase()) {
            case 1 -> List.of(Skill.ASTRAL_ANNIHILATION, Skill.STARFALL, Skill.COSMIC_CHAINS, Skill.GRAVITY_COLLAPSE);
            case 2 -> List.of(Skill.GRAVITY_COLLAPSE, Skill.STARFALL, Skill.DIMENSIONAL_RIFT, Skill.ASTRAL_ANNIHILATION);
            case 3 -> List.of(Skill.REALITY_SHIFT, Skill.CELESTIAL_ECHO, Skill.DIMENSIONAL_RIFT, Skill.GRAVITY_COLLAPSE);
            case 5 -> List.of(Skill.STARFALL, Skill.NOVA_BURST, Skill.CELESTIAL_ECHO, Skill.NOVA_BURST);
            case 6 -> List.of(Skill.REALITY_SHIFT, Skill.DIMENSIONAL_RIFT, Skill.CELESTIAL_ECHO, Skill.ASTRAL_ANNIHILATION, Skill.COSMIC_CHAINS, Skill.STARFALL);
            default -> List.of(Skill.ASTRAL_ANNIHILATION, Skill.GRAVITY_COLLAPSE, Skill.STARFALL, Skill.COSMIC_CHAINS, Skill.DIMENSIONAL_RIFT, Skill.NOVA_BURST, Skill.CELESTIAL_ECHO, Skill.REALITY_SHIFT);
        });
        deck.remove(last);
        // first what she has not shown yet
        for (Skill s : deck) if (!used.contains(s)) return last = s;
        return last = deck.get(random.nextInt(deck.size()));
    }

    /** Whether something great is going on. */
    public boolean isOccupied() {
        return great != null;
    }

    /** Starts a skill. Also for tests. */
    public void begin(Skill skill, ServerLevel level, LivingEntity target) {
        if (skill.great && great != null) return;
        show(skill);
        int p = phase();
        boolean strong = p >= 5;
        Act act = switch (skill) {
            case ASTRAL_ANNIHILATION -> new Arts.Annihilation(this, target, p >= 2);
            case GRAVITY_COLLAPSE -> new Arts.Collapse(this, target, p >= 2);
            case STARFALL -> new Arts.Starfall(this, strong ? 40 : p >= 2 ? 26 : 16);
            case COSMIC_CHAINS -> new Arts.Chains(this);
            case DIMENSIONAL_RIFT -> new Arts.Rift(this, target, random.nextBoolean());
            case NOVA_BURST -> new Arts.Nova(this);
            case CELESTIAL_ECHO -> new Arts.Echo(this, target, strong ? 5 : 3);
            case REALITY_SHIFT -> new Arts.Shift(this, strong ? 7 : 5);
            case TEMPORAL_REVERSAL -> new Arts.Reversal(this);
            case ABSOLUTE_AUTHORITY -> new Arts.Authority(this);
            case FALSE_REALITY -> new Arts.FalseReality(this);
            case CELESTIAL_JUDGMENT -> new Arts.Judgment(this);
            case ETERNAL_ECLIPSE -> new Arts.Eclipse(this);
            case GENESIS -> new Arts.Genesis(this);
            case ASTRAL_OVERFLOW -> new Arts.Overflow(this);
            case STILLNESS -> new Arts.Stillness(this);
            case OMNIVERSAL_COLLAPSE -> new Arts.OmniversalCollapse(this);
            case ABSOLUTE_ZERO -> new Arts.AbsoluteZero(this);
            case STAR_ALIGNMENT -> new Trials.StarAlignment(this);
            case FRACTURED_DIMENSION -> new Trials.FracturedDimension(this);
            case FINAL_EQUATION -> new Trials.FinalEquation(this);
        };
        if (act instanceof Arts.Great g) great = g;
        perform(act);
    }

    void ended(Arts.Great act) {
        if (great != act) return;
        great = null;
        entityData.set(GREAT, (byte) -1);
        next = Math.max(next, 20);
    }

    // ---------------------------------------------------------------- results of her games
    void aligned(ServerLevel level, int right, int rounds) {
        aligned = true;
        if (right * 2 > rounds) {
            weaken(200 + 60 * right, 1 + 0.25F * right);
            tell(level, ChatFormatting.GREEN, "astra.weak", right, rounds);
        } else {
            anger(level);
        }
    }

    /** Her next true ultimate does not happen. */
    void fractured(ServerLevel level, boolean won) {
        if (won) {
            fated = true;
            weaken(160, 1.5F);
            tell(level, ChatFormatting.GREEN, "astra.cancelled");
        } else {
            anger(level);
        }
    }

    void collapsed() {
        fated = true;
    }

    void solved(ServerLevel level) {
        barrier(barrier() - 1);
        playSound(SoundEvents.GLASS_BREAK, 4, 0.5F);
        level.sendParticles(ModParticles.GOLD.get(), getX(), getY() + 1.6, getZ(), 80, 1, 1.4, 1, 0.6);
    }

    void hideBar() {
        showBar(false);
    }

    net.minecraft.util.RandomSource random() {
        return random;
    }

    void reborn() {
        reborn = true;
        phaseTicks = 0;
    }

    void anger(ServerLevel level) {
        wrath++;
        tell(level, ChatFormatting.RED, "astra.wrath");
        playSound(SoundEvents.WITHER_SPAWN, 3, 0.7F);
    }

    void weaken(int ticks, float factor) {
        weakFor = ticks;
        weakness = factor;
        entityData.set(WEAK, true);
        playSound(SoundEvents.TOTEM_USE, 3, 0.6F);
    }

    public int wrath() {
        return wrath;
    }

    // ---------------------------------------------------------------- everything that goes on beside her skills
    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        super.upkeep(level, target);
        if (weakFor > 0 && --weakFor == 0) {
            weakness = 1;
            entityData.set(WEAK, false);
        }
        if (tickCount % 10 == 0) {
            int pillars = 0;
            for (Witch witch : level.getEntitiesOfClass(Witch.class, getBoundingBox().inflate(96), LivingEntity::isAlive)) pillars |= 1 << witch.order().ordinal();
            entityData.set(PILLARS, (byte) pillars);
            for (var e : resistance.entrySet()) e.setValue(Math.max(0, e.getValue() - 0.012F));
            if (hasPillar(Witch.Order.SERAPHINE) && getHealth() < getMaxHealth() * END[phase() - 1]) heal(getMaxHealth() * 0.0005F);
        }
        if (target == null) return;
        if (great == null) gauge(gauge() + (hasPillar(Witch.Order.ELYSARA) ? 1.6F : 1) / 1100F);
        if (phase() == 7 && reborn && barrier() > 0 && phaseTicks % 400 == 399) solved(level); // no wall holds for ever
        fragments(level);
        if (phase() > 1 && scene() != Scene.FRACTURE) edge(level);
    }

    /** Nobody leaves the arena, and in the fifth phase its edge burns and comes closer. */
    private void edge(ServerLevel level) {
        double field = field();
        for (LivingEntity e : enemies(level)) {
            double out = across(e.position(), middle());
            if (out < field + 0.5) continue;
            if (phase() == 5 && tickCount % 10 == 0) {
                strike(e, 2.2F);
                e.igniteForSeconds(2);
            }
            if (out > field + 1.2) {
                Vec3 in = way(e.position(), middle()).scale(Math.min(0.9, 0.35 + (out - field) * 0.04));
                shove(e, new Vec3(in.x, Math.max(0.1, e.getDeltaMovement().y), in.z));
            }
            if (out > field + 14) e.teleportTo(middle().x, middle().y + 1, middle().z);
        }
    }

    /** Star Fragments: she loses them, and whoever is quick gets their power for a while. */
    private void fragments(ServerLevel level) {
        if (great == null && --nextFragment <= 0) {
            nextFragment = phase() >= 5 ? 280 : 420;
            fragment(level, random.nextInt(5));
        }
        for (AstralObject piece : level.getEntitiesOfClass(AstralObject.class, getBoundingBox().inflate(64), o -> o.kind() == AstralObject.Kind.FRAGMENT && owns(o))) {
            if (piece.tickCount > 400) {
                disown(piece);
                continue;
            }
            for (LivingEntity e : enemies(level, piece.position(), 1.6)) {
                if (Math.abs(e.getY() - piece.getY()) > 3) continue;
                collect(level, e, piece.number());
                disown(piece);
                break;
            }
        }
    }

    void fragment(ServerLevel level, int power) {
        AstralObject.place(level, this, AstralObject.Kind.FRAGMENT, power, anywhere(level, 5, Math.min(field(), 20)).add(0, 0.4, 0));
    }

    private void collect(ServerLevel level, LivingEntity who, int power) {
        switch (power) {
            case 0 -> who.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 240, 1));
            case 1 -> {
                who.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 1));
                who.addEffect(new MobEffectInstance(MobEffects.JUMP, 300, 1));
            }
            case 2 -> {
                who.heal(who.getMaxHealth() * 0.4F);
                who.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1));
            }
            case 3 -> {
                who.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 400, 3));
                who.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 1));
            }
            default -> {
                gauge(gauge() - 0.4F);
                resistance.clear();
            }
        }
        level.sendParticles(ModParticles.GOLD.get(), who.getX(), who.getY() + 1, who.getZ(), 40, 0.4, 0.7, 0.4, 0.4);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 3, 1.4F);
        if (who instanceof Player player) player.displayClientMessage(Component.translatable("message.veilrealms.astra.fragment" + power).withStyle(ChatFormatting.AQUA), true);
    }

    /** Small stars between her skills. */
    private void spray(ServerLevel level, LivingEntity target) {
        Vec3 from = position().add(0, 2, 0), aim = chest(target).subtract(from);
        int count = phase() >= 5 ? 5 : 3;
        for (int i = 0; i < count; i++) shoot(level, SkyMissile.Kind.STAR, 4, from, aim.yRot((float) Math.toRadians((i - (count - 1) / 2.0) * 11)), 0.85F);
        playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 1.3F);
    }

    // ---------------------------------------------------------------- where she is
    /** Goes around her enemy, a step above the ground, near enough for a sword that follows her. */
    private void glide(ServerLevel level, LivingEntity target) {
        if (tickCount % 170 == 0) side = -side;
        Vec3 from = target.position();
        Vec3 to = around(from, Math.atan2(getZ() - from.z, getX() - from.x) + 0.35 * side, 6);
        double most = field() - 4;
        if (across(to, middle()) > most) to = middle().add(way(middle(), to).scale(most));
        hover(new Vec3(to.x, land(level, to.x, to.z).y + 0.5, to.z), phase() >= 5 ? 0.24 : 0.17);
    }

    void hover(Vec3 at) {
        hover(at, 0.5);
    }

    void hover(Vec3 at, double speed) {
        Vec3 way = at.subtract(position());
        if (way.length() > speed) way = way.normalize().scale(speed);
        setDeltaMovement(getDeltaMovement().lerp(way, 0.3));
    }

    void appear(ServerLevel level, Vec3 at) {
        level.sendParticles(ModParticles.DUSK.get(), getX(), getY() + 1.6, getZ(), 40, 0.5, 1.2, 0.5, 0.1);
        teleportTo(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
        level.sendParticles(ModParticles.DUSK.get(), at.x, at.y + 1.6, at.z, 40, 0.5, 1.2, 0.5, 0.1);
        playSound(SoundEvents.ENDERMAN_TELEPORT, 2, 0.5F);
    }

    // ---------------------------------------------------------------- gravity
    /** Other gravity and other jumps for this one, until {@link #straighten}. 1 is how it always is. */
    void bend(LivingEntity e, double gravity, double jump) {
        bent.add(e);
        modify(e, Attributes.GRAVITY, gravity - 1);
        modify(e, Attributes.JUMP_STRENGTH, jump - 1);
        e.resetFallDistance();
    }

    private static void modify(LivingEntity e, Holder<Attribute> attribute, double amount) {
        var instance = e.getAttribute(attribute);
        if (instance != null) instance.addOrUpdateTransientModifier(new AttributeModifier(BENT, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    void straighten() {
        for (LivingEntity e : bent) for (var attribute : List.of(Attributes.GRAVITY, Attributes.JUMP_STRENGTH)) if (e.getAttribute(attribute) != null) e.getAttribute(attribute).removeModifier(BENT);
        bent.clear();
    }

    // ---------------------------------------------------------------- being hurt
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (great != null && great.untouchable()) {
            if (tickCount % 5 == 0) playSound(SoundEvents.AMETHYST_BLOCK_HIT, 2, 0.6F);
            return false;
        }
        if (great instanceof Arts.FalseReality game && source.getEntity() instanceof LivingEntity) game.found((ServerLevel) level());
        if (hasPillar(Witch.Order.VELGRIA)) amount *= 0.7F;
        amount *= weakness;
        for (int i = barrier(); i > 0; i--) amount *= 0.5F;
        String kind = kind(source);
        float used = resistance.getOrDefault(kind, 0F);
        boolean hit = super.hurt(source, amount * (1 - used));
        if (hit && !isDeadOrDying()) adapt(kind, used);
        return hit;
    }

    /** Swords are one kind of attack, every sort of arrow and spell another. */
    private static String kind(DamageSource source) {
        var direct = source.getDirectEntity();
        return direct != null && direct != source.getEntity() ? EntityType.getKey(direct.getType()).toString() : source.getMsgId();
    }

    private void adapt(String kind, float used) {
        for (var e : resistance.entrySet()) if (!e.getKey().equals(kind)) e.setValue(Math.max(0, e.getValue() - FORGETS));
        float now = Math.min(MOST_RESISTANCE, used + LEARNS);
        resistance.put(kind, now);
        if (used < 0.3F && now >= 0.3F) tell((ServerLevel) level(), ChatFormatting.GOLD, "astra.adapts");
    }

    public float resistance(DamageSource source) {
        return resistance.getOrDefault(kind(source), 0F);
    }

    /** One blow never skips a phase. */
    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            super.actuallyHurt(source, amount);
            return;
        }
        float before = getHealth(), least = getMaxHealth() * END[phase()];
        super.actuallyHurt(source, amount);
        if (phase() == 7) least = before - getMaxHealth() * LAST_BLOW;
        if (getHealth() < least) setHealth(Math.min(before, least));
    }

    @Override
    protected boolean isHelpless() {
        return isWeak();
    }

    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable net.minecraft.world.entity.Entity source) {
        return !(effect.getEffect().is(ModEffects.SPELLBOUND) || effect.getEffect().is(ModEffects.FROZEN) || effect.getEffect().is(MobEffects.LEVITATION)) && super.addEffect(effect, source);
    }

    // ---------------------------------------------------------------- the end, and starting over
    private void undo(ServerLevel level) {
        straighten();
        reality.restore(level);
        layout = null;
        scene(Scene.NONE);
        entityData.set(GREAT, (byte) -1);
        entityData.set(FIELD, (float) RADIUS);
        great = null;
        showBar(true);
    }

    @Override
    protected void onReset(ServerLevel level) {
        super.onReset(level);
        undo(level);
        used.clear();
        resistance.clear();
        aligned = fated = reborn = false;
        wrath = phaseTicks = step = 0;
        weakFor = 0;
        weakness = 1;
        entityData.set(WEAK, false);
        barrier(0);
        gauge(0);
        next = 40;
    }

    @Override
    public void die(DamageSource source) {
        if (dead) return;
        // everybody who has never beaten her gets something of their own; it goes into the inventory, the ground here is about to change
        List<ServerPlayer> winners = level() instanceof ServerLevel l ? l.players().stream().filter(p -> !p.isSpectator() && p.isAlive() && p.position().distanceTo(middle()) < arena()).toList() : List.of();
        List<ServerPlayer> first = winners.stream().filter(p -> !BossProgress.hasDefeated(p, getType())).toList();
        super.die(source);
        if (!(level() instanceof ServerLevel level) || !dead) return;
        flash();
        playSound(SoundEvents.END_PORTAL_SPAWN, 6, 0.5F);
        for (ServerPlayer p : first) {
            p.getInventory().placeItemBackInInventory(new ItemStack(ModItems.ASTRAL_BLADE.get()));
            p.getInventory().placeItemBackInInventory(new ItemStack(BuiltInRegistries.ITEM.get(Veilrealms.id("astral_heart"))));
            BossProgress.credit(p, getType());
        }
    }

    /** Not where she falls: her ground is still borrowed. {@link #tickDeath} does it when the real one is back. */
    @Override
    protected void dropFromLootTable(DamageSource source, boolean byPlayer) {}

    /** The last words of the whole story, for everybody who is there. */
    private void epilogue(ServerLevel level) {
        List<ServerPlayer> winners = level.players().stream().filter(p -> p.position().distanceTo(middle()) < arena()).toList();
        for (ServerPlayer p : winners) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(20, 100, 40));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.veilrealms.ending.title").withStyle(ChatFormatting.LIGHT_PURPLE)));
            for (int i = 1; i <= 4; i++) p.sendSystemMessage(Component.translatable("message.veilrealms.ending.line" + i).withStyle(i == 4 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        }
        if (!winners.isEmpty()) level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.veilrealms.ending.all", ComponentUtils.formatList(winners, ServerPlayer::getDisplayName)).withStyle(ChatFormatting.LIGHT_PURPLE), false);
    }

    /** She does not fall over: she turns into light. */
    @Override
    protected void tickDeath() {
        setDeltaMovement(0, 0.03, 0);
        if (++deathTime < 70 || level().isClientSide || isRemoved()) return;
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
        if (!(level() instanceof ServerLevel level)) return;
        Vec3 at = middle();
        setPos(at.x, at.y + 0.5, at.z);
        if (level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) super.dropFromLootTable(damageSources().genericKill(), true);
        epilogue(level);
    }

    /** Only when she is really gone: a chunk that is unloaded brings her and her arena back. */
    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if (!(level() instanceof ServerLevel level)) return;
        straighten();
        if (reason.shouldDestroy()) reality.restore(level);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Aligned", aligned);
        tag.putBoolean("Fated", fated);
        tag.putBoolean("Reborn", reborn);
        tag.putInt("Wrath", wrath);
        tag.putInt("Barrier", barrier());
        tag.putFloat("Gauge", gauge());
        tag.putByte("Scene", entityData.get(SCENE));
        if (layout != null) tag.putString("Layout", layout.name());
        if (!reality.isEmpty()) tag.put("Reality", reality.save());
        tag.putIntArray("Used", used.stream().mapToInt(Skill::ordinal).toArray());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        aligned = tag.getBoolean("Aligned");
        fated = tag.getBoolean("Fated");
        reborn = tag.getBoolean("Reborn");
        wrath = tag.getInt("Wrath");
        barrier(tag.getInt("Barrier"));
        gauge(tag.getFloat("Gauge"));
        entityData.set(STAGE, (byte) phase());
        layout = tag.contains("Layout") ? Layout.valueOf(tag.getString("Layout")) : null;
        reality.load(level(), tag.getCompound("Reality"));
        for (int i : tag.getIntArray("Used")) used.add(Skill.values()[i]);
        if (home() != null) space(home());
        if (layout != null) sceneOfPhase();
        showBar(phase() < 7);
        setNoGravity(true);
    }

    /** For the renderer: where the arms of the Astral Overflow are. */
    public static double overflowTurn(float age) {
        return Arts.Overflow.turn(age);
    }

    public int overflowArms() {
        return Arts.arms(this);
    }

    /** What a player should touch right now in one of her two memory games. For tests and the bot. */
    @Nullable
    public AstralObject wanted() {
        return great instanceof Trials.Memory game ? game.wanted() : null;
    }

    /** The light at the end of the Fractured Dimension. */
    @Nullable
    public Vec3 wayOut() {
        return great instanceof Trials.FracturedDimension game ? game.goal() : null;
    }

    /** For tests. */
    public boolean hasUsed(Skill skill) {
        return used.contains(skill);
    }

    public int borrowedBlocks() {
        return reality.size();
    }
}