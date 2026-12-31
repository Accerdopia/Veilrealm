package com.veilrealms.entity.astra;

import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModParticles;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Another Astra: an afterimage that attacks with her, or one that only pretends to be her. Never saved. */
public class AstralEcho extends Monster {
    private static final EntityDataAccessor<Boolean> FALSE = SynchedEntityData.defineId(AstralEcho.class, EntityDataSerializers.BOOLEAN), GRAND = SynchedEntityData.defineId(AstralEcho.class, EntityDataSerializers.BOOLEAN);
    @Nullable
    private Celestial owner;
    private Consumer<Player> struck = p -> {};

    public AstralEcho(EntityType<? extends AstralEcho> type, Level level) {
        super(type, level);
        xpReward = 0;
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    static AstralEcho appear(ServerLevel level, Astra owner, Vec3 at, boolean pretends) {
        AstralEcho echo = new AstralEcho(ModEntities.ASTRAL_ECHO.get(), level);
        echo.owner = owner;
        echo.entityData.set(FALSE, pretends);
        echo.entityData.set(GRAND, owner.isTrueForm());
        echo.setPos(at.x, at.y, at.z);
        level.addFreshEntity(echo);
        level.sendParticles(ModParticles.DUSK.get(), at.x, at.y + 1.6, at.z, 24, 0.4, 1, 0.4, 0.05);
        return owner.own(echo);
    }

    AstralEcho whenStruck(Consumer<Player> action) {
        struck = action;
        return this;
    }

    /** Looks real, unlike an afterimage that one can see through. */
    public boolean pretends() {
        return entityData.get(FALSE);
    }

    public boolean isTrueForm() {
        return entityData.get(GRAND);
    }

    void face(Vec3 at) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(at.x - getX()), at.z - getZ()));
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    @Override
    protected void registerGoals() {}

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FALSE, false).define(GRAND, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level && (owner == null || !owner.owns(this))) vanish(level);
    }

    void vanish(ServerLevel level) {
        level.sendParticles(ModParticles.DUSK.get(), getX(), getY() + 1.6, getZ(), 24, 0.4, 1, 0.4, 0.08);
        discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && pretends() && source.getEntity() instanceof Player player) struck.accept(player);
        return false;
    }

    /** For tests: a blow without a player. */
    public void expose() {
        if (pretends()) struck.accept(null);
    }

    @Override
    public boolean isPickable() {
        return pretends();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}