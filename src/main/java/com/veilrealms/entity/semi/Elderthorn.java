package com.veilrealms.entity.semi;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.IceMissile;
import com.veilrealms.entity.MagicCircle;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Overworld: a tree that got up and walked. Its roots reach everywhere, and it grows back unless somebody stops it. */
public class Elderthorn extends SemiBoss {
    private static final int SNARE = 0, LOGS = 1, ROOTS = 1, REGROW = 2;
    private static final int GAP = 14, WARNING = 22, GROWING = 120;
    private static final float HEALED = 0.02F, STOPS = 26;

    private record Root(Vec3 at, long when) {}

    private final List<Root> roots = new ArrayList<>();
    private float stopped;

    public Elderthorn(EntityType<? extends Elderthorn> type, Level level) {
        super(type, level);
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder attributes() {
        return stats(240, 8, 0.24, 6);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (distance < 24 && ready(SNARE, 130 - phase() * 15)) {
            begin(ROOTS);
            playSound(SoundEvents.ROOTED_DIRT_BREAK, 3, 0.5F);
        } else if (hasLineOfSight(target) && ready(LOGS, distance > 4 ? 140 : 200)) {
            for (int i = 0; i <= phase(); i++) {
                Vec3 from = position().add(towards(target).yRot((i - phase() / 2F) * 0.7F).scale(3)).add(0, 0.2, 0);
                level.addFreshEntity(new IceMissile(this, IceMissile.Kind.ROCK, 0.9F, skill(6)).block(Blocks.DARK_OAK_LOG.defaultBlockState()).from(from).hold(target, 20 + i * 7, 1.4F));
            }
            playSound(SoundEvents.WOOD_BREAK, 3, 0.5F);
        }
    }

    @Override
    protected void enterPhase(ServerLevel level, int phase) {
        stopped = 0;
        begin(REGROW);
        playSound(SoundEvents.CHERRY_WOOD_HANGING_SIGN_BREAK, 3, 0.4F);
    }

    @Override
    protected void move(ServerLevel level, @Nullable LivingEntity target) {
        if (move == ROOTS) {
            if (moveTicks % GAP == 1) for (LivingEntity foe : foes(level, 28)) {
                Vec3 at = ground(level, foe.getX(), foe.getY(), foe.getZ());
                MagicCircle.place(level, this, MagicCircle.Kind.BURST, at, 2, WARNING, skill(6)).tint(0x5FA83A);
                roots.add(new Root(at, level.getGameTime() + WARNING));
            }
            if (moveTicks >= GAP * (1 + phase())) move = 0;
        } else {
            level.sendParticles(ModParticles.SPORE.get(), getX(), getY() + 2, getZ(), 5, 1.2, 1.6, 1.2, 0);
            if (moveTicks % 10 == 0) heal(getMaxHealth() * HEALED);
            if (moveTicks >= GROWING) move = 0;
        }
    }

    /** Fire, or enough damage, ends its growing at once. */
    @Override
    protected void wounded(DamageSource source, float amount) {
        if (move != REGROW) return;
        stopped += amount;
        if (source.is(DamageTypeTags.IS_FIRE) || stopped >= STOPS * healthFactor()) daze(80);
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        super.upkeep(level, target);
        roots.removeIf(root -> {
            if (level.getGameTime() < root.when) return false;
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, Blocks.MANGROVE_ROOTS.defaultBlockState()), root.at.x, root.at.y + 0.5, root.at.z, 40, 0.8, 0.6, 0.8, 0.1);
            for (LivingEntity foe : foes(level, 40)) if (foe.position().distanceTo(root.at) < 2.3) foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 45, 4), this);
            return true;
        });
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.NETHER_WOOD_HIT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOOD_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WARDEN_DEATH;
    }
}
