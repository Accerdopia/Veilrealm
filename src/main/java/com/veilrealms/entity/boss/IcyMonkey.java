package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.IceMissile;
import com.veilrealms.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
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
 * Jumps from tree to tree and throws bananas, then comes down and fights for seven seconds. Bananas that miss stay on
 * the ground: thrown back they hurt it badly. Two hits in a row heal it. Without trees it throws from where it stands.
 */
public class IcyMonkey extends RealmBoss {
    public static final int GROUND_TICKS = 140;
    private static final int JUMP_TICKS = 16, IN_A_ROW = 2;
    private static final float HEAL = 0.05F, BANANA_SPEED = 1.3F;

    private enum Place { GROUND, JUMP, TREE }

    private Place place = Place.GROUND;
    private int groundTicks = 40, jumpTicks, throwTimer, thrown, hitsInARow;
    private boolean jumpToTree;
    private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
    /** Places to sit, found once per fight. */
    @Nullable
    private List<Vec3> perches;

    public IcyMonkey(EntityType<? extends IcyMonkey> type, Level level) {
        super(type, level, 100);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 650).add(Attributes.MOVEMENT_SPEED, 0.38)
                .add(Attributes.ATTACK_DAMAGE, 11).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 44).add(Attributes.STEP_HEIGHT, 1.1);
    }

    public boolean isInTree() {
        return place == Place.TREE;
    }

    /** On the ground it only strikes. */
    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {}

    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null || !target.isAlive()) {
            comeDown();
            return false;
        }
        switch (place) {
            case GROUND -> {
                if (--groundTicks > 0) return false;
                thrown = 0;
                Vec3 perch = perch(level, target);
                if (perch != null) jump(perch, true);
                else sit();
            }
            case JUMP -> {
                float t = ++jumpTicks / (float) JUMP_TICKS;
                Vec3 at = from.lerp(to, t);
                setPos(at.x, at.y + Math.sin(t * Math.PI) * 3, at.z);
                face(to.subtract(from));
                if (jumpTicks < JUMP_TICKS) return true;
                setPos(to.x, to.y, to.z);
                if (jumpToTree) {
                    sit();
                } else {
                    comeDown();
                    groundTicks = GROUND_TICKS;
                    level.sendParticles(ModParticles.MIST.get(), getX(), getY() + 0.2, getZ(), 20, 0.8, 0.1, 0.8, 0.05);
                    playSound(SoundEvents.GOAT_LONG_JUMP, 1.5F, 0.7F);
                }
            }
            case TREE -> {
                setDeltaMovement(Vec3.ZERO);
                face(target.position().subtract(position()));
                if (--throwTimer > 0) return true;
                throwBanana(level, target);
                throwTimer = 28 - phase() * 4;
                Vec3 next = perch(level, target);
                if (++thrown >= 4 + phase() * 2) {
                    Vec3 side = position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(3);
                    jump(ground(level, target.getX() + side.x, target.getY(), target.getZ() + side.z), false);
                } else if (thrown % 2 == 0 && next != null) {
                    jump(next, true);
                }
            }
        }
        return true;
    }

    private void jump(Vec3 goal, boolean tree) {
        place = Place.JUMP;
        jumpTicks = 0;
        jumpToTree = tree;
        from = position();
        to = goal;
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.FOX_SCREECH, 1.5F, 1.5F);
    }

    private void sit() {
        place = Place.TREE;
        throwTimer = 14;
    }

    private void comeDown() {
        if (place == Place.GROUND) return;
        place = Place.GROUND;
        setNoGravity(false);
    }

    private void face(Vec3 way) {
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** Another branch, not too far from the target. Null where no trees are. */
    @Nullable
    private Vec3 perch(ServerLevel level, LivingEntity target) {
        if (perches == null) {
            perches = new ArrayList<>();
            BlockPos middle = home() != null ? home() : blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(middle.offset(-20, 5, -20), middle.offset(20, 14, 20))) {
                if (level.getBlockState(p).is(ModBlocks.FROSTPINE_LOG.get()) && level.getBlockState(p.above()).isAir() && level.getBlockState(p.above(2)).isAir()) perches.add(Vec3.atBottomCenterOf(p.above()));
            }
        }
        List<Vec3> good = perches.stream().filter(p -> p.distanceTo(position()) > 5 && p.distanceTo(target.position()) < 28).toList();
        return good.isEmpty() ? null : good.get(random.nextInt(good.size()));
    }

    private void throwBanana(ServerLevel level, LivingEntity target) {
        Vec3 hand = getEyePosition().add(0, 0.2, 0), aim = target.getBoundingBox().getCenter().subtract(hand);
        double flat = aim.horizontalDistance();
        aim = aim.add(0, 0.5 * 0.03 * Math.pow(flat / BANANA_SPEED, 2), 0); // it falls on the way
        level.addFreshEntity(new IceMissile(this, IceMissile.Kind.BANANA, 0.5F, skill(7)).from(hand).fly(aim, BANANA_SPEED));
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        playSound(SoundEvents.SNOWBALL_THROW, 1.5F, 0.6F);
    }

    /** Called by every banana that has found its end. */
    public void bananaLanded(boolean hit) {
        hitsInARow = hit ? hitsInARow + 1 : 0;
        if (hitsInARow < IN_A_ROW || !isAlive()) return;
        hitsInARow = 0;
        heal(getMaxHealth() * HEAL);
        if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.HEART, getX(), getY() + 1.8, getZ(), 10, 0.6, 0.4, 0.6, 0);
        playSound(SoundEvents.PLAYER_BURP, 1.5F, 0.8F);
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (place == Place.GROUND && isNoGravity()) setNoGravity(false); // the world was saved while it sat in a tree
    }

    @Override
    protected void onReset(ServerLevel level) {
        comeDown();
        groundTicks = 40;
        hitsInARow = 0;
        perches = null;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.FOX_AGGRO;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.FOX_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.FOX_SCREECH;
    }

    @Override
    public float getVoicePitch() {
        return 0.7F;
    }
}