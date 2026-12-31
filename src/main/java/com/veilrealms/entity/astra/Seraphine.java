package com.veilrealms.entity.astra;

import com.veilrealms.entity.MagicCircle.Kind;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.registry.ModParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Sacred Witch, the eternal benediction: whoever does not stop her fights the same battle twice. */
public class Seraphine extends Witch {
    public static final int RITUAL = 120;
    /** So much of her health has to be taken to break the ritual. */
    private static final float BREAKS = 0.08F;
    private final List<Order> fallen = new ArrayList<>();
    private boolean revived;
    private float blows;

    public Seraphine(EntityType<? extends Seraphine> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return attributes(520, 5, 0.24, 4);
    }

    @Override
    public Order order() {
        return Order.SERAPHINE;
    }

    @Override
    protected boolean usesMelee() {
        return false;
    }

    void remember(Witch dead) {
        if (!fallen.contains(dead.order())) fallen.add(dead.order());
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (performs(Ritual.class)) {
            getNavigation().stop();
            return;
        }
        keepAway(level, target, 9, 18);
        if (!revived && !fallen.isEmpty() && ready(0, 200)) {
            resurrect(level);
            return;
        }
        if (all().stream().filter(w -> w.getHealth() < w.getMaxHealth() * 0.6F).count() >= Math.min(2, all().size()) && ready(1, 760)) benediction(level);
        else if (weakest(0.8F) != null && ready(2, 130)) restore(level, weakest(0.8F));
        else if (ready(3, 280)) barrier(level);
        else if (ready(4, 100)) purification(level);
        else if (weakest(0.7F) != null && ready(5, 420)) bless(level);
        else if (ready(6, 70)) judge(level, target);
        else if (ready(7, 190)) pillars(level);
    }

    // ---------------------------------------------------------------- her skills; also called by tests
    /** Divine Restoration. */
    public void restore(ServerLevel level, Witch ally) {
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 3, 1.2F);
        mark(level, Kind.SEAL, land(level, ally.position()), 1.8, 0, 24, Order.SERAPHINE.color);
        level.sendParticles(ModParticles.HOLY.get(), ally.getX(), ally.getY() + 1, ally.getZ(), 40, 0.4, 0.8, 0.4, 0.05);
        ally.heal(ally.getMaxHealth() * (ally == this ? 0.015F : 0.035F) * (ally.has(Ward.BLESSED) ? 1.5F : 1)); // she cares for the others first
    }

    /** Sacred Barrier, for whoever needs it most. */
    public void barrier(ServerLevel level) {
        Witch ally = weakest(1.01F);
        if (ally == null || ally.shieldLeft() > 0) return;
        playSound(SoundEvents.BEACON_POWER_SELECT, 2, 1.5F);
        ally.shield(ally.getMaxHealth() * (ally == this ? 0.04F : 0.08F));
    }

    public void purification(ServerLevel level) {
        boolean any = false;
        for (Witch w : all()) any |= w.purify();
        if (any) playSound(SoundEvents.BREWING_STAND_BREW, 2, 1.6F);
    }

    /** Blessing of Eternity: every healing is half as strong again. */
    public void bless(ServerLevel level) {
        playSound(SoundEvents.EVOKER_CAST_SPELL, 2, 1.5F);
        for (Witch w : all()) w.ward(Ward.BLESSED, 220);
    }

    /** Two spears of light. */
    public void judge(ServerLevel level, LivingEntity target) {
        for (int i = -1; i <= 1; i += 2) {
            Vec3 side = Vec3.directionFromRotation(0, getYHeadRot() + 90).scale(i * 1.4), from = position().add(side).add(0, 2.4, 0);
            shoot(level, SkyMissile.Kind.SPEAR, 6, from, chest(target).subtract(from), 0.95F);
        }
        playSound(SoundEvents.TRIDENT_THROW.value(), 2, 1.5F);
    }

    private void pillars(ServerLevel level) {
        for (LivingEntity e : enemies(level)) sign(level, Kind.JUDGEMENT, land(level, e.position()), 2.2, 28, 1.8F).lasting(68);
    }

    /** Ultimate: heals all of them, and for eight seconds little hurts them and nothing curses them. */
    public void benediction(ServerLevel level) {
        tell(level, ChatFormatting.YELLOW, "coven.benediction");
        playSound(SoundEvents.TOTEM_USE, 3, 1.3F);
        mark(level, Kind.WAVE, land(level, position()), 22, 0, 24, Order.SERAPHINE.color);
        for (Witch w : all()) {
            w.heal(w.getMaxHealth() * 0.12F * (w.has(Ward.BLESSED) ? 1.5F : 1));
            w.purify();
            w.ward(Ward.BENEDICTION, 160);
        }
    }

    /** Ultimate, once in a fight: brings one of the others back, unless enough blows break it off. */
    public void resurrect(ServerLevel level) {
        if (fallen.isEmpty()) return;
        tell(level, ChatFormatting.RED, "coven.resurrection");
        perform(new Ritual(fallen.get(fallen.size() - 1)));
    }

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        float before = getHealth();
        super.actuallyHurt(source, amount);
        blows += Math.max(0, before - getHealth());
    }

    private final class Ritual extends Act {
        private final Order who;

        Ritual(Order who) {
            this.who = who;
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) {
                blows = 0;
                playSound(SoundEvents.BEACON_ACTIVATE, 4, 1.3F);
                mark(level, Kind.SEAL, land(level, position()), 4.5, RITUAL, RITUAL + 5, who.color);
            }
            ward(Ward.CHANNEL, 5);
            if (blows > getMaxHealth() * BREAKS) {
                tell(level, ChatFormatting.GREEN, "coven.broken");
                playSound(SoundEvents.GLASS_BREAK, 4, 0.5F);
                return false;
            }
            if (age < RITUAL) return true;
            Witch back = who.type().create(level);
            if (back == null) return false;
            revived = true;
            fallen.remove(who);
            Vec3 at = land(level, around(position(), random.nextDouble() * 6, 3));
            back.moveTo(at.x, at.y, at.z, getYRot(), 0);
            back.join(Seraphine.this);
            back.beginAwakening(home());
            level.addFreshEntity(back);
            back.setHealth(back.getMaxHealth() * 0.4F);
            back.setTarget(getTarget());
            playSound(SoundEvents.TOTEM_USE, 4, 0.8F);
            tell(level, ChatFormatting.RED, "coven.returned", back.getDisplayName());
            return false;
        }
    }

    @Override
    protected void onReset(ServerLevel level) {
        super.onReset(level);
        revived = false;
        fallen.clear();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Revived", revived);
        tag.putIntArray("Fallen", fallen.stream().mapToInt(Order::ordinal).toArray());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        revived = tag.getBoolean("Revived");
        fallen.clear();
        for (int i : tag.getIntArray("Fallen")) fallen.add(Order.values()[i]);
    }
}