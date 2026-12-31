package com.veilrealms.entity.astra;

import com.veilrealms.entity.MagicCircle.Kind;
import com.veilrealms.entity.SkyMissile;
import java.util.Comparator;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Iron Witch, the unbreakable guardian: nothing she stands beside is easy to hurt. */
public class Velgria extends Witch {
    public static final double DOMINION = 6;

    public Velgria(EntityType<? extends Velgria> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return attributes(850, 11, 0.24, 18);
    }

    @Override
    public Order order() {
        return Order.VELGRIA;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (performs(Slam.class)) return;
        boolean hurt = all().stream().anyMatch(w -> w.getHealth() < w.getMaxHealth() * 0.85F);
        if (getHealth() < getMaxHealth() * 0.6F || hurt && phase() > 1) {
            if (ready(0, 900)) {
                fortress(level);
                return;
            }
            Witch weak = weakest(0.5F);
            if (weak != null && ready(1, 760)) {
                aegis(level, weak);
                return;
            }
        }
        if (distance < 5 && ready(2, 70)) perform(new Slam(way(position(), target.position())));
        else if (ready(3, 340)) dominion(level);
        else if (distance > 4 && ready(4, 300)) wall(level, target);
        else if (ready(5, 380)) reflect(level);
        else if (ready(6, 260)) prison(level, target);
    }

    // ---------------------------------------------------------------- her skills; also called by tests
    /** A dome in which blows lose half their force. */
    public void dominion(ServerLevel level) {
        playSound(SoundEvents.BEACON_ACTIVATE, 2, 0.6F);
        perform(new Act() {
            @Override
            boolean tick(ServerLevel l) {
                ward(Ward.DOMINION, 15);
                for (Witch w : sisters()) if (w.distanceTo(Velgria.this) < DOMINION) w.ward(Ward.DOMINION, 15);
                return age < 150;
            }
        });
    }

    /** A wall before her that nothing comes through, and that pushes away whoever leans on it. */
    public void wall(ServerLevel level, LivingEntity target) {
        playSound(SoundEvents.SHIELD_BLOCK, 3, 0.5F);
        perform(new Act() {
            @Override
            boolean tick(ServerLevel l) {
                ward(Ward.WALL, 5);
                Vec3 way = front(), at = position().add(way.scale(2.2));
                for (Projectile p : l.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(4), p -> !(p.getOwner() instanceof Celestial))) {
                    if (p.position().subtract(position()).dot(way) > 1.2) p.discard();
                }
                for (LivingEntity e : enemies(l, at, 1.6)) shove(e, way.scale(0.55).add(0, 0.12, 0));
                return age < 110;
            }
        });
    }

    Vec3 front() {
        return Vec3.directionFromRotation(0, getYHeadRot());
    }

    @Override
    boolean blocks(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        return has(Ward.WALL) && from != null && way(position(), from).dot(front()) > 0.35;
    }

    public void reflect(ServerLevel level) {
        playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 2, 0.5F);
        for (Witch w : all()) if (w == this || with(Order.SERAPHINE) && w.order() == Order.RAVENNA) w.ward(Ward.REFLECT, 130);
    }

    public void prison(ServerLevel level, LivingEntity target) {
        playSound(SoundEvents.ANVIL_LAND, 2, 0.4F);
        sign(level, Kind.GRAVITY, land(level, target.position()), 4.6, 20, 1.6F).tint(Order.VELGRIA.color);
    }

    /** Ultimate: everybody on her side, wherever they stand. */
    public void fortress(ServerLevel level) {
        tell(level, ChatFormatting.AQUA, "coven.fortress");
        playSound(SoundEvents.END_PORTAL_SPAWN, 3, 0.8F);
        mark(level, Kind.WAVE, land(level, position()), 24, 0, 24, Order.VELGRIA.color);
        for (Witch w : all()) w.ward(Ward.FORTRESS, 200);
    }

    /** Ultimate: for four seconds nothing can hurt this one. */
    public void aegis(ServerLevel level, Witch ally) {
        tell(level, ChatFormatting.AQUA, "coven.aegis", ally.getDisplayName());
        playSound(SoundEvents.TOTEM_USE, 2, 0.7F);
        ally.ward(Ward.AEGIS, 80);
    }

    /** Her mace comes down in front of her. */
    private final class Slam extends Act {
        private final Vec3 way;

        Slam(Vec3 way) {
            this.way = way;
        }

        @Override
        boolean tick(ServerLevel level) {
            getNavigation().stop();
            face(position().add(way));
            if (age == 0) sign(level, Kind.FAN, land(level, position()), 5, 20, 0).lasting(25).facing(way).tint(Order.VELGRIA.color);
            if (age < 20) return true;
            playSound(SoundEvents.ANVIL_LAND, 2, 0.6F);
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            for (LivingEntity e : enemies(level)) if (inFan(e.position(), position(), way, 5, 80) && Math.abs(e.getY() - getY()) < 3) {
                slash(e, 9);
                shove(e, way.scale(1).add(0, 0.45, 0));
            }
            return false;
        }
    }
}