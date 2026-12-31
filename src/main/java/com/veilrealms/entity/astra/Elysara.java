package com.veilrealms.entity.astra;

import com.veilrealms.entity.MagicCircle.Kind;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.registry.ModEffects;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Arcane Witch, the architect of magic: the longer she is left alone, the more circles she joins together. */
public class Elysara extends Witch {
    public static final int MOST_NODES = 5;
    private static final int PLANTS = 150;
    /** Nodes farther apart than this are not joined. */
    public static final double REACH = 13;
    private final List<AstralObject> nodes = new ArrayList<>();
    private final Map<LivingEntity, Integer> burnt = new HashMap<>();
    private int plant = 60;

    public Elysara(EntityType<? extends Elysara> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return attributes(550, 6, 0.24, 4);
    }

    @Override
    public Order order() {
        return Order.ELYSARA;
    }

    @Override
    protected boolean usesMelee() {
        return false;
    }

    /** Infinite Calculation: a tenth more power and reach for every circle beyond the second. */
    private float order(int count) {
        return count < 3 ? 1 : 1 + 0.1F * (count - 2);
    }

    public int nodes() {
        nodes.removeIf(n -> n.isRemoved() || !owns(n));
        return nodes.size();
    }

    @Override
    protected float might() {
        return super.might() * order(nodes.size()) * (with(Order.VELGRIA) ? 1.15F : 1);
    }

    /** The Sacred Witch gives her strength back after every spell. */
    @Override
    protected float pause() {
        return with(Order.SERAPHINE) ? 0.75F : 1;
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        super.upkeep(level, target);
        if (target == null) return;
        if (nodes() < MOST_NODES && --plant <= 0) {
            plant = PLANTS;
            plant(level, anywhere(level, 4, 14));
        }
        if (tickCount % 3 == 0) join(level);
    }

    public void plant(ServerLevel level, Vec3 at) {
        int[] blows = {0};
        AstralObject[] self = {null};
        self[0] = AstralObject.place(level, this, AstralObject.Kind.NODE, 0, at).linkedTo(this).whenTouched(p -> {
            if (sister(Order.VELGRIA) != null && sister(Order.VELGRIA).distanceTo(self[0]) < 9) { // the Iron Witch stands beside it
                self[0].playSound(SoundEvents.SHIELD_BLOCK, 2, 1.2F);
                return;
            }
            self[0].state(++blows[0]);
            self[0].playSound(SoundEvents.AMETHYST_BLOCK_HIT, 2, 0.8F);
            if (blows[0] < 3) return;
            self[0].playSound(SoundEvents.GLASS_BREAK, 2, 0.6F);
            nodes.remove(self[0]);
            disown(self[0]);
        });
        nodes.add(self[0]);
        playSound(SoundEvents.ENCHANTMENT_TABLE_USE, 2, 1.2F);
    }

    /** The lines between the circles burn. */
    private void join(ServerLevel level) {
        if (nodes.size() < 3) return;
        for (LivingEntity e : enemies(level)) {
            if (burnt.getOrDefault(e, -100) > tickCount - 14) continue;
            for (int i = 0; i < nodes.size(); i++) for (int k = i + 1; k < nodes.size(); k++) {
                Vec3 p = nodes.get(i).position(), q = nodes.get(k).position();
                double length = across(p, q);
                if (length > REACH || Math.abs(e.getY() - p.y) > 2.5 || burnt.getOrDefault(e, -100) == tickCount || !onLine(e.position(), p, way(p, q), length, 0.6)) continue;
                burnt.put(e, tickCount);
                strike(e, 2.5F);
            }
        }
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        keepAway(level, target, 8, 17);
        if (performs(Apocalypse.class) || performs(ForbiddenGenesis.class)) return;
        if (phase() >= 2 && ready(0, 620)) apocalypse(level);
        else if (phase() == 3 && ready(1, 640)) genesis(level, target);
        else if (ready(2, 90)) barrage(level, target);
        else if (ready(3, 150)) lance(level, target);
        else if (ready(4, 200)) catastrophe(level, target);
        else if (ready(5, 280)) distort(level);
    }

    // ---------------------------------------------------------------- her skills; also called by tests
    /** Arcane Barrage. */
    public void barrage(ServerLevel level, LivingEntity target) {
        int count = 8 + nodes.size();
        perform(new Act() {
            @Override
            boolean tick(ServerLevel l) {
                if (!target.isAlive()) return false;
                if (age % 3 == 0) {
                    double t = age * 0.7;
                    Vec3 from = getEyePosition().add(Math.cos(t) * 1.1, 0.6 + Math.sin(t) * 0.6, Math.sin(t) * 1.1);
                    shoot(l, SkyMissile.Kind.ORB, 3.6F, from, chest(target).subtract(from), 0.75F).follow(target, 0.045);
                    playSound(SoundEvents.ILLUSIONER_CAST_SPELL, 1, 1.4F);
                }
                return age < count * 3;
            }
        });
    }

    /** Void Lance: goes through everything in its way. */
    public void lance(ServerLevel level, LivingEntity target) {
        perform(new Act() {
            private static final int AIMS = 28;
            private Vec3 from, way;

            @Override
            boolean tick(ServerLevel l) {
                double length = 26 * order(nodes.size());
                if (age == 0) {
                    from = land(l, position());
                    way = way(from, target.position());
                    sign(l, Kind.LINE, from, length, AIMS, 0).lasting(AIMS + 8).facing(way).tint(Order.ELYSARA.color);
                    playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2, 1.3F);
                }
                getNavigation().stop();
                face(position().add(way));
                if (age < AIMS) return true;
                shoot(l, SkyMissile.Kind.LANCE, 0, from.add(0, 1.4, 0), way, 3.2F);
                playSound(SoundEvents.WARDEN_SONIC_BOOM, 2, 0.8F);
                for (LivingEntity e : enemies(l)) if (onLine(e.position(), from, way, length, 1.8) && Math.abs(e.getY() - from.y) < 3) strike(e, 11);
                return false;
            }
        });
    }

    /** Elemental Catastrophe: fire, lightning and ice in a triangle, and all of them at once in its middle. */
    public void catastrophe(ServerLevel level, LivingEntity target) {
        Vec3 at = target.position();
        playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 2, 1.2F);
        perform(new Act() {
            @Override
            boolean tick(ServerLevel l) {
                if (age == 0) {
                    sign(l, Kind.METEOR, land(l, around(at, 0, 4)), 3, 26, 7);
                    sign(l, Kind.THUNDER, land(l, around(at, 2.1, 4)), 3, 20, 7);
                }
                if (age >= 14 && age < 30 && age % 4 == 0) {
                    Vec3 ice = around(at, 4.2, 4);
                    shoot(l, SkyMissile.Kind.FROST, 4, ice.add(random.nextGaussian(), 9, random.nextGaussian()), new Vec3(0, -1, 0), 0.8F);
                }
                if (age == 24) sign(l, Kind.ANNIHILATION, land(l, at), 3.6, 24, 9);
                return age < 30;
            }
        });
    }

    /** Spatial Distortion: everybody is suddenly on the other side of her, and does not know left from right. */
    public void distort(ServerLevel level) {
        tell(level, ChatFormatting.LIGHT_PURPLE, "coven.distort");
        playSound(SoundEvents.PORTAL_TRIGGER, 1.5F, 1.6F);
        perform(new Act() {
            @Override
            boolean tick(ServerLevel l) {
                if (age == 0) for (LivingEntity e : enemies(l)) mark(l, Kind.SEAL, land(l, e.position()), 1.8, 26, 30, Order.ELYSARA.color);
                if (age < 26) return true;
                for (LivingEntity e : enemies(l)) {
                    Vec3 to = middle().scale(2).subtract(e.position());
                    if (across(to, middle()) > 18) to = middle().add(way(middle(), to).scale(18));
                    to = land(l, to.x, to.z);
                    if (l.noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(to))) e.teleportTo(to.x, to.y, to.z);
                    e.addEffect(new MobEffectInstance(ModEffects.DIZZY, 60));
                    strike(e, 3);
                }
                playSound(SoundEvents.ENDERMAN_TELEPORT, 3, 0.7F);
                return false;
            }
        });
    }

    /** Ultimate. */
    public void apocalypse(ServerLevel level) {
        tell(level, ChatFormatting.LIGHT_PURPLE, "coven.apocalypse");
        perform(new Apocalypse());
    }

    /** Ultimate. */
    public void genesis(ServerLevel level, LivingEntity target) {
        tell(level, ChatFormatting.LIGHT_PURPLE, "coven.genesis");
        perform(new ForbiddenGenesis(target));
    }

    /** Arcane Apocalypse: a circle over the whole arena, and shells of magic out of it. */
    private final class Apocalypse extends Act {
        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) {
                playSound(SoundEvents.BEACON_ACTIVATE, 4, 0.5F);
                mark(level, Kind.SEAL, middle().add(0, 15, 0), 18, 40, 190, Order.ELYSARA.color);
            }
            if (age > 40 && age % 3 == 0) {
                List<LivingEntity> all = enemies(level);
                Vec3 at = age % 9 == 0 && !all.isEmpty() ? all.get(random.nextInt(all.size())).position() : anywhere(level, 0, 18);
                sign(level, Kind.STARFALL, land(level, at), 2.6, 24, 6.5F).tint(age % 2 == 0 ? Order.ELYSARA.color : 0xE07BFF);
            }
            return age < 180;
        }
    }

    /** Forbidden Genesis: four rifts, each with an element of its own. */
    private final class ForbiddenGenesis extends Act {
        private static final SkyMissile.Kind[] ELEMENTS = {SkyMissile.Kind.FIREBALL, SkyMissile.Kind.FROST, SkyMissile.Kind.VENOM, SkyMissile.Kind.STAR};
        private static final int[] COLORS = {0xFF7A22, 0x8FE3FF, 0x8FE03A, 0xFFE0A0};
        private final LivingEntity target;

        ForbiddenGenesis(LivingEntity target) {
            this.target = target;
        }

        private Vec3 rift(int i) {
            return around(middle(), i * Math.PI / 2 + age * 0.012, 13).add(0, 5, 0);
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) playSound(SoundEvents.END_PORTAL_SPAWN, 3, 1.5F);
            for (int i = 0; i < 4; i++) {
                if (age % 12 == 0) mark(level, Kind.GATE, rift(i), 1.9, 0, 17, COLORS[i]);
                if (age > 20 && age % 8 == i * 2) {
                    Vec3 from = rift(i), aim = chest(target).add(random.nextGaussian() * 1.6, 0, random.nextGaussian() * 1.6).subtract(from);
                    shoot(level, ELEMENTS[i], 4, from, aim, 0.85F);
                }
            }
            return target.isAlive() && age < 170;
        }
    }
}