package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.registry.ModDamage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Last Light. The court goes dark but for one flame in the middle. Whoever touches it carries a piece of it to the dead
 * candles around it, walking, because running blows it out. In the dark there are shadows that only move while nobody looks
 * at them, and the lights flicker: in that moment they move whatever anybody does. They cannot enter the circle of a light.
 */
public final class VigilTrial extends LordTrial<Pandea> {
    public static final int TIME = 500, FLAME = 110;
    /** No shadow comes closer to a light than this. */
    public static final double SAFE = 3;
    private static final double RING = 10, RIM = 18, TAKE = 2.2, TOUCH = 1.3, PACE = 0.33, SIGHT = 26, IN_VIEW = 0.62;
    private static final int FLICKER = 90, DARK = 8, WIND = 4, MOST = 12, GOLD = 0xFFC050;

    private final List<VigilLight> lights = new ArrayList<>();
    private final List<MagicCircle> seals = new ArrayList<>();
    private final List<NightStalker> stalkers = new ArrayList<>();
    private final Map<LivingEntity, VigilLight> flames = new LinkedHashMap<>();
    private int hush;

    VigilTrial(Pandea boss) {
        super(boss, "vigil", BossEvent.BossBarColor.YELLOW);
    }

    /** The one in the middle first. */
    public List<VigilLight> lights() {
        return lights;
    }

    public List<NightStalker> stalkers() {
        return stalkers;
    }

    public boolean carries(LivingEntity who) {
        return flames.containsKey(who);
    }

    public int needed() {
        return 3 + boss.party();
    }

    public int lit() {
        return (int) lights.stream().filter(VigilLight::isLit).count() - 1;
    }

    /** The moment in which looking at them does not help. */
    public boolean isDark() {
        return ticks >= FLICKER && ticks % FLICKER < DARK;
    }

    @Override
    protected void start(ServerLevel level) {
        hush = 40;
        put(level, VigilLight.Kind.HEARTH, 0, 0);
        double turn = boss.getRandom().nextDouble() * 6;
        for (int i = 0; i < needed(); i++) {
            double a = turn + i * 2 * Math.PI / needed();
            put(level, VigilLight.Kind.CANDLE, Math.cos(a) * RING, Math.sin(a) * RING);
        }
        kindle(level, lights.get(0));
        boss.playSound(SoundEvents.CANDLE_EXTINGUISH, 5, 0.5F);
        boss.playSound(SoundEvents.WARDEN_EMERGE, 3, 0.7F);
    }

    private void put(ServerLevel level, VigilLight.Kind kind, double x, double z) {
        VigilLight light = VigilLight.create(level, this, kind, RealmBoss.ground(level, middle.x + x, middle.y, middle.z + z));
        lights.add(light);
        level.addFreshEntity(light);
    }

    private void kindle(ServerLevel level, VigilLight light) {
        light.light(true);
        seals.add(MagicCircle.place(level, boss, MagicCircle.Kind.SEAL, new Vec3(light.getX(), middle.y + 0.06, light.getZ()), SAFE, 0, 0).lasting(TIME + 100).tint(GOLD));
        level.sendParticles(ModParticles.EMBER.get(), light.getX(), light.getY() + 1.8, light.getZ(), 60, 0.3, 0.4, 0.3, 0.12);
        level.playSound(null, light.blockPosition(), SoundEvents.FIRECHARGE_USE, boss.getSoundSource(), 2, 1.1F);
        for (NightStalker stalker : stalkers) if (flat(stalker.position(), light.position()) < SAFE + 1.5) banish(level, stalker);
    }

    private static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private boolean inLight(Vec3 at) {
        return lights.stream().anyMatch(l -> l.isLit() && flat(l.position(), at) < SAFE);
    }

    @Override
    protected void play(ServerLevel level) {
        hover(9 + Math.sin(ticks * 0.06) * 0.5);
        if (ticks % FLICKER == FLICKER - 25) boss.playSound(SoundEvents.WARDEN_HEARTBEAT, 4, 0.8F);
        if (ticks % FLICKER == FLICKER - 13) boss.playSound(SoundEvents.WARDEN_HEARTBEAT, 4, 1);
        if (ticks % FLICKER == 0) boss.playSound(SoundEvents.CANDLE_EXTINGUISH, 5, 0.6F);
        lights.get(0).darken(isDark());
        List<LivingEntity> foes = boss.foes(level, 40);
        carry(level, foes);
        if (lit() >= needed()) {
            dawn(level);
            return;
        }
        // one more with every candle, and two more in her second life
        while (ticks > 20 && stalkers.size() < Math.min(MOST, 2 + boss.party() + lit() + (boss.isRevived() ? 2 : 0))) {
            NightStalker stalker = NightStalker.create(level, this);
            stalkers.add(stalker);
            stalker.setPos(middle.x, middle.y, middle.z);
            banish(level, stalker);
            level.addFreshEntity(stalker);
        }
        for (NightStalker stalker : stalkers) stalk(level, stalker, foes);
        if (hush > 0) hush--;
        if (ticks % 5 == 1) show(level, 1 - ticks / (float) TIME);
        if (hush == 0 && ticks % 5 == 1) for (LivingEntity foe : foes) if (foe instanceof Player player) {
            VigilLight mine = flames.get(foe);
            int left = (TIME - ticks) / 20;
            var text = mine == null ? text("left", lit(), needed(), left) : text("flame", "|".repeat(Math.max(1, Math.round(mine.life() * 20))), lit(), needed(), left);
            player.displayClientMessage(text.withStyle(mine != null ? mine.life() < 0.35F ? ChatFormatting.RED : ChatFormatting.GOLD : left < 8 ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE), true);
        }
        if (ticks >= TIME) lose(level);
    }

    // ---------------------------------------------------------------- the flames
    private void carry(ServerLevel level, List<LivingEntity> foes) {
        for (LivingEntity gone : List.copyOf(flames.keySet())) if (!foes.contains(gone)) quench(level, gone);
        for (LivingEntity foe : foes) {
            VigilLight near = lights.stream().filter(l -> flat(l.position(), foe.position()) < TAKE && Math.abs(l.getY() - foe.getY()) < 4).findFirst().orElse(null), mine = flames.get(foe);
            if (near != null && near.isLit()) {
                if (mine == null) {
                    mine = VigilLight.create(level, this, VigilLight.Kind.FLAME, foe.position());
                    mine.follow(foe);
                    flames.put(foe, mine);
                    level.addFreshEntity(mine);
                    level.playSound(null, foe.blockPosition(), SoundEvents.FLINTANDSTEEL_USE, boss.getSoundSource(), 1.5F, 1);
                }
                mine.setPos(foe.position());
                mine.burn(1);
                continue;
            }
            if (mine == null) continue;
            mine.setPos(foe.position());
            mine.burn(mine.life() - (foe.isSprinting() ? WIND : 1) / (float) FLAME);
            if (mine.life() <= 0) {
                quench(level, foe);
                say(foe, "out");
            } else if (near != null) {
                kindle(level, near);
                boss.playSound(SoundEvents.BEACON_POWER_SELECT, 4, 0.7F + lit() * 0.12F);
                boss.playSound(SoundEvents.ILLUSIONER_HURT, 4, 0.7F);
            }
        }
    }

    private void quench(ServerLevel level, LivingEntity who) {
        VigilLight flame = flames.remove(who);
        if (flame == null) return;
        flame.discard();
        level.sendParticles(ModParticles.SMOKE.get(), who.getX(), who.getY() + 1.4, who.getZ(), 10, 0.2, 0.2, 0.2, 0.02);
        level.playSound(null, who.blockPosition(), SoundEvents.CANDLE_EXTINGUISH, boss.getSoundSource(), 2, 0.8F);
    }

    private void say(LivingEntity who, String key) {
        hush = 25;
        if (who instanceof Player player) player.displayClientMessage(text(key).withStyle(ChatFormatting.RED), true);
    }

    // ---------------------------------------------------------------- the shadows
    private static boolean sees(LivingEntity who, NightStalker stalker) {
        if (!(who instanceof Player)) return false;
        Vec3 to = stalker.position().add(0, 1.1, 0).subtract(who.getEyePosition());
        return to.length() < SIGHT && to.normalize().dot(who.getLookAngle()) > IN_VIEW && who.hasLineOfSight(stalker);
    }

    private void stalk(ServerLevel level, NightStalker stalker, List<LivingEntity> foes) {
        boolean still = foes.isEmpty() || !isDark() && foes.stream().anyMatch(f -> sees(f, stalker));
        stalker.freeze(still);
        if (still) return;
        // rather somebody with a flame than somebody without
        LivingEntity prey = foes.stream().min(Comparator.comparingDouble(f -> flat(f.position(), stalker.position()) - (flames.containsKey(f) ? 6 : 0))).orElseThrow();
        Vec3 at = stalker.position(), way = prey.position().subtract(at).multiply(1, 0, 1);
        double far = way.length();
        if (far < TOUCH && Math.abs(prey.getY() - at.y) < 3 && !inLight(prey.position())) {
            seize(level, stalker, prey);
            return;
        }
        Vec3 next = far < 0.1 ? at : at.add(way.scale(Math.min(PACE, far) / far));
        for (NightStalker other : stalkers) if (other != stalker && flat(other.position(), next) < 1.4) {
            Vec3 apart = next.subtract(other.position()).multiply(1, 0, 1);
            next = next.add((apart.length() < 0.05 ? new Vec3(boss.getRandom().nextDouble() - 0.5, 0, 0.6) : apart).normalize().scale(0.12));
        }
        for (VigilLight light : lights) if (light.isLit() && flat(light.position(), next) < SAFE) {
            Vec3 out = next.subtract(light.position()).multiply(1, 0, 1);
            next = light.position().add((out.length() < 0.05 ? new Vec3(1, 0, 0) : out.normalize()).scale(SAFE));
        }
        stalker.go(new Vec3(next.x, middle.y, next.z), way);
        if (ticks % 8 == 0) level.playSound(null, stalker.blockPosition(), SoundEvents.SOUL_SAND_STEP, boss.getSoundSource(), 1.2F, 0.6F);
    }

    private void seize(ServerLevel level, NightStalker stalker, LivingEntity prey) {
        quench(level, prey);
        prey.invulnerableTime = 0;
        prey.hurt(ModDamage.of(level, ModDamage.SHADOW, boss), boss.skill(9));
        level.sendParticles(ModParticles.DUSK.get(), prey.getX(), prey.getY() + 1, prey.getZ(), 30, 0.4, 0.6, 0.4, 0.08);
        level.playSound(null, prey.blockPosition(), SoundEvents.WARDEN_ATTACK_IMPACT, boss.getSoundSource(), 2, 0.8F);
        level.playSound(null, prey.blockPosition(), SoundEvents.GHAST_SCREAM, boss.getSoundSource(), 1, 0.5F);
        say(prey, "caught");
        banish(level, stalker);
    }

    /** A blow does not kill a shadow, but it has to come all the way back. */
    void strike(NightStalker stalker) {
        if (!isPlaying() || !stalkers.contains(stalker) || !(boss.level() instanceof ServerLevel level)) return;
        level.playSound(null, stalker.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, boss.getSoundSource(), 2, 1.3F);
        banish(level, stalker);
    }

    /** To the place at the rim that is farthest from everybody. */
    private void banish(ServerLevel level, NightStalker stalker) {
        level.sendParticles(ModParticles.SMOKE.get(), stalker.getX(), stalker.getY() + 1, stalker.getZ(), 16, 0.3, 0.7, 0.3, 0.02);
        List<LivingEntity> foes = boss.foes(level, 40);
        Vec3 best = middle;
        double most = -1;
        for (int i = 0; i < 6; i++) {
            double a = boss.getRandom().nextDouble() * 2 * Math.PI;
            Vec3 at = middle.add(Math.cos(a) * RIM, 0, Math.sin(a) * RIM);
            double far = foes.stream().mapToDouble(f -> flat(f.position(), at)).min().orElse(0);
            if (far > most) {
                most = far;
                best = at;
            }
        }
        stalker.go(best, middle.subtract(best));
    }

    // ---------------------------------------------------------------- the end
    /** Every candle burns: the light runs through the whole court and pulls her out of the air. */
    private void dawn(ServerLevel level) {
        for (NightStalker stalker : stalkers) level.sendParticles(ModParticles.EMBER.get(), stalker.getX(), stalker.getY() + 1, stalker.getZ(), 40, 0.3, 0.7, 0.3, 0.08);
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24;
            level.sendParticles(ModParticles.HOLY.get(), middle.x, middle.y + 1, middle.z, 0, Math.cos(a), 0.05, Math.sin(a), 1.1);
        }
        level.sendParticles(ModParticles.FLARE.get(), middle.x, middle.y + 3, middle.z, 3, 0.5, 0.5, 0.5, 0);
        boss.playSound(SoundEvents.BEACON_ACTIVATE, 5, 1.2F);
        boss.playSound(SoundEvents.BELL_RESONATE, 5, 1.2F);
        win(level, RealmBoss.ground(level, middle.x + 3, middle.y, middle.z));
    }

    @Override
    protected void clean() {
        List.copyOf(stalkers).forEach(NightStalker::discard);
        stalkers.clear();
        flames.values().forEach(VigilLight::discard);
        flames.clear();
        lights.forEach(VigilLight::discard);
        lights.clear();
        seals.forEach(MagicCircle::discard);
        seals.clear();
    }

    boolean owns(VigilLight light) {
        return lights.contains(light) || flames.containsValue(light);
    }
}
