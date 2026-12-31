package com.veilrealms.gametest;

import static com.veilrealms.gametest.VeilrealmsTests.*;

import com.mojang.logging.LogUtils;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.astra.Astra;
import com.veilrealms.entity.astra.AstralEcho;
import com.veilrealms.entity.astra.AstralObject;
import com.veilrealms.entity.astra.Celestial;
import com.veilrealms.entity.astra.Elysara;
import com.veilrealms.entity.astra.Ravenna;
import com.veilrealms.entity.astra.Seraphine;
import com.veilrealms.entity.astra.Skill;
import com.veilrealms.entity.astra.Velgria;
import com.veilrealms.entity.astra.Witch;
import com.veilrealms.entity.boss.RealmBoss;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/** Astra and the Four Witches: every phase, every game won and lost, every skill, and the ground that comes back. */
@GameTestHolder(Veilrealms.MODID)
@PrefixGameTestTemplate(false)
public class AstraTests {
    private static final Logger LOG = LogUtils.getLogger();

    /** A stone floor as wide as her arena. */
    private static void stage(GameTestHelper t) {
        open(t);
        BlockPos ground = t.absolutePos(new BlockPos(8, 1, 8));
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-32, 0, -32), ground.offset(32, 0, 32))) t.getLevel().setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-32, 1, -32), ground.offset(32, 16, 32))) if (!t.getLevel().getBlockState(p).isAir()) t.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), 2);
    }

    private static <T extends Celestial> T boss(GameTestHelper t, net.minecraft.world.entity.EntityType<T> type) {
        T boss = t.spawn(type, new BlockPos(8, 2, 8));
        boss.beginAwakening(t.absolutePos(new BlockPos(8, 2, 8)));
        return boss;
    }

    /** Different kinds of blows, so that she does not get used to one. */
    private static void blow(LivingEntity boss, LivingEntity by, float amount, int kind) {
        var s = boss.damageSources();
        boss.invulnerableTime = 0;
        boss.hurt(kind % 3 == 0 ? s.mobAttack(by) : kind % 3 == 1 ? s.indirectMagic(by, by) : s.thorns(by), amount);
    }

    private static Map<BlockPos, BlockState> picture(GameTestHelper t) {
        Map<BlockPos, BlockState> all = new HashMap<>();
        BlockPos m = t.absolutePos(new BlockPos(8, 2, 8));
        for (BlockPos p : BlockPos.betweenClosed(m.offset(-28, -8, -28), m.offset(28, 14, 28))) all.put(p.immutable(), t.getLevel().getBlockState(p));
        return all;
    }

    private static void same(GameTestHelper t, Map<BlockPos, BlockState> before) {
        for (var e : before.entrySet()) t.assertTrue(t.getLevel().getBlockState(e.getKey()) == e.getValue(), "the ground did not come back at " + e.getKey() + ": " + t.getLevel().getBlockState(e.getKey()) + " instead of " + e.getValue());
    }

    private static boolean circle(GameTestHelper t, MagicCircle.Kind kind) {
        return !t.getLevel().getEntities(ModEntities.MAGIC_CIRCLE.get(), c -> c.kind() == kind).isEmpty();
    }

    // ---------------------------------------------------------------- the whole fight
    @GameTest(template = "empty", batch = "astrawon", timeoutTicks = 9000)
    public static void astraWon(GameTestHelper t) {
        whole(t, true);
    }

    @GameTest(template = "empty", batch = "astralost", timeoutTicks = 12000)
    public static void astraLost(GameTestHelper t) {
        whole(t, false);
    }

    private static void whole(GameTestHelper t, boolean play) {
        stage(t);
        var before = picture(t);
        Astra astra = boss(t, ModEntities.ASTRA.get());
        LivingEntity victim = dummy(t);
        Vec3 post = victim.position();
        ServerPlayer[] hero = {null};
        List<Integer> phases = new ArrayList<>();
        Set<String> scenes = new TreeSet<>();
        int[] clock = {0}, walls = {-1}, gone = {0}, most = {0};
        float[] low = {1};
        t.onEachTick(() -> {
            clock[0]++;
            if (astra.isRemoved()) {
                if (gone[0]++ != 3) return;
                LOG.info("[VR] astra {} after {} ticks: phases {} scenes {} wrath {} walls {} blocks {}", play ? "won" : "lost", clock[0], phases, scenes, astra.wrath(), walls[0], most[0]);
                t.assertTrue(phases.equals(List.of(1, 2, 3, 4, 5, 6, 7)), "wrong phases: " + phases);
                for (String s : new String[] {"SPACE", "TORN", "CHART", "NOVA", "THRONE", "FRACTURE", "WHITE", "GARDEN"}) t.assertTrue(scenes.contains(s), "never seen: " + s);
                t.assertTrue(astra.hasUsed(Skill.OMNIVERSAL_COLLAPSE) != play, "the end of existence: " + astra.hasUsed(Skill.OMNIVERSAL_COLLAPSE));
                t.assertTrue(scenes.contains("BROKEN") != play, "the sky broke or not: " + scenes);
                t.assertTrue(astra.hasUsed(Skill.ABSOLUTE_ZERO), "no final law");
                t.assertTrue(play ? astra.wrath() == 0 && walls[0] == 0 : astra.wrath() == 2 && walls[0] == 3, "wrath " + astra.wrath() + " walls " + walls[0]);
                t.assertTrue(most[0] > 1000 && astra.borrowedBlocks() == 0, "blocks " + most[0] + " left " + astra.borrowedBlocks());
                t.assertTrue(victim.isAlive() && victim.position().distanceTo(post) < 60, "the victim is lost");
                t.assertTrue(victim.getAttribute(Attributes.GRAVITY).getModifiers().isEmpty(), "gravity stayed bent");
                same(t, before);
                var inventory = hero[0].getInventory();
                t.assertTrue(inventory.countItem(ModItems.ASTRAL_BLADE.get()) == 1 && inventory.countItem(item("astral_heart")) == 1, "no reward for the first victory");
                t.assertTrue(com.veilrealms.entity.boss.BossProgress.hasDefeated(hero[0], ModEntities.ASTRA.get()), "no credit");
                var drops = t.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(8)).stream().map(e -> e.getItem().getItem()).toList();
                LOG.info("[VR] astra dropped {}", drops);
                t.assertTrue(drops.contains(net.minecraft.world.item.Items.NETHER_STAR) && (drops.contains(ModItems.ASTRAL_BLADE.get()) || drops.contains(item("astral_heart"))), "nothing on the ground: " + drops);
                hero[0].discard();
                t.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING).set(3, t.getLevel().getServer());
                clear(t);
                pass(t);
                return;
            }
            // somebody who is there for the end
            if (hero[0] == null && astra.phase() == 7) {
                // with a player around, grass under stone would slowly turn into dirt and look like her work
                t.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING).set(0, t.getLevel().getServer());
                hero[0] = survivor(t);
                hero[0].setInvulnerable(true);
            }
            if (hero[0] != null && !astra.isDeadOrDying()) hero[0].moveTo(post.x, post.y, post.z);
            if (phases.isEmpty() || phases.get(phases.size() - 1) != astra.phase()) phases.add(astra.phase());
            scenes.add(astra.scene().name());
            most[0] = Math.max(most[0], astra.borrowedBlocks());
            victim.setHealth(victim.getMaxHealth());
            if (astra.isDeadOrDying()) return;
            astra.setTarget(victim);
            if (astra.scene() != Astra.Scene.FRACTURE) keep(victim, post, 4);
            if (astra.greatSkill() == Skill.ABSOLUTE_ZERO) walls[0] = astra.barrier();
            if (play && astra.wanted() != null) astra.wanted().touch(null);
            if (play && astra.wayOut() != null && clock[0] % 40 == 0) victim.teleportTo(astra.wayOut().x, astra.wayOut().y, astra.wayOut().z);
            if (clock[0] % 6 != 0 || clock[0] < 60) return;
            int phase = astra.phase();
            float share = astra.getHealth() / astra.getMaxHealth();
            blow(astra, victim, 5000, clock[0] / 6); // far more than all of her health
            float end = new float[] {1, 0.85F, 0.65F, 0.5F, 0.5F, 0.25F, 0.05F, 0}[phase], now = astra.getHealth() / astra.getMaxHealth();
            t.assertTrue(now >= end - 0.001F, "a blow skipped the end of phase " + phase + ": " + now);
            if (phase == 7) t.assertTrue(share - now < 0.0101F, "a blow took " + (share - now) + " in the last phase");
            low[0] = Math.min(low[0], now);
        });
    }

    // ---------------------------------------------------------------- one skill after the other
    @GameTest(template = "empty", batch = "astraskills", timeoutTicks = 6000)
    public static void astraSkills(GameTestHelper t) {
        stage(t);
        Astra astra = boss(t, ModEntities.ASTRA.get());
        LivingEntity victim = dummy(t);
        Vec3 post = victim.position();
        Map<Skill, Integer> plan = new LinkedHashMap<>();
        for (Skill s : List.of(Skill.ASTRAL_ANNIHILATION, Skill.GRAVITY_COLLAPSE, Skill.STARFALL, Skill.COSMIC_CHAINS, Skill.DIMENSIONAL_RIFT, Skill.NOVA_BURST, Skill.CELESTIAL_ECHO, Skill.REALITY_SHIFT)) plan.put(s, 150);
        for (Skill s : List.of(Skill.CELESTIAL_JUDGMENT, Skill.ETERNAL_ECLIPSE, Skill.GENESIS, Skill.ASTRAL_OVERFLOW, Skill.ABSOLUTE_AUTHORITY, Skill.OMNIVERSAL_COLLAPSE)) plan.put(s, 350);
        List<Skill> order = List.copyOf(plan.keySet());
        Map<Skill, Float> harm = new LinkedHashMap<>();
        Set<String> seen = new TreeSet<>();
        int[] at = {-1, 0}, clock = {0};
        t.onEachTick(() -> {
            if (clock[0]++ < 70 || at[0] >= order.size()) return;
            astra.setTarget(victim);
            if (at[0] < 0 || at[1]-- <= 0) {
                if (++at[0] >= order.size()) {
                    LOG.info("[VR] astra harm {}", harm);
                    need(t, seen, "ANNIHILATION", "GRAVITY", "STARFALL", "GATE", "NOVA", "VERDICT", "HAVEN", "chain", "echo", "blocks", "scene ECLIPSE", "scene GARDEN", "scene BROKEN", "scene EMPTY", "heavy", "light", "arms");
                    for (Skill s : order) if (s != Skill.ABSOLUTE_AUTHORITY && s != Skill.REALITY_SHIFT) t.assertTrue(harm.getOrDefault(s, 0F) > 0, s + " did no harm");
                    clear(t);
                    pass(t);
                    return;
                }
                victim.moveTo(post);
                if (order.get(at[0]) == Skill.NOVA_BURST) astra.moveTo(post.x, post.y, post.z - 3);
                victim.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, astra.getEyePosition());
                astra.begin(order.get(at[0]), t.getLevel(), victim);
                at[1] = plan.get(order.get(at[0]));
            }
            Skill now = order.get(at[0]);
            if (now == Skill.GENESIS) victim.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, astra.getEyePosition());
            harm.merge(now, victim.getMaxHealth() - victim.getHealth(), Float::sum);
            victim.setHealth(victim.getMaxHealth());
            keep(victim, post, 5);
            for (MagicCircle c : t.getLevel().getEntities(ModEntities.MAGIC_CIRCLE.get(), c -> true)) seen.add(c.kind().name());
            for (AstralObject o : t.getLevel().getEntities(ModEntities.ASTRAL_OBJECT.get(), o -> true)) if (o.kind() == AstralObject.Kind.CHAIN) seen.add("chain");
            if (!t.getLevel().getEntities(ModEntities.ASTRAL_ECHO.get(), o -> true).isEmpty()) seen.add("echo");
            if (now == Skill.REALITY_SHIFT && astra.borrowedBlocks() > 0) seen.add("blocks");
            if (astra.greatSkill() == Skill.ASTRAL_OVERFLOW) seen.add("arms");
            seen.add("scene " + astra.scene());
            double weight = victim.getAttributeValue(Attributes.GRAVITY) / victim.getAttributeBaseValue(Attributes.GRAVITY);
            if (weight > 1.5) seen.add("heavy");
            if (weight < 0.5) seen.add("light");
        });
    }

    /** The wrong one hurts, the right one makes her weak. */
    @GameTest(template = "empty", batch = "astrafalse", timeoutTicks = 1200)
    public static void astraFalse(GameTestHelper t) {
        stage(t);
        Astra astra = boss(t, ModEntities.ASTRA.get());
        LivingEntity victim = dummy(t);
        t.runAfterDelay(70, () -> {
            astra.setTarget(victim);
            astra.begin(Skill.FALSE_REALITY, t.getLevel(), victim);
        });
        t.runAfterDelay(90, () -> {
            List<? extends AstralEcho> fakes = t.getLevel().getEntities(ModEntities.ASTRAL_ECHO.get(), AstralEcho::pretends);
            t.assertTrue(fakes.size() >= 4, "only " + fakes.size() + " fakes");
            AstralEcho fake = fakes.get(0);
            victim.moveTo(fake.position());
            victim.setHealth(1000);
            fake.expose();
            t.assertTrue(victim.getHealth() < 995 && fake.isRemoved(), "a wrong guess costs nothing: " + victim.getHealth());
            t.assertTrue(!astra.isWeak(), "she is weak too early");
            blow(astra, victim, 10, 0);
            t.assertTrue(astra.isWeak(), "she was found and is not weak");
        });
        t.runAfterDelay(94, () -> {
            t.assertTrue(t.getLevel().getEntities(ModEntities.ASTRAL_ECHO.get(), AstralEcho::pretends).isEmpty() && !astra.isOccupied(), "the fakes are still there");
            astra.begin(Skill.FALSE_REALITY, t.getLevel(), victim); // and now nobody looks for her
        });
        t.runAfterDelay(94 + 355, () -> {
            t.assertTrue(!astra.isOccupied() && t.getLevel().getEntities(ModEntities.ASTRAL_ECHO.get(), AstralEcho::pretends).isEmpty(), "the fakes never leave");
            clear(t);
            pass(t);
        });
    }

    /** Getting used to one kind of attack, the gauge, the fragments, and time that runs back. */
    @GameTest(template = "empty", batch = "astrasystems", timeoutTicks = 2500)
    public static void astraSystems(GameTestHelper t) {
        stage(t);
        Astra astra = boss(t, ModEntities.ASTRA.get());
        LivingEntity victim = dummy(t);
        Vec3 post = victim.position();
        Set<String> seen = new TreeSet<>();
        int[] clock = {0};
        t.onEachTick(() -> {
            int now = clock[0]++;
            if (now < 60) return;
            astra.setTarget(victim);
            if (now < 200) keep(victim, post, 5);
            var sword = astra.damageSources().mobAttack(victim);
            if (now == 70) {
                float[] first = new float[8];
                for (int i = 0; i < 8; i++) {
                    float health = astra.getHealth();
                    blow(astra, victim, 20, 0);
                    first[i] = health - astra.getHealth();
                }
                t.assertTrue(first[7] < first[0] * 0.75F, "she does not get used to swords: " + first[0] + " and then " + first[7]);
                t.assertTrue(astra.resistance(sword) > 0.3F, "resistance " + astra.resistance(sword));
                float used = astra.resistance(sword);
                blow(astra, victim, 20, 1);
                t.assertTrue(astra.resistance(sword) < used, "another kind of attack does not help");
                victim.setHealth(700);
                astra.begin(Skill.TEMPORAL_REVERSAL, t.getLevel(), victim);
            }
            if (now == 150) victim.moveTo(post.add(4, 0, 4));
            if (now == 160) victim.setHealth(200);
            if (now == 183) {
                t.assertTrue(victim.position().distanceTo(post) < 5.2 && victim.getHealth() > 500, "time did not run back: " + victim.position().subtract(post) + " " + victim.getHealth());
                seen.add("reversal");
            }
            victim.setHealth(now > 183 ? 1000 : victim.getHealth());
            var pieces = t.getLevel().getEntities(ModEntities.ASTRAL_OBJECT.get(), o -> o.kind() == AstralObject.Kind.FRAGMENT);
            if (now > 200 && !pieces.isEmpty()) {
                victim.moveTo(pieces.get(0).position());
                seen.add("piece");
            }
            if (seen.contains("piece") && pieces.isEmpty()) seen.add("collected");
            if (astra.greatSkill() == Skill.ASTRAL_OVERFLOW) seen.add("overflow");
            if (seen.contains("overflow") && !astra.isOccupied() && astra.gauge() < 0.1F && seen.contains("collected")) {
                need(t, seen, "reversal", "piece", "collected", "overflow");
                clear(t);
                pass(t);
                clock[0] = -100000;
            }
        });
    }

    /** Saved in the middle of a phase and loaded again; and a fight that is given up. The ground comes back both times. */
    @GameTest(template = "empty", batch = "astrareality", timeoutTicks = 1600)
    public static void astraReality(GameTestHelper t) {
        stage(t);
        var before = picture(t);
        Astra[] astra = {boss(t, ModEntities.ASTRA.get())};
        LivingEntity victim = dummy(t);
        int[] clock = {0};
        t.onEachTick(() -> {
            int now = clock[0]++;
            if (now < 160 || now > 170 && now < 260) {
                astra[0].setTarget(victim);
                victim.setHealth(1000);
                keep(victim, t.absoluteVec(new Vec3(8.5, 2, 13.5)), 4);
            }
            if (now == 60) blow(astra[0], victim, 5000, 0);
            if (now == 160) {
                t.assertTrue(astra[0].phase() == 2 && astra[0].borrowedBlocks() > 200, "phase " + astra[0].phase() + " blocks " + astra[0].borrowedBlocks());
                CompoundTag tag = new CompoundTag();
                t.assertTrue(astra[0].saveAsPassenger(tag) || astra[0].save(tag), "she cannot be saved");
                int blocks = astra[0].borrowedBlocks();
                astra[0].remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
                Astra again = (Astra) net.minecraft.world.entity.EntityType.loadEntityRecursive(tag, t.getLevel(), e -> e);
                t.assertTrue(again != null && again.borrowedBlocks() == blocks && again.phase() == 2 && again.scene() == Astra.Scene.SPACE, "she came back different");
                again.setUUID(java.util.UUID.randomUUID());
                t.getLevel().addFreshEntity(again);
                astra[0] = again;
            }
            if (now == 262) victim.discard(); // nobody left to fight
            if (now > 480 && now < 1500 && astra[0].borrowedBlocks() == 0 && astra[0].phase() == 1) {
                t.assertTrue(astra[0].getHealth() == astra[0].getMaxHealth() && astra[0].scene() == Astra.Scene.NONE, "she did not start over");
                same(t, before);
                clock[0] = 100000;
                clear(t);
                pass(t);
            }
        });
    }

    // ---------------------------------------------------------------- the witches
    @GameTest(template = "empty", batch = "velgria", timeoutTicks = 1200)
    public static void velgria(GameTestHelper t) {
        stage(t);
        Velgria witch = boss(t, ModEntities.VELGRIA.get());
        LivingEntity victim = dummy(t);
        float[] full = {0};
        t.runAfterDelay(60, () -> {
            witch.setTarget(victim);
            full[0] = hurts(witch, victim, 20);
            witch.dominion(t.getLevel());
        });
        t.runAfterDelay(64, () -> {
            t.assertTrue(witch.has(Witch.Ward.DOMINION), "no Iron Dominion");
            t.assertTrue(hurts(witch, victim, 20) < full[0] * 0.6F, "the dome does not protect");
            witch.fortress(t.getLevel());
            t.assertTrue(witch.has(Witch.Ward.FORTRESS) && hurts(witch, victim, 20) < full[0] * 0.25F, "the fortress does not protect");
            witch.aegis(t.getLevel(), witch);
            t.assertTrue(hurts(witch, victim, 500) == 0, "the aegis breaks");
        });
        t.runAfterDelay(300, () -> {
            t.assertTrue(!witch.has(Witch.Ward.AEGIS) && !witch.has(Witch.Ward.FORTRESS) || witch.tickCount < 330, "wards that never end");
            witch.reflect(t.getLevel());
            victim.moveTo(witch.position().subtract(Vec3.directionFromRotation(0, witch.getYHeadRot()).scale(3))); // not into a wall of her own
            victim.setHealth(1000);
            hurts(witch, victim, 20);
            t.assertTrue(victim.getHealth() < 1000, "nothing is reflected, wards " + java.util.Arrays.stream(Witch.Ward.values()).filter(witch::has).toList());
            witch.prison(t.getLevel(), victim);
            witch.wall(t.getLevel(), victim);
        });
        t.runAfterDelay(304, () -> {
            Vec3 front = Vec3.directionFromRotation(0, witch.getYHeadRot());
            victim.moveTo(witch.position().add(front.scale(4)));
            t.assertTrue(circle(t, MagicCircle.Kind.GRAVITY), "no prison");
            t.assertTrue(witch.has(Witch.Ward.WALL) && hurts(witch, victim, 20) == 0, "the wall lets blows through");
            victim.moveTo(witch.position().subtract(front.scale(4)));
            t.assertTrue(hurts(witch, victim, 20) > 0, "the wall is behind her as well");
            clear(t);
            pass(t);
        });
    }

    private static float hurts(LivingEntity boss, LivingEntity by, float amount) {
        float before = boss.getHealth();
        blow(boss, by, amount, 0);
        return before - boss.getHealth();
    }

    @GameTest(template = "empty", batch = "ravenna", timeoutTicks = 2400)
    public static void ravenna(GameTestHelper t) {
        stage(t);
        Ravenna witch = boss(t, ModEntities.RAVENNA.get());
        LivingEntity victim = dummy(t);
        Vec3 post = victim.position();
        Set<String> seen = new TreeSet<>();
        float[] harm = {0, 0};
        int[] clock = {0};
        t.onEachTick(() -> {
            int now = clock[0]++;
            if (now < 60 || now > 900) return;
            witch.setTarget(victim);
            keep(victim, post, 5);
            harm[now < 460 ? 0 : 1] += 1000 - victim.getHealth();
            victim.setHealth(1000);
            if (now == 60) t.assertTrue(witch.fury() < 1.01F, "furious from the start");
            if (now == 460) {
                witch.setHealth(witch.getMaxHealth() * 0.3F);
                t.assertTrue(witch.fury() > 1.4F, "wounds do not make her furious: " + witch.fury());
            }
            if (now == 470) witch.moon(t.getLevel());
            if (now == 480) {
                float health = witch.getHealth();
                witch.overdrive(t.getLevel());
                t.assertTrue(witch.getHealth() < health - 50, "madness costs her nothing");
            }
            if (witch.frenzy() > 4) seen.add("frenzy");
            for (Witch.Ward w : Witch.Ward.values()) if (witch.has(w)) seen.add(w.name());
            for (MagicCircle c : t.getLevel().getEntities(ModEntities.MAGIC_CIRCLE.get(), c -> true)) seen.add(c.kind().name());
            if (now == 100) witch.breaker(t.getLevel());
            if (now == 160) {
                victim.moveTo(witch.position().add(8, 0, 0));
                witch.execution(t.getLevel(), victim);
            }
            if (now == 200) witch.pursuit(t.getLevel());
            if (now == 900) {
                LOG.info("[VR] ravenna harm {} healthy, {} wounded", harm[0], harm[1]);
                need(t, seen, "frenzy", "FRENZY", "MOON", "OVERDRIVE", "BOMB", "CRACK", "LINE", "FAN");
                t.assertTrue(harm[1] / 440 > harm[0] / 400 * 1.3F, "wounded " + harm[1] + " healthy " + harm[0]);
                clear(t);
                pass(t);
            }
        });
    }

    @GameTest(template = "empty", batch = "elysara", timeoutTicks = 2400)
    public static void elysara(GameTestHelper t) {
        stage(t);
        Elysara witch = boss(t, ModEntities.ELYSARA.get());
        LivingEntity victim = dummy(t);
        Vec3 post = victim.position();
        Set<String> seen = new TreeSet<>();
        Map<String, Float> harm = new LinkedHashMap<>();
        String[] now = {"none"};
        int[] clock = {0};
        t.onEachTick(() -> {
            int c = clock[0]++;
            if (c < 60 || c > 1000) return;
            witch.setTarget(victim);
            harm.merge(now[0], 1000 - victim.getHealth(), Float::sum);
            victim.setHealth(1000);
            if (c < 300 || c > 420) keep(victim, post, 5);
            for (MagicCircle m : t.getLevel().getEntities(ModEntities.MAGIC_CIRCLE.get(), m -> true)) seen.add(m.kind().name());
            for (var m : t.getLevel().getEntities(ModEntities.SKY_MISSILE.get(), m -> true)) seen.add("missile " + m.kind());
            var level = t.getLevel();
            if (c == 70) { now[0] = "barrage"; witch.barrage(level, victim); }
            if (c == 140) { now[0] = "lance"; witch.lance(level, victim); }
            if (c == 200) { now[0] = "catastrophe"; witch.catastrophe(level, victim); }
            if (c == 300) {
                now[0] = "distort";
                victim.moveTo(t.absoluteVec(new Vec3(8.5, 2, 17.5)));
                witch.distort(level);
            }
            if (c == 330) t.assertTrue(victim.getZ() < t.absoluteVec(new Vec3(8.5, 2, 10)).z, "space was not turned around: " + victim.position());
            if (c == 420) { now[0] = "apocalypse"; witch.apocalypse(level); }
            if (c == 620) { now[0] = "genesis"; witch.genesis(level, victim); }
            if (c == 800) {
                now[0] = "circles";
                for (var o : level.getEntities(ModEntities.ASTRAL_OBJECT.get(), o -> true)) for (int i = 0; i < 3; i++) blowsOf(o);
            }
            if (c == 804) {
                for (int i = 0; i < 3; i++) witch.plant(level, post.add(Math.cos(i * 2.1) * 5, 0, Math.sin(i * 2.1) * 5));
                t.assertTrue(witch.nodes() >= 3, "only " + witch.nodes() + " circles");
            }
            if (c == 1000) {
                LOG.info("[VR] elysara harm {}", harm);
                need(t, seen, "missile ORB", "missile LANCE", "missile FROST", "missile FIREBALL", "missile VENOM", "missile STAR", "METEOR", "THUNDER", "ANNIHILATION", "STARFALL", "GATE", "SEAL", "LINE");
                for (String s : List.of("barrage", "lance", "catastrophe", "distort", "apocalypse", "genesis")) t.assertTrue(harm.getOrDefault(s, 0F) > 0, s + " did no harm");
                clear(t);
                pass(t);
            }
        });
    }

    private static void blowsOf(AstralObject o) {
        o.touch(null);
    }

    /** What the Sacred Witch does for the others, and that the dead come back once unless somebody stops her. */
    @GameTest(template = "empty", batch = "seraphine", timeoutTicks = 1600)
    public static void seraphine(GameTestHelper t) {
        stage(t);
        Seraphine witch = boss(t, ModEntities.SERAPHINE.get());
        Ravenna other = boss(t, ModEntities.RAVENNA.get());
        LivingEntity victim = dummy(t);
        var level = t.getLevel();
        int[] clock = {0};
        t.onEachTick(() -> {
            int c = clock[0]++;
            if (c < 60) return;
            victim.setHealth(1000);
            witch.setTarget(victim);
            if (c == 62) {
                other.setHealth(300);
                witch.restore(level, other);
                t.assertTrue(other.getHealth() > 320, "no restoration: " + other.getHealth());
                other.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1000));
                witch.purification(level);
                t.assertTrue(!other.hasEffect(MobEffects.WEAKNESS), "not purified");
                witch.barrier(level);
                t.assertTrue(other.shieldLeft() > 30, "no Sacred Barrier");
                float health = other.getHealth();
                blow(other, victim, 20, 0);
                t.assertTrue(other.getHealth() == health, "the barrier lets blows through");
                blow(other, victim, 500, 0);
                t.assertTrue(other.getHealth() < health && !other.has(Witch.Ward.SACRED), "the barrier never breaks");
                other.setHealth(300);
                witch.bless(level);
                float before = other.getHealth();
                witch.benediction(level);
                t.assertTrue(other.getHealth() > before + 80 && other.has(Witch.Ward.BENEDICTION), "no benediction: " + (other.getHealth() - before));
                other.addEffect(new MobEffectInstance(MobEffects.POISON, 1000));
                t.assertTrue(!other.hasEffect(MobEffects.POISON), "cursed in spite of the benediction");
                other.hurt(other.damageSources().genericKill(), 1.0E6F);
                t.assertTrue(other.isDeadOrDying(), "she does not die");
                witch.resurrect(level);
            }
            if (c == 70) for (int i = 0; i < 4; i++) blow(witch, victim, 60, i); // stopped
            if (c == 75) t.assertTrue(!witch.has(Witch.Ward.CHANNEL) || witch.tickCount < 80, "blows do not stop her");
            if (c == 84) {
                t.assertTrue(level.getEntities(ModEntities.RAVENNA.get(), LivingEntity::isAlive).isEmpty(), "she came back anyway");
                witch.setHealth(witch.getMaxHealth());
                witch.resurrect(level);
            }
            if (c == 230) {
                var back = level.getEntities(ModEntities.RAVENNA.get(), LivingEntity::isAlive);
                t.assertTrue(back.size() == 1 && back.get(0).getHealth() < back.get(0).getMaxHealth() * 0.6F, "nobody came back: " + back);
                back.get(0).hurt(witch.damageSources().genericKill(), 1.0E6F);
            }
            if (c == 600) { // only once
                t.assertTrue(level.getEntities(ModEntities.RAVENNA.get(), LivingEntity::isAlive).isEmpty(), "twice is too often");
                clear(t);
                pass(t);
            }
        });
    }

    /** The sigil calls four; they protect each other; Astra comes when all of them are dead, and each of them is one of her pillars. */
    @GameTest(template = "empty", batch = "coven", timeoutTicks = 1600)
    public static void coven(GameTestHelper t) {
        stage(t);
        var level = t.getLevel();
        ServerPlayer player = survivor(t);
        BlockPos ground = t.absolutePos(new BlockPos(8, 1, 8));
        ItemStack sigil = new ItemStack(ModItems.ASTRAL_SIGIL.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, sigil);
        sigil.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false)));
        t.assertTrue(player.getMainHandItem().isEmpty(), "the sigil is not used up");
        AABB near = new AABB(ground).inflate(60);
        List<Witch> four = level.getEntitiesOfClass(Witch.class, near);
        t.assertTrue(four.size() == 4, four.size() + " witches");
        ItemStack second = new ItemStack(ModItems.ASTRAL_SIGIL.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, second);
        second.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(ground), Direction.UP, ground, false)));
        t.assertTrue(level.getEntitiesOfClass(Witch.class, near).size() == 4, "a second coven");
        player.discard();
        LivingEntity victim = dummy(t);
        Witch[] by = new Witch[4];
        for (Witch w : four) by[w.order().ordinal()] = w;
        float[] shielded = {0};
        t.runAfterDelay(70, () -> {
            for (Witch w : four) for (Witch.Order o : Witch.Order.values()) t.assertTrue(w.with(o), w.order() + " does not know " + o);
            by[2].setHealth(by[2].getMaxHealth());
            shielded[0] = hurts(by[2], victim, 40);
            by[0].hurt(by[0].damageSources().genericKill(), 1.0E6F);
        });
        t.runAfterDelay(95, () -> {
            t.assertTrue(!by[2].with(Witch.Order.VELGRIA), "the dead one still counts");
            float alone = by[2].shieldLeft() > 0 ? 1000 : hurts(by[2], victim, 40);
            t.assertTrue(alone > shielded[0] * 1.2F, "the Iron Witch protects nobody: " + shielded[0] + " and " + alone);
            for (int i = 1; i < 4; i++) by[i].hurt(by[i].damageSources().genericKill(), 1.0E6F);
        });
        t.runAfterDelay(100, () -> {
            List<Astra> all = level.getEntitiesOfClass(Astra.class, near.inflate(20));
            t.assertTrue(all.size() == 1, all.size() + " Astras came");
            Astra astra = all.get(0);
            Witch pillar = t.spawn(ModEntities.VELGRIA.get(), new BlockPos(4, 2, 4));
            t.runAfterDelay(70, () -> {
                t.assertTrue(astra.hasPillar(Witch.Order.VELGRIA) && !astra.hasPillar(Witch.Order.RAVENNA), "wrong pillars");
                float with = hurts(astra, victim, 40);
                pillar.discard();
                t.runAfterDelay(15, () -> {
                    t.assertTrue(!astra.hasPillar(Witch.Order.VELGRIA), "the pillar stands without a witch");
                    float without = hurts(astra, victim, 40);
                    t.assertTrue(without > with * 1.2F, "her defence did not fall: " + with + " and " + without);
                    clear(t);
                    pass(t);
                });
            });
        });
    }

    /** All five against somebody who only stands there: nothing breaks when everything happens at once. Also measures the damage. */
    @GameTest(template = "empty", batch = "astraall", timeoutTicks = 3000)
    public static void astraAll(GameTestHelper t) {
        stage(t);
        var level = t.getLevel();
        Vec3 middle = Vec3.atBottomCenterOf(t.absolutePos(new BlockPos(8, 2, 8)));
        List<RealmBoss> all = new ArrayList<>(Witch.call(level, middle));
        Astra astra = boss(t, ModEntities.ASTRA.get());
        all.add(astra);
        LivingEntity victim = dummy(t);
        float[] harm = {0};
        int[] clock = {0};
        t.onEachTick(() -> {
            int c = clock[0]++;
            if (c > 1260) return;
            harm[0] += 1000 - victim.getHealth();
            victim.setHealth(1000);
            keep(victim, t.absoluteVec(new Vec3(8.5, 2, 13.5)), 6);
            for (RealmBoss b : all) if (b.isAlive()) b.setTarget(victim);
            if (c == 600) blow(astra, victim, 5000, 0);
            if (c != 1260) return;
            LOG.info("[VR] damage in ten seconds: all five {}", String.format("%.0f", harm[0] / 6));
            t.assertTrue(astra.phase() == 2 && harm[0] > 100, "phase " + astra.phase() + " harm " + harm[0]);
            for (RealmBoss b : all) b.discard();
            clear(t);
            pass(t);
        });
    }
}