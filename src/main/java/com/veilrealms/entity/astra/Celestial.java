package com.veilrealms.entity.astra;

import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.entity.boss.RealmBoss;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What Astra and her four witches share: they fight wherever they appear, and do several things at once. */
public abstract class Celestial extends RealmBoss {
    static final Vec3 UP = new Vec3(0, 1, 0);

    private final List<Act> acts = new ArrayList<>();
    /** Everything that belongs to this one. What is not in here any more disappears by itself. */
    private final Set<Entity> belongings = new HashSet<>();

    protected Celestial(EntityType<? extends Celestial> type, Level level, int xp) {
        super(type, level, xp);
    }

    // ---------------------------------------------------------------- acts
    final void perform(Act act) {
        acts.add(act);
    }

    final boolean performs(Class<? extends Act> kind) {
        return acts.stream().anyMatch(kind::isInstance);
    }

    final void stopActs(ServerLevel level) {
        List<Act> all = List.copyOf(acts);
        acts.clear();
        for (Act act : all) act.stop(level);
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        for (Act act : List.copyOf(acts)) {
            if (!acts.contains(act)) continue; // another one has put an end to it
            boolean goesOn = act.tick(level);
            act.age++;
            if (!goesOn && acts.remove(act)) act.stop(level);
        }
        if (tickCount % 20 == 0) belongings.removeIf(Entity::isRemoved);
    }

    final <T extends Entity> T own(T thing) {
        belongings.add(thing);
        return thing;
    }

    final void disown(Entity thing) {
        belongings.remove(thing);
    }

    final boolean owns(Entity thing) {
        return isAlive() && belongings.contains(thing);
    }

    final void dropBelongings() {
        for (Entity e : List.copyOf(belongings)) e.discard();
        belongings.clear();
    }

    /** No altar wakes them: the place where they appear is the middle of their fight. */
    @Override
    protected void customServerAiStep() {
        if (home() == null) beginAwakening(blockPosition());
        super.customServerAiStep();
    }

    @Override
    protected void onReset(ServerLevel level) {
        stopActs(level);
        dropBelongings();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && dead) {
            stopActs(level);
            dropBelongings();
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel level) {
            stopActs(level);
            dropBelongings();
        }
        super.remove(reason);
    }

    // ---------------------------------------------------------------- tools of their skills
    /** The middle of the fight, at the height of the feet. */
    final Vec3 middle() {
        BlockPos home = home();
        return home == null ? position() : Vec3.atBottomCenterOf(home);
    }

    final List<LivingEntity> enemies(ServerLevel level) {
        return foes(level, arena());
    }

    /** Those whose feet are this close to the place, however high they are. */
    final List<LivingEntity> enemies(ServerLevel level, Vec3 at, double radius) {
        List<LivingEntity> all = enemies(level);
        all.removeIf(e -> across(e.position(), at) > radius);
        return all;
    }

    static double across(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    final float power(float damage) {
        return skill(damage);
    }

    /** Magic that no pause between two blows holds back. */
    final void strike(LivingEntity victim, float damage) {
        victim.invulnerableTime = 0;
        victim.hurt(damageSources().indirectMagic(this, this), skill(damage));
    }

    final void slash(LivingEntity victim, float damage) {
        victim.invulnerableTime = 0;
        victim.hurt(damageSources().mobAttack(this), skill(damage));
    }

    static void shove(LivingEntity victim, Vec3 speed) {
        victim.setDeltaMovement(speed);
        victim.hurtMarked = true;
    }

    /** Where one can stand at this place, close to the height of the middle. */
    final Vec3 land(ServerLevel level, double x, double z) {
        return ground(level, x, middle().y, z);
    }

    final Vec3 land(ServerLevel level, Vec3 at) {
        return ground(level, at.x, at.y, at.z);
    }

    /** On a ring around the middle or anybody else. */
    static Vec3 around(Vec3 at, double angle, double radius) {
        return at.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    /** Somewhere on the ground around the middle, evenly spread. */
    final Vec3 anywhere(ServerLevel level, double least, double most) {
        double r = Math.sqrt(Mth.lerp(random.nextDouble(), least * least, most * most));
        Vec3 p = around(middle(), random.nextDouble() * 2 * Math.PI, r);
        return land(level, p.x, p.z);
    }

    final MagicCircle sign(ServerLevel level, MagicCircle.Kind kind, Vec3 at, double radius, int delay, float damage) {
        return own(MagicCircle.place(level, this, kind, at, radius, delay, skill(damage)));
    }

    /** Only the look of one. */
    final MagicCircle mark(ServerLevel level, MagicCircle.Kind kind, Vec3 at, double radius, int delay, int life, int color) {
        return own(MagicCircle.place(level, this, kind, at, radius, delay, 0)).lasting(life).tint(color);
    }

    final SkyMissile shoot(ServerLevel level, SkyMissile.Kind kind, float damage, Vec3 from, Vec3 direction, float speed) {
        SkyMissile missile = new SkyMissile(this, kind, skill(damage), from, direction, speed);
        level.addFreshEntity(missile);
        return own(missile);
    }

    static Vec3 chest(LivingEntity e) {
        return e.getBoundingBox().getCenter();
    }

    static Vec3 way(Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from).multiply(1, 0, 1);
        return way.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : way.normalize();
    }

    final void face(Vec3 at) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(at.x - getX()), at.z - getZ()));
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    /** Whether somebody stands in the way of a stroke along this line. */
    static boolean onLine(Vec3 p, Vec3 from, Vec3 way, double length, double wide) {
        Vec3 d = p.subtract(from);
        double along = d.x * way.x + d.z * way.z;
        return along > -0.5 && along < length && Math.abs(d.x * way.z - d.z * way.x) < wide;
    }

    static boolean inFan(Vec3 p, Vec3 from, Vec3 way, double radius, double half) {
        Vec3 d = p.subtract(from).multiply(1, 0, 1);
        return d.length() < radius && (d.length() < 0.8 || d.normalize().dot(way) > Math.cos(Math.toRadians(half)));
    }

    final void tell(ServerLevel level, ChatFormatting color, String key, Object... values) {
        Component text = Component.translatable("message.veilrealms." + key, values).withStyle(color);
        for (ServerPlayer player : level.players()) if (player.position().distanceTo(middle()) < arena()) player.displayClientMessage(text, true);
    }
}