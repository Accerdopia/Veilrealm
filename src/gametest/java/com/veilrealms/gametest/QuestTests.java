package com.veilrealms.gametest;

import static com.veilrealms.gametest.VeilrealmsTests.*;

import com.mojang.logging.LogUtils;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.Traveler;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.Spell;
import com.veilrealms.quest.Quest;
import com.veilrealms.quest.Quests;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
import com.veilrealms.world.CampPiece;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/** Gathering, crafting, slaying, helping, and quests about quests; the travelers and their camps. */
@GameTestHolder(Veilrealms.MODID)
@PrefixGameTestTemplate(false)
public class QuestTests {
    private static final Logger LOG = LogUtils.getLogger();

    private static int has(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static boolean done(ServerPlayer player, TrialWorld world, String key) {
        return Quests.get(player).done(Quest.of(world, key));
    }

    /** Lays items on a crafting table in rows and takes what comes out. */
    private static void craft(GameTestHelper t, ServerPlayer player, int sets, ClickType click, String pattern, Item... items) {
        CraftingMenu menu = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(t.getLevel(), t.absolutePos(new BlockPos(8, 2, 8))));
        for (int i = 0; i < 9; i++) if (pattern.charAt(i) != ' ') menu.getSlot(i + 1).set(new ItemStack(items[pattern.charAt(i) - 'a'], sets));
        t.assertTrue(menu.getSlot(0).hasItem(), "nothing can be made of " + List.of(items));
        menu.clicked(0, 0, click, player);
        for (int i = 0; i < 9; i++) menu.getSlot(i + 1).set(ItemStack.EMPTY);
        menu.setCarried(ItemStack.EMPTY);
    }

    @GameTest(template = "empty", batch = "questgoals", timeoutTicks = 200)
    public static void questGoals(GameTestHelper t) {
        MasteryTests.wide(t);
        ServerPlayer player = survivor(t);
        TrialWorld w = TrialWorld.OVERWORLD;
        t.runAfterDelay(5, () -> {
            player.getInventory().clearContent();
            Magic.set(player, Magic.get(player).learn(Spell.MOON_BOLT));
            // gather: only with enough, only once, and the second one only after the first
            Quest gather = Quest.of(w, "gather"), more = Quest.of(w, "more");
            player.getInventory().add(new ItemStack(gather.item(), gather.count() - 1));
            player.getInventory().add(new ItemStack(more.item(), more.count()));
            t.assertTrue(!Quests.handIn(player, gather) && has(player, gather.item()) == gather.count() - 1, "handed in too little");
            t.assertTrue(!Quests.handIn(player, more) && has(player, more.item()) == more.count(), "a closed quest was finished");
            player.getInventory().add(new ItemStack(gather.item(), 2));
            int before = Magic.get(player).xp(Spell.MOON_BOLT);
            t.assertTrue(Quests.handIn(player, gather) && has(player, gather.item()) == 1, "left over: " + has(player, gather.item()));
            t.assertTrue(has(player, Items.AMETHYST_SHARD) == 4 && Magic.get(player).xp(Spell.MOON_BOLT) == before + gather.xp(), "no reward");
            player.getInventory().add(new ItemStack(gather.item(), gather.count()));
            t.assertTrue(!Quests.handIn(player, gather), "handed in twice");
            t.assertTrue(Quests.handIn(player, more), "the second one stays closed");

            // craft: at a real crafting table, one at a time and many at once
            craft(t, player, 1, ClickType.PICKUP, " a  b  c ", Items.AMETHYST_SHARD, Items.ENDER_PEARL, Items.GOLD_INGOT);
            t.assertTrue(done(player, w, "craft"), "a crafted key does not count");
            Quest cloth = Quest.of(TrialWorld.MOONLIT, "craft");
            craft(t, player, 1, ClickType.PICKUP, "ababcbaba", Items.STRING, ModItems.MOON_DUST.get(), Items.WHITE_WOOL);
            t.assertTrue(Quests.get(player).progress(cloth) == 2, "two pieces of cloth count as " + Quests.get(player).progress(cloth));
            craft(t, player, 3, ClickType.QUICK_MOVE, "ababcbaba", Items.STRING, ModItems.MOON_DUST.get(), Items.WHITE_WOOL);
            t.assertTrue(done(player, TrialWorld.MOONLIT, "craft") && Quests.get(player).progress().isEmpty(), "cloth: " + Quests.get(player));

            // slay: after the hunt, with any weapon, and only the right ones
            Quest slay = Quest.of(w, "slay");
            Runnable spider = () -> t.spawnWithNoFreeWill(EntityType.SPIDER, new BlockPos(4, 2, 5)).hurt(player.damageSources().playerAttack(player), 1000);
            spider.run();
            t.assertTrue(Quests.get(player).progress(slay) == 0, "counts before the hunt");
            Quests.set(player, Quests.get(player).withHunted(w, w.hunt));
            for (int i = 1; i < slay.count(); i++) spider.run();
            t.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 5)).hurt(player.damageSources().playerAttack(player), 1000);
            t.assertTrue(Quests.get(player).progress(slay) == slay.count() - 1 && !done(player, w, "slay"), "slain " + Quests.get(player).progress(slay));

            // saved and loaded, and saves from before there were so many
            Quests quests = Quests.get(player);
            var tag = (CompoundTag) Quests.CODEC.encodeStart(NbtOps.INSTANCE, quests).getOrThrow();
            t.assertTrue(Quests.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow().equals(quests), "lost when saving: " + tag);
            tag.remove("progress");
            tag.remove("finished");
            Quests old = Quests.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
            t.assertTrue(old.hasHunted(w) && old.done(w) == 1, "an old save: " + old);

            spider.run();
            t.assertTrue(done(player, w, "slay"), "eight spiders are not enough");
            t.assertTrue(!done(player, w, "favour") && !done(player, w, "legend"), "chains are done too early");
            // the last piece finishes three quests at once: this one, the one about three, the one about all
            Quests.set(player, Quests.get(player).withFound(w).withWin(w).withFinished(Quest.of(w, "rescue")));
            Quest bring = Quest.of(w, "bring");
            player.getInventory().add(new ItemStack(bring.item(), bring.count()));
            t.assertTrue(Quests.handIn(player, bring) && done(player, w, "favour") && done(player, w, "legend"), "the chains stay open: " + Quests.get(player));
            t.assertTrue(has(player, w.essence()) == 4 && has(player, Items.ENCHANTED_GOLDEN_APPLE) == 1, "essences " + has(player, w.essence()));
            t.assertTrue(Quests.get(player).done(w) == 11 && Quests.get(player).done() == 12, "done " + Quests.get(player).done(w) + " " + Quests.get(player).done());
            player.discard();
            clear(t);
            pass(t);
        });
    }

    /** In every world: talk, beat three waves, bring something, and be thanked. */
    @GameTest(template = "empty", batch = "questrescue", timeoutTicks = 4000)
    public static void questRescue(GameTestHelper t) {
        MasteryTests.wide(t);
        ServerPlayer player = survivor(t);
        int[] at = {-1};
        Traveler[] who = {null};
        Map<Integer, Integer> waves = new HashMap<>();
        t.onEachTick(() -> {
            if (at[0] >= TrialWorld.values().length) return;
            player.setHealth(player.getMaxHealth());
            player.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(9.5, 2, 6.5)));
            if (who[0] == null) {
                if (++at[0] >= TrialWorld.values().length) {
                    player.discard();
                    clear(t);
                    pass(t);
                    return;
                }
                player.getInventory().clearContent();
                waves.clear();
                who[0] = t.spawn(ModEntities.TRAVELER.get(), new BlockPos(8, 2, 8)).of(TrialWorld.values()[at[0]]);
                t.assertTrue(!who[0].hurt(who[0].damageSources().playerAttack(player), 50) && !who[0].hurt(who[0].damageSources().lava(), 50), "it can be hurt in peace");
                player.interactOn(who[0], InteractionHand.MAIN_HAND);
                t.assertTrue(who[0].wave() == 1 && who[0].isAfraid(), "nobody comes");
                return;
            }
            TrialWorld w = TrialWorld.values()[at[0]];
            if (who[0].wave() > 0) {
                List<Mob> foes = who[0].foes();
                waves.merge(who[0].wave(), foes.size(), Math::max);
                for (Mob foe : foes) if (foe.tickCount > 5) foe.hurt(foe.damageSources().genericKill(), 100000);
                return;
            }
            LOG.info("[VR] waves in {}: {} {}", w, waves, Quests.get(player).finished());
            t.assertTrue(waves.size() == 3 && waves.get(1) >= 3 && waves.get(2) > 0 && waves.get(3) >= 4, "waves in " + w + ": " + waves);
            t.assertTrue(done(player, w, "rescue") && !who[0].isAfraid(), "no rescue in " + w);
            for (var reward : Quest.of(w, "rescue").rewards()) t.assertTrue(has(player, reward.item()) >= reward.count(), "no " + reward.id());
            Quest bring = Quest.of(w, "bring");
            player.interactOn(who[0], InteractionHand.MAIN_HAND);
            t.assertTrue(who[0].wave() == 0 && !done(player, w, "bring"), "a gift of nothing in " + w);
            for (int i = 0; i < bring.count(); i++) player.getInventory().add(new ItemStack(bring.item()));
            player.interactOn(who[0], InteractionHand.MAIN_HAND);
            t.assertTrue(done(player, w, "bring") && has(player, bring.item()) == 0, "the gift was not taken in " + w);
            player.interactOn(who[0], InteractionHand.MAIN_HAND);
            t.assertTrue(who[0].wave() == 0, "it starts again in " + w);
            who[0].discard();
            who[0] = null;
        });
    }

    /** Nobody helps: the enemies really go for the traveler, who falls but does not die, and one can try again. */
    @GameTest(template = "empty", batch = "questsiege", timeoutTicks = 14000)
    public static void questSiege(GameTestHelper t) {
        MasteryTests.wide(t);
        ServerPlayer player = survivor(t);
        player.setGameMode(GameType.CREATIVE);
        int[] at = {-1, 0};
        Traveler[] who = {null};
        List<String> times = new ArrayList<>();
        Set<Mob> left = new HashSet<>();
        t.onEachTick(() -> {
            if (at[0] >= TrialWorld.values().length) return;
            player.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(9.5, 8, 6.5)));
            if (who[0] == null) {
                if (++at[0] >= TrialWorld.values().length) {
                    LOG.info("[VR] unprotected: {}", times);
                    player.discard();
                    clear(t);
                    pass(t);
                    return;
                }
                left.clear();
                at[1] = 0;
                who[0] = t.spawn(ModEntities.TRAVELER.get(), new BlockPos(8, 2, 8)).of(TrialWorld.values()[at[0]]);
                player.interactOn(who[0], InteractionHand.MAIN_HAND);
                return;
            }
            at[1]++;
            TrialWorld w = TrialWorld.values()[at[0]];
            t.assertTrue(who[0].isAlive(), "the traveler died in " + w);
            if (who[0].wave() > 0) {
                left.addAll(who[0].foes());
                if (at[1] == 300) LOG.info("[VR] {} after 300 ticks: health {} foes {}", w, who[0].getHealth(), who[0].foes().stream().map(f -> f.getType().toShortString() + " " + (int) f.distanceTo(who[0]) + (f.getTarget() == who[0] ? "!" : "")).toList());
                t.assertTrue(at[1] < 1700, "after 1700 ticks the traveler still has " + who[0].getHealth() + " in " + w);
                return;
            }
            times.add(w + " " + at[1]);
            t.assertTrue(at[1] > 160, "down after only " + at[1] + " ticks in " + w);
            t.assertTrue(!left.isEmpty() && left.stream().noneMatch(Mob::isAlive), "enemies stay in " + w);
            t.assertTrue(!done(player, w, "rescue"), "a rescue without a rescue in " + w);
            player.interactOn(who[0], InteractionHand.MAIN_HAND);
            t.assertTrue(who[0].wave() == 1 && who[0].getHealth() == who[0].getMaxHealth(), "no second try in " + w);
            who[0].discard();
            who[0] = null;
        });
    }

    /** Neither a peaceful world nor running away wins a siege. */
    @GameTest(template = "empty", batch = "questpeace", timeoutTicks = 600)
    public static void questPeace(GameTestHelper t) {
        MasteryTests.wide(t);
        ServerPlayer player = survivor(t);
        player.setGameMode(GameType.CREATIVE);
        player.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(9.5, 8, 6.5)));
        Traveler who = t.spawn(ModEntities.TRAVELER.get(), new BlockPos(8, 2, 8)).of(TrialWorld.OVERWORLD);
        var server = t.getLevel().getServer();
        var before = t.getLevel().getDifficulty();
        player.interactOn(who, InteractionHand.MAIN_HAND);
        t.runAfterDelay(90, () -> {
            t.assertTrue(who.wave() == 1 && who.foes().size() == 3, "wave " + who.wave() + " with " + who.foes());
            server.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        });
        t.runAfterDelay(95, () -> {
            boolean on = who.wave() > 0;
            player.interactOn(who, InteractionHand.MAIN_HAND);
            boolean again = who.wave() > 0;
            server.setDifficulty(before, true);
            t.assertTrue(!on && !again && !done(player, TrialWorld.OVERWORLD, "rescue"), "a peaceful siege: " + on + " " + again);
            player.interactOn(who, InteractionHand.MAIN_HAND);
            t.assertTrue(who.wave() == 1, "no siege after the peace");
        });
        t.runAfterDelay(190, () -> {
            t.assertTrue(who.foes().size() == 3, "foes " + who.foes());
            player.moveTo(player.getX() + 90, player.getY(), player.getZ());
        });
        t.runAfterDelay(420, () -> {
            t.assertTrue(who.isAlive() && who.wave() == 0 && who.foes().isEmpty() && !done(player, TrialWorld.OVERWORLD, "rescue"), "the siege goes on alone, wave " + who.wave());
            player.discard();
            clear(t);
            pass(t);
        });
    }

    /** Every quest has its texts, and everything it names exists. */
    @GameTest(template = "empty", batch = "questtexts")
    public static void questTexts(GameTestHelper t) throws Exception {
        String names;
        try (var in = Veilrealms.class.getResourceAsStream("/assets/veilrealms/lang/en_us.json")) {
            names = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        Set<String> keys = new HashSet<>(), ids = new HashSet<>();
        for (Quest q : Quest.all()) {
            t.assertTrue(ids.add(q.id()) && Quest.byId(q.id()).orElseThrow() == q, "two quests " + q.id());
            for (var text : List.of(q.title(), q.goal(), q.story())) if (text.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents c) {
                keys.add(c.getKey());
                for (Object arg : c.getArgs()) if (arg instanceof net.minecraft.network.chat.Component part && part.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents p && p.getKey().contains("veilrealms")) keys.add(p.getKey());
            }
            if (!q.target().isEmpty()) t.assertTrue(q.kind() == Quest.Kind.SLAY ? q.prey() != EntityType.PIG : q.item() != Items.AIR, "unknown target " + q.target());
            t.assertTrue(!q.rewards().isEmpty() && q.rewards().stream().allMatch(r -> r.item() != Items.AIR), "rewards of " + q.id());
            for (Quest before : q.before()) t.assertTrue(before != q, q.id() + " waits for itself");
        }
        t.assertTrue(ids.size() == 77, ids.size() + " quests");
        for (TrialWorld w : TrialWorld.values()) for (String line : List.of("help", "thanks", "bring", "gift")) keys.add("traveler.veilrealms." + w.getSerializedName() + "." + line);
        for (String key : keys) t.assertTrue(names.contains("\"" + key + "\""), "no text for " + key);
        LOG.info("[VR] {} quests, {} texts", ids.size(), keys.size());
        pass(t);
    }

    // ---------------------------------------------------------------- camps
    private static void checkCamp(GameTestHelper t, ServerLevel level, TrialWorld world, BoundingBox box) {
        var people = level.getEntitiesOfClass(Traveler.class, AABB.of(box));
        t.assertTrue(people.size() == 1 && people.get(0).world() == world, "in " + world.camp + " at " + box.getCenter() + ": " + people);
        Traveler who = people.get(0);
        BlockPos p = BlockPos.containing(who.getX(), who.getY() + 0.5, who.getZ()); // a path is a little lower than a whole block
        t.assertTrue(standable(level, p), "the traveler of " + world.camp + " stands badly at " + p + ": " + level.getBlockState(p) + " on " + level.getBlockState(p.below()));
        int chests = 0;
        for (BlockPos c : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) if (level.getBlockState(c).getBlock() instanceof ChestBlock) chests++;
        Set<BlockPos> walk = walk(level, p, box.inflatedBy(3));
        BlockPos out = walk.stream().filter(q -> !box.isInside(q)).findFirst().orElse(null);
        // room for a fight: most of the floor around can be walked on
        long room = walk.stream().filter(q -> Math.abs(q.getY() - p.getY()) <= 1 && q.distManhattan(p) <= 9).map(q -> q.atY(0)).distinct().count();
        LOG.info("[VR] {} traveler {} chests {} exit {} room {}", world.camp, p, chests, out, room);
        t.assertTrue(out != null && chests >= 1 && room >= 60, world.camp + ": exit " + out + " chests " + chests + " room " + room);
        t.assertTrue(level.noCollision(who), "the traveler of " + world.camp + " is stuck");
    }

    /** Checks the camps once the land around them really runs, and has run for this long. Counting ticks alone is not enough on a busy computer. */
    private static void whenAwake(GameTestHelper t, ServerLevel level, TrialWorld world, List<BoundingBox> boxes, int ticks) {
        int[] clock = {0, 0};
        t.onEachTick(() -> {
            if (clock[1] < 0) return;
            clock[0]++;
            for (BoundingBox b : boxes) for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++)
                if (!level.isPositionEntityTicking(new BlockPos(cx << 4, 64, cz << 4))) {
                    clock[1] = 0;
                    return;
                }
            if (++clock[1] < ticks) return;
            LOG.info("[VR] {}: the land was awake after {} ticks", world.camp, clock[0] - ticks);
            clock[1] = -1;
            for (BoundingBox box : boxes) checkCamp(t, level, world, box);
            pass(t);
        });
    }

    private static void camp(GameTestHelper t, TrialWorld world, int far) {
        ServerLevel level = t.getLevel().getServer().getLevel(world.dimension);
        List<BoundingBox> boxes = new ArrayList<>();
        for (BlockPos from : List.of(new BlockPos(far, 60, 0), new BlockPos(-far - 1500, 60, 2500))) {
            BlockPos at = nearest(level, world.camp, from);
            t.assertTrue(at != null, "no " + world.camp + " near " + from);
            var type = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(world.structure(true));
            var start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(at), type, level.getChunk(at.getX() >> 4, at.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS));
            t.assertTrue(start != null && start.isValid(), "no valid start of " + world.camp);
            BoundingBox box = start.getBoundingBox();
            for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) {
                level.getChunk(cx, cz);
                level.setChunkForced(cx, cz, true);
            }
            LOG.info("[VR] {} is {} blocks from {}", world.camp, (int) Math.sqrt(at.atY(60).distSqr(from)), from);
            boxes.add(box);
        }
        whenAwake(t, level, world, boxes, 200); // long enough to fall or to burn
    }

    @GameTest(template = "empty", batch = "campnether", timeoutTicks = 4000)
    public static void campNether(GameTestHelper t) { camp(t, TrialWorld.NETHER, 0); }

    @GameTest(template = "empty", batch = "campend", timeoutTicks = 4000)
    public static void campEnd(GameTestHelper t) { camp(t, TrialWorld.END, 1500); }

    @GameTest(template = "empty", batch = "campmoonlit", timeoutTicks = 4000)
    public static void campMoonlit(GameTestHelper t) { camp(t, TrialWorld.MOONLIT, 0); }

    @GameTest(template = "empty", batch = "campfrozen", timeoutTicks = 4000)
    public static void campFrozen(GameTestHelper t) { camp(t, TrialWorld.FROZEN, 0); }

    @GameTest(template = "empty", batch = "campsky", timeoutTicks = 4000)
    public static void campSky(GameTestHelper t) { camp(t, TrialWorld.SKY, 0); }

    @GameTest(template = "empty", batch = "campfungal", timeoutTicks = 4000)
    public static void campFungal(GameTestHelper t) { camp(t, TrialWorld.FUNGAL, 0); }

    /** Only on the server with an ordinary overworld. */
    @GameTest(template = "empty", batch = "campwild", timeoutTicks = 4000)
    public static void campWild(GameTestHelper t) { camp(t, TrialWorld.OVERWORLD, 0); }

    /** The test world is flat and has no structures: built by hand, in all four directions. */
    @GameTest(template = "empty", batch = "campoverworld", timeoutTicks = 4000)
    public static void campOverworld(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        List<BoundingBox> boxes = new ArrayList<>();
        for (int turn = 0; turn < 4; turn++) {
            BlockPos at = new BlockPos(1200 + turn * 80, -61, 800);
            CampPiece piece = new CampPiece(TrialWorld.OVERWORLD, at, turn);
            BoundingBox box = piece.getBoundingBox();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) level.setChunkForced(cx, cz, true);
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), box, new ChunkPos(at), at);
            boxes.add(box);
        }
        whenAwake(t, level, TrialWorld.OVERWORLD, boxes, 100);
    }
}