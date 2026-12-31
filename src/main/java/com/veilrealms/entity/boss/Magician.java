package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.WildCard;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModEntities;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** First of the Fungal Forest. Throws cards, fills his stage with phantoms that look like him, and takes reality apart. */
public class Magician extends RealmBoss {
    public static final int MATRICES = 3, MOST_GHOSTS = 10, SHOWER_CARDS = 36, COLLAPSE_TIME = 260;
    /** How wide the last blow of Reality Collapse is. */
    public static final double COLLAPSE_RADIUS = 14, SHOWER_RADIUS = 8;
    private static final int WILD = 0, MATRIX = 1, SHOWER = 2, EXCHANGE = 3, COLLAPSE = 4, CURTAIN = 5;
    private static final int THROW = 11, SHOWER_TIME = 60, GHOST_EVERY = 34, GONE = 40, TIRED = 60, LAST_CIRCLE = 185, LAST_BLOW = 245;
    private static final double RANGE = 9, YARD = 19;
    /** Ticks since Reality Collapse began, 0 while there is none: the players see the stage float away. */
    private static final EntityDataAccessor<Integer> COLLAPSING = SynchedEntityData.defineId(Magician.class, EntityDataSerializers.INT);

    private final CurtainTrial curtain = new CurtainTrial(this);
    private final List<PhantomMatrix> matrices = new ArrayList<>();
    private final List<PhantomGhost> ghosts = new ArrayList<>();
    private int healed, throwTicks, showerTicks, collapseTicks, gone, tired, blinkPause;
    private Vec3 shower = Vec3.ZERO;
    private double angle;
    private int turn = 1;

    public Magician(EntityType<? extends Magician> type, Level level) {
        super(type, level, 220);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1000).add(Attributes.MOVEMENT_SPEED, 0.33)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COLLAPSING, 0);
    }

    public CurtainTrial curtain() {
        return curtain;
    }

    public List<PhantomMatrix> matrices() {
        return matrices;
    }

    public List<PhantomGhost> ghosts() {
        return ghosts;
    }

    public int collapsing() {
        return entityData.get(COLLAPSING);
    }

    @Override
    protected boolean usesMelee() {
        return false;
    }

    @Override
    protected double arena() {
        return 52;
    }

    @Override
    protected boolean isHelpless() {
        return curtain.isExposed();
    }

    // ---------------------------------------------------------------- the fight
    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        getLookControl().setLookAt(target, 40, 40);
        if (tired > 0) { // the great trick has cost him his breath
            tired--;
            getNavigation().stop();
            if (tired % 6 == 0) level.sendParticles(ModParticles.MIST.get(), getX(), getEyeY(), getZ(), 2, 0.2, 0.1, 0.2, 0.02);
            return;
        }
        if (phase() >= 2 && ready(CURTAIN, 1300)) {
            curtain.begin(level);
            return;
        }
        if (phase() >= 3 && ready(COLLAPSE, 1000)) {
            startCollapse(level);
            return;
        }
        stroll(level, target, distance);
        if (matrices.isEmpty() && ready(MATRIX, 420 - phase() * 40)) placeMatrices(level);
        else if (!ghosts.isEmpty() && ready(EXCHANGE, 130 - phase() * 15)) exchange(level);
        else if (distance < 34 && ready(SHOWER, 300 - phase() * 30)) {
            shower = ground(level, target.getX(), target.getY(), target.getZ());
            showerTicks = 1;
            MagicCircle.place(level, this, MagicCircle.Kind.SEAL, shower.add(0, 0.05, 0), SHOWER_RADIUS, 0, 0).lasting(SHOWER_TIME + 30).tint(0xC070FF);
            playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 3, 0.7F);
        } else if (distance < 30 && hasLineOfSight(target) && ready(WILD, 105 - phase() * 15)) {
            throwTicks = THROW * Math.min(3, phase());
            playSound(SoundEvents.BOOK_PAGE_TURN, 3, 0.6F);
        }
    }

    /** Around the victim and never away from his stage; whoever comes too close finds only smoke. */
    private void stroll(ServerLevel level, LivingEntity target, double distance) {
        if (blinkPause > 0) blinkPause--;
        if (tickCount % 120 == 0 && random.nextBoolean()) turn = -turn;
        if (distance < 3.4 && blinkPause == 0) {
            blinkPause = 110;
            Vec3 away = position().subtract(target.position()).multiply(1, 0, 1).normalize().yRot((random.nextFloat() - 0.5F) * 2);
            Vec3 to = inYard(level, target.position().add(away.scale(RANGE + 1)));
            blinkTo(level, to);
            return;
        }
        if (tickCount % 10 != 0) return;
        angle += turn * 0.4;
        Vec3 goal = inYard(level, target.position().add(Math.cos(angle) * RANGE, 0, Math.sin(angle) * RANGE));
        getNavigation().moveTo(goal.x, goal.y, goal.z, 1);
    }

    private Vec3 inYard(ServerLevel level, Vec3 goal) {
        if (home() != null) {
            Vec3 middle = Vec3.atBottomCenterOf(home()), out = goal.subtract(middle).multiply(1, 0, 1);
            if (out.length() > YARD) goal = middle.add(out.normalize().scale(YARD));
        }
        return ground(level, goal.x, goal.y, goal.z);
    }

    // ---------------------------------------------------------------- Wild Card
    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (curtain.tick(level, target)) return true;
        if (gone > 0) {
            if (--gone == 0) appear(level, target);
            if (gone == GONE - 22) say(level, "message.veilrealms.magician.end2");
            return true;
        }
        if (throwTicks <= 0 && collapseTicks <= 0) return false;
        if (target == null || !target.isAlive()) {
            throwTicks = 0;
            if (collapseTicks > 0) endCollapse();
            return false;
        }
        getLookControl().setLookAt(target, 60, 60);
        if (collapseTicks > 0) {
            collapse(level);
            return true;
        }
        if (--throwTicks % THROW == 0) throwCards(level, target);
        return true;
    }

    /** A green card has hit somebody. */
    public void onHealed() {
        healed = 200;
    }

    /** One card of each colour, in an order that nobody knows. */
    private void throwCards(ServerLevel level, LivingEntity target) {
        List<WildCard.Suit> hand = new ArrayList<>(List.of(WildCard.Suit.values()));
        // only one green card in a throw, and none for ten seconds after one has healed him: nobody could keep up with it
        if (healed > 0 || throwTicks != THROW * (Math.min(3, phase()) - 1)) hand.set(WildCard.Suit.HEAL.ordinal(), random.nextBoolean() ? WildCard.Suit.DAMAGE : WildCard.Suit.STUN);
        Collections.shuffle(hand, new java.util.Random(random.nextLong()));
        Vec3 from = getEyePosition().subtract(0, 0.4, 0), way = target.getBoundingBox().getCenter().add(target.getKnownMovement().multiply(5, 0, 5)).subtract(from);
        for (int i = 0; i < hand.size(); i++) level.addFreshEntity(new WildCard(this, hand.get(i), skill(10), from, way.yRot((i - 1) * 0.2F), 1.15F));
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        playSound(SoundEvents.EVOKER_CAST_SPELL, 2, 1.4F);
    }

    // ---------------------------------------------------------------- Phantom Matrix, Phantom Exchange, Card Shower
    private void placeMatrices(ServerLevel level) {
        double from = random.nextDouble() * 2 * Math.PI;
        Vec3 middle = home() != null ? Vec3.atBottomCenterOf(home()) : position();
        for (int i = 0; i < MATRICES; i++) {
            double a = from + i * 2 * Math.PI / MATRICES;
            PhantomMatrix matrix = PhantomMatrix.place(level, this, ground(level, middle.x + Math.cos(a) * 12, middle.y, middle.z + Math.sin(a) * 12));
            if (matrix != null) matrices.add(matrix);
        }
        playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 3, 1);
    }

    private void exchange(ServerLevel level) {
        PhantomGhost ghost = ghosts.get(random.nextInt(ghosts.size()));
        Vec3 mine = position(), other = ghost.position();
        for (Vec3 at : List.of(mine, other)) {
            level.sendParticles(ModParticles.MIST.get(), at.x, at.y + 1, at.z, 25, 0.4, 0.8, 0.4, 0.05);
            level.sendParticles(ModParticles.SHADE.get(), at.x, at.y + 1, at.z, 25, 0.4, 0.8, 0.4, 0.1);
        }
        getNavigation().stop();
        teleportTo(other.x, other.y, other.z);
        ghost.teleportTo(mine.x, mine.y, mine.z);
        playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 2, 1.2F);
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        ghosts.removeIf(g -> !g.isAlive() || g.isRemoved());
        if (matrices.removeIf(m -> !m.isAlive() || m.isRemoved()) && matrices.isEmpty()) setCooldown(MATRIX, 420 - phase() * 40);
        if (target == null) return;
        if (!matrices.isEmpty() && tickCount % GHOST_EVERY == 0 && ghosts.size() < MOST_GHOSTS && !curtain.isPlaying()) {
            PhantomMatrix from = matrices.get(random.nextInt(matrices.size()));
            Vec3 front = Vec3.directionFromRotation(0, from.getYRot()).scale(1.6).add(from.position());
            addGhost(PhantomGhost.rise(level, this, ground(level, front.x, front.y, front.z), false));
        }
        if (showerTicks > 0) rain(level);
        if (healed > 0) healed--;
    }

    private void addGhost(@Nullable PhantomGhost ghost) {
        if (ghost != null) ghosts.add(ghost);
    }

    private void rain(ServerLevel level) {
        int fallen = (showerTicks - 1) * SHOWER_CARDS / SHOWER_TIME, now = showerTicks * SHOWER_CARDS / SHOWER_TIME;
        for (int i = fallen; i < now; i++) {
            double a = random.nextDouble() * 2 * Math.PI, r = Math.sqrt(random.nextDouble()) * SHOWER_RADIUS;
            MagicCircle.place(level, this, MagicCircle.Kind.CARD, ground(level, shower.x + Math.cos(a) * r, shower.y, shower.z + Math.sin(a) * r), 1.9, 24, skill(5));
        }
        if (++showerTicks > SHOWER_TIME) showerTicks = 0;
    }

    /** Out of the box of illusion: two that look exactly like him, and as many ghosts as there may be. */
    void illusion(ServerLevel level, Vec3 middle) {
        int count = MOST_GHOSTS - ghosts.size();
        for (int i = 0; i < Math.max(2, count); i++) {
            double a = i * 2 * Math.PI / Math.max(2, count);
            addGhost(PhantomGhost.rise(level, this, ground(level, middle.x + Math.cos(a) * 8, middle.y, middle.z + Math.sin(a) * 8), i % 5 == 0));
        }
        playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 4, 0.6F);
    }

    // ---------------------------------------------------------------- the end of a show
    void vanish(ServerLevel level) {
        level.sendParticles(ModParticles.SMOKE.get(), getX(), getY() + 1, getZ(), 80, 0.6, 1, 0.6, 0.05);
        setInvisible(true);
        gone = GONE;
    }

    private void appear(ServerLevel level, @Nullable LivingEntity target) {
        setInvisible(false);
        double a = random.nextDouble() * 2 * Math.PI;
        Vec3 around = target != null ? target.position() : position();
        blinkTo(level, inYard(level, around.add(Math.cos(a) * RANGE, 0, Math.sin(a) * RANGE)));
    }

    /** In the middle of everybody's screen. */
    void say(ServerLevel level, String key) {
        Component text = Component.translatable(key).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC);
        for (ServerPlayer player : level.players()) {
            if (player.distanceTo(this) > 64) continue;
            player.connection.send(new ClientboundSetTitlesAnimationPacket(8, 60, 15));
            player.connection.send(new ClientboundSetSubtitleTextPacket(text));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
        }
    }

    // ---------------------------------------------------------------- Reality Collapse
    void startCollapse(ServerLevel level) {
        collapseTicks = 1;
        getNavigation().stop();
        playSound(SoundEvents.EVOKER_PREPARE_WOLOLO, 4, 0.5F);
        playSound(SoundEvents.PORTAL_TRIGGER, 1.5F, 0.6F);
        Vec3 middle = middle(level);
        MagicCircle.place(level, this, MagicCircle.Kind.SEAL, middle.add(0, 0.08, 0), 21, 0, 0).lasting(COLLAPSE_TIME).tint(0x9A3BFF);
    }

    private Vec3 middle(ServerLevel level) {
        return home() != null ? Vec3.atBottomCenterOf(home()) : ground(level, getX(), getY(), getZ());
    }

    /** He rises, the stage breaks apart, tears open around everybody, and in the end the middle falls in. */
    private void collapse(ServerLevel level) {
        int t = ++collapseTicks;
        entityData.set(COLLAPSING, t);
        Vec3 middle = middle(level), up = middle.add(0, 7.5, 0);
        setNoGravity(true);
        setDeltaMovement(up.subtract(position()).scale(0.12));
        hasImpulse = true;
        if (t % 3 == 0) {
            double a = random.nextDouble() * 2 * Math.PI, r = random.nextDouble() * 20;
            Vec3 at = ground(level, middle.x + Math.cos(a) * r, middle.y, middle.z + Math.sin(a) * r);
            BlockState floor = level.getBlockState(net.minecraft.core.BlockPos.containing(at.x, at.y - 0.5, at.z));
            if (!floor.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), at.x, at.y + 0.3, at.z, 14, 0.6, 0.2, 0.6, 0.15);
            level.sendParticles(ModParticles.DUSK.get(), at.x, at.y + 0.5, at.z, 10, 0.4, 0.8, 0.4, 0.05);
        }
        List<LivingEntity> foes = foes(level, 44);
        if (t >= 35 && t < LAST_CIRCLE + 20) {
            if (t % 14 == 0) for (LivingEntity foe : foes) tear(level, foe.position().add(foe.getKnownMovement().multiply(5, 0, 5)));
            if (t % 6 == 0) {
                double a = random.nextDouble() * 2 * Math.PI, r = random.nextDouble() * 19;
                tear(level, middle.add(Math.cos(a) * r, 0, Math.sin(a) * r));
            }
        }
        // left is right for a while, again and again
        if (t >= 50 && t < LAST_CIRCLE && t % 70 == 50) for (LivingEntity foe : foes) {
            foe.addEffect(new MobEffectInstance(ModEffects.DIZZY, 34), this);
            level.sendParticles(ModParticles.SHADE.get(), foe.getX(), foe.getY() + 1, foe.getZ(), 40, 0.4, 0.8, 0.4, 0.4);
        }
        if (t == LAST_CIRCLE) {
            MagicCircle.place(level, this, MagicCircle.Kind.BURST, middle.add(0, 0.12, 0), COLLAPSE_RADIUS, LAST_BLOW - LAST_CIRCLE, skill(20));
            say(level, "message.veilrealms.magician.reality");
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 5, 0.5F);
        }
        if (t > LAST_CIRCLE && t < LAST_BLOW) level.sendParticles(ModParticles.SHADE.get(), middle.x, middle.y + 1.5, middle.z, 30, 5, 1.5, 5, 1.5);
        if (t == LAST_BLOW + 1) {
            for (int i = 0; i < 14; i++) level.sendParticles(ModParticles.GREAT_BLAST.get(), middle.x + Math.cos(i) * i * 0.9, middle.y + 1, middle.z + Math.sin(i) * i * 0.9, 1, 0, 0, 0, 0);
            level.sendParticles(ModParticles.RIPPLE.get(), middle.x, middle.y + 2, middle.z, 6, 3, 1, 3, 0);
            playSound(SoundEvents.WARDEN_SONIC_BOOM, 5, 0.5F);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 5, 0.4F);
        }
        if (t >= COLLAPSE_TIME) {
            endCollapse();
            Vec3 down = ground(level, middle.x + 2, middle.y, middle.z);
            blinkTo(level, down);
            tired = TIRED;
        }
    }

    private void tear(ServerLevel level, Vec3 at) {
        MagicCircle.place(level, this, MagicCircle.Kind.BURST, ground(level, at.x, at.y, at.z).add(0, 0.05, 0), 2.6, 26, skill(7));
    }

    private void endCollapse() {
        collapseTicks = 0;
        entityData.set(COLLAPSING, 0);
        setNoGravity(false);
    }

    // ---------------------------------------------------------------- housekeeping
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (curtain.isPlaying() || gone > 0) return false;
            if (curtain.isExposed()) amount *= LordTrial.EXPOSED_DAMAGE;
        }
        return super.hurt(source, amount);
    }

    private void clearStage() {
        curtain.cancel();
        emptyStage();
    }

    /** Before the show everything else has to go. */
    void emptyStage() {
        matrices.forEach(PhantomMatrix::discard);
        matrices.clear();
        ghosts.forEach(PhantomGhost::vanish);
        ghosts.clear();
    }

    @Override
    protected void onReset(ServerLevel level) {
        clearStage();
        throwTicks = showerTicks = gone = tired = 0;
        endCollapse();
        setInvisible(false);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) clearStage();
        super.remove(reason);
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
        return 0.8F;
    }
}
