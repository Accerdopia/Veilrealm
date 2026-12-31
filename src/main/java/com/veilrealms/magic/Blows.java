package com.veilrealms.magic;

import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MoonBolt;
import com.veilrealms.entity.boss.RealmBoss;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/**
 * For half a second after a blow the game ignores every other blow that is not stronger. That swallowed the second spell of
 * a combo, every other Moon Bolt, and most of what a group of five does to a boss. Here each player and each kind of attack
 * only waits for itself.
 */
@EventBusSubscriber(modid = Veilrealms.MODID)
public final class Blows {
    /** Ticks between two blows of the same kind. Bolts that arrive together still count as one. */
    private static final int MAGIC = 4, SWORD = 7;
    private static final Map<LivingEntity, Map<String, Long>> LAST = new WeakHashMap<>();

    /** Right before a spell hurts somebody. */
    public static void spell(Player player, LivingEntity victim, Spell spell) {
        if (victim instanceof Enemy) open(player, victim, spell.getSerializedName(), MAGIC);
    }

    /** The same for a weapon with a power of its own. */
    public static void item(Player player, LivingEntity victim, String name) {
        if (victim instanceof Enemy) open(player, victim, name, MAGIC);
    }

    private static void open(Player player, LivingEntity victim, String kind, int pause) {
        long now = victim.level().getGameTime();
        Map<String, Long> blows = LAST.computeIfAbsent(victim, v -> new HashMap<>());
        String key = player.getUUID() + kind;
        long since = now - blows.getOrDefault(key, now - pause);
        if (since >= 0 && since < pause) return;
        blows.put(key, now);
        victim.invulnerableTime = 0;
    }

    private static LivingEntity body(Entity victim) {
        return (victim instanceof PartEntity<?> part ? part.getParent() : victim) instanceof LivingEntity living ? living : null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onSword(AttackEntityEvent event) {
        if (!event.getEntity().level().isClientSide && body(event.getTarget()) instanceof RealmBoss boss) open(event.getEntity(), boss, "sword", SWORD);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShot(ProjectileImpactEvent event) {
        var shot = event.getProjectile();
        if (shot.level().isClientSide || !(shot.getOwner() instanceof Player player) || !(event.getRayTraceResult() instanceof EntityHitResult hit)) return;
        LivingEntity victim = body(hit.getEntity());
        if (victim instanceof RealmBoss || victim instanceof Enemy && shot instanceof MoonBolt) open(player, victim, shot instanceof MoonBolt ? Spell.MOON_BOLT.getSerializedName() : EntityType.getKey(shot.getType()).toString(), MAGIC);
    }

    private Blows() {}
}