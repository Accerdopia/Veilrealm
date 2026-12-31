package com.veilrealms.gametest;

import static com.veilrealms.gametest.VeilrealmsTests.*;

import com.mojang.logging.LogUtils;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.MoonBolt;
import com.veilrealms.entity.boss.BossProgress;
import com.veilrealms.entity.semi.SemiBoss;
import com.veilrealms.magic.Blows;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.MagicData;
import com.veilrealms.magic.Mastery;
import com.veilrealms.magic.Spell;
import com.veilrealms.magic.SpellShow;
import com.veilrealms.quest.Quests;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.world.TrialPiece;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/** The ranks of the spells, the quests of the worlds, their semi-bosses and proving grounds. */
@GameTestHolder(Veilrealms.MODID)
@PrefixGameTestTemplate(false)
public class MasteryTests {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int HEALTH = 200;

    // ---------------------------------------------------------------- helpers
    static void wide(GameTestHelper t) {
        open(t);
        BlockPos o = t.absolutePos(BlockPos.ZERO);
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-10, 1, -10), o.offset(28, 9, 28))) t.getLevel().setBlock(p, (p.getY() == o.getY() + 1 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
    }

    private static List<LivingEntity> husks(GameTestHelper t, int... xz) {
        List<LivingEntity> list = new ArrayList<>();
        for (int i = 0; i < xz.length; i += 2) {
            LivingEntity husk = t.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(xz[i], 2, xz[i + 1]));
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
            husk.setHealth(HEALTH);
            list.add(husk);
        }
        return list;
    }

    private static float lost(LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    private static void ready(ServerPlayer player, Spell spell, Mastery rank) {
        MagicData data = Magic.get(player).learn(spell).withRank(spell, rank.ordinal()).assign(0, Optional.of(spell)).withMana(100);
        Magic.set(player, data.withCooldown(spell, player.level().getGameTime(), 0));
    }

    /** Casts with a fresh player state: standing at the edge, looking along +z. */
    private static void cast(GameTestHelper t, ServerPlayer player, Spell spell, Mastery rank) {
        ready(player, spell, rank);
        player.moveTo(t.absoluteVec(new Vec3(8.5, 2, 2.5)), 0, 0);
        player.setYHeadRot(0);
        player.removeAllEffects();
        t.assertTrue(Magic.cast(player, 0), spell + " was not cast as " + rank);
    }

    private static void give(ServerPlayer player, Mastery rank) {
        for (Mastery.Price price : rank.prices) player.getInventory().add(new ItemStack(price.item(), price.count()));
    }

    /** Marks quests as done until there are this many. */
    static void quests(ServerPlayer player, int count) {
        Quests quests = Quests.get(player);
        for (com.veilrealms.quest.Quest q : com.veilrealms.quest.Quest.all()) if (quests.done() < count && !quests.done(q)) quests = switch (q.kind()) {
            case HUNT -> quests.withHunted(q.world(), q.count());
            case FIND -> quests.withFound(q.world());
            case WIN -> quests.withWin(q.world());
            default -> quests.withFinished(q);
        };
        Quests.set(player, quests);
    }

    /** A blow only waits for blows of the same kind by the same player. */
    @GameTest(template = "empty", batch = "blows", timeoutTicks = 200)
    public static void blows(GameTestHelper t) {
        wide(t);
        ServerPlayer one = survivor(t), two = survivor(t);
        LivingEntity husk = husks(t, 8, 8).get(0);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
        DamageSource first = one.damageSources().indirectMagic(one, one), second = two.damageSources().indirectMagic(two, two);
        Blows.spell(one, husk, Spell.FROST_NOVA);
        husk.hurt(first, 5);
        Blows.spell(one, husk, Spell.FROST_NOVA);
        husk.hurt(first, 5);
        t.assertTrue(lost(husk) == 5, "the same spell counts twice at once: " + lost(husk));
        Blows.spell(one, husk, Spell.GLACIAL_LANCE);
        husk.hurt(first, 5);
        t.assertTrue(lost(husk) == 10, "a second spell is swallowed: " + lost(husk));
        Blows.spell(two, husk, Spell.FROST_NOVA);
        husk.hurt(second, 5);
        t.assertTrue(lost(husk) == 15, "a second player is swallowed: " + lost(husk));
        // the stars of Astra's blade: on those in front, not on the one behind
        LivingEntity ahead = husks(t, 8, 7).get(0), behind = husks(t, 8, 1).get(0);
        for (LivingEntity e : List.of(ahead, behind)) e.getAttribute(Attributes.ARMOR).setBaseValue(0);
        one.moveTo(t.absoluteVec(new Vec3(8.5, 2, 3.5)), 0, 0);
        one.setYHeadRot(0);
        ItemStack blade = new ItemStack(com.veilrealms.registry.ModItems.ASTRAL_BLADE.get());
        one.setItemInHand(InteractionHand.MAIN_HAND, blade);
        blade.use(t.getLevel(), one, InteractionHand.MAIN_HAND);
        LOG.info("[VR] stars: {} ahead, {} behind", lost(ahead), lost(behind));
        t.assertTrue(lost(ahead) == 14 && lost(behind) == 0 && one.getCooldowns().isOnCooldown(blade.getItem()), "stars: " + lost(ahead) + " ahead, " + lost(behind) + " behind");
        one.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ahead.discard();
        behind.discard();
        // swords on a boss: two players at the same time
        SemiBoss boss = com.veilrealms.block.TrialStoneBlock.call(t.getLevel(), t.absolutePos(new BlockPos(16, 2, 16)), TrialWorld.OVERWORLD);
        float[] was = {0, 0};
        t.runAfterDelay(100, () -> {
            husk.discard();
            for (ServerPlayer p : new ServerPlayer[] {one, two}) p.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(20);
            was[0] = boss.getHealth();
            one.attack(boss);
            was[1] = boss.getHealth();
            two.attack(boss);
            LOG.info("[VR] blows: {} then {} then {}", was[0], was[1], boss.getHealth());
            t.assertTrue(was[1] < was[0] && boss.getHealth() < was[1], "one of two swords is swallowed: " + was[0] + " " + was[1] + " " + boss.getHealth());
            boss.discard();
            one.discard();
            two.discard();
            pass(t);
        });
    }

    // ---------------------------------------------------------------- ranks
    @GameTest(template = "empty", batch = "masteryrise", timeoutTicks = 200)
    public static void masteryRise(GameTestHelper t) {
        floorOnly(t);
        ServerPlayer player = survivor(t);
        for (Spell spell : List.of(Spell.MOON_BOLT, Spell.LIFE_BLOOM)) {
            Magic.set(player, Magic.get(player).learn(spell));
            t.assertTrue(Mastery.of(player, spell) == Mastery.NOVICE, "does not start as novice");
            for (Mastery next : Mastery.values()) {
                if (next == Mastery.NOVICE) continue;
                player.getInventory().clearContent();
                t.assertTrue(!Mastery.rise(player, spell), next + " for nothing");
                // everything but the experience
                Magic.set(player, Magic.get(player).withXp(spell, next.xp - 1));
                next.bosses(spell).forEach(b -> BossProgress.credit(player, b.type().get()));
                for (TrialWorld w : next.worlds) Quests.set(player, Quests.get(player).withTrial(spell, w));
                give(player, next);
                t.assertTrue(!Mastery.rise(player, spell), next + " without the experience");
                Magic.set(player, Magic.get(player).withXp(spell, next.xp));
                if (Quests.get(player).done() < next.quests) {
                    quests(player, next.quests - 1);
                    t.assertTrue(!Mastery.rise(player, spell), next + " with one quest too few");
                    quests(player, next.quests);
                }
                t.assertTrue(next.ready(player, spell), next + " is not ready with everything");
                // without one of its trials
                Quests all = Quests.get(player);
                Quests.set(player, all.withoutTrials(spell));
                t.assertTrue(!Mastery.rise(player, spell), next + " without its trial");
                Quests.set(player, all);
                // one piece short of every single price
                for (Mastery.Price price : next.prices) {
                    player.getInventory().clearOrCountMatchingItems(s -> s.is(price.item()), 1, player.inventoryMenu.getCraftSlots());
                    t.assertTrue(!Mastery.rise(player, spell), next + " with too little " + price.id());
                    player.getInventory().add(new ItemStack(price.item()));
                }
                player.getInventory().add(new ItemStack(Items.DIRT, 3));
                float before = Magic.cost(player, spell);
                t.assertTrue(Mastery.rise(player, spell), next + " refused");
                t.assertTrue(Mastery.of(player, spell) == next, "rank is " + Mastery.of(player, spell));
                for (Mastery.Price price : next.prices) t.assertTrue(player.getInventory().countItem(price.item()) == 0, price.id() + " was not used up");
                t.assertTrue(player.getInventory().countItem(Items.DIRT) == 3, "took something else");
                t.assertTrue(next.worlds.stream().noneMatch(w -> Quests.get(player).passed(spell, w)), "the trials count twice");
                t.assertTrue(Magic.cost(player, spell) <= before && Mastery.cooldown(player, spell) < spell.cooldown, "not cheaper as " + next);
                LOG.info("[VR] {} {}: {} mana, {} ticks, trial {} casts", spell, next, Magic.cost(player, spell), Mastery.cooldown(player, spell), next.casts(spell));
            }
            t.assertTrue(!Mastery.rise(player, spell), "rose above the highest rank");
        }
        // the boss alone is missing: a new player, everything else done
        ServerPlayer other = survivor(t);
        for (Mastery next : List.of(Mastery.APPRENTICE, Mastery.EXPERT, Mastery.MASTER, Mastery.GRANDMASTER, Mastery.SUPREME)) {
            other.getInventory().clearContent();
            Magic.set(other, Magic.get(other).withRank(Spell.MOON_BOLT, next.ordinal() - 1).withXp(Spell.MOON_BOLT, next.xp));
            for (TrialWorld w : next.worlds) Quests.set(other, Quests.get(other).withTrial(Spell.MOON_BOLT, w));
            give(other, next);
            quests(other, next.quests);
            t.assertTrue(!Mastery.rise(other, Spell.MOON_BOLT), next + " without its boss");
            // the bosses of the other spells do not count, and one final boss alone is not enough
            for (Spell s : Spell.values()) if (s != Spell.MOON_BOLT && next != Mastery.SUPREME) for (var b : next.bosses(s)) if (!next.bosses(Spell.MOON_BOLT).contains(b)) BossProgress.credit(other, b.type().get());
            if (next == Mastery.SUPREME) next.bosses(Spell.MOON_BOLT).stream().skip(1).forEach(b -> BossProgress.credit(other, b.type().get()));
            t.assertTrue(!Mastery.rise(other, Spell.MOON_BOLT), next + " with the wrong bosses");
        }
        // the final bosses are all for the last rank, every spell has bosses of its own, and the trials become more and more
        var finals = java.util.Arrays.stream(com.veilrealms.realm.Realm.values()).map(com.veilrealms.realm.Realm::finalBoss).toList();
        for (Spell a : Spell.values()) {
            t.assertTrue(Mastery.SUPREME.bosses(a).equals(finals) && finals.size() == 4, "the last rank of " + a + " wants " + Mastery.SUPREME.bosses(a));
            var own = new ArrayList<com.veilrealms.realm.Realm.Boss>();
            for (int i = 1; i < 5; i++) {
                var list = Mastery.values()[i].bosses(a);
                t.assertTrue(list.size() == 1 && com.veilrealms.realm.Realm.values()[i - 1].bosses.contains(list.get(0)) && !finals.contains(list.get(0)), a + " " + Mastery.values()[i] + " wants " + list);
                own.addAll(list);
            }
            LOG.info("[VR] {}: {}", a, own.stream().map(com.veilrealms.realm.Realm.Boss::lair).toList());
            for (Spell b : Spell.values()) if (a != b) {
                long same = java.util.stream.IntStream.range(1, 5).filter(i -> own.contains(Mastery.values()[i].bosses(b).get(0))).count();
                t.assertTrue(same <= 1, a + " and " + b + " share " + same + " bosses");
            }
        }
        for (int i = 1; i < Mastery.values().length; i++) t.assertTrue(Mastery.values()[i].worlds.size() > Mastery.values()[i - 1].worlds.size() && Mastery.values()[i].quests > Mastery.values()[i - 1].quests, "rank " + i + " has no more trials or quests than the one before");
        t.assertTrue(Mastery.SUPREME.quests < com.veilrealms.quest.Quest.all().size(), "the last rank wants more quests than there are");
        t.assertTrue(!Mastery.rise(other, Spell.GALE_LEAP), "an unknown spell rose");
        other.setGameMode(GameType.CREATIVE);
        Magic.set(other, Magic.get(other).learn(Spell.GALE_LEAP));
        t.assertTrue(Mastery.rise(other, Spell.GALE_LEAP), "creative players may try it out");
        // each rank is harder than the one before
        for (int i = 2; i < Mastery.values().length; i++) t.assertTrue(Mastery.values()[i].xp - Mastery.values()[i - 1].xp > Mastery.values()[i - 1].xp - Mastery.values()[i - 2].xp, "rank " + i + " is not harder");

        // saved, loaded, and saves from before the ranks existed
        var magic = MagicData.CODEC.encodeStart(NbtOps.INSTANCE, Magic.get(player)).getOrThrow();
        MagicData loaded = MagicData.CODEC.parse(NbtOps.INSTANCE, magic).getOrThrow();
        t.assertTrue(loaded.rank(Spell.LIFE_BLOOM) == 5 && loaded.xp(Spell.LIFE_BLOOM) == Mastery.SUPREME.xp, "ranks are lost when saving: " + magic);
        CompoundTag old = ((CompoundTag) magic).copy();
        old.remove("mastery");
        old.remove("ranks");
        MagicData before = MagicData.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        t.assertTrue(before.rank(Spell.LIFE_BLOOM) == 0 && before.known().contains(Spell.LIFE_BLOOM), "an old save does not load");
        Quests quests = Quests.get(player).withHunted(TrialWorld.END, 5).withFound(TrialWorld.SKY).withWin(TrialWorld.NETHER).withTrial(Spell.FROST_NOVA, TrialWorld.FROZEN);
        t.assertTrue(Quests.CODEC.parse(NbtOps.INSTANCE, Quests.CODEC.encodeStart(NbtOps.INSTANCE, quests).getOrThrow()).getOrThrow().equals(quests), "quests are lost when saving");
        t.assertTrue(Quests.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow().equals(Quests.NONE), "players without quests do not load");
        player.discard();
        other.discard();
        pass(t);
    }

    private static void floorOnly(GameTestHelper t) {
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) t.setBlock(x, 1, z, Blocks.STONE);
    }

    @GameTest(template = "empty", batch = "masteryxp", timeoutTicks = 200)
    public static void masteryXp(GameTestHelper t) {
        wide(t);
        ServerPlayer player = survivor(t);
        t.runAfterDelay(5, () -> {
            Spell nova = Spell.FROST_NOVA;
            cast(t, player, nova, Mastery.NOVICE);
            t.assertTrue(Magic.get(player).xp(nova) == 0, "practice against nobody");
            cast(t, player, Spell.GALE_LEAP, Mastery.NOVICE);
            t.assertTrue(Magic.get(player).xp(Spell.GALE_LEAP) == 0, "leaping about is practice");
            var cow = t.spawnWithNoFreeWill(EntityType.COW, new BlockPos(8, 2, 5));
            cast(t, player, nova, Mastery.NOVICE);
            t.assertTrue(Magic.get(player).xp(nova) == 0 && cow.getHealth() == cow.getMaxHealth(), "practice against a cow");
            husks(t, 8, 6, 9, 6);
            cast(t, player, nova, Mastery.NOVICE);
            t.assertTrue(Magic.get(player).xp(nova) == nova.cost, "one cast at two husks gave " + Magic.get(player).xp(nova));
            var boss = t.spawnWithNoFreeWill(ModEntities.ELDERTHORN.get(), new BlockPos(8, 2, 7));
            boss.setTarget(player);
            cast(t, player, nova, Mastery.NOVICE);
            t.assertTrue(Magic.get(player).xp(nova) == nova.cost * 4, "a boss is not worth three times as much: " + Magic.get(player).xp(nova));
            cast(t, player, Spell.GALE_LEAP, Mastery.NOVICE);
            t.assertTrue(Magic.get(player).xp(Spell.GALE_LEAP) == Spell.GALE_LEAP.cost * 3, "a leap in a boss fight gave " + Magic.get(player).xp(Spell.GALE_LEAP));
            player.setGameMode(GameType.CREATIVE);
            cast(t, player, nova, Mastery.NOVICE);
            t.assertTrue(Magic.get(player).xp(nova) == nova.cost * 4, "practice in creative");
            clear(t);
            player.discard();
            pass(t);
        });
    }

    /** What every spell can do more as Master and as Sorcerer Supreme. */
    @GameTest(template = "empty", batch = "masteryforms", timeoutTicks = 400)
    public static void masteryForms(GameTestHelper t) {
        wide(t);
        ServerPlayer player = survivor(t), friend = survivor(t);
        Mastery novice = Mastery.NOVICE, master = Mastery.MASTER, supreme = Mastery.SUPREME;
        AABB around = new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(40);
        List<LivingEntity> targets = new ArrayList<>();
        t.runAfterDelay(80, () -> { // new players cannot be hurt for three seconds
            // Shadow Step
            double[] far = new double[3];
            int i = 0;
            for (Mastery rank : List.of(novice, master, supreme)) {
                List<LivingEntity> close = husks(t, 10, 3);
                cast(t, player, Spell.SHADOW_STEP, rank);
                far[i++] = player.position().distanceTo(t.absoluteVec(new Vec3(8.5, 2, 2.5)));
                t.assertTrue(lost(close.get(0)) > 0 == rank.atLeast(master), "shadows as " + rank + " did " + lost(close.get(0)));
                t.assertTrue(hit(player, player.damageSources().mobAttack(close.get(0)), 10) == 0 == (rank == supreme), "untouchable as " + rank);
                close.get(0).discard();
            }
            t.assertTrue(far[1] > far[0] + 4 && far[2] > far[1] + 2, "steps " + far[0] + " " + far[1] + " " + far[2]);
            // Lunar Ward
            for (Mastery rank : List.of(novice, master, supreme)) {
                friend.removeAllEffects();
                friend.moveTo(t.absoluteVec(new Vec3(11.5, 2, 2.5)));
                cast(t, player, Spell.LUNAR_WARD, rank);
                t.assertTrue(friend.hasEffect(MobEffects.ABSORPTION) == rank.atLeast(master), "friend's ward as " + rank);
                t.assertTrue(player.getEffect(MobEffects.DAMAGE_RESISTANCE).getAmplifier() == (rank == supreme ? 1 : 0), "resistance as " + rank);
                t.assertTrue(player.getEffect(MobEffects.ABSORPTION).getAmplifier() == 1 + rank.ordinal() / 2, "absorption as " + rank);
            }
            // Glacial Lance: one in the way, one beside it, one off to the side that only a second lance reaches
            for (Mastery rank : List.of(novice, master, supreme)) {
                List<LivingEntity> h = husks(t, 8, 10, 10, 10, 13, 24);
                cast(t, player, Spell.GLACIAL_LANCE, rank);
                LOG.info("[VR] lance as {}: {} {} {}", rank, lost(h.get(0)), lost(h.get(1)), lost(h.get(2)));
                t.assertTrue(lost(h.get(0)) >= 10 && lost(h.get(1)) > 0 == rank.atLeast(master) && lost(h.get(2)) > 0 == (rank == supreme), "lance as " + rank);
                h.forEach(LivingEntity::discard);
            }
            // Frost Nova
            for (Mastery rank : List.of(novice, master, supreme)) {
                List<LivingEntity> h = husks(t, 8, 6, 8, 11, 11, 4);
                h.get(2).addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200));
                cast(t, player, Spell.FROST_NOVA, rank);
                t.assertTrue(lost(h.get(0)) > 0 && lost(h.get(1)) > 0 == rank.atLeast(master), "nova as " + rank);
                near(t, "nova against the slowed as " + rank, lost(h.get(2)) / lost(h.get(0)), rank == supreme ? 2 : 1);
                h.forEach(LivingEntity::discard);
            }
            // Chain Lightning
            for (Mastery rank : List.of(novice, master, supreme)) {
                List<LivingEntity> h = husks(t, 6, 9, 7, 9, 8, 9, 9, 9, 10, 9, 6, 11, 7, 11, 8, 11, 9, 11, 10, 11);
                cast(t, player, Spell.CHAIN_LIGHTNING, rank);
                long struck = h.stream().filter(e -> lost(e) > 0).count();
                t.assertTrue(struck == (rank.atLeast(master) ? 9 : 5), "lightning as " + rank + " struck " + struck);
                double most = h.stream().mapToDouble(MasteryTests::lost).max().orElse(0), least = h.stream().mapToDouble(MasteryTests::lost).filter(d -> d > 0).min().orElse(0);
                t.assertTrue(most - least < 0.1 == (rank == supreme), "lightning as " + rank + " from " + most + " to " + least);
                h.forEach(LivingEntity::discard);
            }
            // Gale Leap
            for (Mastery rank : List.of(novice, master, supreme)) {
                List<LivingEntity> h = husks(t, 10, 3);
                cast(t, player, Spell.GALE_LEAP, rank);
                t.assertTrue(lost(h.get(0)) > 0 == rank.atLeast(master) && player.hasEffect(MobEffects.MOVEMENT_SPEED) == (rank == supreme), "leap as " + rank);
                near(t, "leap as " + rank, player.getDeltaMovement().z, rank == supreme ? 2.1 : 1.5);
                h.get(0).discard();
            }
            // Spore Burst
            for (Mastery rank : List.of(novice, master, supreme)) {
                List<LivingEntity> h = husks(t, 8, 12, 14, 12);
                player.setHealth(10);
                cast(t, player, Spell.SPORE_BURST, rank);
                t.assertTrue(lost(h.get(0)) > 0 && lost(h.get(1)) > 0 == rank.atLeast(master), "spores as " + rank);
                t.assertTrue(h.get(0).getEffect(MobEffects.WITHER).getAmplifier() == (rank == supreme ? 2 : 1), "rot as " + rank);
                near(t, "health after spores as " + rank, player.getHealth(), rank == supreme ? 12 : 10);
                h.forEach(LivingEntity::discard);
            }
            // Life Bloom
            for (Mastery rank : List.of(novice, master, supreme)) {
                ready(player, Spell.LIFE_BLOOM, rank);
                friend.moveTo(t.absoluteVec(new Vec3(8.5, 2, 12.5)));
                player.moveTo(t.absoluteVec(new Vec3(8.5, 2, 2.5)), 0, 0);
                player.removeAllEffects();
                player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
                player.setHealth(5);
                friend.setHealth(5);
                t.assertTrue(Magic.cast(player, 0), "no bloom as " + rank);
                near(t, "bloom as " + rank, player.getHealth(), 5 + 6 * rank.power);
                t.assertTrue(player.hasEffect(MobEffects.POISON) != rank.atLeast(master) && friend.getHealth() > 5 == (rank == supreme) && player.hasEffect(MobEffects.ABSORPTION) == (rank == supreme), "bloom as " + rank);
            }
            friend.discard();
            // Moon Bolt
            for (Mastery rank : List.of(novice, master)) {
                cast(t, player, Spell.MOON_BOLT, rank);
                var bolts = t.getLevel().getEntitiesOfClass(MoonBolt.class, around);
                t.assertTrue(bolts.size() == (rank == master ? 3 : 1), bolts.size() + " bolts as " + rank);
                bolts.forEach(MoonBolt::discard);
            }
            targets.addAll(husks(t, 8, 9, 8, 11)); // the second stands behind the first: only a burst gets there
            cast(t, player, Spell.MOON_BOLT, supreme);
        });
        t.runAfterDelay(110, () -> {
            LOG.info("[VR] bolt {} burst {}", lost(targets.get(0)), lost(targets.get(1)));
            t.assertTrue(lost(targets.get(0)) >= 7 * supreme.power && lost(targets.get(1)) > 0, "the last bolt does not burst");
            clear(t);
            player.discard();
            pass(t);
        });
    }

    // ---------------------------------------------------------------- quests
    @GameTest(template = "empty", batch = "questchain", timeoutTicks = 400)
    public static void questChain(GameTestHelper t) {
        wide(t);
        ServerPlayer player = survivor(t);
        ServerLevel level = t.getLevel();
        TrialWorld world = TrialWorld.OVERWORLD;
        BlockPos stone = new BlockPos(8, 2, 8);
        t.setBlock(stone, ModBlocks.TRIAL_STONE.get());
        t.runAfterDelay(5, () -> {
            var sword = husks(t, 4, 4).get(0);
            sword.hurt(player.damageSources().playerAttack(player), 1000);
            var pig = t.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 2, 5));
            pig.hurt(player.damageSources().indirectMagic(player, player), 1000);
            t.assertTrue(Quests.get(player).hunted(world) == 0, "a sword or a pig counts for the hunt");
            use(t, player, stone, new ItemStack(world.offering(), world.price));
            t.assertTrue(semis(t).isEmpty(), "the stone answers before the hunt");
            // the first with a real spell
            var weak = husks(t, 8, 5).get(0);
            weak.setHealth(1);
            cast(t, player, Spell.FROST_NOVA, Mastery.NOVICE);
            t.assertTrue(Quests.get(player).hunted(world) == 1, "a spell does not count for the hunt");
            for (int i = 1; i < world.hunt; i++) husks(t, 4, 4).get(0).hurt(player.damageSources().indirectMagic(player, player), 1000);
            t.assertTrue(Quests.get(player).hasHunted(world) && player.getInventory().countItem(com.veilrealms.registry.ModItems.MOON_DUST.get()) == 4, "the hunt is not rewarded");
            ItemStack few = new ItemStack(world.offering(), world.price - 1), enough = new ItemStack(world.offering(), world.price + 1);
            use(t, player, stone, few);
            t.assertTrue(semis(t).isEmpty() && few.getCount() == world.price - 1, "the stone takes too little");
            use(t, player, stone, enough);
            t.assertTrue(semis(t).size() == 1 && enough.getCount() == 1, "the offering calls nothing");
            use(t, player, stone, new ItemStack(world.offering(), world.price));
            t.assertTrue(semis(t).size() == 1, "two at once");
        });
        // it has woken up by now
        t.runAfterDelay(100, () -> {
            SemiBoss boss = semis(t).get(0);
            int casts = Mastery.APPRENTICE.casts(Spell.MOON_BOLT);
            for (int i = 0; i < casts; i++) Mastery.practise(player, Spell.MOON_BOLT, 3);
            for (int i = 0; i < Mastery.APPRENTICE.casts(Spell.FROST_NOVA) - 1; i++) Mastery.practise(player, Spell.FROST_NOVA, 3);
            int before = Magic.get(player).xp(Spell.MOON_BOLT);
            boss.hurt(boss.damageSources().genericKill(), 100000);
            t.assertTrue(!boss.isAlive(), "it lives");
            Quests quests = Quests.get(player);
            t.assertTrue(quests.beaten(world) == 1 && quests.passed(Spell.MOON_BOLT, world), "the trial was not passed: " + quests);
            t.assertTrue(!quests.passed(Spell.FROST_NOVA, world), "passed with one cast too few");
            int kept = Mastery.APPRENTICE.casts(Spell.FROST_NOVA) - 1;
            t.assertTrue(quests.casts(Spell.FROST_NOVA, world) == kept && quests.casts(Spell.MOON_BOLT, world) == 0, "casts kept: " + quests);
            t.assertTrue(Quests.CODEC.parse(NbtOps.INSTANCE, Quests.CODEC.encodeStart(NbtOps.INSTANCE, quests).getOrThrow()).getOrThrow().casts(Spell.FROST_NOVA, world) == kept, "the casts are not saved");
            for (Spell s : Spell.values()) for (Mastery r : Mastery.values()) t.assertTrue(r == Mastery.NOVICE || r.casts(s) >= 3 && r.casts(s) <= 20, r + " wants " + r.casts(s) + " casts of " + s);
            t.assertTrue(player.getInventory().countItem(world.essence()) == 3, "essences: " + player.getInventory().countItem(world.essence()));
            t.assertTrue(Magic.get(player).xp(Spell.MOON_BOLT) == before + 200, "no experience for the first win");
            // everything for the first rank is there now but the amethyst, the experience and the boss of the spell
            Magic.set(player, Magic.get(player).withXp(Spell.MOON_BOLT, Mastery.APPRENTICE.xp));
            player.getInventory().add(new ItemStack(Items.AMETHYST_SHARD, 8));
            t.assertTrue(!Mastery.rise(player, Spell.MOON_BOLT), "rose without the boss of the spell");
            Mastery.APPRENTICE.bosses(Spell.MOON_BOLT).forEach(b -> BossProgress.credit(player, b.type().get()));
            t.assertTrue(!Mastery.rise(player, Spell.MOON_BOLT), "rose with two quests");
            quests(player, Mastery.APPRENTICE.quests);
            t.assertTrue(Mastery.rise(player, Spell.MOON_BOLT), "cannot rise after the quests");
            // once more: a smaller share
            SemiBoss second = com.veilrealms.block.TrialStoneBlock.call(level, t.absolutePos(stone), world);
            Mastery.practise(player, Spell.FROST_NOVA, 3); // the one that was missing
            second.hurt(second.damageSources().genericKill(), 100000);
            t.assertTrue(Quests.get(player).passed(Spell.FROST_NOVA, world) && Quests.get(player).casts(Spell.FROST_NOVA, world) == 0, "two fights do not add up: " + Quests.get(player));
            LOG.info("[VR] second win: beaten {} essences {}", Quests.get(player).beaten(world), player.getInventory().countItem(world.essence()));
            t.assertTrue(Quests.get(player).beaten(world) == 2 && player.getInventory().countItem(world.essence()) == 4, "the second win gave " + (player.getInventory().countItem(world.essence()) - 2));

            // finding a proving ground, in a real one
            ServerLevel moon = level.getServer().getLevel(TrialWorld.MOONLIT.dimension);
            BlockPos at = nearest(moon, TrialWorld.MOONLIT.site, new BlockPos(0, 60, 0));
            BlockPos real = stone(t, moon, TrialWorld.MOONLIT, at);
            ServerPlayer scout = survivor(t);
            scout.tickCount = 40;
            scout.doTick();
            t.assertTrue(Quests.get(scout).found().isEmpty(), "found where there is none");
            scout.teleportTo(moon, real.getX() + 2.5, real.getY(), real.getZ() + 0.5, 0, 0);
            scout.tickCount = 40;
            scout.doTick();
            t.assertTrue(Quests.get(scout).found().equals(List.of(TrialWorld.MOONLIT)), "found " + Quests.get(scout).found());
            t.assertTrue(scout.getInventory().countItem(TrialWorld.MOONLIT.offering()) == TrialWorld.MOONLIT.price, "no offering for the finder");
            Quests.guide(scout, TrialWorld.MOONLIT, false);
            Quests.guide(scout, TrialWorld.END, true); // elsewhere: must only say so
            scout.discard();
            player.discard();
            clear(t);
            pass(t);
        });
    }

    private static List<SemiBoss> semis(GameTestHelper t) {
        return t.getLevel().getEntitiesOfClass(SemiBoss.class, new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(40), LivingEntity::isAlive);
    }

    private static void use(GameTestHelper t, ServerPlayer player, BlockPos at, ItemStack stack) {
        BlockPos p = t.absolutePos(at);
        ItemStack held = player.getMainHandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        t.getLevel().getBlockState(p).useItemOn(stack, t.getLevel(), player, InteractionHand.MAIN_HAND, new BlockHitResult(p.getCenter(), net.minecraft.core.Direction.UP, p, false));
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
    }

    // ---------------------------------------------------------------- proving grounds
    /** The only trial stone of the ground at this place; builds the chunks around it. */
    private static BlockPos stone(GameTestHelper t, ServerLevel level, TrialWorld world, BlockPos at) {
        var type = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(world.structure());
        var start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(at), type, level.getChunk(at.getX() >> 4, at.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS));
        t.assertTrue(start != null && start.isValid(), "no valid start of " + world.site + " at " + at);
        return stone(t, level, world, start.getBoundingBox());
    }

    private static BlockPos stone(GameTestHelper t, ServerLevel level, TrialWorld world, BoundingBox box) {
        for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) level.getChunk(cx, cz);
        List<BlockPos> stones = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) if (level.getBlockState(p).is(ModBlocks.TRIAL_STONE.get())) stones.add(p.immutable());
        t.assertTrue(stones.size() == 1, stones.size() + " stones in " + world.site);
        return stones.get(0);
    }

    private static void checkGround(GameTestHelper t, ServerLevel level, TrialWorld world, BlockPos stone, BoundingBox box) {
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            if (Math.hypot(x, z) > 5) continue;
            t.assertTrue(!level.getBlockState(stone.offset(x, -1, z)).getCollisionShape(level, stone).isEmpty(), "hole in " + world.site + " at " + stone.offset(x, -1, z));
            for (int y = 1; y < 5; y++) t.assertTrue(level.getBlockState(stone.offset(x, y, z)).getCollisionShape(level, stone).isEmpty(), world.site + " is blocked at " + stone.offset(x, y, z) + " by " + level.getBlockState(stone.offset(x, y, z)));
        }
        Set<BlockPos> walk = walk(level, stone.east(), box.inflatedBy(3));
        BlockPos out = walk.stream().filter(p -> !box.isInside(p)).findFirst().orElse(null);
        LOG.info("[VR] {} stone {} exit {} steps {}", world.site, stone, out, walk.size());
        t.assertTrue(out != null, "no way into " + world.site + " at " + stone);
    }

    private static void ground(GameTestHelper t, TrialWorld world, int far) {
        ServerLevel level = t.getLevel().getServer().getLevel(world.dimension);
        for (BlockPos from : List.of(new BlockPos(far, 60, 0), new BlockPos(-far - 1500, 60, 2500))) {
            BlockPos at = nearest(level, world.site, from);
            t.assertTrue(at != null, "no " + world.site + " near " + from);
            var type = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(world.structure());
            var start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(at), type, level.getChunk(at.getX() >> 4, at.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS));
            BlockPos stone = stone(t, level, world, at);
            LOG.info("[VR] {} is {} blocks from {}", world.site, (int) Math.sqrt(stone.atY(60).distSqr(from)), from);
            checkGround(t, level, world, stone, start.getBoundingBox());
        }
        pass(t);
    }

    /** Only on the server with an ordinary overworld: the others are flat. */
    @GameTest(template = "empty", batch = "groundwild", timeoutTicks = 4000)
    public static void groundWild(GameTestHelper t) { ground(t, TrialWorld.OVERWORLD, 0); }

    @GameTest(template = "empty", batch = "groundnether", timeoutTicks = 4000)
    public static void groundNether(GameTestHelper t) {
        ground(t, TrialWorld.NETHER, 0);
    }

    @GameTest(template = "empty", batch = "groundend", timeoutTicks = 4000)
    public static void groundEnd(GameTestHelper t) {
        ground(t, TrialWorld.END, 1500);
    }

    @GameTest(template = "empty", batch = "groundmoonlit", timeoutTicks = 4000)
    public static void groundMoonlit(GameTestHelper t) {
        ground(t, TrialWorld.MOONLIT, 0);
    }

    @GameTest(template = "empty", batch = "groundfrozen", timeoutTicks = 4000)
    public static void groundFrozen(GameTestHelper t) {
        ground(t, TrialWorld.FROZEN, 0);
    }

    @GameTest(template = "empty", batch = "groundsky", timeoutTicks = 4000)
    public static void groundSky(GameTestHelper t) {
        ground(t, TrialWorld.SKY, 0);
    }

    @GameTest(template = "empty", batch = "groundfungal", timeoutTicks = 4000)
    public static void groundFungal(GameTestHelper t) {
        ground(t, TrialWorld.FUNGAL, 0);
    }

    /** This test world is flat, so the grove is built by hand, and its search for a place runs on the land of a normal world. */
    @GameTest(template = "empty", batch = "groundoverworld", timeoutTicks = 4000)
    public static void groundOverworld(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        BlockPos at = new BlockPos(800, -61, 800);
        TrialPiece piece = new TrialPiece(TrialWorld.OVERWORLD, at, 1);
        BoundingBox box = piece.getBoundingBox();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) level.getChunk(cx, cz);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), box, new ChunkPos(at), at);
        checkGround(t, level, TrialWorld.OVERWORLD, stone(t, level, TrialWorld.OVERWORLD, box), box);

        var access = level.registryAccess();
        var land = (NoiseBasedChunkGenerator) access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.NORMAL).value().createWorldDimensions().overworld();
        var random = RandomState.create(land.generatorSettings().value(), access.lookupOrThrow(Registries.NOISE), 20261228L);
        var grove = access.registryOrThrow(Registries.STRUCTURE).get(TrialWorld.OVERWORLD.structure());
        int good = 0, tries = 60;
        for (int i = 0; i < tries; i++) {
            ChunkPos chunk = new ChunkPos(i % 10 * 26 - 130, i / 10 * 26 - 78);
            var start = grove.generate(access, land, land.getBiomeSource(), random, level.getServer().getStructureManager(), 20261228L, chunk, 0, level, grove.biomes()::contains);
            if (start.isValid()) good++;
        }
        LOG.info("[VR] groves fit at {} of {} places of a normal overworld", good, tries);
        t.assertTrue(good >= tries / 6, "only " + good + " of " + tries + " places suit a grove");
        // and all three open worlds know them
        for (String set : List.of("elder_grove", "cinder_pit", "starless_ring")) t.assertTrue(access.registryOrThrow(Registries.STRUCTURE_SET).containsKey(Veilrealms.id(set)), "no structure set " + set);
        pass(t);
    }

    // ---------------------------------------------------------------- semi-bosses
    private static DamageSource magicFrom(LivingEntity boss, double side) {
        Vec3 look = Vec3.directionFromRotation(0, boss.yBodyRot);
        return new DamageSource(boss.damageSources().magic().typeHolder(), boss.position().add(look.scale(3 * side)));
    }

    private static float wound(LivingEntity boss, DamageSource source, float amount) {
        float before = boss.getHealth();
        boss.invulnerableTime = 0;
        boss.hurt(source, amount);
        return before - boss.getHealth();
    }

    /** Lets it fight through all three phases and writes down what happens. Everybody has to be dazed at some point, and take double damage then. */
    private static <T extends SemiBoss> void semi(GameTestHelper t, EntityType<T> type, BiConsumer<T, LivingEntity> prepare, SemiWatch<T> watch, List<String> wanted, Item... drops) {
        open(t);
        T boss = t.spawn(type, new BlockPos(8, 2, 5));
        LivingEntity victim = dummy(t);
        Vec3 post = victim.position();
        prepare.accept(boss, victim);
        Set<String> seen = new HashSet<>();
        int[] clock = {0};
        t.onEachTick(() -> {
            int now = clock[0]++;
            if (!boss.isAlive() || now > 1200) return;
            boss.setTarget(victim);
            keep(victim, post, 5);
            if (victim.getHealth() < victim.getMaxHealth()) seen.add("hurt");
            victim.setHealth(victim.getMaxHealth());
            for (MagicCircle c : t.getLevel().getEntities(ModEntities.MAGIC_CIRCLE.get(), c -> true)) seen.add("sign " + c.kind());
            if (now == 350) boss.setHealth(boss.getMaxHealth() * 0.6F);
            if (now == 750) boss.setHealth(boss.getMaxHealth() * 0.3F);
            if (now > 20 && boss.isDazed() && !seen.contains("dazed")) {
                float once = wound(boss, boss.damageSources().magic(), 5);
                t.assertTrue(Math.abs(once - 10) < 0.1, "dazed it takes " + once + " of 5");
                seen.add("dazed");
            } else if (!boss.isDazed() && !seen.contains("plain")) {
                float once = wound(boss, boss.damageSources().magic(), 5);
                if (Math.abs(once - 5) < 0.1) seen.add("plain");
            }
            watch.tick(boss, victim, seen);
        });
        t.runAfterDelay(1201, () -> {
            var all = new ArrayList<>(wanted);
            all.addAll(List.of("hurt", "dazed", "plain"));
            need(t, seen, all.toArray(String[]::new));
            loot(t, boss, seen, drops);
        });
    }

    private interface SemiWatch<T> {
        void tick(T boss, LivingEntity victim, Set<String> seen);
    }

    @GameTest(template = "empty", batch = "elderthorn", timeoutTicks = 1500)
    public static void elderthorn(GameTestHelper t) {
        float[] last = {0};
        semi(t, ModEntities.ELDERTHORN.get(), (b, v) -> {}, (boss, victim, seen) -> {
            var slow = victim.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if (slow != null && slow.getAmplifier() >= 4) seen.add("snared");
            if (!t.getLevel().getEntitiesOfClass(com.veilrealms.entity.IceMissile.class, boss.getBoundingBox().inflate(40)).isEmpty()) seen.add("log");
            if (last[0] > 0 && boss.getHealth() > last[0] + 1 && !boss.isDazed()) {
                seen.add("grows back");
                if (wound(boss, boss.damageSources().inFire(), 1) > 0 && boss.isDazed()) seen.add("fire stops it");
            }
            last[0] = boss.getHealth();
        }, List.of("snared", "log", "grows back", "fire stops it", "sign BURST"), Items.EMERALD);
    }

    @GameTest(template = "empty", batch = "cinderhorn", timeoutTicks = 1500)
    public static void cinderhorn(GameTestHelper t) {
        semi(t, ModEntities.CINDERHORN.get(), (b, v) -> {
            for (int x = -3; x < 19; x++) for (int y = 1; y < 8; y++) for (int z : new int[] {-3, 18}) t.getLevel().setBlock(t.absolutePos(new BlockPos(x, y, z)), Blocks.STONE.defaultBlockState(), 2);
        }, (boss, victim, seen) -> {
            if (boss.getDeltaMovement().horizontalDistance() > 0.4) seen.add("charge");
            // beside the wall it would only stomp: back to its place, as if the player had run away
            if (boss.tickCount % 160 == 0) boss.moveTo(t.absoluteVec(new Vec3(8.5, 2, 3.5)));
        }, List.of("charge", "sign LINE", "sign METEOR", "sign FIRE"), Items.GOLD_INGOT);
    }

    @GameTest(template = "empty", batch = "starless", timeoutTicks = 1500)
    public static void starless(GameTestHelper t) {
        Vec3[] last = {null};
        semi(t, ModEntities.STARLESS.get(), (b, v) -> {}, (boss, victim, seen) -> {
            if (last[0] != null && boss.position().distanceTo(last[0]) > 3) seen.add("blink");
            last[0] = boss.position();
            Vec3 to = boss.position().subtract(victim.position()).multiply(1, 0, 1);
            if (to.length() > 1.5 && victim.getDeltaMovement().dot(to.normalize()) > 0.08) seen.add("pull");
        }, List.of("blink", "pull", "sign BURST"), Items.ENDER_PEARL);
    }

    @GameTest(template = "empty", batch = "lanternkeeper", timeoutTicks = 1500)
    public static void lanternKeeper(GameTestHelper t) {
        semi(t, ModEntities.LANTERN_KEEPER.get(), (b, v) -> {}, (boss, victim, seen) -> {
            if (boss.isInvisible()) seen.add("dark");
            else if (seen.contains("dark")) seen.add("back");
            if (!t.getLevel().getEntitiesOfClass(com.veilrealms.entity.Shade.class, boss.getBoundingBox().inflate(40)).isEmpty()) seen.add("shades");
        }, List.of("dark", "back", "shades", "sign JUDGEMENT", "sign FAN"), com.veilrealms.registry.ModItems.MOON_DUST.get());
    }

    @GameTest(template = "empty", batch = "rimeclaw", timeoutTicks = 1500)
    public static void rimeclaw(GameTestHelper t) {
        float[] yaw = {0};
        semi(t, ModEntities.RIMECLAW.get(), (b, v) -> {}, (boss, victim, seen) -> {
            boolean spins = Math.abs(net.minecraft.util.Mth.wrapDegrees(boss.yBodyRot - yaw[0])) > 25;
            yaw[0] = boss.yBodyRot;
            if (spins) seen.add("spin");
            if (spins || boss.isDazed() || seen.contains("shell")) return;
            float front = wound(boss, magicFrom(boss, 1), 10), back = wound(boss, magicFrom(boss, -1), 10);
            if (front == 0 || back == 0) return;
            near(t, "through the shell", front, 3.5);
            near(t, "from behind", back, 10);
            seen.add("shell");
        }, List.of("shell", "spin", "sign FAN", "sign BURST"), com.veilrealms.registry.ModItems.MOON_DUST.get());
    }

    @GameTest(template = "empty", batch = "skylash", timeoutTicks = 1500)
    public static void skylash(GameTestHelper t) {
        semi(t, ModEntities.SKYLASH.get(), (b, v) -> {}, (boss, victim, seen) -> {
            if (boss.getY() > victim.getY() + 5) seen.add("flies");
            if (boss.isDazed() && boss.getY() < victim.getY() + 1.5) seen.add("grounded");
            else if (seen.contains("grounded") && boss.getY() > victim.getY() + 5) seen.add("up again");
        }, List.of("flies", "grounded", "up again", "sign THUNDER", "sign BURST"), com.veilrealms.registry.ModItems.MOON_DUST.get());
    }

    @GameTest(template = "empty", batch = "sporemother", timeoutTicks = 1500)
    public static void sporemother(GameTestHelper t) {
        float[] last = {0};
        semi(t, ModEntities.SPOREMOTHER.get(), (b, v) -> {}, (boss, victim, seen) -> {
            if (boss.getY() > victim.getY() + 2.5) seen.add("leap");
            if (victim.hasEffect(MobEffects.POISON)) seen.add("cloud");
            int children = t.getLevel().getEntitiesOfClass(com.veilrealms.entity.FungalMob.Sporeling.class, boss.getBoundingBox().inflate(40), LivingEntity::isAlive).size();
            if (children > 0) seen.add("children");
            if (children > 0 && last[0] > 0 && boss.getHealth() > last[0] + 2) seen.add("healed");
            last[0] = boss.getHealth();
        }, List.of("leap", "children", "healed", "cloud", "sign TOXIC", "sign BURST"), com.veilrealms.registry.ModItems.MOON_DUST.get());
    }

    /** Every spell at every rank survives the way to the client, and a crowd of victims is cut short instead of breaking it. */
    @GameTest(template = "empty", batch = "spellshow")
    public static void spellShow(GameTestHelper t) {
        List<Vec3> marks = new ArrayList<>();
        for (int i = 0; i < 50; i++) marks.add(new Vec3(i, 64.5, -i));
        for (Spell spell : Spell.values()) for (Mastery rank : Mastery.values()) for (int kind : new int[] {SpellShow.CAST, SpellShow.STRIKE, SpellShow.RISE}) {
            var buffer = io.netty.buffer.Unpooled.buffer();
            SpellShow sent = SpellShow.of(kind, spell, rank, 7, new Vec3(1, 2, 3), new Vec3(0, 0, 1), marks);
            SpellShow.CODEC.encode(buffer, sent);
            SpellShow got = SpellShow.CODEC.decode(buffer);
            t.assertTrue(got.equals(sent) && buffer.readableBytes() == 0, "lost on the way: " + sent);
            t.assertTrue(got.kind() == kind && got.spell() == spell && got.rank() == rank, "read as " + got.kind() + " " + got.spell() + " " + got.rank());
            t.assertTrue(got.marks().size() == 32, "marks " + got.marks().size());
        }
        pass(t);
    }
    /** Every quest, rank and spell form has its text. */
    @GameTest(template = "empty", batch = "masterytexts")
    public static void masteryTexts(GameTestHelper t) throws Exception {
        String names;
        try (var in = Veilrealms.class.getResourceAsStream("/assets/veilrealms/lang/en_us.json")) {
            names = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        List<String> keys = new ArrayList<>();
        for (Spell s : Spell.values()) for (String form : List.of("master", "supreme")) keys.add("spell.veilrealms." + s.getSerializedName() + "." + form);
        for (Mastery m : Mastery.values()) keys.add("mastery.veilrealms." + m.name().toLowerCase());
        for (TrialWorld w : TrialWorld.values()) {
            keys.addAll(List.of("quest.veilrealms.world." + w.getSerializedName(), "structure.veilrealms." + w.site, w.boss.get().getDescriptionId(), w.essence().getDescriptionId(), "guide.veilrealms." + w.boss.get().toShortString() + ".about", "guide.veilrealms." + w.boss.get().toShortString() + ".tip"));
            t.assertTrue(w.offering() != Items.AIR && w.essence() != Items.AIR && TrialWorld.of(w.boss.get()) == w, "broken world " + w);
            t.assertTrue(w.boss.get().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES), w.boss.get() + " is no boss");
        }
        for (Mastery m : Mastery.values()) for (Mastery.Price p : m.prices) t.assertTrue(p.item() != Items.AIR, "no item " + p.id());
        for (String key : keys) t.assertTrue(names.contains("\"" + key + "\""), "no text for " + key);
        pass(t);
    }
}