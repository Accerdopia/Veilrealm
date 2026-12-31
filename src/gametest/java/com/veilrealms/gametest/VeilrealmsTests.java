package com.veilrealms.gametest;

import com.mojang.logging.LogUtils;
import com.veilrealms.Veilrealms;
import com.veilrealms.block.BossAltarBlock;
import com.veilrealms.block.VeilPortalBlock;
import com.veilrealms.entity.HollowKing;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.entity.boss.CraterTrials;
import com.veilrealms.entity.boss.FallenOne;
import com.veilrealms.entity.boss.Sanctuary;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.MagicData;
import com.veilrealms.magic.Spell;
import com.veilrealms.realm.Realm;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

@GameTestHolder(Veilrealms.MODID)
@PrefixGameTestTemplate(false)
public class VeilrealmsTests {
    private static final Logger LOG = LogUtils.getLogger();

    /** Servers only announce passes to players, so the test script looks for this line. */
    static void pass(GameTestHelper t) {
        LOG.info("[VR] PASS {}", t.testInfo.getTestName());
        t.succeed();
    }

    private static ServerLevel realm(GameTestHelper t) {
        ServerLevel level = t.getLevel().getServer().getLevel(Realm.MOONLIT.dimension);
        t.assertTrue(level != null, "moonlit dimension is missing");
        return level;
    }

    @GameTest(template = "empty", batch = "world", timeoutTicks = 400)
    public static void terrain(GameTestHelper t) {
        ServerLevel level = realm(t);
        var biomes = new TreeMap<String, Integer>();
        int min = 999, max = -999, wet = 0, samples = 0;
        var gen = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        for (int x = -3000; x <= 3000; x += 150) for (int z = -3000; z <= 3000; z += 150) {
            int y = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
            min = Math.min(min, y);
            max = Math.max(max, y);
            samples++;
            if (y <= level.getSeaLevel()) wet++;
            String b = gen.getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, random.sampler()).unwrapKey().orElseThrow().location().getPath();
            biomes.merge(b, 1, Integer::sum);
        }
        LOG.info("[VR] height {}..{} underwater {}% biomes {}", min, max, wet * 100 / samples, biomes);
        t.assertTrue(biomes.size() == 3, "expected all three biomes, got " + biomes);

        var found = new TreeMap<String, Integer>();
        for (int cx = 0; cx < 6; cx++) for (int cz = 0; cz < 6; cz++) {
            var chunk = level.getChunk(cx, cz);
            for (BlockPos p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), -60, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), 180, chunk.getPos().getMaxBlockZ())) {
                var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(p).getBlock());
                if (id.getNamespace().equals(Veilrealms.MODID)) found.merge(id.getPath(), 1, Integer::sum);
            }
        }
        LOG.info("[VR] blocks in 6x6 chunks {}", found);
        for (String s : List.of("moonstone", "lunar_dirt", "lunar_grass", "moonsilver_ore")) t.assertTrue(found.containsKey(s), "no " + s + " generated");
        pass(t);
    }

    @GameTest(template = "empty", batch = "crypt", timeoutTicks = 2000)
    public static void crypts(GameTestHelper t) {
        ServerLevel level = realm(t);
        Set<BlockPos> tested = new HashSet<>();
        for (BlockPos from : List.of(new BlockPos(0, 60, 0), new BlockPos(3000, 60, 0), new BlockPos(0, 60, 3000), new BlockPos(-3000, 60, -3000), new BlockPos(5000, 60, 5000))) {
            BlockPos at = nearest(level, "hollow_crypt", from);
            t.assertTrue(at != null, "no crypt near " + from);
            if (tested.add(at)) checkCrypt(t, level, at);
        }
        LOG.info("[VR] {} crypts checked", tested.size());
        pass(t);
    }

    /** The middle of the boss's own map, which lies beside its fortress. */
    private static BlockPos arena(ServerLevel level, String structure) {
        BlockPos found = nearest(level, structure, new BlockPos(0, 60, 0));
        Structure type = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(Veilrealms.id(structure));
        StructureStart start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(found), type, level.getChunk(found.getX() >> 4, found.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS));
        return start.getPieces().get(0).getBoundingBox().getCenter();
    }

    /** The Veil Map: use opens and closes it, sneaking changes the zoom, only one is open, and it knows the lair that is near but no lair far away. */
    @GameTest(template = "empty", batch = "veilmap", timeoutTicks = 4000)
    public static void veilMap(GameTestHelper t) {
        ServerPlayer player = survivor(t);
        ItemStack first = new ItemStack(ModItems.VEIL_MAP.get()), second = new ItemStack(ModItems.VEIL_MAP.get());
        player.getInventory().setItem(20, second);
        player.setItemInHand(InteractionHand.MAIN_HAND, first);
        t.assertTrue(!com.veilrealms.item.VeilMapItem.shown(player).open(), "open before it was used");
        first.use(t.getLevel(), player, InteractionHand.MAIN_HAND);
        int zoom = com.veilrealms.item.VeilMapItem.shown(player).zoom();
        t.assertTrue(com.veilrealms.item.VeilMapItem.shown(player).open(), "does not open");
        player.setShiftKeyDown(true);
        first.use(t.getLevel(), player, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
        var view = com.veilrealms.item.VeilMapItem.shown(player);
        t.assertTrue(view.open() && view.zoom() == (zoom + 1) % 3, "zoom " + view);
        ItemStack copy = ItemStack.parseOptional(t.getLevel().registryAccess(), (net.minecraft.nbt.CompoundTag) first.save(t.getLevel().registryAccess()));
        t.assertTrue(com.veilrealms.item.VeilMapItem.view(copy).equals(view), "forgets its zoom when it is saved");
        player.setItemInHand(InteractionHand.MAIN_HAND, second);
        player.getInventory().setItem(20, first);
        second.use(t.getLevel(), player, InteractionHand.MAIN_HAND);
        t.assertTrue(com.veilrealms.item.VeilMapItem.view(second).open() && !com.veilrealms.item.VeilMapItem.view(first).open(), "two maps are open");
        second.use(t.getLevel(), player, InteractionHand.MAIN_HAND);
        t.assertTrue(!com.veilrealms.item.VeilMapItem.shown(player).open(), "does not close");

        ServerLevel level = realm(t);
        BlockPos hall = arena(level, "howling_den");
        level.getChunk(hall);
        var marks = com.veilrealms.map.MapMarks.near(level, hall);
        t.assertTrue(marks.stream().anyMatch(m -> m.place().equals("howling_den") && Math.abs(m.x() - hall.getX()) < 2 && Math.abs(m.z() - hall.getZ()) < 2), "the den at " + hall + " is not on the map: " + marks);
        t.assertTrue(marks.stream().allMatch(m -> Math.abs(m.x() - hall.getX()) < 400 && Math.abs(m.z() - hall.getZ()) < 400), "marks from far away: " + marks);
        pass(t);
    }
    static BlockPos nearest(ServerLevel level, String structure, BlockPos from) {
        var holder = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, Veilrealms.id(structure)));
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(holder), from, 100, false);
        return found == null ? null : found.getFirst();
    }

    /** Every lair can be found, has one altar with room to fight around it, and a player can walk there from outside. */
    private static void lair(GameTestHelper t, int index) {
        lair(t, realm(t), Realm.MOONLIT.bosses.get(index).lair());
    }

    private static void lair(GameTestHelper t, ServerLevel level, String lair) {
        for (BlockPos from : List.of(new BlockPos(0, 60, 0), new BlockPos(4000, 60, -4000), new BlockPos(-6000, 60, 2500))) {
            BlockPos at = nearest(level, lair, from);
            t.assertTrue(at != null, "no " + lair + " near " + from);
            checkLair(t, level, lair, at);
        }
        pass(t);
    }

    @GameTest(template = "empty", batch = "lairden", timeoutTicks = 4000)
    public static void lairDen(GameTestHelper t) {
        lair(t, 0);
    }

    @GameTest(template = "empty", batch = "lairsilk", timeoutTicks = 4000)
    public static void lairSilk(GameTestHelper t) {
        lair(t, 1);
    }

    @GameTest(template = "empty", batch = "lairhalls", timeoutTicks = 4000)
    public static void lairHalls(GameTestHelper t) {
        lair(t, 2);
    }

    @GameTest(template = "empty", batch = "laircastle", timeoutTicks = 4000)
    public static void lairCastle(GameTestHelper t) {
        lair(t, 3);
    }

    private static void checkLair(GameTestHelper t, ServerLevel level, String lair, BlockPos at) {
        long began = System.currentTimeMillis();
        Structure type = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(Veilrealms.id(lair));
        StructureStart start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(at), type, level.getChunk(at.getX() >> 4, at.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS));
        t.assertTrue(start != null && start.isValid(), "no valid start of " + lair + " at " + at);
        BoundingBox box = start.getBoundingBox();
        for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) level.getChunk(cx, cz);
        List<BlockPos> altars = new ArrayList<>(), chests = new ArrayList<>();
        int spawners = 0;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = level.getBlockState(p);
            if (state.getBlock() instanceof BossAltarBlock) altars.add(p.immutable());
            if (state.is(Blocks.SPAWNER)) spawners++;
            if (state.is(Blocks.CHEST) && level.getBlockEntity(p) instanceof ChestBlockEntity chest && chest.saveWithoutMetadata(level.registryAccess()).getString("LootTable").startsWith("veilrealms:")) chests.add(p.immutable());
        }
        t.assertTrue(altars.size() == 1, altars.size() + " altars in " + lair + " at " + at);
        BlockPos altar = altars.get(0);
        if (lair.equals("ember_keep")) t.assertTrue(altar.getY() == -30, "Jenivia waits at " + altar + " and not at y -30");
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            if (Math.hypot(x, z) > 7) continue;
            t.assertTrue(!level.getBlockState(altar.offset(x, -1, z)).getCollisionShape(level, altar).isEmpty(), "hole in the floor of " + lair + " at " + altar.offset(x, -1, z));
            for (int y = 0; y < 5; y++) if (x != 0 || z != 0) t.assertTrue(level.getBlockState(altar.offset(x, y, z)).getCollisionShape(level, altar).isEmpty(), lair + " is blocked at " + altar.offset(x, y, z) + " by " + level.getBlockState(altar.offset(x, y, z)));
        }
        if (start.getPieces().stream().anyMatch(p -> p instanceof com.veilrealms.world.FortPiece)) fort(t, level, lair, start, altar);
        // the steps of the walk are at most one block up, so a way out is also a way in
        Set<BlockPos> walk = walk(level, altar.east(), box.inflatedBy(3));
        BlockPos out = walk.stream().filter(p -> start.getPieces().stream().noneMatch(piece -> piece.getBoundingBox().isInside(p))).findFirst().orElse(null);
        long lost = chests.stream().filter(p -> !near(walk, p)).count();
        LOG.info("[VR] {} altar {} box {}x{}x{} pieces {} chests {} (unreachable {}) spawners {} exit {} in {} ms", lair, altar, box.getXSpan(), box.getYSpan(), box.getZSpan(), start.getPieces().size(), chests.size(), lost, spawners, out, System.currentTimeMillis() - began);
        t.assertTrue(out != null, "no way between the altar of " + lair + " at " + altar + " and the outside; highest step " + walk.stream().max(java.util.Comparator.comparingInt(BlockPos::getY)).orElse(null) + " box " + box);
        for (BlockPos p : chests) if (!near(walk, p)) for (var piece : start.getPieces()) if (piece.getBoundingBox().isInside(p)) LOG.info("[VR] lost chest {} in {} {}", p, piece.getBoundingBox(), piece.createTag(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext.fromLevel(level)));
        t.assertTrue(chests.size() >= 3 && lost == 0, lost + " of " + chests.size() + " chests cannot be reached in " + lair + " at " + altar);
    }

    /** One can walk from the road through the whole fortress into the arena, past all three wards, without leaving it. */
    private static void fort(GameTestHelper t, ServerLevel level, String lair, StructureStart start, BlockPos altar) {
        var fort = start.getPieces().stream().filter(p -> p instanceof com.veilrealms.world.FortPiece).findFirst().orElseThrow();
        var tag = fort.createTag(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext.fromLevel(level));
        BlockPos origin = new BlockPos(tag.getInt("OX"), tag.getInt("OY"), tag.getInt("OZ"));
        int turn = tag.getInt("Turn");
        java.util.function.BiFunction<Integer, Integer, BlockPos> at = (x, z) -> origin.offset(turn == 0 ? x : turn == 1 ? -z : turn == 2 ? -x : z, 1, turn == 0 ? z : turn == 1 ? x : turn == 2 ? -z : -x);
        var wards = com.veilrealms.world.Wards.all(level, altar);
        t.assertTrue(wards.size() == 3, lair + " has the wards " + wards);
        for (BlockPos w : wards) t.assertTrue(level.getBlockState(w).is(ModBlocks.WARD_STONE.get()), "no ward at " + w + " of " + lair + " but " + level.getBlockState(w));
        t.assertTrue(com.veilrealms.world.Wards.standing(level, altar).size() == 3, "not all wards of " + lair + " stand");
        // only what belongs to it: from the deepest crypt to the highest floor
        BlockPos gate = at.apply(57, 0), arena = at.apply(-2, 0);
        BoundingBox inside = BoundingBox.fromCorners(at.apply(-2, -29).below(13), at.apply(57, 29).above(27));
        t.assertTrue(standable(level, gate), "the gate of " + lair + " is blocked at " + gate);
        Set<BlockPos> way = walk(level, gate, inside);
        if (!way.contains(arena)) { // a map of the places one can get to, with their heights, and of what lies beside them
            for (int z = -29; z <= 29; z++) {
                StringBuilder row = new StringBuilder();
                for (int x = 0; x < 58; x++) {
                    BlockPos c = at.apply(x, z);
                    int found = 99;
                    for (int y = -12; y <= 27; y++) if (way.contains(c.above(y))) found = Math.min(found, y);
                    row.append(found == 99 ? "." : Integer.toString(Math.floorMod(found, 36), 36));
                }
                LOG.info("[VR] map {} {}", String.format("%3d", z), row);
            }
        }
        t.assertTrue(way.contains(arena), "no way through the fortress of " + lair + " from " + gate + " to " + arena + " turn " + turn + ", " + way.size() + " places");
        for (BlockPos w : wards) t.assertTrue(way.stream().anyMatch(p -> p.distManhattan(w.below(2)) <= 5), "nobody can walk to the ward " + w + " of " + lair);
        var steps = new HashMap<BlockPos, Integer>(java.util.Map.of(gate, 0));
        var queue = new ArrayDeque<BlockPos>(steps.keySet());
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.Plane.HORIZONTAL) for (int dy = -1; dy <= 1; dy++) {
                BlockPos q = p.relative(d).above(dy);
                if (way.contains(q) && steps.putIfAbsent(q, steps.get(p) + 1) == null) queue.add(q);
            }
        }
        int length = steps.getOrDefault(arena, -1);
        LOG.info("[VR] fort of {} at {} turn {}: way {} blocks, places {}", lair, origin, turn, length, way.size());
        t.assertTrue(length >= 57, "the way through " + lair + " is only " + length + " blocks long");
        int far = 0;
        for (BlockPos w : wards) {
            int to = steps.entrySet().stream().filter(e -> e.getKey().distManhattan(w.below(2)) <= 5).mapToInt(java.util.Map.Entry::getValue).min().orElse(-1);
            LOG.info("[VR] ward of {} at {}: {} blocks from the gate", lair, w.subtract(origin), to);
            far = Math.max(far, to);
        }
        t.assertTrue(far >= 45, "all wards of " + lair + " are close to the gate");
    }

    @GameTest(template = "empty", batch = "guardsfrozen", timeoutTicks = 120000)
    public static void guardsFrozen(GameTestHelper t) { guards(t, frozen(t), "frozen_canopy", "rime_sanctum", "yeti_hollow", "bloodfrost_graves", "ember_keep"); }

    @GameTest(template = "empty", batch = "guardssky", timeoutTicks = 120000)
    public static void guardsSky(GameTestHelper t) { guards(t, sky(t), "tempest_coven", "inferno_crater", "storm_roost", "fallen_cathedral", "rift_temple"); }

    @GameTest(template = "empty", batch = "guardsfungal", timeoutTicks = 120000)
    public static void guardsFungal(GameTestHelper t) { guards(t, fungal(t), "phantom_theatre", "abyssal_mire", "serpent_sanctum", "forsaken_citadel", "blighted_crown"); }

    /** Left alone for fifteen seconds, the guards of every map are still there: not in a wall, not in lava, and no keeper is dead or gone. */
    private static void guards(GameTestHelper t, ServerLevel level, String... lairs) {
        int[] state = {0, 0};
        List<String> wrong = new ArrayList<>();
        BoundingBox[] box = {null};
        List<BlockPos> wards = new ArrayList<>();
        Set<java.util.UUID> seen = new HashSet<>();
        Set<String> late = new HashSet<>();
        t.onEachTick(() -> {
            if (state[0] >= lairs.length) return;
            String lair = lairs[state[0]];
            if (state[1]++ == 0) {
                BlockPos found = nearest(level, lair, new BlockPos(0, 60, 0));
                Structure type = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(Veilrealms.id(lair));
                StructureStart start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(found), type, level.getChunk(found.getX() >> 4, found.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS));
                box[0] = start.getBoundingBox();
                net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(box[0].minX() >> 4, box[0].minZ() >> 4), new net.minecraft.world.level.ChunkPos(box[0].maxX() >> 4, box[0].maxZ() >> 4)).forEach(c -> level.setChunkForced(c.x, c.z, true));
                wards.clear();
                wards.addAll(com.veilrealms.world.Wards.all(level, start.getPieces().get(start.getPieces().size() - 1).getBoundingBox().getCenter()));
            }
            // on a busy computer the creatures of a chunk come later than its blocks
            if (state[1] < 60 && net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(box[0].minX() >> 4, box[0].minZ() >> 4), new net.minecraft.world.level.ChunkPos(box[0].maxX() >> 4, box[0].maxZ() >> 4)).anyMatch(c -> !level.areEntitiesLoaded(c.toLong()))) {
                state[1] = 1;
                if (late.add(lair)) LOG.info("[VR] waiting for the creatures of {}", lair);
            }
            if (state[1] < 60) { // as soon as they are there, before they can free themselves
                for (var m : level.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, net.minecraft.world.phys.AABB.of(box[0]).inflate(8), m -> m.isPersistenceRequired())) {
                    if (!seen.add(m.getUUID()) || level.noBlockCollision(m, m.getBoundingBox().deflate(0.1))) continue;
                    LOG.info("[VR] stuck in {}: {} {} keeper {} in {}", lair, m.getType().toShortString(), m.position(), m.hasCustomName(), BlockPos.betweenClosedStream(m.getBoundingBox()).filter(p -> !level.getBlockState(p).getCollisionShape(level, p).isEmpty()).map(p -> p.immutable() + " " + level.getBlockState(p) + " below " + level.getBlockState(p.below())).toList());
                    if (!wrong.contains(lair)) wrong.add(lair);
                }
            }
            if (state[1] < 300) return;
            var mobs = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, net.minecraft.world.phys.AABB.of(box[0]).inflate(8, 80, 8), m -> m.isPersistenceRequired());
            var walled = mobs.stream().filter(m -> m.isInWall() || m.isInLava() && !m.fireImmune()).map(m -> m.getType().toShortString() + " " + m.blockPosition()).toList();
            var fallen = mobs.stream().filter(m -> m.getY() < box[0].minY() - 3).map(m -> m.getType().toShortString() + " " + m.blockPosition()).toList();
            List<String> lost = new ArrayList<>();
            for (BlockPos w : wards) {
                var keeper = mobs.stream().filter(m -> com.veilrealms.block.WardStoneBlock.isKeeper(m, w)).findFirst().orElse(null);
                if (keeper == null) lost.add(w + " " + level.getBlockState(w));
                else if (keeper.getHealth() < keeper.getMaxHealth() * 0.9F || Math.abs(keeper.getY() - w.getY()) > 6) lost.add(w + " hurt or fallen: " + keeper.getHealth() + " at " + keeper.blockPosition());
            }
            LOG.info("[VR] guards of {}: {} seen at once, {} monsters, wards {}, in walls {}, fallen {}, keepers lost {}, burning {}", lair, seen.size(), mobs.size(), wards.size(), walled, fallen, lost, mobs.stream().filter(m -> m.isOnFire() && !m.fireImmune()).map(m -> m.getType().toShortString()).toList());
            if (seen.size() < 20 || mobs.size() < 20 || wards.size() != 3 || !walled.isEmpty() || !fallen.isEmpty() || !lost.isEmpty()) wrong.add(lair);
            net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(box[0].minX() >> 4, box[0].minZ() >> 4), new net.minecraft.world.level.ChunkPos(box[0].maxX() >> 4, box[0].maxZ() >> 4)).forEach(c -> level.setChunkForced(c.x, c.z, false));
            seen.clear();
            state[0]++;
            state[1] = 0;
            if (state[0] < lairs.length) return;
            t.assertTrue(wrong.isEmpty(), "something is wrong with the guards of " + wrong);
            pass(t);
        });
    }

    /** The altar sleeps until every keeper is dead; a lost keeper comes back when the ward is touched. */
    @GameTest(template = "empty", batch = "wards", timeoutTicks = 1200)
    public static void wardsAndKeepers(GameTestHelper t) {
        ServerLevel level = fungal(t);
        BlockPos found = nearest(level, "forsaken_citadel", new BlockPos(0, 60, 0));
        Structure type = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(Veilrealms.id("forsaken_citadel"));
        StructureStart start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(found), type, level.getChunk(found.getX() >> 4, found.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS));
        BoundingBox box = start.getBoundingBox();
        var chunks = net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(box.minX() >> 4, box.minZ() >> 4), new net.minecraft.world.level.ChunkPos(box.maxX() >> 4, box.maxZ() >> 4)).toList();
        BlockPos altar = null;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.minY() + 50, box.maxZ())) if (level.getBlockState(p).is(ModBlocks.FORSAKEN_ALTAR.get())) altar = p.immutable();
        BlockPos home = altar;
        t.assertTrue(home != null, "no altar");
        for (var c : chunks) level.setChunkForced(c.x, c.z, true);
        var wards = com.veilrealms.world.Wards.all(level, home);
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        for (var boss : List.of(ModEntities.MAGICIAN.get(), ModEntities.SHADOW_SHARK.get(), ModEntities.HYDRA.get())) com.veilrealms.entity.boss.BossProgress.credit(player, boss);
        java.util.function.Consumer<BlockPos> touch = p -> level.getBlockState(p).useWithoutItem(level, player, new net.minecraft.world.phys.BlockHitResult(p.getCenter(), Direction.UP, p, false));
        java.util.function.Function<BlockPos, List<net.minecraft.world.entity.Mob>> keepers = w -> level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(w).inflate(60), m -> com.veilrealms.block.WardStoneBlock.isKeeper(m, w));
        java.util.function.Predicate<BlockPos> broken = w -> level.getBlockState(w).getValue(com.veilrealms.block.WardStoneBlock.BROKEN);
        int[] clock = {0};
        t.onEachTick(() -> {
            clock[0]++;
            if (clock[0] == 60) {
                var guards = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, net.minecraft.world.phys.AABB.of(box));
                LOG.info("[VR] {} monsters in the citadel, keepers {}", guards.size(), wards.stream().map(w -> keepers.apply(w).stream().map(k -> k.getType().toShortString() + " " + k.getMaxHealth()).toList()).toList());
                t.assertTrue(guards.size() >= 20, "only " + guards.size() + " monsters");
                for (BlockPos w : wards) t.assertTrue(keepers.apply(w).size() == 1 && keepers.apply(w).get(0).getMaxHealth() >= 100, "keepers of " + w + ": " + keepers.apply(w));
                touch.accept(home);
                t.assertTrue(!level.getBlockState(home).getValue(BossAltarBlock.SPENT), "the altar wakes although all wards stand");
                keepers.apply(wards.get(0)).get(0).kill();
                t.assertTrue(broken.test(wards.get(0)) && com.veilrealms.world.Wards.standing(level, home).size() == 2, "the ward does not break with its keeper, or others break as well");
                keepers.apply(wards.get(1)).get(0).discard(); // lost without dying
                t.assertTrue(!broken.test(wards.get(1)), "a lost keeper broke the ward");
                BlockPos w = wards.get(1);
                player.teleportTo(level, w.getX() + 0.5, w.getY() - 2, w.getZ() + 4.5, 0, 0);
                touch.accept(w);
            }
            if (clock[0] == 66) {
                t.assertTrue(keepers.apply(wards.get(1)).size() == 1, "no new keeper came");
                for (int i = 1; i < 3; i++) keepers.apply(wards.get(i)).get(0).kill();
                t.assertTrue(com.veilrealms.world.Wards.standing(level, home).isEmpty(), "a ward still stands");
                touch.accept(home);
                t.assertTrue(level.getBlockState(home).getValue(BossAltarBlock.SPENT), "the altar does not wake");
                level.getEntitiesOfClass(com.veilrealms.entity.boss.RealmBoss.class, new net.minecraft.world.phys.AABB(home).inflate(30)).forEach(net.minecraft.world.entity.Entity::discard);
                player.discard();
                for (var c : chunks) level.setChunkForced(c.x, c.z, false);
                pass(t);
            }
        });
    }

    // ---------------------------------------------------------------- 0.6.0: the Frozen Underworld
    private static ServerLevel frozen(GameTestHelper t) {
        ServerLevel level = t.getLevel().getServer().getLevel(Realm.FROZEN.dimension);
        t.assertTrue(level != null, "frozen dimension is missing");
        return level;
    }

    /** An open cavern with a closed roof, all four biomes, and everything that should grow in it. */
    @GameTest(template = "empty", batch = "frozenworld", timeoutTicks = 2000)
    public static void frozenTerrain(GameTestHelper t) {
        ServerLevel level = frozen(t);
        var gen = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        var biomes = new TreeMap<String, Integer>();
        var homes = new TreeMap<String, BlockPos>();
        int pillars = 0, lakes = 0, samples = 0, min = 999, max = 0, lowRoof = 999;
        for (int x = -2400; x <= 2400; x += 80) for (int z = -2400; z <= 2400; z += 80) {
            samples++;
            var column = gen.getBaseColumn(x, z, level, random);
            t.assertTrue(!column.getBlock(250).isAir() && !column.getBlock(2).isAir() && !column.getBlock(-20).isAir(), "the cavern is open at " + x + " " + z);
            String b = gen.getBiomeSource().getNoiseBiome(x >> 2, 60 >> 2, z >> 2, random.sampler()).unwrapKey().orElseThrow().location().getPath();
            biomes.merge(b, 1, Integer::sum);
            if (!column.getBlock(106).isAir()) { pillars++; continue; }
            int y = 106, top = 106;
            while (column.getBlock(y).isAir()) y--;
            while (column.getBlock(top).isAir()) top++;
            min = Math.min(min, y);
            max = Math.max(max, y);
            lowRoof = Math.min(lowRoof, top);
            if (column.getBlock(y).is(Blocks.PACKED_ICE)) lakes++;
            homes.putIfAbsent(b, new BlockPos(x, y, z));
        }
        LOG.info("[VR] cavern floor {}..{} lowest roof {} pillars {}% lakes {}% biomes {}", min, max, lowRoof, pillars * 100 / samples, lakes * 100 / samples, biomes);
        t.assertTrue(biomes.size() == 4, "expected all four biomes, got " + biomes);
        t.assertTrue(pillars * 100 / samples >= 2 && pillars * 100 / samples <= 30, "pillars fill " + pillars * 100 / samples + "%");

        for (var home : homes.entrySet()) {
            var found = new TreeMap<String, Integer>();
            for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) {
                var chunk = level.getChunk((home.getValue().getX() >> 4) + cx, (home.getValue().getZ() >> 4) + cz);
                for (BlockPos p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), 0, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), 200, chunk.getPos().getMaxBlockZ())) {
                    var state = chunk.getBlockState(p);
                    if (!state.isAir()) found.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), 1, Integer::sum);
                }
            }
            LOG.info("[VR] {} at {}: {}", home.getKey(), home.getValue(), found);
            List<String> wanted = new ArrayList<>(List.of("rimestone", "rimestone_frostite_ore", "frostglow", "iron_ore"));
            wanted.addAll(switch (home.getKey()) {
                case "frostpine_hollow" -> List.of("frostmoss", "permafrost", "frostpine_log", "frostpine_leaves", "rime_fern");
                case "glacier_fields" -> List.of("snow_block", "packed_ice");
                case "soul_barrens" -> List.of("soul_soil");
                default -> List.of("calcite");
            });
            for (String s : wanted) t.assertTrue(found.containsKey(s), "no " + s + " in " + home.getKey());
        }
        pass(t);
    }

    @GameTest(template = "empty", batch = "lairkeep", timeoutTicks = 4000)
    public static void lairKeep(GameTestHelper t) {
        lair(t, frozen(t), "ember_keep");
    }

    /** Towers and camps: their chests have loot and can be reached from outside. */
    @GameTest(template = "empty", batch = "frozenruins", timeoutTicks = 4000)
    public static void frozenRuins(GameTestHelper t) {
        ServerLevel level = frozen(t);
        for (String name : List.of("rime_tower", "giant_camp")) for (BlockPos from : List.of(new BlockPos(0, 60, 0), new BlockPos(2500, 60, -2500), new BlockPos(-4000, 60, 1500))) {
            BlockPos at = nearest(level, name, from);
            t.assertTrue(at != null, "no " + name + " near " + from);
            Structure type = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(Veilrealms.id(name));
            StructureStart start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(at), type, level.getChunk(at.getX() >> 4, at.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS));
            BoundingBox box = start.getBoundingBox();
            for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) level.getChunk(cx, cz);
            List<BlockPos> chests = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (level.getBlockEntity(p) instanceof ChestBlockEntity chest && chest.saveWithoutMetadata(level.registryAccess()).getString("LootTable").startsWith("veilrealms:chests/frozen_")) chests.add(p.immutable());
            }
            int distance = (int) Math.sqrt(from.atY(0).distSqr(at.atY(0)));
            t.assertTrue(chests.size() == (name.equals("rime_tower") ? 3 : 2), chests.size() + " chests in " + name + " at " + at);
            BlockPos first = chests.get(0);
            BlockPos beside = null;
            for (Direction d : Direction.Plane.HORIZONTAL) if (standable(level, first.relative(d))) beside = first.relative(d);
            t.assertTrue(beside != null, "no place in front of the chest at " + first);
            Set<BlockPos> walk = walk(level, beside, box.inflatedBy(2));
            long lost = chests.stream().filter(p -> !near(walk, p)).count();
            boolean out = walk.stream().anyMatch(p -> !box.isInside(p));
            LOG.info("[VR] {} at {}, {} blocks away, unreachable chests {}, way out {}", name, at, distance, lost, out);
            t.assertTrue(lost == 0 && out, name + " at " + at + ": unreachable chests " + lost + ", way out " + out);
        }
        pass(t);
    }

    /** The realm has a roof: the portal must open on the ground of the cavern, not on top of the world. */
    @GameTest(template = "empty", batch = "frozenportal", timeoutTicks = 400)
    public static void frozenPortal(GameTestHelper t) {
        ServerLevel over = t.getLevel(), level = frozen(t);
        var block = (VeilPortalBlock) ModBlocks.FROZEN_PORTAL.get();
        var pig = t.spawn(EntityType.PIG, 6, 4, 2);
        for (int i = 0; i < 6; i++) {
            BlockPos from = new BlockPos(i * 300 - 700, 64, 500 - i * 170);
            DimensionTransition go = block.getPortalDestination(over, pig, from);
            BlockPos arrive = BlockPos.containing(go.pos()).below();
            LOG.info("[VR] frozen portal for {} opens at {}", from, arrive);
            t.assertTrue(go.newLevel() == level && level.getBlockState(arrive).is(block), "no return portal at " + arrive);
            t.assertTrue(arrive.getY() < 130, "the portal is above the cavern: " + arrive);
            for (int y = 1; y <= 4; y++) t.assertTrue(level.getBlockState(arrive.above(y)).isAir(), "no room above the portal at " + arrive);
            t.assertTrue(block.getPortalDestination(over, pig, from).pos().distanceTo(go.pos()) < 2, "second trip built another portal"); // any of its four blocks
        }
        pig.discard();
        pass(t);
    }

    /** The three creatures fight, their victims freeze, and Jenivia's altar wakes her. */
    @GameTest(template = "empty", batch = "frozenmobs", timeoutTicks = 600)
    public static void frozenMobs(GameTestHelper t) {
        open(t);
        Set<String> seen = new java.util.TreeSet<>();
        var types = List.of(ModEntities.RIMEBOUND.get(), ModEntities.FROST_WRAITH.get(), ModEntities.FROST_GIANT.get());
        var victim = dummy(t);
        for (int i = 0; i < 3; i++) {
            int n = i;
            t.runAfterDelay(1 + i * 120, () -> {
                victim.setHealth(1000);
                victim.setTicksFrozen(0);
                victim.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 13.5)));
                var mob = t.spawn(types.get(n), new BlockPos(8, 2, 8));
                mob.setTarget(victim);
                mob.goalSelector.getAvailableGoals().removeIf(g -> g.getGoal() instanceof net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal);
                t.runAfterDelay(110, () -> {
                    String name = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(types.get(n)).getPath();
                    LOG.info("[VR] {} did {} damage, victim frozen {}", name, 1000 - victim.getHealth(), victim.getTicksFrozen());
                    if (victim.getHealth() < 1000) seen.add(name);
                    if (victim.getTicksFrozen() > 0) seen.add("chill");
                    mob.discard();
                });
            });
        }
        t.runAfterDelay(380, () -> {
            need(t, seen, "rimebound", "frost_wraith", "frost_giant", "chill");
            BlockPos altar = new BlockPos(8, 2, 8);
            t.setBlock(altar, ModBlocks.EMBER_ALTAR.get());
            ServerPlayer player = t.makeMockServerPlayerInLevel();
            player.setGameMode(GameType.SURVIVAL);
            for (Realm.Boss b : Realm.FROZEN.bosses) if (b != Realm.FROZEN.finalBoss()) com.veilrealms.entity.boss.BossProgress.credit(player, b.type().get());
            t.useBlock(altar, player);
            t.assertTrue(t.getLevel().getEntities(ModEntities.JENIVIA.get(), e -> true).size() == 1, "Jenivia did not wake");
            player.discard();
            clear(t);
            pass(t);
        });
    }

    // ---------------------------------------------------------------- 0.7.0: the four bosses of the Frozen Underworld
    @GameTest(template = "empty", batch = "laircanopy", timeoutTicks = 4000)
    public static void lairCanopy(GameTestHelper t) { lair(t, frozen(t), "frozen_canopy"); }
    @GameTest(template = "empty", batch = "lairsanctum", timeoutTicks = 4000)
    public static void lairSanctum(GameTestHelper t) { lair(t, frozen(t), "rime_sanctum"); }
    @GameTest(template = "empty", batch = "lairhollow", timeoutTicks = 4000)
    public static void lairHollow(GameTestHelper t) { lair(t, frozen(t), "yeti_hollow"); }
    @GameTest(template = "empty", batch = "lairgraves", timeoutTicks = 4000)
    public static void lairGraves(GameTestHelper t) { lair(t, frozen(t), "bloodfrost_graves"); }

    /** Each altar wakes its boss only after the one before was beaten, and the key always leads to the next one. */
    @GameTest(template = "empty", batch = "frozenorder", timeoutTicks = 200)
    public static void frozenOrder(GameTestHelper t) {
        order(t, Realm.FROZEN, List.of(ModBlocks.BANANA_IDOL, ModBlocks.RIME_ALTAR, ModBlocks.YETI_CAIRN, ModBlocks.BLOODFROST_ALTAR, ModBlocks.EMBER_ALTAR));
    }

    @GameTest(template = "empty", batch = "skyorder", timeoutTicks = 200)
    public static void skyOrder(GameTestHelper t) {
        order(t, Realm.SKY, List.of(ModBlocks.STORM_CAULDRON, ModBlocks.INFERNAL_BRAZIER, ModBlocks.DRAGON_BEACON, ModBlocks.SERAPH_ALTAR, ModBlocks.RIFT_ALTAR));
    }

    @GameTest(template = "empty", batch = "fungalorder", timeoutTicks = 200)
    public static void fungalOrder(GameTestHelper t) {
        order(t, Realm.FUNGAL, List.of(ModBlocks.MAGIC_HAT, ModBlocks.SUNKEN_IDOL, ModBlocks.SERPENT_IDOL, ModBlocks.FORSAKEN_ALTAR, ModBlocks.PLAGUE_ALTAR));
    }

    private static void order(GameTestHelper t, Realm realm, List<? extends net.neoforged.neoforge.registries.DeferredBlock<BossAltarBlock>> altars) {
        open(t);
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = new BlockPos(8, 2, 8);
        for (int beaten = 0; beaten < realm.bosses.size(); beaten++) {
            t.assertTrue(realm.goals(player).equals(List.of(realm.bosses.get(beaten))), "the key leads to " + realm.goals(player));
            for (int i = altars.size() - 1; i >= 0; i--) {
                t.setBlock(at, altars.get(i).get());
                t.useBlock(at, player);
                var type = realm.bosses.get(i).type().get();
                int awake = t.getLevel().getEntities(type, e -> true).size();
                t.assertTrue(awake == (i <= beaten ? 1 : 0), awake + " of " + type + " awake after " + beaten + " bosses");
                t.getLevel().getEntities(type, e -> true).forEach(net.minecraft.world.entity.Entity::discard);
            }
            com.veilrealms.entity.boss.BossProgress.credit(player, realm.bosses.get(beaten).type().get());
        }
        player.discard();
        clear(t);
        pass(t);
    }

    // ---------------------------------------------------------------- 0.8.0: the Sky Islands
    private static ServerLevel sky(GameTestHelper t) {
        ServerLevel level = t.getLevel().getServer().getLevel(Realm.SKY.dimension);
        t.assertTrue(level != null, "sky dimension is missing");
        return level;
    }

    /** Islands with sky between and below them, all four biomes, and everything that should grow there. */
    @GameTest(template = "empty", batch = "skyworld", timeoutTicks = 2000)
    public static void skyTerrain(GameTestHelper t) {
        ServerLevel level = sky(t);
        var gen = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        var biomes = new TreeMap<String, Integer>();
        var homes = new TreeMap<String, BlockPos>();
        int land = 0, high = 0, low = 0, samples = 0, thick = 0;
        for (int x = -2400; x <= 2400; x += 96) for (int z = -2400; z <= 2400; z += 96) {
            samples++;
            var column = gen.getBaseColumn(x, z, level, random);
            for (int y : new int[] {0, 5, 250}) t.assertTrue(column.getBlock(y).isAir(), "something at the edge of the world at " + x + " " + y + " " + z);
            int top = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random) - 1;
            if (top <= 0) continue;
            land++;
            if (top > 140) high++;
            if (top < 80) low++;
            int y = top;
            while (y > 0 && !column.getBlock(y).isAir()) y--;
            thick = Math.max(thick, top - y);
            String b = gen.getBiomeSource().getNoiseBiome(x >> 2, top >> 2, z >> 2, random.sampler()).unwrapKey().orElseThrow().location().getPath();
            biomes.merge(b, 1, Integer::sum);
            if (top > 85 && top < 130 && top - y > 8) homes.putIfAbsent(b, new BlockPos(x, top, z));
        }
        LOG.info("[VR] sky land {}% high {}% low {}% thickest {} biomes {}", land * 100 / samples, high * 100 / samples, low * 100 / samples, thick, biomes);
        t.assertTrue(land * 100 / samples >= 35 && land * 100 / samples <= 70, "land covers " + land * 100 / samples + "%");
        t.assertTrue(homes.size() == 4, "expected all four biomes, got " + homes.keySet());
        var all = new TreeMap<String, Integer>();
        for (var home : homes.entrySet()) {
            var found = new TreeMap<String, Integer>();
            for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) {
                var chunk = level.getChunk((home.getValue().getX() >> 4) + cx, (home.getValue().getZ() >> 4) + cz);
                for (BlockPos p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), 0, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), 230, chunk.getPos().getMaxBlockZ())) {
                    var state = chunk.getBlockState(p);
                    if (!state.isAir()) found.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), 1, Integer::sum);
                }
            }
            LOG.info("[VR] {} at {}: {}", home.getKey(), home.getValue(), found);
            found.forEach((k, v) -> all.merge(k, v, Integer::sum));
            List<String> wanted = new ArrayList<>(List.of("galestone", "galestone_stormite_ore", "iron_ore"));
            wanted.addAll(switch (home.getKey()) {
                case "golden_groves" -> List.of("sky_grass", "sky_soil", "galewood_log", "galewood_leaves", "wind_reed");
                case "cloudfields" -> List.of("cloud");
                case "stormreach" -> List.of("storm_cloud", "stormglass");
                default -> List.of("sky_grass", "sky_soil");
            });
            for (String s : wanted) t.assertTrue(found.containsKey(s), "no " + s + " in " + home.getKey());
        }
        for (String s : List.of("sunpetal", "gale_vent", "water", "cloud", "stormglass")) t.assertTrue(all.containsKey(s), "no " + s + " anywhere");
        pass(t);
    }

    /** Wherever the portal leads: there is a way back, and dry land can be reached on foot. */
    @GameTest(template = "empty", batch = "skyportal", timeoutTicks = 1200)
    public static void skyPortal(GameTestHelper t) {
        ServerLevel over = t.getLevel(), level = sky(t);
        var block = (VeilPortalBlock) ModBlocks.SKY_PORTAL.get();
        var pig = t.spawn(EntityType.PIG, 6, 4, 2);
        int bridges = 0;
        for (int i = 0; i < 8; i++) {
            BlockPos from = new BlockPos(i * 310 - 900, 64, 500 - i * 190);
            DimensionTransition go = block.getPortalDestination(over, pig, from);
            BlockPos arrive = BlockPos.containing(go.pos()).below();
            t.assertTrue(go.newLevel() == level && level.getBlockState(arrive).is(block), "no return portal at " + arrive);
            for (int y = 1; y <= 3; y++) t.assertTrue(level.getBlockState(arrive.above(y)).getCollisionShape(level, arrive.above(y)).isEmpty(), "no room above the portal at " + arrive);
            t.assertTrue(block.getPortalDestination(over, pig, from).pos().distanceTo(go.pos()) < 2, "second trip built another portal");
            BlockPos beside = null;
            for (BlockPos p : BlockPos.betweenClosed(arrive.offset(-3, 0, -3), arrive.offset(3, 2, 3))) if (beside == null && standable(level, p) && !level.getBlockState(p.below()).is(block)) beside = p.immutable();
            t.assertTrue(beside != null, "nowhere to step out of the portal at " + arrive);
            BlockPos land = com.veilrealms.realm.SkyIslands.nearestLand(level, from);
            t.assertTrue(land != null, "no land near " + from);
            boolean bridge = Math.sqrt(land.atY(0).distSqr(arrive.atY(0))) > 32;
            if (bridge) bridges++;
            Set<BlockPos> walk = walk(level, beside, BoundingBox.fromCorners(arrive.offset(-12, -8, -12), land.offset(12, 12, 12)).encapsulate(arrive.offset(12, 12, 12)).encapsulate(land.offset(-12, -8, -12)));
            boolean dry = walk.stream().anyMatch(p -> level.getBlockState(p.below()).is(ModBlocks.SKY_GRASS) || level.getBlockState(p.below()).is(ModBlocks.GALESTONE) || p.closerThan(land, 4));
            LOG.info("[VR] sky portal for {} at {}, land {} ({}), {} places to walk", from, arrive, land, bridge ? "cloud path" : "on it", walk.size());
            t.assertTrue(dry, "no way from the portal at " + arrive + " to the land at " + land);
        }
        LOG.info("[VR] {} of 8 portals needed a path of clouds", bridges);
        pig.discard();
        pass(t);
    }

    @GameTest(template = "empty", batch = "lairrift", timeoutTicks = 4000)
    public static void lairRift(GameTestHelper t) { lair(t, sky(t), "rift_temple"); }

    /** Shrines and ships: a vent with free air above it, and all of their chests. */
    @GameTest(template = "empty", batch = "skyruins", timeoutTicks = 4000)
    public static void skyRuins(GameTestHelper t) {
        ServerLevel level = sky(t);
        for (String name : List.of("wind_shrine", "storm_ship")) for (BlockPos from : List.of(new BlockPos(0, 60, 0), new BlockPos(2500, 60, -2500), new BlockPos(-4000, 60, 1500))) {
            BlockPos at = nearest(level, name, from);
            t.assertTrue(at != null, "no " + name + " near " + from);
            Structure type = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(Veilrealms.id(name));
            StructureStart start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(at), type, level.getChunk(at.getX() >> 4, at.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS));
            BoundingBox box = start.getBoundingBox();
            for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) level.getChunk(cx, cz);
            int chests = 0, vents = 0;
            BlockPos vent = null, middle = box.getCenter();
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (level.getBlockEntity(p) instanceof ChestBlockEntity chest && chest.saveWithoutMetadata(level.registryAccess()).getString("LootTable").startsWith("veilrealms:chests/sky_")) chests++;
                if (level.getBlockState(p).is(ModBlocks.GALE_VENT) && p.getX() == middle.getX() && p.getZ() == middle.getZ()) { vents++; vent = p.immutable(); }
            }
            LOG.info("[VR] {} at {}, {} blocks away, chests {}, vent {}", name, at, (int) Math.sqrt(from.atY(0).distSqr(at.atY(0))), chests, vent);
            t.assertTrue(chests == (name.equals("storm_ship") ? 3 : 2), chests + " chests in " + name + " at " + at);
            t.assertTrue(vents == 1, vents + " vents in " + name + " at " + at);
            for (int y = 1; y <= 20; y++) t.assertTrue(level.getBlockState(vent.above(y)).getCollisionShape(level, vent.above(y)).isEmpty(), "the wind of " + name + " at " + vent + " is blocked by " + level.getBlockState(vent.above(y)) + " at " + y);
        }
        pass(t);
    }

    /** Vents lift, the sail glides, and whoever falls comes back hurt but alive. */
    @GameTest(template = "empty", batch = "skywind", timeoutTicks = 200)
    public static void skyWind(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        t.setBlock(8, 1, 8, ModBlocks.GALE_VENT.get());
        player.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 7, 8.5)));
        player.setOnGround(false);
        player.setDeltaMovement(0, -0.8, 0);
        player.fallDistance = 20;
        for (int i = 0; i < 12; i++) com.veilrealms.realm.SkyIslands.lift(player);
        t.assertTrue(player.getDeltaMovement().y > 0.4 && player.fallDistance == 0, "the vent does not lift: " + player.getDeltaMovement());
        player.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 29, 8.5)));
        for (int i = 0; i < 12; i++) com.veilrealms.realm.SkyIslands.lift(player);
        t.assertTrue(player.getDeltaMovement().y < 0, "the vent lifts without end: " + player.getDeltaMovement());
        t.setBlock(8, 1, 8, Blocks.STONE);

        var sail = ModItems.SKYSAIL.get().getDefaultInstance();
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, sail);
        player.setYRot(0);
        player.setDeltaMovement(0, -1, 0);
        player.fallDistance = 20;
        sail.inventoryTick(t.getLevel(), player, 0, false);
        var glide = player.getDeltaMovement();
        t.assertTrue(near(glide.y, -0.11) && glide.z > 0.03 && player.fallDistance == 0, "the sail does not glide: " + glide);
        player.setShiftKeyDown(true);
        player.setDeltaMovement(0, -1, 0);
        sail.inventoryTick(t.getLevel(), player, 0, false);
        t.assertTrue(player.getDeltaMovement().y == -1, "sneaking does not fold the sail");
        player.setShiftKeyDown(false);

        ServerLevel level = sky(t);
        player.teleportTo(level, 300, 5, -200, 0, 0);
        player.hasChangedDimension(); // a real client answers this; until then nothing hurts
        player.setHealth(20);
        player.invulnerableTime = 0;
        com.veilrealms.realm.SkyIslands.rescue(level, player);
        BlockPos below = player.blockPosition().below();
        LOG.info("[VR] rescued to {} on {} with {} health", player.position(), level.getBlockState(below), player.getHealth());
        t.assertTrue(player.getY() > 40 && !level.getBlockState(below).getCollisionShape(level, below).isEmpty(), "rescued into the air: " + player.position());
        t.assertTrue(player.getHealth() == 20 - com.veilrealms.realm.SkyIslands.FALL_DAMAGE, "health after the fall: " + player.getHealth());
        player.discard();
        clear(t);
        pass(t);
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 0.001; }

    /** The three creatures find their target and hurt it, and the altar wakes Void. */
    @GameTest(template = "empty", batch = "skymobs", timeoutTicks = 900)
    public static void skyMobs(GameTestHelper t) {
        open(t);
        Set<String> seen = new java.util.TreeSet<>();
        var types = List.of(ModEntities.ZEPHYR.get(), ModEntities.STORMHAWK.get(), ModEntities.TEMPLE_SENTINEL.get());
        var victim = dummy(t);
        for (int i = 0; i < 3; i++) {
            int n = i;
            t.runAfterDelay(1 + i * 210, () -> {
                victim.setHealth(1000);
                victim.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                victim.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 13.5)));
                var mob = t.spawn(types.get(n), new BlockPos(8, n == 2 ? 2 : 6, 6));
                mob.setTarget(victim);
                t.runAfterDelay(200, () -> {
                    String name = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(types.get(n)).getPath();
                    LOG.info("[VR] {} did {} damage, is at {}, victim at {}", name, 1000 - victim.getHealth(), t.relativePos(mob.blockPosition()), t.relativePos(victim.blockPosition()));
                    if (victim.getHealth() < 1000) seen.add(name);
                    if (mob.distanceTo(victim) < 30) seen.add(name + " stays near");
                    mob.discard();
                });
            });
        }
        t.runAfterDelay(650, () -> {
            need(t, seen, "zephyr", "stormhawk", "temple_sentinel", "zephyr stays near", "stormhawk stays near");
            BlockPos altar = new BlockPos(8, 2, 8);
            t.setBlock(altar, ModBlocks.RIFT_ALTAR.get());
            ServerPlayer player = t.makeMockServerPlayerInLevel();
            player.setGameMode(GameType.SURVIVAL);
            for (int i = 0; i < 4; i++) com.veilrealms.entity.boss.BossProgress.credit(player, Realm.SKY.bosses.get(i).type().get());
            t.useBlock(altar, player);
            t.assertTrue(t.getLevel().getEntities(ModEntities.VOID.get(), e -> true).size() == 1, "Void did not wake");
            player.discard();
            clear(t);
            pass(t);
        });
    }

    // ---------------------------------------------------------------- 0.9.0: the four lesser bosses of the Sky Islands
    @GameTest(template = "empty", batch = "laircoven", timeoutTicks = 4000)
    public static void lairCoven(GameTestHelper t) { lair(t, sky(t), "tempest_coven"); }
    @GameTest(template = "empty", batch = "laircrater", timeoutTicks = 4000)
    public static void lairCrater(GameTestHelper t) { lair(t, sky(t), "inferno_crater"); }
    @GameTest(template = "empty", batch = "lairroost", timeoutTicks = 4000)
    public static void lairRoost(GameTestHelper t) { lair(t, sky(t), "storm_roost"); }
    @GameTest(template = "empty", batch = "laircathedral", timeoutTicks = 4000)
    public static void lairCathedral(GameTestHelper t) { lair(t, sky(t), "fallen_cathedral"); }

    // ---------------------------------------------------------------- 0.11.0: the Fungal Forest
    private static ServerLevel fungal(GameTestHelper t) {
        ServerLevel level = t.getLevel().getServer().getLevel(Realm.FUNGAL.dimension);
        t.assertTrue(level != null, "fungal dimension is missing");
        return level;
    }

    /** Dry land and marshes, all four biomes, giant mushrooms and everything else that should grow, and caves below. */
    @GameTest(template = "empty", batch = "fungalworld", timeoutTicks = 2000)
    public static void fungalTerrain(GameTestHelper t) {
        ServerLevel level = fungal(t);
        var gen = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        var biomes = new TreeMap<String, Integer>();
        var homes = new TreeMap<String, BlockPos>();
        int water = 0, samples = 0, low = 999, high = 0;
        for (int x = -2400; x <= 2400; x += 96) for (int z = -2400; z <= 2400; z += 96) {
            samples++;
            var column = gen.getBaseColumn(x, z, level, random);
            int top = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random) - 1;
            low = Math.min(low, top);
            high = Math.max(high, top);
            boolean wet = !column.getBlock(top).getFluidState().isEmpty();
            if (wet) water++;
            String b = gen.getBiomeSource().getNoiseBiome(x >> 2, top >> 2, z >> 2, random.sampler()).unwrapKey().orElseThrow().location().getPath();
            biomes.merge(b, 1, Integer::sum);
            if (!wet) homes.putIfAbsent(b, new BlockPos(x, top, z));
        }
        LOG.info("[VR] fungal ground {}..{} water {}% biomes {}", low, high, water * 100 / samples, biomes);
        t.assertTrue(water * 100 / samples >= 3 && water * 100 / samples <= 35, "water covers " + water * 100 / samples + "%");
        t.assertTrue(homes.size() == 4 && biomes.values().stream().allMatch(n -> n > 120), "expected all four biomes, got " + biomes);
        for (var home : homes.entrySet()) {
            var found = new TreeMap<String, Integer>();
            int caves = 0, tallest = 0;
            for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) {
                var chunk = level.getChunk((home.getValue().getX() >> 4) + cx, (home.getValue().getZ() >> 4) + cz);
                for (BlockPos p : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), -60, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), 200, chunk.getPos().getMaxBlockZ())) {
                    var state = chunk.getBlockState(p);
                    if (state.isAir()) { if (p.getY() < 40) caves++; continue; }
                    found.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), 1, Integer::sum);
                    if (state.is(ModBlocks.FUNGAL_STEM)) tallest = Math.max(tallest, p.getY() - home.getValue().getY());
                }
            }
            LOG.info("[VR] {} at {} caves {} tallest {}: {}", home.getKey(), home.getValue(), caves, tallest, found);
            List<String> wanted = new ArrayList<>(List.of("sporestone", "sporestone_sporite_ore", "iron_ore", "fungal_soil", "fungal_stem", "cap_gills", "glowshroom"));
            wanted.addAll(switch (home.getKey()) {
                case "glowcap_forest" -> List.of("spore_grass", "glowcap", "spore_fern");
                case "rosecap_groves" -> List.of("spore_grass", "rosecap", "spore_fern");
                case "spore_marsh" -> List.of("spore_grass", "mirecap", "water");
                default -> List.of("mycelium", "blightcap");
            });
            for (String s : wanted) t.assertTrue(found.containsKey(s), "no " + s + " in " + home.getKey());
            t.assertTrue(caves > 500, "no caves below " + home.getKey());
        }
        pass(t);
    }

    /** The portal opens on the forest floor with room above it, never on top of a mushroom. */
    @GameTest(template = "empty", batch = "fungalportal", timeoutTicks = 1200)
    public static void fungalPortal(GameTestHelper t) {
        ServerLevel over = t.getLevel(), level = fungal(t);
        var block = (VeilPortalBlock) ModBlocks.FUNGAL_PORTAL.get();
        var pig = t.spawn(EntityType.PIG, 6, 4, 2);
        var gen = level.getChunkSource().getGenerator();
        for (int i = 0; i < 8; i++) {
            BlockPos from = new BlockPos(i * 310 - 900, 64, 500 - i * 190);
            DimensionTransition go = block.getPortalDestination(over, pig, from);
            BlockPos arrive = BlockPos.containing(go.pos()).below();
            int ground = gen.getBaseHeight(arrive.getX(), arrive.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState()) - 1;
            LOG.info("[VR] fungal portal for {} opens at {}, ground {}", from, arrive, ground);
            t.assertTrue(go.newLevel() == level && level.getBlockState(arrive).is(block), "no return portal at " + arrive);
            t.assertTrue(Math.abs(arrive.getY() - ground) <= 2, "the portal is not on the ground: " + arrive + ", ground " + ground);
            for (int y = 1; y <= 3; y++) t.assertTrue(level.getBlockState(arrive.above(y)).getCollisionShape(level, arrive.above(y)).isEmpty(), "no room above the portal at " + arrive);
            t.assertTrue(block.getPortalDestination(over, pig, from).pos().distanceTo(go.pos()) < 2, "second trip built another portal");
        }
        pig.discard();
        pass(t);
    }

    @GameTest(template = "empty", batch = "laircrown", timeoutTicks = 4000)
    public static void lairCrown(GameTestHelper t) { lair(t, fungal(t), "blighted_crown"); }

    // ---------------------------------------------------------------- 0.13.0: the Magician and the Shadow Shark
    @GameTest(template = "empty", batch = "lairtheatre", timeoutTicks = 4000)
    public static void lairTheatre(GameTestHelper t) { lair(t, fungal(t), "phantom_theatre"); }
    @GameTest(template = "empty", batch = "lairmire", timeoutTicks = 4000)
    public static void lairMire(GameTestHelper t) { lair(t, fungal(t), "abyssal_mire"); }
    @GameTest(template = "empty", batch = "laircitadel", timeoutTicks = 4000)
    public static void lairCitadel(GameTestHelper t) { lair(t, fungal(t), "forsaken_citadel"); }

    /** What each card does, that ghosts come out of the walls until those are broken, that he changes places with them, and the end of reality. */
    @GameTest(template = "empty", batch = "magician", timeoutTicks = 3000)
    public static void magicianSkills(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var boss = t.spawn(ModEntities.MAGICIAN.get(), new BlockPos(8, 2, 8));
        boss.setNoAi(true);
        boss.setHealth(300);
        ServerPlayer player = onStage(t, 26);
        var victim = dummy(t);
        var post = t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 15.5));
        Set<String> seen = new java.util.TreeSet<>();
        int[] clock = {0}, most = {0};
        float[] red = {0}, last = {0};
        net.minecraft.world.phys.Vec3[] before = {boss.position()};
        var ghostsBefore = new HashMap<Integer, net.minecraft.world.phys.Vec3>();
        t.onEachTick(() -> {
            if (seen.contains("done")) return;
            int now = ++clock[0];
            float lost = 1000 - victim.getHealth();
            victim.setHealth(1000);
            keep(victim, post, 0.5);
            if (now < 60) {
                boss.setTarget(victim);
                var suits = com.veilrealms.entity.WildCard.Suit.values();
                if (now % 20 == 5) level.addFreshEntity(new com.veilrealms.entity.WildCard(boss, suits[2 - now / 20], 13, post.add(3, 1, 0), new net.minecraft.world.phys.Vec3(-1, 0, 0), 1));
                if (now == 20) t.assertTrue(about(boss.getHealth(), 400), "the green card healed him to " + boss.getHealth() + ", player " + player.position() + ", cards " + level.getEntitiesOfClass(com.veilrealms.entity.WildCard.class, boss.getBoundingBox().inflate(60)));
                if (now == 35) t.assertTrue(victim.hasEffect(com.veilrealms.registry.ModEffects.SPELLBOUND) && victim.getEffect(com.veilrealms.registry.ModEffects.SPELLBOUND).getDuration() <= 40, "the yellow card does not stun for two seconds");
                if (now > 40) red[0] = Math.max(red[0], lost);
                if (now == 59) {
                    t.assertTrue(about(red[0], 13), "the red card takes " + red[0]);
                    boss.setHealth(300);
                    boss.setNoAi(false);
                }
                return;
            }
            boss.setTarget(victim);
            boss.setHealth(300);
            if (boss.curtain().isActive()) boss.curtain().cancel(); // has a test of its own
            most[0] = Math.max(most[0], boss.ghosts().size());
            t.assertTrue(most[0] <= 10, most[0] + " ghosts");
            if (!circles(t, MagicCircle.Kind.CARD).isEmpty()) seen.add("card shower");
            if (!level.getEntitiesOfClass(com.veilrealms.entity.WildCard.class, boss.getBoundingBox().inflate(40)).isEmpty()) seen.add("wild cards");
            if (boss.matrices().size() == 3 && boss.ghosts().size() == 10) {
                for (var matrix : List.copyOf(boss.matrices())) {
                    float whole = matrix.getHealth();
                    matrix.hurt(level.damageSources().magic(), 500);
                    t.assertTrue(matrix.getHealth() == whole, "a wall breaks without a player");
                    matrix.hurt(level.damageSources().playerAttack(player), 500);
                    t.assertTrue(!matrix.isAlive(), "a wall cannot be broken");
                }
                seen.add("ten ghosts, three walls");
            }
            if (boss.position().distanceTo(before[0]) > 2 && ghostsBefore.values().stream().anyMatch(p -> p.distanceTo(boss.position()) < 0.8)) seen.add("exchange");
            before[0] = boss.position();
            ghostsBefore.clear();
            for (var ghost : boss.ghosts()) ghostsBefore.put(ghost.getId(), ghost.position());
            if (boss.collapsing() > 0) {
                seen.add("collapse");
                if (victim.hasEffect(com.veilrealms.registry.ModEffects.DIZZY)) seen.add("dizzy");
                if (boss.collapsing() > 240) last[0] = Math.max(last[0], lost);
                if (boss.collapsing() > 200) t.assertTrue(boss.getY() - post.y > 3, "he does not float");
            }
            if (last[0] > 25) seen.add("last blow");
        });
        t.succeedWhen(() -> {
            if (!seen.contains("last blow")) throw new net.minecraft.gametest.framework.GameTestAssertException("magician after " + clock[0] + " ticks: " + seen);
            need(t, seen, "wild cards", "card shower", "ten ghosts, three walls", "exchange", "collapse", "dizzy", "last blow");
            LOG.info("[VR] magician {} last blow {}", seen, last[0]);
            seen.add("done");
            boss.discard();
            t.assertTrue(level.getEntitiesOfClass(com.veilrealms.entity.boss.PhantomGhost.class, player.getBoundingBox().inflate(40), LivingEntity::isAlive).isEmpty(), "ghosts stay without him");
            player.discard();
            clear(t);
            LOG.info("[VR] PASS {}", t.testInfo.getTestName());
        });
    }

    /** Curtain Call, won once and lost once. */
    @GameTest(template = "empty", batch = "curtain", timeoutTicks = 3000)
    public static void curtainCall(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var boss = t.spawn(ModEntities.MAGICIAN.get(), new BlockPos(8, 2, 8));
        ServerPlayer player = onStage(t, 26);
        var game = boss.curtain();
        var middle = t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 8.5));
        int[] stage = {0}, clock = {0}, places = {0};
        float[] value = {0};
        net.minecraft.world.phys.Vec3[] was = {null};
        player.moveTo(middle.add(0, 0, 22));
        t.onEachTick(() -> {
            if (stage[0] < 0) return;
            boss.setTarget(player);
            clock[0]++;
            float lost = 200 - player.getHealth();
            player.setHealth(200);
            switch (stage[0]) {
                case 0 -> {
                    if (clock[0] < 5) return;
                    boss.setHealth(600);
                    game.begin(level);
                    t.assertTrue(game.boxes().size() == 3 && game.boxes().stream().map(b -> b.content()).distinct().count() == 3, "boxes: " + game.boxes());
                    t.assertTrue(level.getEntitiesOfClass(com.veilrealms.entity.boss.StageCurtain.class, player.getBoundingBox().inflate(60)).size() == 1, "no curtain");
                    clock[0] = 0;
                    stage[0]++;
                }
                case 1 -> {
                    if (clock[0] < 40) return;
                    t.assertTrue(player.position().subtract(boss.position()).horizontalDistance() < 17, "nobody drags the player onto the stage: " + player.position().subtract(boss.position()).horizontalDistance());
                    t.assertTrue(blow(boss) == 0, "hurt during his show");
                    if (clock[0] == 40) player.moveTo(boss.getX(), middle.y, boss.getZ());
                    if (clock[0] < 44) return;
                    t.assertTrue(game.boxes().stream().allMatch(b -> b.shown() == null), "a box tells the truth from afar");
                    stage[0]++;
                }
                case 2 -> { // breaks them all, always next to the first one
                    if (game.isExposed()) {
                        value[0] = blow(boss);
                        LOG.info("[VR] curtain won after {} ticks, a blow of 20 takes {}", clock[0], value[0]);
                        t.assertTrue(about(value[0], 40), "no double damage: " + value[0]);
                        t.assertTrue(places[0] > 0, "the boxes never changed places");
                        stage[0]++;
                        return;
                    }
                    t.assertTrue(game.isPlaying(), "over although boxes were left");
                    var box = game.boxes().get(0);
                    if (was[0] != null && was[0].distanceTo(box.position()) > 3) places[0]++;
                    was[0] = box.position();
                    if (player.position().distanceTo(box.position()) < 2 && box.tickCount > 60 && box.shown() != null) t.assertTrue(box.shown() == box.content(), "a box lies close up");
                    player.moveTo(box.getX() + 1.5, box.getY(), box.getZ());
                    int left = box.blowsLeft();
                    box.hurt(level.damageSources().magic(), 50);
                    t.assertTrue(box.blowsLeft() == left, "magic breaks a box");
                    box.hurt(level.damageSources().playerAttack(player), 1);
                    box.hurt(level.damageSources().playerAttack(player), 1);
                    t.assertTrue(left - box.blowsLeft() <= 1, "two blows in one tick");
                }
                case 3 -> { // and now nobody touches them
                    if (game.isActive()) return;
                    boss.setHealth(500);
                    boss.ghosts().forEach(g -> g.discard());
                    game.begin(level);
                    clock[0] = 0;
                    stage[0]++;
                }
                case 4 -> {
                    if (clock[0] < 400) boss.setHealth(500);
                    player.moveTo(middle.x, middle.y, middle.z + (clock[0] % 40 < 20 ? 4 : -4));
                    if (game.isActive()) {
                        value[0] = lost;
                        return;
                    }
                    LOG.info("[VR] curtain lost after {} ticks: {} damage, health 500 -> {}, {} ghosts, {} doubles", clock[0], lost, boss.getHealth(), boss.ghosts().size(), boss.ghosts().stream().filter(g -> g.isDouble()).count());
                    t.assertTrue(clock[0] >= 499 && clock[0] <= 502, "ends after " + clock[0]);
                    t.assertTrue(lost > 21, "death takes " + lost);
                    t.assertTrue(about(boss.getHealth(), 700), "rebirth: " + boss.getHealth());
                    t.assertTrue(boss.ghosts().size() == 10 && boss.ghosts().stream().filter(g -> g.isDouble()).count() == 2, "illusion: " + boss.ghosts().size());
                    t.assertTrue(boss.isInvisible() && blow(boss) == 0, "he is still there after the show");
                    clock[0] = 0;
                    stage[0]++;
                }
                case 5 -> {
                    if (clock[0] < 60) return;
                    t.assertTrue(!boss.isInvisible() && blow(boss) > 0, "he never comes back");
                    t.assertTrue(level.getEntitiesOfClass(com.veilrealms.entity.boss.StageCurtain.class, player.getBoundingBox().inflate(60)).isEmpty(), "the curtain stays");
                    stage[0] = -1;
                    player.discard();
                    clear(t);
                    pass(t);
                }
                default -> {}
            }
        });
    }

    /** Every move of the Shadow Shark, and that each of them can hurt. */
    @GameTest(template = "empty", batch = "shark", timeoutTicks = 6000)
    public static void sharkSkills(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var boss = t.spawn(ModEntities.SHADOW_SHARK.get(), new BlockPos(8, 2, 8));
        ServerPlayer player = onStage(t, 40);
        var victim = dummy(t);
        var post = t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 18.5));
        Set<String> seen = new java.util.TreeSet<>();
        var worst = new TreeMap<String, Float>();
        int[] clock = {0};
        boolean[] over = {false};
        t.onEachTick(() -> {
            if (over[0]) return;
            clock[0]++;
            float lost = 1000 - victim.getHealth();
            victim.setHealth(1000);
            keep(victim, post, 0.5);
            boss.setTarget(victim);
            boolean first = seen.containsAll(List.of("RUSH", "DIVE", "BITE", "PULL", "toxic", "marked")), second = first && seen.containsAll(List.of("WHIRL", "BELOW"));
            boss.setHealth(boss.getMaxHealth() * (second ? 0.25F : first ? 0.5F : 1));
            String move = boss.move().name();
            seen.add(move);
            if (lost > 0) worst.merge(move, lost, Math::max);
            if (victim.hasEffect(com.veilrealms.registry.ModEffects.PREDATOR_MARK) && boss.marked() == victim) seen.add("marked");
            if (!circles(t, MagicCircle.Kind.TOXIC).isEmpty() && victim.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) seen.add("toxic");
            if (boss.move() == com.veilrealms.entity.boss.ShadowShark.Move.BELOW && boss.fins().size() >= 4) seen.add("fins");
            if (boss.isApex() && boss.fins().size() >= 4) seen.add("shadows in the flood");
            if (boss.isApex()) t.assertTrue(boss.flood() > post.y + 1 && boss.flood() < post.y + 1.4, "flood at " + (boss.flood() - post.y));
            if (boss.move() == com.veilrealms.entity.boss.ShadowShark.Move.STRANDED) {
                t.assertTrue(!boss.isApex() && boss.fins().isEmpty(), "the flood stays");
                if (blow(boss) > 0) seen.add("stranded and hurt");
            }
            t.assertTrue(boss.position().distanceTo(post) < 60 && Math.abs(boss.getY() - post.y) < 14, "it swims away: " + boss.position().subtract(post) + " in " + move + " after " + clock[0] + " speed " + boss.getDeltaMovement() + " " + seen);
        });
        t.succeedWhen(() -> {
            if (!seen.contains("stranded and hurt")) throw new net.minecraft.gametest.framework.GameTestAssertException("shark after " + clock[0] + " ticks: " + seen + " " + worst);
            LOG.info("[VR] shark in {} ticks {} worst {}", clock[0], seen, worst);
            need(t, seen, "RUSH", "DIVE", "BITE", "PULL", "WHIRL", "BELOW", "APEX", "toxic", "marked", "fins", "shadows in the flood");
            for (String s : List.of("RUSH", "DIVE", "BITE", "BELOW", "APEX")) t.assertTrue(worst.getOrDefault(s, 0F) > 7, s + " never hurts: " + worst);
            over[0] = true;
            boss.discard();
            player.discard();
            clear(t);
            LOG.info("[VR] PASS {}", t.testInfo.getTestName());
        });
    }

    @GameTest(template = "empty", batch = "lairserpent", timeoutTicks = 4000)
    public static void lairSerpent(GameTestHelper t) { lair(t, fungal(t), "serpent_sanctum"); }

    /** Everything the heads and the whole Hydra do can hurt somebody who stands still, and it stays in its arena. */
    @GameTest(template = "empty", batch = "hydraskills", timeoutTicks = 5000)
    public static void hydraSkills(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var boss = t.spawn(ModEntities.HYDRA.get(), new BlockPos(8, 2, 8));
        boss.beginAwakening(t.absolutePos(new BlockPos(8, 2, 8)));
        ServerPlayer player = onStage(t, 40);
        var victim = dummy(t);
        var near = t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 15.5));
        Set<String> seen = new java.util.TreeSet<>();
        var worst = new TreeMap<String, Float>();
        int[] clock = {0};
        boolean[] over = {false};
        t.onEachTick(() -> {
            if (over[0]) return;
            clock[0]++;
            float lost = 1000 - victim.getHealth();
            victim.setHealth(1000);
            // close enough for the tail at first, then in the reach of bites and breaths
            boolean wheel = boss.move().name().equals("WRATH");
            boolean inside = wheel && !seen.contains("stomp");
            keep(victim, wheel ? boss.position().add(0, 0, inside ? 0.5 : 8) : near.add(0, 0, clock[0] < 400 ? 0 : 5), 0.5);
            if (inside && boss.moveTime(0) > 45 && lost > 6) seen.add("stomp");
            boss.setTarget(victim);
            boolean heads = seen.containsAll(List.of("bite", "breath", "spit", "TAIL"));
            boss.setHealth(boss.getMaxHealth() * (!heads ? 1 : seen.contains("DIVE") ? 0.3F : 0.6F));
            String move = boss.move().name();
            if (!move.equals("NONE")) seen.add(move);
            boolean bite = circles(t, MagicCircle.Kind.SEAL).stream().anyMatch(c -> c.position().distanceTo(victim.position()) < 3), breath = java.util.stream.IntStream.range(0, com.veilrealms.entity.boss.Hydra.MOST).anyMatch(boss::isBreathing);
            if (bite) seen.add("bite");
            if (breath) seen.add("breath");
            for (var kind : List.of(SkyMissile.Kind.VENOM, SkyMissile.Kind.FROST, SkyMissile.Kind.FIREBALL)) if (!missiles(t, kind).isEmpty()) { seen.add("spit"); seen.add(kind.name()); }
            for (var kind : List.of(MagicCircle.Kind.CONE, MagicCircle.Kind.TOXIC, MagicCircle.Kind.FIRE, MagicCircle.Kind.BURST)) if (!circles(t, kind).isEmpty()) seen.add(kind.name());
            if (lost > 0) worst.merge(!move.equals("NONE") ? inside ? "stomp" : move : breath && !bite ? "breath" : bite ? "bite" : "other", lost, Math::max);
            if (victim.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) seen.add("poison");
            if (victim.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)) seen.add("slow");
            if (victim.isOnFire()) seen.add("burns");
            if (boss.isUnder()) {
                float before = boss.getHealth();
                boss.invulnerableTime = 0;
                boss.hurt(boss.damageSources().mobAttack(victim), 20);
                t.assertTrue(boss.getHealth() == before, "it can be hurt below the ground");
                seen.add("safe below");
            }
            if (move.equals("WRATH") && boss.spokeCount() >= 5) seen.add("five spokes");
            if (boss.isHelpless()) seen.add("tired");
            t.assertTrue(boss.position().distanceTo(near) < 40 && Math.abs(boss.getY() - near.y) < 4, "it leaves: " + boss.position().subtract(near) + " in " + move + " after " + clock[0]);
        });
        t.succeedWhen(() -> {
            if (!seen.containsAll(List.of("tired", "VENOM", "FROST", "FIREBALL", "TOXIC", "FIRE", "poison", "slow", "burns")) || !worst.containsKey("WRATH")) throw new net.minecraft.gametest.framework.GameTestAssertException("hydra after " + clock[0] + " ticks: " + seen + " " + worst);
            LOG.info("[VR] hydra in {} ticks {} worst {}", clock[0], seen, worst);
            need(t, seen, "RISE", "TAIL", "DIVE", "WRATH", "bite", "breath", "spit", "CONE", "BURST", "safe below", "five spokes", "stomp");
            for (String s : List.of("TAIL", "DIVE", "WRATH", "bite", "breath")) t.assertTrue(worst.getOrDefault(s, 0F) > 4, s + " never hurts: " + worst);
            over[0] = true;
            boss.discard();
            player.discard();
            clear(t);
            LOG.info("[VR] PASS {}", t.testInfo.getTestName());
        });
    }

    /** A head can be aimed at and cut off, two grow back, and a stump that was burned with fire from a bowl stays closed. */
    @GameTest(template = "empty", batch = "hydraheads", timeoutTicks = 2400)
    public static void hydraHeads(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var boss = t.spawn(ModEntities.HYDRA.get(), new BlockPos(8, 2, 8));
        boss.beginAwakening(t.absolutePos(new BlockPos(8, 2, 8)));
        ServerPlayer player = onStage(t, 30);
        var away = t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 26.5));
        BlockPos bowl = t.absolutePos(new BlockPos(8, 2, 28));
        var alive = com.veilrealms.entity.boss.Hydra.State.ALIVE;
        var stump = com.veilrealms.entity.boss.Hydra.State.STUMP;
        var burned = com.veilrealms.entity.boss.Hydra.State.BURNED;
        int[] step = {0, 0}, most = {0};
        t.onEachTick(() -> {
            if (step[0] > 5) return;
            step[1]++;
            keep(player, away, 0.3);
            player.setHealth(200);
            boss.setTarget(player);
            boss.invulnerableTime = 0;
            var first = boss.head(0);
            switch (step[0]) {
                case 0 -> { // awake: the crosshair and an arrow must find the head
                    if (step[1] < 70) return;
                    t.assertTrue(boss.count(alive) == 3, boss.count(alive) + " heads at first");
                    t.assertTrue(first.getBoundingBox().getCenter().distanceTo(boss.position()) > 4, "the head is inside of the body");
                    var found = level.getEntities((net.minecraft.world.entity.Entity) null, first.getBoundingBox().inflate(-0.5), e -> e.isPickable());
                    t.assertTrue(found.contains(first), "nobody can aim at the head: " + found);
                    t.assertTrue(level.getEntityOrPart(first.getId()) == first, "the server does not know the head");
                    float before = boss.getHealth();
                    boss.hurt(boss.damageSources().mobAttack(player), 20);
                    float body = before - boss.getHealth();
                    boss.invulnerableTime = 0;
                    before = boss.getHealth();
                    var arrow = new net.minecraft.world.entity.projectile.Arrow(level, player, net.minecraft.world.item.Items.ARROW.getDefaultInstance(), null);
                    arrow.setPos(first.getBoundingBox().getCenter().add(0, 0, 2.5));
                    arrow.shoot(0, 0, -1, 2, 0);
                    level.addFreshEntity(arrow);
                    LOG.info("[VR] a blow of 20 against the body takes {}", body);
                    next(step);
                }
                case 1 -> {
                    if (step[1] < 10) return;
                    float before = boss.getHealth();
                    t.assertTrue(first.hurt(boss.damageSources().mobAttack(player), 20), "a head cannot be hurt");
                    LOG.info("[VR] a blow of 20 against a head takes {}", before - boss.getHealth());
                    if (boss.state(0) == stump) next(step);
                    t.assertTrue(step[1] < 40, "the head never comes off");
                }
                case 2 -> { // without fire: two come back
                    if (step[1] == 5) {
                        first.hurt(boss.damageSources().mobAttack(player), 5);
                        t.assertTrue(boss.state(0) == stump, "a blow without fire closed the wound");
                    }
                    most[0] = Math.max(most[0], boss.count(alive));
                    if (step[1] < 175) {
                        if (step[1] < 150) t.assertTrue(boss.count(alive) == 2, "it grows too early: " + boss.count(alive) + " after " + step[1]);
                        return;
                    }
                    t.assertTrue(boss.count(alive) == 4, boss.count(alive) + " heads after a cut");
                    level.setBlockAndUpdate(bowl, Blocks.CAMPFIRE.defaultBlockState());
                    next(step);
                }
                case 3 -> {
                    if (step[1] < 12) return;
                    t.assertTrue(boss.carriesFire(player), "the bowl does not light the weapon");
                    level.removeBlock(bowl, false);
                    for (int i = 0; i < 30 && boss.state(0) == alive; i++) {
                        boss.invulnerableTime = 0;
                        first.hurt(boss.damageSources().mobAttack(player), 20);
                    }
                    boss.invulnerableTime = 0;
                    t.assertTrue(boss.state(0) == stump, "not cut");
                    float before = boss.getHealth();
                    first.hurt(boss.damageSources().playerAttack(player), 20);
                    LOG.info("[VR] the burning blow takes {}", before - boss.getHealth());
                    t.assertTrue(boss.state(0) == burned && boss.count(alive) == 3, "fire does not close the wound: " + boss.state(0));
                    next(step);
                }
                case 4 -> {
                    if (step[1] == 3) {
                        t.assertTrue(boss.isHelpless(), "it is not stunned");
                        float before = boss.getHealth();
                        boss.hurt(boss.damageSources().magic(), 10);
                        near(t, "double damage", 20, before - boss.getHealth());
                    }
                    if (step[1] == 80) t.assertTrue(!boss.isHelpless(), "it is stunned for too long");
                    if (step[1] < 200) return;
                    t.assertTrue(boss.state(0) == burned && boss.count(alive) == 3, "a burned head came back");
                    boss.setHealth(boss.getMaxHealth() * 0.6F); // the second phase brings all of them back
                    next(step);
                }
                default -> {
                    if (boss.count(alive) < 4) {
                        t.assertTrue(step[1] < 300, "no new heads in the second phase");
                        return;
                    }
                    var saved = new net.minecraft.nbt.CompoundTag();
                    boss.saveWithoutId(saved);
                    var copy = ModEntities.HYDRA.get().create(level);
                    copy.load(saved);
                    t.assertTrue(copy.count(alive) == boss.count(alive), "heads are lost when the world is saved");
                    step[0] = 9;
                    boss.discard();
                    player.discard();
                    clear(t);
                    pass(t);
                }
            }
        });
    }

    private static void next(int[] step) {
        step[0]++;
        step[1] = 0;
    }

    /** Every move of the Forsaken Knight can hurt, his shield stops magic and projectiles but no sword, and the Final Stand changes him. */
    @GameTest(template = "empty", batch = "knight", timeoutTicks = 6000)
    public static void forsakenSkills(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var boss = t.spawn(ModEntities.FORSAKEN_KNIGHT.get(), new BlockPos(8, 2, 8));
        boss.beginAwakening(t.absolutePos(new BlockPos(8, 2, 8)));
        ServerPlayer player = onStage(t, 40);
        var victim = dummy(t);
        var post = t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 18.5));
        Set<String> seen = new java.util.TreeSet<>();
        var worst = new TreeMap<String, Float>();
        int[] clock = {0};
        boolean[] over = {false};
        var moves = com.veilrealms.entity.boss.ForsakenKnight.Move.values();
        t.onEachTick(() -> {
            if (over[0]) return;
            clock[0]++;
            float lost = 1000 - victim.getHealth();
            victim.setHealth(1000);
            keep(victim, post, 0.5);
            boss.setTarget(victim);
            boolean first = java.util.Arrays.stream(moves).filter(m -> m != com.veilrealms.entity.boss.ForsakenKnight.Move.FINAL).allMatch(m -> seen.contains(m.name())) && seen.containsAll(List.of("shield", "legion"));
            boss.setHealth(boss.getMaxHealth() * (first ? 0.25F : 1));
            String move = boss.move().name();
            seen.add(move);
            if (move.equals("NONE") && !seen.contains("DASH") && clock[0] % 80 == 0) boss.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 6.5))); // a dash needs some distance
            if (lost > 0) worst.merge(boss.isFurious() ? move + " furious" : move, lost, Math::max);
            if (lost > 0 && !missiles(t, SkyMissile.Kind.QI).isEmpty()) seen.add("qi hits");
            if (!level.getEntitiesOfClass(com.veilrealms.entity.boss.FallenKnight.class, boss.getBoundingBox().inflate(50)).isEmpty()) seen.add("legion");
            boss.invulnerableTime = 0;
            float before = boss.getHealth();
            if (boss.isShielded()) {
                t.assertTrue(blow(boss) == 0, "magic goes through the shield");
                boss.hurt(boss.damageSources().thrown(victim, victim), 20);
                t.assertTrue(boss.getHealth() == before, "projectiles go through the shield");
                boss.hurt(boss.damageSources().mobAttack(victim), 20);
                t.assertTrue(boss.getHealth() < before, "a sword does not hurt him");
                seen.add("shield");
            } else if (clock[0] > 60 && !boss.isGolden() && blow(boss) > 19) seen.add("magic hurts");
            else if (boss.isGolden()) {
                float now = blow(boss);
                t.assertTrue(Math.abs(now - 8) < 0.1F, "golden, but he loses " + now + " of 20");
                seen.add("less damage");
            }
            for (var kind : List.of(MagicCircle.Kind.SWORD, MagicCircle.Kind.CRACK)) if (!circles(t, kind).isEmpty()) seen.add(kind.name());
            if (boss.isFurious() && !circles(t, MagicCircle.Kind.WAVE).isEmpty() && (move.equals("SLASH") || move.equals("SMASH") || move.equals("QI"))) seen.add("aftershock");
            t.assertTrue(boss.position().distanceTo(post) < 60 && Math.abs(boss.getY() - post.y) < 6, "he leaves: " + boss.position().subtract(post) + " in " + move + " after " + clock[0]);
        });
        t.succeedWhen(() -> {
            if (!seen.containsAll(List.of("aftershock", "less damage")) || !worst.containsKey("SLASH furious")) throw new net.minecraft.gametest.framework.GameTestAssertException("knight after " + clock[0] + " ticks: " + seen + " " + worst);
            LOG.info("[VR] knight in {} ticks {} worst {}", clock[0], seen, worst);
            need(t, seen, "SLASH", "DASH", "QI", "SMASH", "KINGDOM", "PURSUIT", "LEGION", "FINAL", "SWORD", "CRACK", "shield", "legion", "magic hurts", "qi hits");
            for (String s : List.of("SLASH", "DASH", "SMASH", "KINGDOM", "PURSUIT", "FINAL")) t.assertTrue(worst.getOrDefault(s, 0F) > 7, s + " never hurts: " + worst);
            over[0] = true;
            boss.discard();
            player.discard();
            clear(t);
            LOG.info("[VR] PASS {}", t.testInfo.getTestName());
        });
    }

    /** Mazes and houses: every chest can be reached from outside. */
    @GameTest(template = "empty", batch = "fungalruins", timeoutTicks = 4000)
    public static void fungalRuins(GameTestHelper t) {
        ServerLevel level = fungal(t);
        for (String name : List.of("overgrown_maze", "toadstool_house")) for (BlockPos from : List.of(new BlockPos(0, 60, 0), new BlockPos(2500, 60, -2500), new BlockPos(-4000, 60, 1500))) {
            BlockPos at = nearest(level, name, from);
            t.assertTrue(at != null, "no " + name + " near " + from);
            Structure type = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(Veilrealms.id(name));
            StructureStart start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(at), type, level.getChunk(at.getX() >> 4, at.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS));
            BoundingBox box = start.getBoundingBox();
            for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) level.getChunk(cx, cz);
            List<BlockPos> chests = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                if (level.getBlockEntity(p) instanceof ChestBlockEntity chest && chest.saveWithoutMetadata(level.registryAccess()).getString("LootTable").startsWith("veilrealms:chests/fungal_")) chests.add(p.immutable());
            }
            t.assertTrue(chests.size() == (name.equals("overgrown_maze") ? 3 : 2), chests.size() + " chests in " + name + " at " + at);
            BlockPos first = chests.get(0), beside = null;
            for (Direction d : Direction.Plane.HORIZONTAL) if (standable(level, first.relative(d))) beside = first.relative(d);
            t.assertTrue(beside != null, "no place in front of the chest at " + first);
            Set<BlockPos> walk = walk(level, beside, box.inflatedBy(3));
            long lost = chests.stream().filter(p -> !near(walk, p)).count();
            boolean out = walk.stream().anyMatch(p -> !box.isInside(p));
            LOG.info("[VR] {} at {}, {} blocks away, unreachable chests {}, way out {}", name, at, (int) Math.sqrt(from.atY(0).distSqr(at.atY(0))), lost, out);
            t.assertTrue(lost == 0 && out, name + " at " + at + ": unreachable chests " + lost + ", way out " + out);
        }
        pass(t);
    }

    /** The three creatures hurt their target, a dead sporeling leaves a cloud, a beetle that rams a wall lies on its back, and the altar wakes Pandea. */
    @GameTest(template = "empty", batch = "fungalmobs", timeoutTicks = 1200)
    public static void fungalMobs(GameTestHelper t) {
        open(t);
        Set<String> seen = new java.util.TreeSet<>();
        var types = List.of(ModEntities.SPORELING.get(), ModEntities.DUSK_BEETLE.get(), ModEntities.MYCONID.get());
        var victim = dummy(t);
        var post = t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 13.5));
        for (int i = 0; i < 3; i++) {
            int n = i;
            t.runAfterDelay(1 + i * 170, () -> {
                victim.setHealth(1000);
                victim.removeAllEffects();
                victim.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                victim.moveTo(post);
                var mob = t.spawn(types.get(n), new BlockPos(8, 2, 6));
                mob.setTarget(victim);
                t.runAfterDelay(155, () -> {
                    String name = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(types.get(n)).getPath();
                    LOG.info("[VR] {} did {} damage, effects {}", name, 1000 - victim.getHealth(), victim.getActiveEffects());
                    if (victim.getHealth() < 1000) seen.add(name);
                    if (n == 2 && victim.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) seen.add("myconid poisons");
                    mob.hurt(mob.damageSources().generic(), 5000);
                    if (n == 0 && !t.getLevel().getEntitiesOfClass(net.minecraft.world.entity.AreaEffectCloud.class, mob.getBoundingBox().inflate(3)).isEmpty()) seen.add("cloud");
                });
            });
        }
        com.veilrealms.entity.FungalMob.DuskBeetle[] charging = {null};
        t.runAfterDelay(520, () -> {
            victim.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            victim.moveTo(post);
            for (int x = 5; x <= 11; x++) t.setBlock(new BlockPos(x, 2, 10), Blocks.STONE); // low enough to look over
            charging[0] = t.spawn(ModEntities.DUSK_BEETLE.get(), new BlockPos(8, 2, 5));
        });
        // planned from the start: many new steps inside of a step can crash the test runner
        for (int k = 521; k < 720; k++) t.runAfterDelay(k, () -> {
                var beetle = charging[0];
                if (!beetle.isAlive()) return;
                beetle.setTarget(victim);
                if (beetle.state() != com.veilrealms.entity.FungalMob.DuskBeetle.State.FLIPPED) return;
                seen.add("flipped");
                float before = beetle.getHealth();
                beetle.invulnerableTime = 0;
                beetle.hurt(beetle.damageSources().magic(), 10);
                LOG.info("[VR] a beetle on its back loses {} of 10", before - beetle.getHealth());
                if (Math.abs(before - beetle.getHealth() - 20) < 0.1F) seen.add("soft belly");
                beetle.discard();
        });
        t.runAfterDelay(740, () -> {
            need(t, seen, "sporeling", "dusk_beetle", "myconid", "myconid poisons", "cloud", "flipped", "soft belly");
            for (int x = 5; x <= 11; x++) t.setBlock(new BlockPos(x, 2, 10), Blocks.AIR);
            BlockPos altar = new BlockPos(8, 2, 8);
            t.setBlock(altar, ModBlocks.PLAGUE_ALTAR.get());
            ServerPlayer player = t.makeMockServerPlayerInLevel();
            player.setGameMode(GameType.SURVIVAL);
            for (var type : List.of(ModEntities.MAGICIAN.get(), ModEntities.SHADOW_SHARK.get(), ModEntities.HYDRA.get(), ModEntities.FORSAKEN_KNIGHT.get())) com.veilrealms.entity.boss.BossProgress.credit(player, type);
            t.assertTrue(Realm.FUNGAL.goals(player).equals(List.of(Realm.FUNGAL.finalBoss())), "the key leads to " + Realm.FUNGAL.goals(player));
            t.useBlock(altar, player);
            t.assertTrue(t.getLevel().getEntities(ModEntities.PANDEA.get(), e -> true).size() == 1, "Pandea did not wake");
            player.discard();
            clear(t);
            pass(t);
        });
    }

    /** A spore grows into a whole mushroom. */
    @GameTest(template = "empty", batch = "fungalspore", timeoutTicks = 100)
    public static void fungalSpore(GameTestHelper t) {
        open(t);
        BlockPos at = new BlockPos(8, 2, 8);
        t.setBlock(at.below(), ModBlocks.SPORE_GRASS.get());
        t.setBlock(at, ModBlocks.GLOWCAP_SPORE.get());
        BlockPos world = t.absolutePos(at);
        for (int i = 0; i < 60 && t.getBlockState(at).is(ModBlocks.GLOWCAP_SPORE); i++) ((net.minecraft.world.level.block.SaplingBlock) ModBlocks.GLOWCAP_SPORE.get()).performBonemeal(t.getLevel(), t.getLevel().random, world, t.getBlockState(at));
        long caps = BlockPos.betweenClosedStream(world.offset(-9, 0, -9), world.offset(9, 20, 9)).filter(p -> t.getLevel().getBlockState(p).is(ModBlocks.GLOWCAP)).count();
        LOG.info("[VR] the spore became {} with {} blocks of cap", t.getBlockState(at), caps);
        t.assertTrue(t.getBlockState(at).is(ModBlocks.FUNGAL_STEM) && caps > 20, "the spore did not grow");
        for (BlockPos p : BlockPos.betweenClosed(world.offset(-9, 0, -9), world.offset(9, 20, 9))) if (t.getLevel().getBlockState(p).is(ModBlocks.GLOWCAP) || t.getLevel().getBlockState(p).is(ModBlocks.CAP_GILLS) || t.getLevel().getBlockState(p).is(ModBlocks.FUNGAL_STEM)) t.getLevel().removeBlock(p, false);
        clear(t);
        pass(t);
    }

    private static ServerPlayer onStage(GameTestHelper t, int size) {
        BlockPos ground = t.absolutePos(new BlockPos(8, 1, 8));
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-size, 0, -size), ground.offset(size, 0, size))) t.getLevel().setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        ServerPlayer player = survivor(t);
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        return player;
    }

    /** Shadow Masquerade: one wrong guess hurts, three right ones make her helpless, and nobody guessing at all is lost. */
    @GameTest(template = "empty", batch = "masquerade", timeoutTicks = 3000)
    public static void pandeaMasquerade(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var lord = t.spawn(ModEntities.PANDEA.get(), new BlockPos(8, 2, 8));
        ServerPlayer player = onStage(t, 20);
        var post = t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 12.5));
        var trial = lord.masquerade();
        int[] stage = {0}, clock = {0}, wrong = {0}, right = {0}, moved = {0};
        float[] value = {0};
        net.minecraft.world.phys.Vec3[] shown = {null};
        t.onEachTick(() -> {
            if (stage[0] < 0) return;
            lord.setTarget(player);
            clock[0]++;
            float health = player.getHealth();
            player.setHealth(200);
            player.moveTo(post);
            switch (stage[0]) {
                case 0 -> {
                    if (clock[0] == 30) {
                        t.assertTrue(!trial.isActive(), "masquerade at full health");
                        value[0] = blow(lord);
                        lord.setHealth(lord.getMaxHealth() * 0.6F);
                    }
                    if (!trial.isActive()) {
                        t.assertTrue(clock[0] < 300, "the masquerade never starts");
                        return;
                    }
                    t.assertTrue(trial.masks().size() == 6 && lord.isInvisible(), trial.masks().size() + " figures, invisible " + lord.isInvisible());
                    t.assertTrue(trial.truth().isLit() && trial.masks().stream().filter(com.veilrealms.entity.boss.ShadowMask::isLit).count() == 1, "nobody can see which one she is");
                    t.assertTrue(blow(lord) == 0, "hurt while she hides");
                    clock[0] = 0;
                    stage[0]++;
                }
                case 1 -> {
                    if (trial.isExposed()) {
                        LOG.info("[VR] masquerade won after {} s, right {} wrong {}, she had moved in {} rounds", clock[0] / 20, right[0], wrong[0], moved[0]);
                        t.assertTrue(right[0] == 3 && wrong[0] == 1 && moved[0] >= 1, "right " + right[0] + " wrong " + wrong[0] + " moved " + moved[0]);
                        t.assertTrue(!lord.isInvisible() && !lord.isNoGravity() && level.getEntities(ModEntities.SHADOW_MASK.get(), e -> e.isAlive()).isEmpty(), "something is left over");
                        float hit = blow(lord);
                        t.assertTrue(Math.abs(hit - value[0] * 2) < 0.2, "helpless she takes " + hit + " instead of twice " + value[0]);
                        clock[0] = 0;
                        stage[0]++;
                        return;
                    }
                    t.assertTrue(trial.isPlaying() && clock[0] < 1200, "not over after " + clock[0]);
                    var truth = trial.truth();
                    if (trial.mood() == com.veilrealms.entity.boss.ShadowMask.Mood.SHOW) shown[0] = truth.position();
                    if (trial.mood() == com.veilrealms.entity.boss.ShadowMask.Mood.DANCE) {
                        t.assertTrue(!truth.isLit() && !truth.isCurrentlyGlowing(), "the light still shows her");
                        truth.hurt(level.damageSources().playerAttack(player), 5); // too early: does not count
                        t.assertTrue(trial.mood() == com.veilrealms.entity.boss.ShadowMask.Mood.DANCE, "struck while they dance");
                    }
                    if (trial.mood() != com.veilrealms.entity.boss.ShadowMask.Mood.GUESS) return;
                    if (wrong[0] == 0) {
                        int before = trial.masks().size();
                        var other = trial.masks().stream().filter(m -> m != truth).findFirst().orElseThrow();
                        other.hurt(level.damageSources().playerAttack(player), 5);
                        t.assertTrue(trial.masks().size() == before - 1 && player.getHealth() < 200, "a wrong guess costs nothing: " + player.getHealth());
                        wrong[0]++;
                        return;
                    }
                    if (truth.position().distanceTo(shown[0]) > 3) moved[0]++;
                    truth.hurt(level.damageSources().playerAttack(player), 5);
                    t.assertTrue(trial.mood() == com.veilrealms.entity.boss.ShadowMask.Mood.FOUND, "the right one does not count");
                    right[0]++;
                }
                case 2 -> {
                    if (trial.isActive()) {
                        t.assertTrue(clock[0] < 3 || !lord.isCasting(), "helpless, but still casting");
                        return;
                    }
                    t.assertTrue(clock[0] > 60 && clock[0] < 85, "helpless for " + clock[0] + " ticks");
                    lord.setHealth(500);
                    trial.begin(level);
                    clock[0] = 0;
                    stage[0]++;
                }
                case 3 -> { // nobody strikes
                    if (trial.isActive()) {
                        t.assertTrue(clock[0] < 500, "never ends");
                        return;
                    }
                    LOG.info("[VR] nobody guessed: over after {} ticks, she has {} health, player lost {}", clock[0], lord.getHealth(), 200 - health);
                    t.assertTrue(Math.abs(lord.getHealth() - 500 - lord.getMaxHealth() * 0.1F) < 1, "healed " + (lord.getHealth() - 500));
                    t.assertTrue(!lord.isInvisible() && !lord.isNoGravity() && trial.masks().isEmpty(), "something is left over");
                    stage[0] = -1;
                    player.discard();
                    clear(t);
                    pass(t);
                }
                default -> {}
            }
        });
    }

    private static void look(ServerPlayer player, net.minecraft.world.phys.Vec3 at) {
        var to = at.subtract(player.position());
        player.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
        player.setXRot(0);
    }

    /** The Last Light: seen shadows stand still, others come and hurt; running blows the flame out; four candles and she is helpless; or she heals. */
    @GameTest(template = "empty", batch = "vigil", timeoutTicks = 3000)
    public static void pandeaVigil(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var lord = t.spawn(ModEntities.PANDEA.get(), new BlockPos(8, 2, 8));
        ServerPlayer player = onStage(t, 24);
        var trial = lord.vigil();
        int[] stage = {0}, clock = {0};
        float[] value = {0};
        net.minecraft.world.phys.Vec3[] at = {null, null};
        player.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 14.5)));
        t.onEachTick(() -> {
            if (stage[0] < 0) return;
            lord.setTarget(player);
            clock[0]++;
            float lost = 200 - player.getHealth();
            player.setHealth(200);
            switch (stage[0]) {
                case 0 -> {
                    if (clock[0] == 30) {
                        t.assertTrue(!trial.isActive(), "dark at full health");
                        value[0] = blow(lord);
                        lord.setHealth(lord.getMaxHealth() * 0.3F);
                    }
                    if (!trial.isActive()) {
                        t.assertTrue(clock[0] < 300, "the light never goes out");
                        return;
                    }
                    t.assertTrue(!lord.masquerade().isActive(), "both games at once");
                    t.assertTrue(trial.lights().size() == 5 && trial.lit() == 0 && trial.needed() == 4 && trial.lights().get(0).isLit(), trial.lights().size() + " lights, lit " + trial.lit());
                    t.assertTrue(blow(lord) == 0, "hurt while she hovers");
                    at[0] = trial.lights().get(0).position();
                    player.moveTo(at[0].x + 5, player.getY(), at[0].z);
                    clock[0] = 0;
                    stage[0]++;
                }
                case 1 -> { // a shadow that is looked at
                    if (trial.stalkers().isEmpty()) return;
                    t.assertTrue(trial.stalkers().size() == 3, trial.stalkers().size() + " shadows");
                    var first = trial.stalkers().get(0);
                    look(player, first.position());
                    if (clock[0] == 24) at[1] = first.position();
                    if (clock[0] > 26) t.assertTrue(first.isFrozen() && first.position().distanceTo(at[1]) < 0.01, "moves although it is seen");
                    if (clock[0] < 55) return;
                    clock[0] = 0;
                    stage[0]++;
                }
                case 2 -> { // and nobody looks any more
                    player.moveTo(at[0].x + 5, player.getY(), at[0].z);
                    player.setXRot(-90);
                    t.assertTrue(clock[0] < 150, "nobody comes");
                    if (lost < 1) return;
                    LOG.info("[VR] caught after {} ticks, {} damage", clock[0], lost);
                    var other = trial.stalkers().get(1);
                    other.hurt(level.damageSources().playerAttack(player), 5);
                    t.assertTrue(Math.abs(other.position().subtract(at[0]).horizontalDistance() - 18) < 0.5 && other.isAlive(), "a blow does not send it back");
                    clock[0] = 0;
                    stage[0]++;
                }
                case 3 -> { // running
                    if (clock[0] < 4) {
                        player.moveTo(at[0].x + 1.5, player.getY(), at[0].z);
                        return;
                    }
                    if (clock[0] == 4) {
                        t.assertTrue(trial.carries(player), "no flame from the fire");
                        player.setSprinting(true);
                        player.moveTo(at[0].x + 2.7, player.getY(), at[0].z); // out of reach of the fire, but still in its light
                        return;
                    }
                    t.assertTrue(clock[0] < 40, "running does not blow it out");
                    if (trial.carries(player)) return;
                    t.assertTrue(clock[0] > 25, "out after " + clock[0]);
                    player.setSprinting(false);
                    clock[0] = 0;
                    stage[0]++;
                }
                case 4 -> { // walking
                    player.moveTo(at[0].x + (clock[0] < 4 ? 1.5 : 2.7), player.getY(), at[0].z);
                    t.assertTrue(clock[0] < 6 || trial.carries(player), "walking blows it out");
                    if (clock[0] < 40) return;
                    clock[0] = 0;
                    stage[0]++;
                }
                case 5 -> { // from candle to candle
                    if (trial.isExposed()) {
                        t.assertTrue(!lord.isNoGravity() && level.getEntities(ModEntities.VIGIL_LIGHT.get(), e -> e.isAlive()).isEmpty() && level.getEntities(ModEntities.NIGHT_STALKER.get(), e -> e.isAlive()).isEmpty(), "something is left over");
                        float hit = blow(lord);
                        t.assertTrue(Math.abs(hit - value[0] * 2) < 0.2, "helpless she takes " + hit + " instead of twice " + value[0]);
                        clock[0] = 0;
                        stage[0]++;
                        return;
                    }
                    t.assertTrue(trial.isPlaying() && clock[0] < 100, "four candles are not enough: " + trial.lit());
                    var next = trial.lights().stream().filter(l -> trial.carries(player) != l.isLit()).findFirst().orElse(null);
                    if (next != null) player.moveTo(next.getX() + 1.2, player.getY(), next.getZ());
                }
                case 6 -> {
                    if (trial.isActive()) return;
                    t.assertTrue(clock[0] > 60 && clock[0] < 85, "helpless for " + clock[0] + " ticks");
                    lord.setHealth(250);
                    trial.begin(level);
                    clock[0] = 0;
                    stage[0]++;
                }
                case 7 -> { // nobody plays
                    if (trial.isActive()) {
                        t.assertTrue(clock[0] < 600, "never ends");
                        return;
                    }
                    LOG.info("[VR] nobody lit anything: over after {} ticks, she has {} health", clock[0], lord.getHealth());
                    t.assertTrue(Math.abs(lord.getHealth() - 250 - lord.getMaxHealth() * 0.1F) < 1, "healed " + (lord.getHealth() - 250));
                    t.assertTrue(!lord.isNoGravity() && trial.lights().isEmpty() && trial.stalkers().isEmpty() && level.getEntities(ModEntities.VIGIL_LIGHT.get(), e -> e.isAlive()).isEmpty(), "something is left over");
                    stage[0] = -1;
                    player.discard();
                    clear(t);
                    pass(t);
                }
                default -> {}
            }
        });
    }

    /** Plays The Last Light eight times without any tricks: walks, turns no faster than a person, strikes at what comes close. It has to be possible, but not easy. */
    @GameTest(template = "empty", batch = "vigilplayed", timeoutTicks = 9000)
    public static void pandeaVigilPlayed(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var lord = t.spawn(ModEntities.PANDEA.get(), new BlockPos(8, 2, 8));
        ServerPlayer player = onStage(t, 24);
        var trial = lord.vigil();
        var middle = t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 8.5));
        int[] games = {0}, won = {0}, clock = {0}, rest = {0}, caught = {0}, best = {9999}, lit = {0};
        boolean[] playing = {false};
        t.onEachTick(() -> {
            if (games[0] < 0) return;
            if (lord.masquerade().isActive()) lord.masquerade().cancel(); // a lost game heals her into the phase of the other one
            lord.setTarget(player);
            clock[0]++;
            if (player.getHealth() < 190 && playing[0] && trial.isPlaying()) caught[0]++;
            player.setHealth(200);
            if (playing[0] && !trial.isPlaying()) {
                playing[0] = false;
                games[0]++;
                boolean win = trial.isExposed();
                if (win) {
                    won[0]++;
                    best[0] = Math.min(best[0], clock[0]);
                }
                LOG.info("[VR] game {}: {} after {} s, {} candles, caught {} times", games[0], win ? "won" : "lost", clock[0] / 20, win ? 4 : lit[0], caught[0]);
                trial.cancel();
                if (games[0] == 8) {
                    LOG.info("[VR] won {} of 8, fastest {} s", won[0], best[0] / 20);
                    t.assertTrue(won[0] > 0, "cannot be won");
                    games[0] = -1;
                    player.discard();
                    clear(t);
                    pass(t);
                    return;
                }
            }
            if (!playing[0]) {
                if (clock[0] < 60 && games[0] == 0) return;
                lord.setHealth(250);
                lord.teleportTo(middle.x, middle.y, middle.z); // without an altar the game is played where she stands
                trial.begin(level);
                player.moveTo(middle.x + 5, middle.y, middle.z);
                playing[0] = true;
                clock[0] = caught[0] = 0;
                return;
            }
            lit[0] = trial.lit();
            if (clock[0] < 20) return; // reads what is written on the screen
            if (rest[0] > 0) rest[0]--;
            var me = player.position();
            var close = trial.stalkers().stream().filter(s -> s.position().distanceTo(me) < 3.3).min(java.util.Comparator.comparingDouble(s -> s.position().distanceTo(me))).orElse(null);
            var next = trial.lights().stream().filter(l -> trial.carries(player) != l.isLit()).min(java.util.Comparator.comparingDouble(l -> l.position().distanceTo(me))).orElse(null);
            if (next == null) return;
            var way = (close != null && rest[0] == 0 ? close : next).position().subtract(me).multiply(1, 0, 1);
            float turn = net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-way.x, way.z)) - player.getYRot());
            float yaw = player.getYRot() + net.minecraft.util.Mth.clamp(turn, -30, 30);
            var step = net.minecraft.world.phys.Vec3.directionFromRotation(0, yaw).scale(0.216);
            boolean ahead = Math.abs(turn) < 40;
            if (close != null && rest[0] == 0) {
                if (ahead) {
                    close.hurt(level.damageSources().playerAttack(player), 5);
                    rest[0] = 13; // the time a sword needs
                }
                player.moveTo(me.x, me.y, me.z, yaw, 0);
            } else player.moveTo(me.x + (ahead ? step.x : 0), me.y, me.z + (ahead ? step.z : 0), yaw, 0);
        });
    }

    /** Feed the Black Hole: struck from behind the stars fly in, he falls down helpless without his shields; if nobody plays he heals. */
    @GameTest(template = "empty", batch = "starfall", timeoutTicks = 9000)
    public static void voidStarfall(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var lord = t.spawn(ModEntities.VOID.get(), new BlockPos(8, 2, 8));
        ServerPlayer player = onStage(t, 30);
        var trial = lord.starfall();
        int[] stage = {0}, clock = {0}, strikes = {0}, hurt = {0}, lost = {0};
        float[] value = {0};
        double[] farthest = {0}, roamed = {0}, height = {0};
        int[] next = {40};
        net.minecraft.world.phys.Vec3[] middle = {null};
        t.onEachTick(() -> {
            if (stage[0] < 0) return;
            lord.setTarget(player);
            clock[0]++;
            if (player.getHealth() < 199 && trial.isPlaying()) hurt[0]++;
            player.setHealth(200);
            player.invulnerableTime = 0;
            switch (stage[0]) {
                case 0 -> {
                    if (clock[0] == 30) {
                        t.assertTrue(!trial.isActive(), "stars at full health");
                        value[0] = blow(lord);
                        lord.setHealth(lord.getMaxHealth() * 0.4F); // with his five shields
                    }
                    if (!trial.isActive()) {
                        t.assertTrue(clock[0] < 400, "the stars never fall");
                        return;
                    }
                    t.assertTrue(trial.stars().size() == 5 && trial.needed() == 4 && lord.isPulling() && lord.isHoleGreat(), trial.stars().size() + " stars, needed " + trial.needed());
                    t.assertTrue(blow(lord) == 0, "hurt during the game");
                    clock[0] = 0;
                    stage[0]++;
                }
                case 1 -> {
                    if (trial.isExposed()) {
                        LOG.info("[VR] black hole fed after {} s with {} strikes, player hurt {} times, stars up to {} from the middle, lost {} times before", clock[0] / 20, strikes[0], hurt[0], farthest[0], lost[0]);
                        t.assertTrue(lord.shields() == 0 && !lord.isPulling() && !lord.isNoGravity(), "shields " + lord.shields() + ", hole " + lord.isPulling());
                        t.assertTrue(level.getEntities(ModEntities.LOST_STAR.get(), e -> e.isAlive()).isEmpty(), "stars left over");
                        float hit = blow(lord);
                        t.assertTrue(Math.abs(hit - value[0] * 2) < 0.2, "helpless he takes " + hit + " instead of twice " + value[0]);
                        clock[0] = 0;
                        stage[0]++;
                        return;
                    }
                    if (!trial.isActive()) { // too slow this time
                        t.assertTrue(++lost[0] < 12, "cannot be won");
                        lord.setHealth(lord.getMaxHealth() * 0.4F);
                        trial.begin(level);
                        clock[0] = 0;
                        next[0] = 40;
                        return;
                    }
                    t.assertTrue(clock[0] < 600, "not over after " + clock[0]);
                    var hole = trial.hole();
                    if (clock[0] < 5) middle[0] = hole;
                    roamed[0] = Math.max(roamed[0], hole.subtract(middle[0]).horizontalDistance());
                    height[0] = Math.max(height[0], hole.y - middle[0].y);
                    for (var star : trial.stars()) farthest[0] = Math.max(farthest[0], Math.hypot(star.getX() - middle[0].x, star.getZ() - middle[0].z));
                    if (clock[0] < next[0]) return; // two seconds to get behind the next one, and then the right moment
                    var star = trial.stars().get(strikes[0] % trial.stars().size());
                    var goal = lead(trial, star.position());
                    if (!trial.isLow((int) flight(star.position(), goal))) return;
                    next[0] = clock[0] + 40;
                    var out = star.position().subtract(goal).multiply(1, 0, 1).normalize();
                    boolean good = strikes[0] % 3 != 1; // and every third one goes the wrong way
                    player.moveTo(star.getX() + out.x * 2, star.getY(), star.getZ() + out.z * 2, (float) Math.toDegrees(Math.atan2(good ? out.x : out.z, good ? -out.z : out.x)), 10);
                    star.hurt(level.damageSources().playerAttack(player), 5);
                    strikes[0]++;
                }
                case 2 -> {
                    if (trial.isActive()) {
                        t.assertTrue(clock[0] < 3 || !lord.isCasting(), "helpless, but still casting");
                        return;
                    }
                    t.assertTrue(clock[0] > 60 && clock[0] < 85, "helpless for " + clock[0] + " ticks");
                    LOG.info("[VR] the hole went {} blocks away from the middle and {} up", roamed[0], height[0]);
                    t.assertTrue(farthest[0] < 25.5, "a star flew " + farthest[0] + " blocks away");
                    t.assertTrue(roamed[0] > 3 && roamed[0] < 18, "the hole went " + roamed[0] + " blocks away");
                    t.assertTrue(height[0] > 3 && height[0] < 4.5, "the hole rose by " + height[0]);
                    lord.setHealth(lord.getMaxHealth() * 0.3F);
                    // without an altar the game is played wherever he is, and the hole may have taken him to the edge
                    lord.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 8.5)));
                    trial.begin(level);
                    clock[0] = hurt[0] = 0;
                    player.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 18.5)));
                    stage[0]++;
                }
                case 3 -> { // nobody plays: he throws stars, and in the end everything bursts
                    if (trial.isActive()) return;
                    LOG.info("[VR] nobody played: over after {} ticks, health {}, thrown stars and the hole hurt {} times, fed {}", clock[0], lord.getHealth(), hurt[0], trial.fed());
                    t.assertTrue(trial.fed() == 0, "the hole feeds itself: " + trial.fed());
                    LOG.info("[VR] his own attacks: rifts hit {} times, the blade {} times", trial.riftHits(), trial.bladeHits());
                    t.assertTrue(hurt[0] > 0, "nothing he throws ever hits");
                    t.assertTrue(trial.riftHits() >= 2 && trial.bladeHits() >= 2, "rifts " + trial.riftHits() + ", blade " + trial.bladeHits());
                    t.assertTrue(!lord.isInvisible() && !lord.isNoGravity(), "still in his portal");
                    t.assertTrue(clock[0] >= com.veilrealms.entity.boss.StarfallTrial.TIME && Math.abs(lord.getHealth() - lord.getMaxHealth() * 0.4F) < 1, "healed to " + lord.getHealth());
                    stage[0] = -1;
                    player.discard();
                    clear(t);
                    pass(t);
                }
                default -> {}
            }
        });
    }

    /** Where the hole will be when a star that is struck here arrives. */
    static net.minecraft.world.phys.Vec3 lead(com.veilrealms.entity.boss.StarfallTrial trial, net.minecraft.world.phys.Vec3 from) {
        var to = trial.hole();
        for (int i = 0; i < 3; i++) to = trial.hole().add(trial.drift().scale(flight(from, to)));
        return to;
    }

    /** Ticks that a star needs. */
    static double flight(net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to) {
        return -Math.log(Math.max(0.08, 1 - 0.045 * to.subtract(from).horizontalDistance())) / 0.046;
    }

    private static List<MagicCircle> circles(GameTestHelper t, MagicCircle.Kind kind) {
        return new ArrayList<>(t.getLevel().getEntities(ModEntities.MAGIC_CIRCLE.get(), c -> c.kind() == kind));
    }

    private static List<SkyMissile> missiles(GameTestHelper t, SkyMissile.Kind kind) {
        return new ArrayList<>(t.getLevel().getEntities(ModEntities.SKY_MISSILE.get(), c -> c.kind() == kind));
    }

    /** Blows push the victim away; without this most skills would soon miss it. */
    static void keep(LivingEntity victim, net.minecraft.world.phys.Vec3 post, double leash) {
        if (victim.position().distanceTo(post) > leash) {
            victim.moveTo(post);
            victim.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        }
    }

    @GameTest(template = "empty", batch = "sky0", timeoutTicks = 1500)
    public static void witchSkills(GameTestHelper t) {
        open(t);
        var boss = t.spawn(ModEntities.TORNADO_WITCH.get(), new BlockPos(8, 2, 5));
        var victim = dummy(t);
        var post = victim.position();
        Set<String> seen = new java.util.TreeSet<>();
        float[] light = {0};
        t.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            boss.setHealth(400);
            float lost = 1000 - victim.getHealth();
            if (!circles(t, MagicCircle.Kind.TORNADO).isEmpty() && victim.getDeltaMovement().y > 0.4) seen.add("thrown by a tornado");
            if (about(lost, 10.4)) seen.add("thunder");
            for (var c : circles(t, MagicCircle.Kind.JUDGEMENT)) {
                if (c.radius() == 7) seen.add("judgement");
                if (c.tickCount < c.delay() - 1 && about(lost, 3.9)) seen.add("burns too early");
                if (c.tickCount >= c.delay() && lost >= 3.8) light[0] += 3.9F;
            }
            victim.setHealth(1000);
            keep(victim, post, 6);
        });
        t.runAfterDelay(1000, () -> {
            LOG.info("[VR] judgement did {} damage in all", light[0]);
            need(t, seen, "thrown by a tornado", "thunder", "judgement");
            t.assertTrue(!seen.contains("burns too early") && light[0] > 30, "judgement: " + light[0] + " " + seen);
            loot(t, boss, seen, item("storm_fan"), net.minecraft.world.item.Items.WIND_CHARGE, ModItems.MOONSILVER_INGOT.get());
        });
    }

    /** Fire from the air, servants from below, and the change into ARMAGEDDON, even after a blow that should have killed him. */
    @GameTest(template = "empty", batch = "sky1", timeoutTicks = 2400)
    public static void ghastSkills(GameTestHelper t) {
        open(t);
        var boss = t.spawn(ModEntities.GHASTANIOUS.get(), new BlockPos(8, 8, 5));
        var victim = dummy(t);
        var post = victim.position();
        Set<String> seen = new java.util.TreeSet<>();
        Set<Integer> servants = new HashSet<>();
        int[] most = {0, 0};
        t.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            float lost = 1000 - victim.getHealth();
            if (!boss.isArmageddon()) {
                if (missiles(t, SkyMissile.Kind.FIREBALL).size() >= 5) seen.add("machinegun");
                if (about(lost, 3.25)) seen.add("fireball hits");
                if (about(lost, 15.6)) seen.add("meteor");
                most[0] = Math.max(most[0], circles(t, MagicCircle.Kind.SUMMON).size());
                for (var e : t.getLevel().getEntities(ModEntities.HELL_THRALL.get(), e -> true)) {
                    servants.add(e.getId());
                    if (e.isRising()) seen.add("climbs out of the ground");
                    if (e.tickCount > 60) e.discard(); // the victim should not be buried under them
                }
                if (boss.tickCount < 900) boss.setHealth(450);
            } else {
                victim.invulnerableTime = 0; // or a blow right after that of a copy counts only for the difference
                if (lost > 15.5) seen.add("dagger"); // a copy may strike in the same moment; nothing else is this strong
                if (about(lost, 7.8)) seen.add("echo hits");
                if (!circles(t, MagicCircle.Kind.FIRE).isEmpty()) seen.add("trail of fire");
                for (var e : t.getLevel().getEntities(ModEntities.BOSS_ECHO.get(), e -> true)) {
                    seen.add("echoes");
                    most[1] = Math.max(most[1], e.tickCount);
                }
            }
            victim.setHealth(1000);
            keep(victim, post, 8);
        });
        t.runAfterDelay(900, () -> {
            LOG.info("[VR] {} circles, {} servants", most[0], servants.size());
            need(t, seen, "machinegun", "fireball hits", "meteor", "climbs out of the ground");
            t.assertTrue(most[0] == 4 && servants.size() == 12, most[0] + " circles and " + servants.size() + " servants for one player");
            boss.invulnerableTime = 0;
            boss.hurt(boss.damageSources().mobAttack(victim), 100000);
            t.assertTrue(boss.isAlive() && !boss.isDeadOrDying(), "died without changing");
        });
        t.runAfterDelay(1000, () -> {
            t.assertTrue(boss.isArmageddon() && boss.getName().getString().toUpperCase(java.util.Locale.ROOT).contains("ARMAGEDDON"), "name after the change: " + boss.getName().getString());
            t.assertTrue(Math.abs(boss.getHealth() / boss.getMaxHealth() - 0.7) < 0.03, "health after the change: " + boss.getHealth());
            t.assertTrue(boss.getBbHeight() < 3 && boss.getMainHandItem().is(ModItems.INFERNO_DAGGER.get()), "body after the change");
        });
        t.runAfterDelay(1700, () -> {
            LOG.info("[VR] echoes lasted {} ticks", most[1]);
            need(t, seen, "dagger", "echo hits", "trail of fire", "echoes");
            t.assertTrue(most[1] <= 100, "echoes lasted " + most[1] + " ticks");
            boss.invulnerableTime = 0;
            boss.hurt(boss.damageSources().mobAttack(victim), 100000);
            t.assertTrue(!boss.isAlive(), "changed twice");
            loot(t, boss, seen, ModItems.INFERNO_DAGGER.get(), net.minecraft.world.item.Items.GHAST_TEAR);
        });
    }

    private static final int A = 20, A_FAIL = 60, B = 640, C = 1120;

    /** The three trials of the crater: machines and shield, bombs and safe places, and the falling floor. */
    @GameTest(template = "empty", batch = "sky2", timeoutTicks = 2400)
    public static void ghastTrials(GameTestHelper t) {
        open(t);
        var boss = t.spawn(ModEntities.GHASTANIOUS.get(), new BlockPos(8, 10, 5));
        var victim = dummy(t);
        var post = victim.position();
        Set<String> seen = new java.util.TreeSet<>();
        int[] count = new int[3];
        net.minecraft.world.phys.Vec3[] safest = {null};
        BlockPos ground = victim.blockPosition().below(); // a floor as wide as the crater
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-38, 0, -38), ground.offset(38, 0, 38))) t.getLevel().setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        t.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            float lost = 1000 - victim.getHealth();
            // only the trials: his other attacks have a test of their own
            missiles(t, SkyMissile.Kind.FIREBALL).forEach(net.minecraft.world.entity.Entity::discard);
            for (var kind : List.of(MagicCircle.Kind.METEOR, MagicCircle.Kind.SUMMON)) circles(t, kind).forEach(net.minecraft.world.entity.Entity::discard);
            victim.clearFire();
            if (about(lost, 18.2)) seen.add("too late");
            if (about(lost, 16.9)) seen.add("bombed");
            if (lost >= 16.8 && safest[0] != null) seen.add("bombed in the safe place");
            if (about(lost, 3.9) && !circles(t, MagicCircle.Kind.TILE).isEmpty()) seen.add("lava");
            victim.setHealth(1000);
            keep(victim, safest[0] == null ? post : safest[0], 0.3);
        });
        t.runAfterDelay(A, () -> {
            boss.invulnerableTime = 0;
            float before = boss.getHealth();
            boss.hurt(boss.damageSources().magic(), 20);
            float shielded = before - boss.getHealth();
            t.assertTrue(boss.isShielded() && shielded > 0, "no shield at the start");
            boss.trials().begin(t.getLevel(), CraterTrials.Trial.DEVICES);
            var devices = List.copyOf(boss.trials().devices());
            t.assertTrue(devices.size() == 3, devices.size() + " machines");
            for (int i = 0; i < 3; i++) t.assertTrue(devices.get(i).distanceTo(devices.get((i + 1) % 3)) > 5, "machines next to each other");
            ServerPlayer player = survivor(t);
            devices.get(0).interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
            devices.get(1).hurt(boss.damageSources().playerAttack(player), 1);
            t.runAfterDelay(5, () -> {
                t.assertTrue(boss.isShielded(), "two machines were enough");
                devices.get(2).interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
                player.discard();
            });
            t.runAfterDelay(8, () -> {
                t.assertTrue(!boss.isShielded() && boss.trials().current() == null && devices.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved), "shield still up");
                boss.invulnerableTime = 0;
                float now = boss.getHealth();
                boss.hurt(boss.damageSources().magic(), 20);
                float open = now - boss.getHealth();
                LOG.info("[VR] damage with shield {} without {}", shielded, open);
                t.assertTrue(Math.abs(open - shielded * 2) < 0.1, "shield lets through " + shielded + " of " + open);
            });
        });
        t.runAfterDelay(A_FAIL, () -> boss.trials().begin(t.getLevel(), CraterTrials.Trial.DEVICES));
        t.runAfterDelay(A_FAIL + 540, () -> need(t, seen, "too late"));
        for (int i = 0; i < 3; i++) {
            int n = i;
            t.runAfterDelay(B + i * 150, () -> {
                boss.setHealth(boss.getMaxHealth() * new float[] {1, 0.6F, 0.32F}[n]);
                t.runAfterDelay(20, () -> boss.trials().begin(t.getLevel(), CraterTrials.Trial.BOMBS));
                t.runAfterDelay(24, () -> {
                    var bombs = List.copyOf(boss.trials().bombs());
                    count[n] = bombs.size();
                    t.assertTrue(boss.phase() == n + 1, "phase " + boss.phase());
                    net.minecraft.world.phys.Vec3 safe = null;
                    for (double r = 0; r < 14 && safe == null; r += 0.5) for (int k = 0; k < 32 && safe == null; k++) {
                        var p = victim.position().add(Math.cos(k * Math.PI / 16) * r, 0, Math.sin(k * Math.PI / 16) * r);
                        if (bombs.stream().allMatch(b -> Math.hypot(b.x - p.x, b.z - p.z) > 4.5)) safe = p;
                    }
                    t.assertTrue(safe != null, "no safe place within 14 blocks in phase " + (n + 1));
                    LOG.info("[VR] victim {} post {} target {} boss {} away, nearest bomb {}", victim.position(), post, boss.getTarget(), boss.distanceTo(victim), bombs.stream().min(java.util.Comparator.comparingDouble(b -> b.distanceTo(victim.position()))));
                    LOG.info("[VR] phase {}: {} bombs, safe place {} blocks away", n + 1, bombs.size(), String.format("%.1f", safe.distanceTo(victim.position())));
                    if (n < 2) return;
                    safest[0] = safe;
                    seen.add("stands in the safe place");
                });
                if (n == 2) t.runAfterDelay(100, () -> safest[0] = null); // the blast came 95 ticks after this
                if (n == 2) t.runAfterDelay(104, () -> boss.trials().begin(t.getLevel(), CraterTrials.Trial.FLOOR));
            });
        }
        t.runAfterDelay(B + 440, () -> {
            need(t, seen, "bombed", "stands in the safe place");
            t.assertTrue(!seen.contains("bombed in the safe place"), "the safe place was hit");
            t.assertTrue(count[0] > 10 && count[0] < count[1] && count[1] < count[2], "bombs per phase: " + java.util.Arrays.toString(count));
        });
        t.runAfterDelay(C, () -> {
            seen.remove("lava");
            boss.trials().begin(t.getLevel(), CraterTrials.Trial.FLOOR);
        });
        t.runAfterDelay(C + 450, () -> {
            need(t, seen, "lava");
            t.assertTrue(boss.trials().current() == null, "the floor never stops falling");
            clear(t);
            pass(t);
        });
    }

    @GameTest(template = "empty", batch = "sky3", timeoutTicks = 2400)
    public static void dragoonSkills(GameTestHelper t) {
        open(t);
        var boss = t.spawn(ModEntities.DRAGOON.get(), new BlockPos(8, 2, 5));
        var victim = dummy(t);
        var post = victim.position();
        Set<String> seen = new java.util.TreeSet<>();
        int[] dives = {0, 0};
        t.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            boss.setHealth(boss.getMaxHealth() * 0.3F);
            float lost = 1000 - victim.getHealth();
            if (about(lost, 4.55)) seen.add("breath");
            if (!circles(t, MagicCircle.Kind.FIELD).isEmpty()) seen.add("fields");
            if (about(lost, 11.7)) {
                seen.add("dive");
                if (t.getTick() - dives[0] < 90 && dives[0] > 0) seen.add("two dives");
                dives[0] = (int) t.getTick();
            }
            if (boss.isFlapping() && victim.getDeltaMovement().horizontalDistance() > 0.3) seen.add("wing");
            if (about(lost, 6.5)) seen.add("claw");
            if (about(lost, 10.4)) seen.add("claw wave");
            if (about(lost, 9.1)) seen.add("tail");
            if (!circles(t, MagicCircle.Kind.SEAL).isEmpty()) {
                seen.add("storm in the sky");
                if (!circles(t, MagicCircle.Kind.TORNADO).isEmpty() && !circles(t, MagicCircle.Kind.THUNDER).isEmpty()) seen.add("lightning and tornadoes");
                if (boss.getY() > post.y + 10) seen.add("in the eye");
            }
            if (lost > 25.9) seen.add("final stroke");
            victim.setHealth(1000);
            keep(victim, post, seen.contains("storm in the sky") && !circles(t, MagicCircle.Kind.SEAL).isEmpty() ? 1 : 9);
        });
        t.runAfterDelay(1900, () -> {
            need(t, seen, "breath", "fields", "dive", "two dives", "wing", "claw", "claw wave", "tail", "storm in the sky", "lightning and tornadoes", "in the eye", "final stroke");
            loot(t, boss, seen, item("tempest_edge"), item("dragon_scale"));
        });
    }

    /** In the real arena the fight uses the three sanctuaries that are built there, and the attackers can get to all of them. */
    @GameTest(template = "empty", batch = "arenashrines", timeoutTicks = 6000)
    public static void arenaShrines(GameTestHelper t) {
        ServerLevel level = sky(t);
        BlockPos at = arena(level, "fallen_cathedral");
        t.assertTrue(at != null, "no arena");
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            level.getChunk(cx + x, cz + z);
            level.setChunkForced(cx + x, cz + z, true);
        }
        BlockPos altar = null;
        for (BlockPos p : BlockPos.betweenClosed((cx << 4) - 4, 20, (cz << 4) - 4, (cx << 4) + 20, 250, (cz << 4) + 20)) if (level.getBlockState(p).is(ModBlocks.SERAPH_ALTAR.get())) altar = p.immutable();
        t.assertTrue(altar != null, "no altar near " + at);
        BlockPos home = altar;
        int[] fell = {0}, clock = {0};
        com.veilrealms.entity.boss.DarkAngel[] angel = {null};
        List<Sanctuary> shrines = new java.util.ArrayList<>();
        var victim = EntityType.VILLAGER.create(level); // without an opponent he would go back to sleep
        victim.setNoAi(true);
        victim.setInvulnerable(true);
        t.runAfterDelay(20, () -> ((BossAltarBlock) level.getBlockState(home).getBlock()).awaken(level, home, level.getBlockState(home)));
        t.runAfterDelay(90, () -> {
            victim.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 8.5);
            level.addFreshEntity(victim);
            var boss = level.getEntitiesOfClass(com.veilrealms.entity.boss.DarkAngel.class, new AABB(home).inflate(60)).get(0);
            boss.setTarget(victim);
            boss.sanctuaries().begin(level);
            shrines.addAll(boss.sanctuaries().shrines());
            t.assertTrue(shrines.size() == 3, shrines.size() + " sanctuaries");
            for (var s : shrines) t.assertTrue(level.getBlockState(s.blockPosition().below()).is(Blocks.LODESTONE) && Math.abs(Math.hypot(s.getX() - home.getX() - 0.5, s.getZ() - home.getZ() - 0.5) - 26) < 1, "a sanctuary at " + s.position() + " is not on its place");
            angel[0] = boss;
        });
        // from the start: a timer that is added by another timer can crash the test runner
        t.onEachTick(() -> {
            var boss = angel[0];
            if (boss == null || fell[0] >= 3) return;
            t.assertTrue(boss.isAlive(), "the angel is gone after " + fell[0] + " sanctuaries");
            clock[0]++;
            victim.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 8.5);
            boss.setTarget(victim);
            if (boss.sanctuaries().isActive()) return;
            LOG.info("[VR] sanctuary {} of the arena: {} after {} ticks", fell[0] + 1, shrines.get(fell[0]).state(), clock[0]);
            t.assertTrue(shrines.get(fell[0]).state() == Sanctuary.State.BROKEN, "nobody attacks sanctuary " + (fell[0] + 1));
            boss.sanctuaries().save(level); // on to the next one
            clock[0] = 0;
            if (++fell[0] < 3) {
                boss.sanctuaries().begin(level);
                return;
            }
            victim.discard();
            boss.hurt(level.damageSources().genericKill(), 1000000);
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) level.setChunkForced(cx + x, cz + z, false);
            pass(t);
        });
    }
    /** Somebody at the edge of the great nest is still in the fight: he does not give up, heal and raise his crystals again. */
    @GameTest(template = "empty", batch = "arenaedge", timeoutTicks = 3000)
    public static void arenaEdge(GameTestHelper t) {
        ServerPlayer player = survivor(t);
        ServerLevel level = sky(t);
        BlockPos at = arena(level, "storm_roost");
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            level.getChunk(cx + x, cz + z);
            level.setChunkForced(cx + x, cz + z, true);
        }
        BlockPos altar = null;
        for (BlockPos p : BlockPos.betweenClosed((cx << 4) - 4, 20, (cz << 4) - 4, (cx << 4) + 20, 250, (cz << 4) + 20)) if (level.getBlockState(p).is(ModBlocks.DRAGON_BEACON.get())) altar = p.immutable();
        BlockPos home = altar;
        player.teleportTo(level, home.getX() + 12, home.getY(), home.getZ(), 0, 0);
        player.hasChangedDimension();
        double[] far = {12};
        com.veilrealms.entity.boss.Dragoon[] dragon = {null};
        t.onEachTick(() -> {
            player.setHealth(player.getMaxHealth());
            player.moveTo(home.getX() + 0.5 + far[0], home.getY() + 1, home.getZ() + 0.5);
            player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            if (dragon[0] != null && dragon[0].isAlive() && far[0] > 20 && far[0] < 60) dragon[0].setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        });
        var near = new AABB(home).inflate(60);
        t.runAfterDelay(20, () -> ((BossAltarBlock) level.getBlockState(home).getBlock()).awaken(level, home, level.getBlockState(home)));
        t.runAfterDelay(260, () -> {
            dragon[0] = level.getEntitiesOfClass(com.veilrealms.entity.boss.Dragoon.class, near).get(0);
            t.assertTrue(dragon[0].getTarget() == player, "does not see the player but " + dragon[0].getTarget() + ", awakening or far: " + dragon[0].position().distanceTo(player.position()));
            level.getEntitiesOfClass(com.veilrealms.entity.boss.StormCrystal.class, near).get(0).hurt(level.damageSources().generic(), 50);
            far[0] = 52;
        });
        t.runAfterDelay(660, () -> {
            int crystals = level.getEntitiesOfClass(com.veilrealms.entity.boss.StormCrystal.class, near).size();
            LOG.info("[VR] player at the edge for 20 s: target {}, {} crystals", dragon[0].getTarget() == player, crystals);
            t.assertTrue(dragon[0].getTarget() == player && crystals == 7, "he gave up: target " + dragon[0].getTarget() + ", " + crystals + " crystals");
            far[0] = 100; // really gone
        });
        t.runAfterDelay(1060, () -> {
            int crystals = level.getEntitiesOfClass(com.veilrealms.entity.boss.StormCrystal.class, near).size();
            LOG.info("[VR] player gone for 20 s: target {}, {} crystals", dragon[0].getTarget(), crystals);
            t.assertTrue(dragon[0].getTarget() == null && crystals == 8, "fights on without anybody: " + dragon[0].getTarget() + ", " + crystals + " crystals");
            dragon[0].hurt(level.damageSources().genericKill(), 1000000);
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) level.setChunkForced(cx + x, cz + z, false);
            pass(t);
        });
    }

    /** In his real nest: eight crystals on eight pillars that heal him, and break. */
    @GameTest(template = "empty", batch = "roostcrystals", timeoutTicks = 4000)
    public static void roostCrystals(GameTestHelper t) {
        ServerLevel level = sky(t);
        BlockPos at = arena(level, "storm_roost");
        t.assertTrue(at != null, "no roost");
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            level.getChunk(cx + x, cz + z);
            level.setChunkForced(cx + x, cz + z, true);
        }
        BlockPos altar = null;
        for (BlockPos p : BlockPos.betweenClosed((cx << 4) - 4, 20, (cz << 4) - 4, (cx << 4) + 20, 250, (cz << 4) + 20)) if (level.getBlockState(p).is(ModBlocks.DRAGON_BEACON.get())) altar = p.immutable();
        t.assertTrue(altar != null, "no altar near " + at);
        BlockPos home = altar;
        t.runAfterDelay(20, () -> ((BossAltarBlock) level.getBlockState(home).getBlock()).awaken(level, home, level.getBlockState(home)));
        t.runAfterDelay(90, () -> {
            var near = new AABB(home).inflate(60);
            var crystals = level.getEntitiesOfClass(com.veilrealms.entity.boss.StormCrystal.class, near);
            var dragons = level.getEntitiesOfClass(com.veilrealms.entity.boss.Dragoon.class, near);
            LOG.info("[VR] {} dragons, crystals at heights {}", dragons.size(), crystals.stream().map(c -> c.getBlockY() - home.getY()).toList());
            t.assertTrue(dragons.size() == 1 && crystals.size() == 8, dragons.size() + " dragons and " + crystals.size() + " crystals");
            t.assertTrue(crystals.stream().allMatch(c -> c.getBlockY() - home.getY() >= 15 && c.getBlockY() - home.getY() <= 27), "a crystal is not on a pillar that a vent can reach");
            // from how many places on the ground can an archer see them?
            {
                int places = 0, seen = 0, blind = 0;
                int[] each = new int[8];
                for (int x = -46; x <= 46; x += 4) for (int z = -46; z <= 46; z += 4) {
                    if (Math.hypot(x, z) > 46) continue;
                    BlockPos stand = home.offset(x, 0, z);
                    if (!level.getBlockState(stand).getCollisionShape(level, stand).isEmpty() || !level.getBlockState(stand.above()).getCollisionShape(level, stand.above()).isEmpty()) continue;
                    var eye = net.minecraft.world.phys.Vec3.atBottomCenterOf(stand).add(0, 1.6, 0);
                    int here = 0;
                    for (int i = 0; i < 8; i++) {
                        var aim = crystals.get(i).getBoundingBox().getCenter();
                        if (level.clip(new net.minecraft.world.level.ClipContext(eye, aim, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, crystals.get(i))).getType() != net.minecraft.world.phys.HitResult.Type.MISS) continue;
                        here++;
                        each[i]++;
                    }
                    places++;
                    seen += here;
                    if (here == 0) blind++;
                }
                LOG.info("[VR] crystals from {} places on the ground: {} of 8 seen on average, {} places see none, worst crystal seen from {}", places, String.format("%.1f", seen / (double) places), blind, java.util.Arrays.stream(each).min().getAsInt());
                t.assertTrue(places > 250 && blind <= places / 50 && java.util.Arrays.stream(each).min().getAsInt() > places / 4, "the crystals are hidden: " + blind + " of " + places + " places see none");
            }
            var dragon = dragons.get(0);
            dragon.setHealth(500);
            t.runAfterDelay(100, () -> {
                float healed = dragon.getHealth() - 500;
                LOG.info("[VR] eight crystals healed {} in five seconds", healed);
                t.assertTrue(healed >= 160 && healed <= 240, "healed " + healed);
                crystals.get(0).hurt(level.damageSources().generic(), 50);
                t.assertTrue(dragon.getHealth() < 500 + healed, "breaking a crystal does not hurt him");
                dragon.hurt(level.damageSources().genericKill(), 100000);
            });
            t.runAfterDelay(110, () -> {
                t.assertTrue(level.getEntitiesOfClass(com.veilrealms.entity.boss.StormCrystal.class, near).isEmpty(), "crystals outlive the dragon");
                for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) level.setChunkForced(cx + x, cz + z, false);
                pass(t);
            });
        });
    }

    @GameTest(template = "empty", batch = "sky4", timeoutTicks = 2400)
    public static void angelSkills(GameTestHelper t) {
        open(t);
        var boss = t.spawn(ModEntities.DARK_ANGEL.get(), new BlockPos(8, 2, 5));
        var victim = dummy(t);
        var post = victim.position();
        Set<String> seen = new java.util.TreeSet<>();
        int[] most = {0};
        Set<Integer> thrown = new java.util.HashSet<>();
        for (int i = 0; i < 3; i++) boss.sanctuaries().save(t.getLevel()); // they have a test of their own
        t.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            boss.setHealth(boss.getMaxHealth() * 0.3F);
            float lost = 1000 - victim.getHealth();
            int feathers = missiles(t, SkyMissile.Kind.FEATHER).size();
            if (!boss.hasSixWings()) for (var m : missiles(t, SkyMissile.Kind.ORB)) thrown.add(m.getId());
            if (thrown.size() >= 9) seen.add("orbs"); // three volleys; near its victim an orb bursts before the next one is thrown
            if (about(lost, 7.8)) seen.add("orb or spear hits");
            if (missiles(t, SkyMissile.Kind.SPEAR).stream().filter(s -> s.tickCount <= 2).count() == 40) seen.add("40 spears");
            if (about(lost, 10.4)) seen.add("wings or step");
            if (!t.getLevel().getEntities(ModEntities.BOSS_ECHO.get(), e -> !e.isInferno()).isEmpty()) {
                seen.add("afterimage");
                if (boss.distanceTo(victim) < 3.5) seen.add("behind you");
            }
            if (!circles(t, MagicCircle.Kind.SIGIL).isEmpty()) seen.add("sigil");
            if (victim.hasEffect(net.minecraft.world.effect.MobEffects.WITHER)) seen.add("cursed");
            most[0] = Math.max(most[0], feathers);
            if (feathers > 40) seen.add("feathers");
            if (seen.contains("feathers") && feathers == 0 && lost > 10 && !boss.hasSixWings()) seen.add("feathers burst");
            if (boss.hasSixWings() && circles(t, MagicCircle.Kind.GATE).size() == 6) seen.add("six gates");
            if (seen.contains("six gates") && lost > 27) seen.add("seraph ends");
            victim.setHealth(1000);
            if (boss.hasSixWings()) victim.moveTo(boss.getX(), post.y, boss.getZ()); // in the very middle of it
            else keep(victim, post, feathers > 0 ? 1.5 : 7);
        });
        t.runAfterDelay(1700, () -> {
            LOG.info("[VR] up to {} feathers, {} dark orbs", most[0], thrown.size());
            need(t, seen, "orbs", "orb or spear hits", "40 spears", "wings or step", "afterimage", "behind you", "sigil", "cursed", "feathers", "feathers burst", "six gates", "seraph ends");
            loot(t, boss, seen, ModItems.BLACK_FEATHER.get(), item("fallen_wings"));
        });
    }

    private static float blow(com.veilrealms.entity.boss.RealmBoss boss) {
        boss.invulnerableTime = 0;
        float before = boss.getHealth();
        boss.hurt(boss.damageSources().magic(), 20);
        return before - boss.getHealth();
    }

    /** Three sanctuaries: 80%, 50%, 30% and 0% less damage; one that falls heals him and has to be held again; no phase can be skipped. */
    @GameTest(template = "empty", batch = "sky5", timeoutTicks = 5000)
    public static void angelSanctuaries(GameTestHelper t) {
        open(t);
        var boss = t.spawn(ModEntities.DARK_ANGEL.get(), new BlockPos(8, 2, 8));
        var trial = boss.sanctuaries();
        var victim = dummy(t);
        var post = victim.position();
        boolean[] defend = {true};
        int[] stage = {0}, clock = {0}, most = {0};
        float[] worst = {1};
        java.util.function.Supplier<List<FallenOne>> servants = () -> new ArrayList<>(t.getLevel().getEntities(ModEntities.FALLEN_ONE.get(), e -> true));
        t.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            victim.setHealth(1000);
            keep(victim, post, 5);
            most[0] = Math.max(most[0], servants.get().size());
            if (trial.isActive()) worst[0] = Math.min(worst[0], trial.shrines().get(trial.saved()).getHealth() / 100);
            // a defender who kills each of them three seconds after it has come up
            if (defend[0]) for (var e : servants.get()) if (e.tickCount > 90) e.discard();
            clock[0]++;
            switch (stage[0]) {
                case 0 -> {
                    if (clock[0] < 60) return;
                    t.assertTrue(trial.shrines().size() == 3, trial.shrines().size() + " sanctuaries");
                    for (int i = 0; i < 3; i++) t.assertTrue(trial.shrines().get(i).distanceTo(trial.shrines().get((i + 1) % 3)) > 7, "sanctuaries next to each other");
                    float hit = blow(boss);
                    t.assertTrue(Math.abs(hit - 4) < 0.1, "80% less of 20 is " + hit);
                    boss.invulnerableTime = 0;
                    boss.hurt(boss.damageSources().magic(), 100000);
                    t.assertTrue(boss.isAlive() && boss.getHealth() > boss.getMaxHealth() * 2 / 3, "phase 1 skipped, health " + boss.getHealth());
                    stage[0]++;
                }
                case 1 -> {
                    if (trial.isActive()) {
                        var shrine = trial.shrines().get(0);
                        shrine.hurt(boss.damageSources().mobAttack(victim), 50);
                        t.assertTrue(shrine.getHealth() > 50, "anybody can hurt the sanctuary");
                    }
                    if (trial.saved() == 0) return;
                    LOG.info("[VR] first sanctuary saved after {} ticks, at worst {} of its health, up to {} servants", clock[0], worst[0], most[0]);
                    boss.setHealth(boss.getMaxHealth());
                    float hit = blow(boss);
                    t.assertTrue(boss.phase() == 1 && Math.abs(hit - 10) < 0.1, "50% less of 20 is " + hit);
                    boss.setHealth(boss.getMaxHealth() * 0.5F);
                    defend[0] = false;
                    clock[0] = 0;
                    stage[0]++;
                }
                case 2 -> {
                    if (boss.getHealth() < boss.getMaxHealth()) return;
                    LOG.info("[VR] undefended sanctuary fell {} ticks after the phase began", clock[0]);
                    t.assertTrue(clock[0] < 540, "an undefended sanctuary lasts " + clock[0]);
                    t.assertTrue(trial.saved() == 1 && !trial.isActive() && boss.phase() == 2, "after the fall: saved " + trial.saved() + " phase " + boss.phase());
                    t.assertTrue(trial.shrines().get(1).state() == Sanctuary.State.BROKEN, "sanctuary still stands");
                    float hit = blow(boss);
                    t.assertTrue(Math.abs(hit - 10) < 0.1, "after the fall 20 does " + hit);
                    defend[0] = true;
                    worst[0] = 1;
                    clock[0] = 0;
                    stage[0]++;
                }
                case 3 -> {
                    if (trial.saved() == 1) return;
                    LOG.info("[VR] second try saved after {} ticks, at worst {} of its health", clock[0], worst[0]);
                    float hit = blow(boss);
                    t.assertTrue(Math.abs(hit - 14) < 0.1, "30% less of 20 is " + hit);
                    boss.invulnerableTime = 0;
                    boss.hurt(boss.damageSources().magic(), 100000);
                    t.assertTrue(boss.isAlive(), "died in phase 2");
                    boss.setHealth(boss.getMaxHealth() * 0.3F);
                    worst[0] = 1;
                    stage[0]++;
                }
                case 4 -> {
                    if (trial.saved() == 2) return;
                    LOG.info("[VR] third saved, at worst {} of its health", worst[0]);
                    float hit = blow(boss);
                    t.assertTrue(boss.phase() == 3 && Math.abs(hit - 20) < 0.1, "without a shield 20 does " + hit);
                    boss.invulnerableTime = 0;
                    boss.hurt(boss.damageSources().magic(), 100000);
                    t.assertTrue(!boss.isAlive(), "cannot be killed");
                    stage[0]++;
                    t.runAfterDelay(20, () -> {
                        t.assertTrue(servants.get().isEmpty() && t.getLevel().getEntities(ModEntities.SANCTUARY.get(), e -> true).isEmpty(), "something is left over");
                        clear(t);
                        pass(t);
                    });
                }
                default -> {}
            }
        });
    }

    /** Right-click with the Inferno Dagger: forward through monsters, fire behind, mana gone, and nobody else is hurt. */
    @GameTest(template = "empty", batch = "dagger", timeoutTicks = 200)
    public static void infernoDagger(GameTestHelper t) {
        open(t);
        ServerPlayer player = survivor(t);
        Magic.set(player, Magic.get(player).withMana(100));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack("inferno_dagger"));
        var zombie = t.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 2, 6));
        var friend = t.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(8, 2, 8));
        zombie.setHealth(20);
        player.getMainHandItem().use(t.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
        t.assertTrue(zombie.getHealth() < 12 && zombie.isOnFire(), "zombie has " + zombie.getHealth());
        t.assertTrue(Magic.get(player).mana() <= 81, "mana left " + Magic.get(player).mana());
        t.assertTrue(circles(t, MagicCircle.Kind.FIRE).size() >= 3, "no trail");
        t.runAfterDelay(30, () -> {
            t.assertTrue(friend.getHealth() == friend.getMaxHealth(), "a villager was burnt");
            player.discard();
            clear(t);
            pass(t);
        });
    }

    private static boolean about(float value, double wanted) {
        return Math.abs(value - wanted) < 0.15;
    }

    static void loot(GameTestHelper t, LivingEntity boss, Set<String> seen, net.minecraft.world.item.Item... wanted) {
        boss.hurt(boss.damageSources().genericKill(), 100000);
        t.runAfterDelay(25, () -> {
            var drops = t.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(50)).stream().map(e -> e.getItem().getItem()).toList();
            LOG.info("[VR] {} dropped {}", boss.getType().toShortString(), drops);
            for (var w : wanted) t.assertTrue(drops.contains(w), w + " is missing in " + drops);
            clear(t);
            pass(t);
        });
    }

    @GameTest(template = "empty", batch = "frost0", timeoutTicks = 1500)
    public static void monkeySkills(GameTestHelper t) {
        open(t);
        for (int[] tree : new int[][] {{2, 2}, {14, 2}, {2, 12}, {14, 12}}) for (int y = 2; y <= 10; y++) t.setBlock(new BlockPos(tree[0], y, tree[1]), ModBlocks.FROSTPINE_LOG.get());
        var boss = t.spawn(ModEntities.ICY_MONKEY.get(), new BlockPos(8, 2, 5));
        var victim = dummy(t);
        Set<String> seen = new java.util.TreeSet<>();
        boss.setHealth(300);
        double ground = boss.getY();
        float[] health = {300};
        int[] down = {0, 0, 0}; // ticks on the ground now, the longest stay after a tree, was in a tree
        float[] aim = {0}, least = {0}, far = {0};
        int[] blows = {0};
        var post = victim.position();
        t.onEachTick(() -> {
            least[0] = Math.min(least[0], boss.getHealth());
            far[0] = Math.max(far[0], (float) victim.position().distanceTo(post));
            keep(victim, post, 4); // every blow throws it back
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            float lost = 1000 - victim.getHealth();
            if (about(lost, 9.1)) seen.add("banana");
            if (lost >= 10.5) {
                seen.add("blow");
                blows[0]++;
            }
            if (boss.isInTree() && boss.getY() > ground + 6) seen.add("tree");
            if (boss.isInTree()) down[2] = 1;
            if (!boss.isCasting()) down[0]++; // from the landing to the next climb; it is busy all the time in between
            else down[0] = 0;
            if (down[2] == 1) down[1] = Math.max(down[1], down[0]);
            if (Math.abs(boss.getHealth() - health[0] - boss.getMaxHealth() * 0.05F) < 0.5) seen.add("heal");
            health[0] = boss.getHealth();
            victim.setHealth(1000);
        });
        t.runAfterDelay(800, () -> {
            LOG.info("[VR] longest stay on the ground: {} ticks, {} blows, victim up to {} away", down[1], blows[0], far[0]);
            t.assertTrue(down[1] >= 130 && down[1] <= 142, "stayed on the ground for " + down[1] + " ticks");
            need(t, seen, "banana", "blow", "tree", "heal");
            t.getLevel().getEntities(ModEntities.ICE_MISSILE.get(), e -> true).forEach(net.minecraft.world.entity.Entity::discard);
            t.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(50)).forEach(net.minecraft.world.entity.Entity::discard);
            // one that misses stays on the ground
            t.getLevel().addFreshEntity(new com.veilrealms.entity.IceMissile(boss, com.veilrealms.entity.IceMissile.Kind.BANANA, 0.5F, 5).from(t.absoluteVec(new net.minecraft.world.phys.Vec3(4, 5, 8))).fly(new net.minecraft.world.phys.Vec3(0, -1, 0), 1));
        });
        t.runAfterDelay(812, () -> {
            var bananas = t.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(t.absolutePos(new BlockPos(4, 2, 8))).inflate(3), e -> e.getItem().is(ModItems.BANANA.get()));
            t.assertTrue(bananas.size() == 1, bananas.size() + " bananas on the ground");
            // thrown at a monkey that jumps about it can miss, so this one is only noted
            boss.invulnerableTime = 0;
            aim[0] = boss.getHealth();
            least[0] = aim[0];
            var was = boss.position();
            t.getLevel().addFreshEntity(new com.veilrealms.entity.IceMissile(victim, com.veilrealms.entity.IceMissile.Kind.BANANA, 0.5F, 3).from(boss.getBoundingBox().getCenter().add(0, 3, 0)).fly(new net.minecraft.world.phys.Vec3(0, -1, 0), 1.5F));
            t.runAfterDelay(6, () -> {
                LOG.info("[VR] a banana at the moving monkey did {} damage, it moved {} blocks", aim[0] - least[0], boss.position().distanceTo(was));
                // and thrown back at one that sits still it hurts
                boss.setNoAi(true);
                boss.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                boss.invulnerableTime = 0;
                aim[0] = boss.getHealth();
                least[0] = aim[0];
                t.getLevel().addFreshEntity(new com.veilrealms.entity.IceMissile(victim, com.veilrealms.entity.IceMissile.Kind.BANANA, 0.5F, 3).from(boss.getBoundingBox().getCenter().add(0, 3, 0)).fly(new net.minecraft.world.phys.Vec3(0, -1, 0), 1.5F));
            });
            t.runAfterDelay(12, () -> {
                LOG.info("[VR] a banana thrown back did {} damage", aim[0] - least[0]);
                t.assertTrue(aim[0] - least[0] > 18, "a banana thrown back did " + (aim[0] - least[0]));
                boss.setNoAi(false);
                loot(t, boss, seen, ModItems.BANANA.get(), ModItems.MOONSILVER_INGOT.get());
            });
        });
    }
    @GameTest(template = "empty", batch = "frost1", timeoutTicks = 1500)
    public static void sorcererSkills(GameTestHelper t) {
        open(t);
        var boss = t.spawn(ModEntities.FROZEN_SORCERER.get(), new BlockPos(8, 2, 5));
        var victim = dummy(t);
        Set<String> seen = new java.util.TreeSet<>();
        int[] walls = {0, 0};
        t.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            if (about(1000 - victim.getHealth(), 6.5)) seen.add("crystal");
            if (about(1000 - victim.getHealth(), 9.1)) seen.add("spike");
            if (victim.hasEffect(com.veilrealms.registry.ModEffects.FROZEN) && victim.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == 0) seen.add("frozen");
            if (victim.hasEffect(com.veilrealms.registry.ModEffects.RIME_GRIP)) seen.add("slowed");
            if (boss.isTornadoUp()) {
                seen.add("tornado");
                if (victim.distanceTo(boss) > 6) seen.add("pushed away");
            }
            if (boss.walls() == 5) walls[0]++;
            victim.setHealth(1000);
            // comes close from time to time
            if (t.getTick() % 90 == 0) victim.moveTo(boss.getX(), boss.getY(), boss.getZ() + 3);
        });
        t.runAfterDelay(560, () -> {
            need(t, seen, "crystal", "frozen", "spike", "slowed", "tornado", "pushed away");
            LOG.info("[VR] the barrier stood for {} ticks", walls[0]);
            t.assertTrue(walls[0] % 200 <= 2 || walls[0] % 200 >= 198 || walls[0] > 200, "the barrier stood for " + walls[0] + " ticks");
            boss.readAdditionalSaveData(withWalls(boss));
            boss.setHealth(600);
            for (int i = 0; i < 5; i++) {
                t.assertTrue(boss.walls() == 5 - i, "walls " + boss.walls() + " after " + i);
                for (int k = 0; k < 2; k++) boss.hurt(boss.damageSources().mobAttack(victim), 13);
            }
            t.assertTrue(boss.walls() == 0 && boss.getHealth() == 600, "walls " + boss.walls() + " health " + boss.getHealth());
            boss.invulnerableTime = 0;
            victim.removeAllEffects(); // whoever is frozen cannot strike
            boss.hurt(boss.damageSources().mobAttack(victim), 13);
            t.assertTrue(boss.getHealth() < 600, "no damage without walls");
            boss.setHealth(300);
        });
        t.runAfterDelay(700, () -> {
            var ghosts = t.getLevel().getEntities(ModEntities.FROST_GHOST.get(), e -> true);
            t.assertTrue(ghosts.size() == 10, ghosts.size() + " ghosts");
            t.assertTrue(ghosts.get(0).getMainHandItem().is(ModItems.ICY_SCYTHE.get()), "a ghost without its scythe");
            for (int i = 0; i < 7; i++) {
                t.assertTrue(ghosts.get(0).isAlive(), "the ghost was gone after " + i + " hits");
                ghosts.get(0).invulnerableTime = 0;
                ghosts.get(0).hurt(boss.damageSources().mobAttack(victim), i % 2 == 0 ? 1 : 500);
            }
            t.assertTrue(!ghosts.get(0).isAlive(), "the ghost survived seven hits");
        });
        t.runAfterDelay(900, () -> {
            t.assertTrue(t.getLevel().getEntities(ModEntities.FROST_GHOST.get(), e -> true).size() == 9, "the nightmare came twice");
            loot(t, boss, seen, ModItems.ICY_SCYTHE.get(), ModItems.MOONSILVER_INGOT.get());
            t.runAfterDelay(5, () -> t.assertTrue(t.getLevel().getEntities(ModEntities.FROST_GHOST.get(), e -> true).isEmpty(), "ghosts outlived the sorcerer"));
        });
    }

    private static net.minecraft.nbt.CompoundTag withWalls(LivingEntity boss) {
        var tag = new net.minecraft.nbt.CompoundTag();
        boss.addAdditionalSaveData(tag);
        tag.putInt("Walls", 5);
        tag.putInt("BarrierTicks", 200);
        tag.putFloat("WallHealth", 25);
        return tag;
    }

    @GameTest(template = "empty", batch = "frost2", timeoutTicks = 1500)
    public static void yetiSkills(GameTestHelper t) {
        open(t);
        var boss = t.spawn(ModEntities.YETI.get(), new BlockPos(8, 2, 3));
        var victim = dummy(t);
        Set<String> seen = new java.util.TreeSet<>();
        boss.setHealth(450);
        double ground = boss.getY();
        var post = victim.position();
        int[] sincePlaced = {0};
        t.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            float lost = 1000 - victim.getHealth();
            if (about(lost, 14.3)) seen.add("snowball");
            if (about(lost, 7.8)) seen.add("rock");
            if (about(lost, 27.3)) seen.add("leap rock");
            if (about(lost, 10.4)) seen.add("landing");
            if (boss.getY() > ground + 12) seen.add("in the sky");
            if (victim.hasEffect(com.veilrealms.registry.ModEffects.DIZZY) && victim.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION)) seen.add("dizzy");
            victim.setHealth(1000);
            // from afar he rolls snowballs: whichever of the two places is further from him, but not out of the way of a leap
            if (++sincePlaced[0] >= 60 && !boss.isCasting()) {
                sincePlaced[0] = 0;
                victim.moveTo(boss.distanceToSqr(post) > boss.distanceToSqr(post.add(0, 0, -11)) ? post : post.add(0, 0, -11));
            }
        });
        t.runAfterDelay(1100, () -> {
            need(t, seen, "snowball", "rock", "leap rock", "landing", "in the sky", "dizzy");
            t.assertBlockPresent(Blocks.AIR, new BlockPos(8, 3, 8));
            loot(t, boss, seen, item("frostite"), ModItems.MOONSILVER_INGOT.get());
        });
    }

    @GameTest(template = "empty", batch = "frost3", timeoutTicks = 2000)
    public static void vechSkills(GameTestHelper t) {
        open(t);
        var boss = t.spawn(ModEntities.VECH.get(), new BlockPos(8, 2, 4));
        var victim = dummy(t);
        Set<String> seen = new java.util.TreeSet<>();
        boss.setHealth(400);
        double ground = boss.getY();
        float[] health = {400};
        int[] rest = {0, 0, 0}, under = {0};
        List<Long> bursts = new java.util.ArrayList<>();
        var post = victim.position();
        t.onEachTick(() -> {
            if (!boss.isAlive()) return;
            boss.setTarget(victim);
            if (victim.position().distanceTo(post) > 12) victim.moveTo(post); // the blows push it further and further away
            float lost = 1000 - victim.getHealth();
            if (!boss.isSecondLife()) {
                if (boss.isInvisible()) under[0]++;
                else if (under[0] > 0) { // just came out: how long was he gone, and is it the third time in a row
                    t.assertTrue(under[0] <= 13, "under the ground for " + under[0] + " ticks");
                    under[0] = 0;
                    bursts.add(t.getTick());
                    int n = bursts.size();
                    if (n >= 3 && bursts.get(n - 1) - bursts.get(n - 3) <= 50) seen.add("three in a row");
                }
                if (boss.isInvisible()) {
                    seen.add("under the ground");
                    if (boss.isInvulnerableTo(boss.damageSources().mobAttack(victim))) seen.add("out of reach");
                }
                if (about(lost, 11.7)) seen.add("burst out");
                if (about(lost, 3.25) && boss.getHealth() > health[0]) seen.add("drinks blood");
                if (t.getLevel().getEntities(ModEntities.ICE_MISSILE.get(), e -> e.tickCount <= 2).size() == 30) seen.add("30 knives");
                if (lost >= 14 && lost < 21) seen.add("behind the knife");
            } else {
                if (boss.isFlying() && boss.getY() > ground + 6) seen.add("flies");
                if (about(lost, 7.8)) seen.add("bomb");
                if (seen.contains("flies") && !boss.isFlying()) rest[0]++;
                else rest[0] = 0;
                rest[1] = Math.max(rest[1], rest[0]);
            }
            health[0] = boss.getHealth();
            victim.setHealth(1000);
        });
        t.runAfterDelay(800, () -> {
            LOG.info("[VR] vech burst out {} times in 800 ticks", bursts.size());
            need(t, seen, "under the ground", "out of reach", "burst out", "three in a row", "drinks blood", "30 knives", "behind the knife");
            boss.setInvisible(false);
        });
        for (int i = 801; i < 901; i++) t.runAfterDelay(i, () -> {
                if (boss.isSecondLife()) return;
                boss.invulnerableTime = 0;
                boss.hurt(boss.damageSources().mobAttack(victim), 5000);
                if (boss.isSecondLife()) t.assertTrue(boss.isAlive() && boss.getHealth() == boss.getMaxHealth(), "second life with " + boss.getHealth());
        });
        t.runAfterDelay(1500, () -> {
            need(t, seen, "flies", "bomb");
            LOG.info("[VR] rested for {} ticks", rest[1]);
            t.assertTrue(rest[1] >= 195 && rest[1] <= 202, "rested for " + rest[1] + " ticks");
            boss.invulnerableTime = 0;
            boss.hurt(boss.damageSources().mobAttack(victim), 50000);
            t.assertTrue(!boss.isAlive(), "a third life");
            loot(t, boss, seen, net.minecraft.world.item.Items.GOLDEN_APPLE, ModItems.MOONSILVER_INGOT.get());
        });
    }

    /** Left-click: free crystals, the third freezes. Right-click: five spikes for mana, and no crystal. */
    @GameTest(template = "empty", batch = "scythe", timeoutTicks = 200)
    public static void icyScythe(GameTestHelper t) {
        clear(t);
        open(t);
        ServerPlayer player = survivor(t);
        player.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 3.5)));
        player.setYRot(0);
        player.setXRot(5);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ModItems.ICY_SCYTHE.get().getDefaultInstance());
        Magic.set(player, Magic.get(player).withMana(50));
        var zombie = t.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 2, 7));
        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
        zombie.setHealth(500);
        for (int i = 0; i < 3; i++) t.runAfterDelay(1 + i * 14, () -> {
            player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            player.swing(net.minecraft.world.InteractionHand.MAIN_HAND); // clicking faster does not help
            int flying = t.getLevel().getEntities(ModEntities.ICE_MISSILE.get(), e -> e.getOwner() == player).size();
            t.assertTrue(flying == 1, "crystals in the air: " + flying);
        });
        t.runAfterDelay(40, () -> {
            t.assertTrue(zombie.hasEffect(com.veilrealms.registry.ModEffects.FROZEN), "not frozen: " + zombie.getActiveEffects());
            near(t, "crystal damage", 500 - zombie.getHealth(), 24); // magic: the armor of a husk does not count
            t.assertTrue(Magic.get(player).mana() >= 50, "crystals cost mana");
            zombie.removeAllEffects();
            zombie.moveTo(player.position().add(0, 0, 3)); // the crystals pushed it out of reach of the spikes
            zombie.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            float mana = Magic.get(player).mana();
            player.getMainHandItem().use(t.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
            near(t, "spike cost", mana - Magic.get(player).mana(), 20);
            t.assertTrue(t.getLevel().getEntities(ModEntities.ICE_SPIKE.get(), e -> true).size() == 5, "spikes");
            t.assertTrue(t.getLevel().getEntities(ModEntities.ICE_MISSILE.get(), e -> true).isEmpty(), "a crystal flew along");
        });
        t.runAfterDelay(60, () -> {
            t.assertTrue(zombie.hasEffect(com.veilrealms.registry.ModEffects.RIME_GRIP), "not slowed");
            player.discard();
            clear(t);
            pass(t);
        });
    }
    /** The throne stays silent until the other four are beaten. */
    @GameTest(template = "empty", batch = "gate", timeoutTicks = 100)
    public static void finalBossLocked(GameTestHelper t) {
        floor(t);
        BlockPos throne = new BlockPos(8, 2, 8);
        t.setBlock(throne, ModBlocks.HOLLOW_THRONE.get());
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        for (Realm.Boss boss : Realm.MOONLIT.bosses) {
            if (boss == Realm.MOONLIT.finalBoss()) break;
            t.useBlock(throne, player);
            t.assertTrue(t.getEntities(ModEntities.HOLLOW_KING.get()).isEmpty(), "king woke with " + Realm.MOONLIT.remaining(player).size() + " bosses left");
            com.veilrealms.entity.boss.BossProgress.credit(player, boss.type().get());
        }
        t.useBlock(throne, player);
        t.assertTrue(t.getEntities(ModEntities.HOLLOW_KING.get()).size() == 1, "king did not wake after all four");
        t.getEntities(ModEntities.HOLLOW_KING.get()).forEach(net.minecraft.world.entity.Entity::discard);
        player.discard();
        pass(t);
    }

    private static void lesserBoss(GameTestHelper t, int index) {
        floor(t);
        Realm.Boss boss = Realm.MOONLIT.bosses.get(index);
        BlockPos spot = new BlockPos(8, 2, 5);
        var fighter = t.spawn(boss.type().get(), spot);
        fighter.beginAwakening(t.absolutePos(spot));
        var victim = t.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(8, 2, 12));
        t.runAfterDelay(60, () -> { fighter.setTarget(victim); fighter.setHealth(fighter.getMaxHealth() * 0.5F); });
        t.runAfterDelay(220, () -> {
            t.assertTrue(fighter.isAlive() && fighter.phase() == 2, "phase " + fighter.phase());
            t.assertTrue(!victim.isAlive() || victim.getHealth() < victim.getMaxHealth(), "never hurt its target");
            fighter.hurt(fighter.damageSources().genericKill(), 10000);
        });
        t.runAfterDelay(245, () -> {
            AABB area = new AABB(t.absolutePos(spot)).inflate(30);
            var drops = t.getLevel().getEntitiesOfClass(ItemEntity.class, area).stream().map(e -> e.getItem().getItem()).toList();
            LOG.info("[VR] {} dropped {}", boss.lair(), drops);
            t.assertTrue(drops.contains(ModItems.MOONSILVER_INGOT.get()) && drops.size() >= 4, "missing loot: " + drops);
            for (var e : t.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, area)) e.discard();
            pass(t);
        });
    }

    @GameTest(template = "empty", batch = "boss0", timeoutTicks = 400)
    public static void bossMoonfang(GameTestHelper t) { lesserBoss(t, 0); }
    @GameTest(template = "empty", batch = "boss1", timeoutTicks = 400)
    public static void bossMatron(GameTestHelper t) { lesserBoss(t, 1); }
    @GameTest(template = "empty", batch = "boss2", timeoutTicks = 400)
    public static void bossColossus(GameTestHelper t) { lesserBoss(t, 2); }
    @GameTest(template = "empty", batch = "boss3", timeoutTicks = 400)
    public static void bossSeer(GameTestHelper t) { lesserBoss(t, 3); }

    /** The test framework boxes every test in with barriers. Bosses that fly and teleport need the open sky. */
    static void open(GameTestHelper t) {
        clear(t); // a test that failed before this one may have left its boss here
        floor(t);
        BlockPos min = t.absolutePos(BlockPos.ZERO);
        // without players only forced chunks tick; a boss that teleports out of them would freeze
        for (int x = -3; x <= 4; x++) for (int z = -3; z <= 4; z++) t.getLevel().setChunkForced((min.getX() >> 4) + x, (min.getZ() >> 4) + z, true);
        for (BlockPos p : BlockPos.betweenClosed(min.offset(-3, -1, -3), min.offset(20, 24, 20))) if (t.getLevel().getBlockState(p).is(Blocks.BARRIER)) t.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), 2);
    }

    /** Something that survives long enough to have every skill used on it. */
    static LivingEntity dummy(GameTestHelper t) {
        var victim = t.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(8, 2, 13));
        victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        victim.setHealth(1000);
        return victim;
    }

    static void clear(GameTestHelper t) {
        for (var e : t.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(50))) e.discard();
    }

    static void need(GameTestHelper t, Set<String> seen, String... wanted) {
        LOG.info("[VR] {} saw {}", t.testInfo.getTestName(), seen);
        for (var b : t.getLevel().getEntitiesOfClass(com.veilrealms.entity.boss.RealmBoss.class, new AABB(t.absolutePos(new BlockPos(8, 2, 8))).inflate(200))) LOG.info("[VR] saw boss {} health {} age {} at {}", b.getType().toShortString(), b.getHealth(), b.tickCount, b.position());
        for (String w : wanted) t.assertTrue(seen.contains(w), "never happened: " + w + ", only " + seen);
    }

    @GameTest(template = "empty", batch = "lord0", timeoutTicks = 1500)
    public static void pandeaSkills(GameTestHelper t) {
        open(t);
        var lord = t.spawn(ModEntities.PANDEA.get(), new BlockPos(8, 2, 5));
        t.onEachTick(() -> { // both have tests of their own
            if (lord.masquerade().isActive()) lord.masquerade().cancel();
            if (lord.vigil().isActive()) lord.vigil().cancel();
        });
        var victim = dummy(t);
        Set<String> seen = new java.util.TreeSet<>();
        lord.setHealth(lord.getMaxHealth() * 0.45F); // phase 2: everything is allowed
        float[] last = {1000};
        var post = victim.position();
        int[] most = {0};
        boolean[] was = {false};
        t.onEachTick(() -> {
            if (!lord.isAlive() || seen.contains("done")) return;
            lord.setTarget(victim);
            float share = victim.getHealth() / last[0];
            if (share < 0.75F && share > 0.65F) seen.add("walker30");
            boolean marked = victim.hasEffect(com.veilrealms.registry.ModEffects.SHADOW_MARK);
            boolean burst = was[0] && !marked;
            was[0] = marked;
            if (burst && share > 0.655F && share < 0.685F) seen.add("assassination33");
            if (burst && share > 0.82F && share < 0.85F) seen.add("defused16");
            if (marked && seen.contains("assassination33")) victim.removeEffectsCuredBy(net.neoforged.neoforge.common.EffectCures.MILK);
            if (!marked && victim.hasEffect(com.veilrealms.registry.ModEffects.PANDEMIC)) {
                victim.removeEffectsCuredBy(net.neoforged.neoforge.common.EffectCures.MILK);
                seen.add(victim.hasEffect(com.veilrealms.registry.ModEffects.PANDEMIC) ? "pandemic incurable" : "pandemic was cured");
            }
            if (victim.hasEffect(com.veilrealms.registry.ModEffects.SHADOW_REALM)) seen.add("slowed " + Math.round(victim.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) * 100 / victim.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)));
            var clones = t.getLevel().getEntitiesOfClass(com.veilrealms.entity.boss.ShadowClone.class, lord.getBoundingBox().inflate(50));
            most[0] = Math.max(most[0], clones.size());
            if (!clones.isEmpty() && clones.get(0).getMaxHealth() == com.veilrealms.entity.boss.Pandea.HEALTH / 100) seen.add("clones");
            var crystals = t.getLevel().getEntitiesOfClass(com.veilrealms.entity.boss.RealmCrystal.class, lord.getBoundingBox().inflate(50), LivingEntity::isAlive);
            if (lord.isRealmOpen() && crystals.size() == 4) seen.add("realm");
            if (victim.position().distanceTo(post) > 4) victim.teleportTo(post.x, post.y, post.z); // or her blows knock it out of the arena
            victim.setHealth(1000); // measure every hit against full health
            last[0] = victim.getHealth();
        });
        t.runAfterDelay(1000, () -> {
            need(t, seen, "walker30", "assassination33", "defused16", "pandemic incurable", "slowed 30", "clones", "realm");
            t.assertTrue(most[0] <= 20, "too many clones: " + most[0]);
            t.assertTrue(lord.isRealmOpen(), "realm closed although the crystals stand");
            float before = lord.getHealth();
            lord.invulnerableTime = 0;
            lord.hurt(lord.damageSources().magic(), 20);
            t.assertTrue(Math.abs(before - lord.getHealth() - 10) < 0.1F, "realm did not halve the damage: " + (before - lord.getHealth()));
            t.getLevel().getEntitiesOfClass(com.veilrealms.entity.boss.RealmCrystal.class, lord.getBoundingBox().inflate(50)).forEach(c -> c.hurt(c.damageSources().generic(), 50));
        });
        t.runAfterDelay(1010, () -> {
            t.assertTrue(!lord.isRealmOpen(), "realm still open without crystals");
            lord.invulnerableTime = 0;
            lord.hurt(lord.damageSources().generic(), 5000);
            t.assertTrue(lord.isAlive() && lord.isRevived() && lord.getHealth() == 2 * com.veilrealms.entity.boss.Pandea.HEALTH, "no resurrection: " + lord.getHealth());
            t.assertTrue(lord.maxClones() == 40, "clone limit " + lord.maxClones());
        });
        t.runAfterDelay(1080, () -> {
            seen.add("done");
            lord.invulnerableTime = 0;
            lord.hurt(lord.damageSources().generic(), 5000);
            t.assertTrue(!lord.isAlive(), "resurrected twice");
            clear(t);
            pass(t);
        });
    }

    @GameTest(template = "empty", batch = "lord1", timeoutTicks = 1700)
    public static void jeniviaSkills(GameTestHelper t) {
        open(t);
        var lord = t.spawn(ModEntities.JENIVIA.get(), new BlockPos(8, 2, 5));
        var victim = dummy(t);
        Set<String> seen = new java.util.TreeSet<>();
        lord.setHealth(lord.getMaxHealth() * 0.5F);
        double ground = lord.getY();
        float[] healed = {lord.getHealth()};
        t.onEachTick(() -> {
            if (lord.exile().isActive()) lord.exile().cancel(); // has a test of its own
            lord.babies(t.getLevel()).forEach(net.minecraft.world.entity.Entity::discard); // so do they
            lord.setTarget(victim);
            float lost = 1000 - victim.getHealth();
            if (lost >= 3 && lost < 5) seen.add("brass");
            if (lost >= 1.5F && lost < 2.6F) seen.add("wrath");
            if (lost >= 14 && lost < 16) seen.add("giga");
            if (victim.isOnFire()) seen.add("burning");
            if (lord.getY() > ground + 8) seen.add("in the sky");
            if (victim.hasEffect(com.veilrealms.registry.ModEffects.ENDLESS_BLINDNESS)) seen.add("blind");
            if (victim.hasEffect(com.veilrealms.registry.ModEffects.HELLFIRE_STUN) && victim.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == 0) seen.add("stunned");
            if (Math.abs(lord.getHealth() - healed[0] - lord.getMaxHealth() * 0.1F) < 1) seen.add("cozy");
            healed[0] = lord.getHealth();
            victim.setHealth(1000);
        });
        t.runAfterDelay(1350, () -> {
            need(t, seen, "brass", "wrath", "giga", "burning", "in the sky", "blind", "stunned", "cozy");
            // a blinded attacker lands about one hit in four
            victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.veilrealms.registry.ModEffects.ENDLESS_BLINDNESS, 100));
            int hits = 0;
            for (int i = 0; i < 400; i++) {
                lord.setHealth(300);
                lord.invulnerableTime = 0;
                if (lord.hurt(lord.damageSources().mobAttack(victim), 5)) hits++;
            }
            LOG.info("[VR] blinded attacker hit {} of 400", hits);
            t.assertTrue(hits > 60 && hits < 145, "blinded attacker hit " + hits + " of 400");
            clear(t);
            pass(t);
        });
    }

    /** Chains of Exile: one player who pulls and braces well gets her down in time; one who does not is dragged and burned. */
    @GameTest(template = "empty", batch = "exilechains", timeoutTicks = 4000)
    public static void exileChains(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var lord = t.spawn(ModEntities.JENIVIA.get(), new BlockPos(8, 2, 8));
        ServerPlayer player = survivor(t);
        BlockPos ground = t.absolutePos(new BlockPos(8, 1, 8));
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-38, 0, -38), ground.offset(38, 0, 38))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        var middle = net.minecraft.world.phys.Vec3.atBottomCenterOf(ground.above());
        int[] stage = {0}, clock = {0}, walk = {0};
        float[] value = {0, 0};
        double[] far = {13, 0};
        int[] killed = {0}, loosened = {0}, bitten = {0};
        float[] wound = {0};
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200); // this is about the chains, not about surviving
        com.veilrealms.entity.boss.ExileChain[] mine = {null};
        t.onEachTick(() -> {
            if (stage[0] < 0) return;
            lord.setTarget(player);
            player.setHealth(player.getMaxHealth());
            clock[0]++;
            var trial = lord.exile();
            switch (stage[0]) {
                case 0 -> { // not hurt yet: nothing happens; at two thirds it starts by itself
                    player.moveTo(middle.x + 13, middle.y, middle.z);
                    if (clock[0] == 30) {
                        t.assertTrue(!trial.isActive(), "chains at full health");
                        value[0] = blow(lord);
                        lord.setHealth(lord.getMaxHealth() * 0.6F);
                    }
                    if (clock[0] < 30 || !trial.isActive()) {
                        t.assertTrue(clock[0] < 300, "she never tries to break free");
                        return;
                    }
                    t.assertTrue(trial.isPulling() && trial.chains().size() == 3, trial.chains().size() + " chains");
                    t.assertTrue(blow(lord) == 0, "hurt while she fights the chains");
                    clock[0] = 0;
                    stage[0]++;
                }
                case 1 -> { // as a person would play it: walk to a chain, take it, pull, sneak at the sign
                    if (trial.isPinned()) {
                        LOG.info("[VR] chains wound in by one player after {} s of {}, killed {} babies, chain loosened {} times, hurt by babies {}", clock[0] / 20, com.veilrealms.entity.boss.ExileTrial.TIME / 20, killed[0], loosened[0], bitten[0]);
                        t.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > 0.09, "still slow after the chains");
                        t.assertTrue(lord.distanceTo(player) < 14, "out of reach: " + lord.distanceTo(player));
                        t.assertTrue(lord.getY() < middle.y + 1.5, "not on the ground: " + (lord.getY() - middle.y));
                        float hit = blow(lord);
                        LOG.info("[VR] a blow does {} normally and {} while she is chained", value[0], hit);
                        t.assertTrue(Math.abs(hit - value[0] * 2) < 0.2, "chained she takes " + hit + " instead of twice " + value[0]);
                        clock[0] = 0;
                        stage[0]++;
                        return;
                    }
                    t.assertTrue(trial.isActive() && clock[0] < com.veilrealms.entity.boss.ExileTrial.TIME + 60, "not wound in after " + clock[0]);
                    if (mine[0] != null) {
                        if (mine[0].wound() < wound[0] - 0.03F && !mine[0].isLocked()) loosened[0]++;
                        wound[0] = mine[0].isLocked() ? 0 : mine[0].wound();
                    }
                    if (player.getLastDamageSource() != null && player.getLastDamageSource().getEntity() instanceof com.veilrealms.entity.boss.BabyDragon) bitten[0] = 1;
                    if (clock[0] % 90 == 0) lord.babies(level).stream().filter(b -> b.distanceTo(player) < 4.5).findFirst().ifPresent(b -> { // seven hits with a sword
                        b.kill();
                        killed[0]++;
                    });
                    if (!trial.isPulling()) return;
                    if (mine[0] == null || mine[0].isLocked()) {
                        mine[0] = trial.chains().stream().filter(c -> !c.isLocked()).findFirst().orElse(null);
                        walk[0] = 90; // four seconds and a half to get there
                        far[0] = 13;
                        return;
                    }
                    if (--walk[0] > 0) return;
                    var way = mine[0].position().subtract(middle).multiply(1, 0, 1).normalize();
                    boolean red = mine[0].signal() == com.veilrealms.entity.boss.ExileChain.Signal.BRACE;
                    player.setShiftKeyDown(red && mine[0].tickCount % 100 > 4);
                    if (!red) far[0] = Math.min(21, far[0] + 0.095);
                    player.moveTo(middle.x + way.x * far[0], middle.y, middle.z + way.z * far[0]);
                    player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                    if (mine[0].holder() == null) {
                        t.assertTrue(mine[0].hold(player), "cannot take the chain");
                        t.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) < 0.06, "the chain weighs nothing");
                    }
                }
                case 2 -> { // three and a half seconds, then she is free
                    if (trial.isActive()) {
                        t.assertTrue(clock[0] < 3 || !lord.isCasting(), "helpless, but still casting");
                        return;
                    }
                    t.assertTrue(clock[0] > 60 && clock[0] < 85, "chained for " + clock[0] + " ticks");
                    t.assertTrue(level.getEntities(ModEntities.EXILE_CHAIN.get(), e -> true).isEmpty(), "chains left over");
                    lord.setHealth(500);
                    trial.begin(level);
                    clock[0] = 0;
                    mine[0] = trial.chains().get(0);
                    stage[0]++;
                }
                case 3 -> { // never sneaks: dragged towards the middle, burned, and in the end the eruption
                    var way = mine[0].position().subtract(middle).multiply(1, 0, 1).normalize();
                    if (trial.isPulling()) {
                        player.setShiftKeyDown(false);
                        player.moveTo(middle.x + way.x * 14, middle.y, middle.z + way.z * 14);
                        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                        if (mine[0].holder() == null) mine[0].hold(player);
                        if (value[1] == 0) value[1] = 1;
                    } else if (!trial.isActive()) {
                        float healed = lord.getHealth() - 500;
                        LOG.info("[VR] nobody pulled: over after {} s, she healed {}", clock[0] / 20, healed);
                        t.assertTrue(clock[0] > com.veilrealms.entity.boss.ExileTrial.TIME && Math.abs(healed - lord.getMaxHealth() * 0.1F) < 1, "healed " + healed);
                        t.assertTrue(level.getEntities(ModEntities.EXILE_CHAIN.get(), e -> true).isEmpty() && !lord.isNoGravity(), "something is left over");
                        stage[0] = -1;
                        player.discard();
                        clear(t);
                        pass(t);
                    }
                }
                default -> {}
            }
        });
    }

    /** One heave: whoever does not sneak flies towards the lava and is burned, whoever sneaks stays and wins chain. */
    @GameTest(template = "empty", batch = "exileheave", timeoutTicks = 1200)
    public static void exileHeave(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        var lord = t.spawn(ModEntities.JENIVIA.get(), new BlockPos(8, 2, 8));
        var careless = dummy(t);
        var careful = dummy(t);
        BlockPos ground = t.absolutePos(new BlockPos(8, 1, 8));
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-38, 0, -38), ground.offset(38, 0, 38))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        var middle = net.minecraft.world.phys.Vec3.atBottomCenterOf(ground.above());
        float[] before = {0, 0};
        t.onEachTick(() -> lord.setTarget(careless));
        t.runAfterDelay(20, () -> {
            lord.exile().begin(level);
            var chains = lord.exile().chains();
            careless.moveTo(chains.get(0).position().add(1, 0, 0));
            careful.moveTo(chains.get(1).position().add(1, 0, 0));
            careful.setShiftKeyDown(true);
            t.assertTrue(chains.get(0).hold(careless) && chains.get(1).hold(careful) && !chains.get(1).hold(careless), "wrong hands on the chains");
            before[0] = (float) careless.position().distanceTo(middle);
            before[1] = (float) careful.position().distanceTo(middle);
        });
        // the first heave comes 50 + 44 ticks after the start
        t.runAfterDelay(125, () -> {
            double dragged = before[0] - careless.position().distanceTo(middle), stood = before[1] - careful.position().distanceTo(middle);
            LOG.info("[VR] a heave drags {} blocks and burns {}, with sneaking {} blocks, {} of the chain won", String.format("%.1f", dragged), 1000 - careless.getHealth(), String.format("%.1f", stood), lord.exile().chains().get(1).wound());
            t.assertTrue(dragged > 2 && careless.getHealth() < 1000 && careless.position().distanceTo(middle) > 5.5, "dragged " + dragged + " to " + careless.position().distanceTo(middle));
            t.assertTrue(Math.abs(stood) < 0.7 && careful.getHealth() == 1000 && lord.exile().chains().get(1).wound() > 0.1, "sneaking did not help: " + stood);
            lord.discard();
        });
        t.runAfterDelay(130, () -> {
            t.assertTrue(level.getEntities(ModEntities.EXILE_CHAIN.get(), e -> true).isEmpty(), "the chains outlive her");
            clear(t);
            pass(t);
        });
    }
    /** Around the lava pool there is a platform; whoever falls off it during the chains is thrown back, whoever stands on it or on the bridge is not. */
    @GameTest(template = "empty", batch = "exilerescue", timeoutTicks = 400)
    public static void exileRescue(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        BlockPos ground = t.absolutePos(new BlockPos(8, 1, 8));
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-32, 0, -32), ground.offset(32, 0, 32))) {
            double r = Math.hypot(p.getX() - ground.getX(), p.getZ() - ground.getZ());
            boolean bridge = Math.abs(p.getZ() - ground.getZ()) < 3 && p.getX() > ground.getX();
            level.setBlock(p, r < 3.5 ? Blocks.LAVA.defaultBlockState() : r < 26 || bridge ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        BlockPos island = ground.offset(0, -1, 29);
        for (BlockPos p : BlockPos.betweenClosed(island.offset(-1, 0, -1), island.offset(1, 0, 1))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        var middle = net.minecraft.world.phys.Vec3.atBottomCenterOf(ground.above());
        var lord = t.spawn(ModEntities.JENIVIA.get(), new BlockPos(17, 2, 8));
        var fallen = dummy(t);
        t.onEachTick(() -> lord.setTarget(fallen));
        t.runAfterDelay(5, () -> {
            fallen.moveTo(middle.add(28, 0, 0)); // on the bridge
            lord.exile().begin(level);
        });
        t.runAfterDelay(50, () -> {
            t.assertTrue(fallen.position().distanceTo(middle) > 26, "taken off the bridge");
            fallen.moveTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(island.above()));
        });
        t.runAfterDelay(80, () -> {
            double far = fallen.position().distanceTo(middle);
            LOG.info("[VR] thrown back from an island to {} blocks from the middle, height {}", String.format("%.1f", far), fallen.getY() - middle.y);
            t.assertTrue(far > 12 && far < 24 && Math.abs(fallen.getY() - middle.y) < 1, "still away: " + far + " height " + (fallen.getY() - middle.y));
            clear(t);
            pass(t);
        });
    }

    /** Baby Dragons: five eggs, which can be smashed; what hatches bites and breathes, disturbs whoever holds a chain, and goes with its mother. */
    @GameTest(template = "empty", batch = "babydragons", timeoutTicks = 2400)
    public static void babyDragons(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        BlockPos ground = t.absolutePos(new BlockPos(8, 1, 8));
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-24, 0, -24), ground.offset(24, 0, 24))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        var lord = t.spawn(ModEntities.JENIVIA.get(), new BlockPos(8, 2, 5));
        var victim = dummy(t);
        Set<String> seen = new java.util.TreeSet<>();
        int[] stage = {0}, clock = {0}, bites = {0, 0}, before = {0};
        float[] wound = {0};
        t.onEachTick(() -> {
            if (stage[0] < 0) return;
            lord.setTarget(victim);
            clock[0]++;
            var babies = lord.babies(level);
            float lost = 1000 - victim.getHealth();
            boolean byBaby = lost > 0 && victim.getLastDamageSource() != null && victim.getLastDamageSource().getEntity() instanceof com.veilrealms.entity.boss.BabyDragon;
            victim.setHealth(1000);
            switch (stage[0]) {
                case 0 -> {
                    if (babies.isEmpty()) {
                        t.assertTrue(clock[0] < 400, "no eggs");
                        return;
                    }
                    t.assertTrue(babies.size() == 5 && babies.stream().allMatch(com.veilrealms.entity.boss.BabyDragon::isEgg), babies.size() + " eggs");
                    babies.get(0).hurt(lord.damageSources().magic(), 21); // smashed in time
                    clock[0] = 0;
                    stage[0]++;
                }
                case 1 -> {
                    if (clock[0] == 50) t.assertTrue(babies.size() == 4 && babies.stream().allMatch(com.veilrealms.entity.boss.BabyDragon::isEgg), "after 50 ticks " + babies.size());
                    if (clock[0] < 70) return;
                    if (clock[0] == 70) t.assertTrue(babies.size() == 4 && babies.stream().noneMatch(com.veilrealms.entity.boss.BabyDragon::isEgg), "after 70 ticks " + babies.size());
                    if (byBaby && lost > 6) { seen.add("bite"); bites[0]++; }
                    else if (byBaby) { seen.add("breath"); bites[1]++; }
                    for (var b : babies) if (b.getY() > victim.getY() + 2) seen.add("flying");
                    if (seen.size() == 3 && clock[0] > 500) {
                        LOG.info("[VR] four babies in {} s: {} bites, {} flames", clock[0] / 20, bites[0], bites[1]);
                        lord.exile().begin(level);
                        clock[0] = 0;
                        stage[0]++;
                    } else t.assertTrue(clock[0] < 1200, "babies only did " + seen);
                }
                case 2 -> { // the mother fights the chains: more of them come, and their bites loosen the chain
                    var chain = lord.exile().chains().get(0);
                    if (clock[0] == 1) {
                        before[0] = babies.size();
                        victim.moveTo(chain.position().add(1, 0, 0));
                        victim.setShiftKeyDown(true); // wins a piece with every heave and never slips
                    }
                    if (chain.holder() == null) chain.hold(victim);
                    if (chain.wound() < wound[0] - 0.05F) seen.add("interrupted");
                    wound[0] = chain.wound();
                    if (babies.size() > before[0]) seen.add("reinforcements");
                    t.assertTrue(babies.size() <= 8, "too many: " + babies.size());
                    if (seen.size() < 5) {
                        t.assertTrue(clock[0] < 700 && lord.exile().isPulling(), "during the chains only " + seen);
                        return;
                    }
                    lord.exile().cancel();
                    lord.discard();
                    clock[0] = 0;
                    stage[0]++;
                }
                default -> {
                    if (clock[0] < 5) return;
                    t.assertTrue(level.getEntities(ModEntities.BABY_DRAGON.get(), e -> true).isEmpty(), "orphans left");
                    stage[0] = -1;
                    clear(t);
                    pass(t);
                }
            }
        });
    }
    /** How fast she runs after somebody, compared with her old speed, and the time from one Hellfire Smash to the next. */
    @GameTest(template = "empty", batch = "jeniviapace", timeoutTicks = 1700)
    public static void jeniviaPace(GameTestHelper t) {
        open(t);
        var level = t.getLevel();
        BlockPos ground = t.absolutePos(new BlockPos(8, 1, 8));
        for (BlockPos p : BlockPos.betweenClosed(ground.offset(-24, 0, -24), ground.offset(24, 0, 24))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        var middle = net.minecraft.world.phys.Vec3.atBottomCenterOf(ground.above());
        var lord = t.spawn(ModEntities.JENIVIA.get(), new BlockPos(8, 2, 8));
        var victim = dummy(t);
        var speed = lord.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        double now = speed.getBaseValue();
        List<List<Double>> paces = List.of(new ArrayList<>(), new ArrayList<>()); // before, now
        int[] side = {1}, walked = {0};
        net.minecraft.world.phys.Vec3[] from = {null};
        List<Long> smashes = new ArrayList<>();
        boolean[] up = {false};
        victim.moveTo(middle.x + 20, middle.y, middle.z);
        t.onEachTick(() -> {
            lord.setTarget(victim);
            victim.setHealth(1000);
            if (lord.distanceTo(victim) < 14) side[0] = -side[0];
            victim.moveTo(middle.x + side[0] * 20, middle.y, middle.z);
            boolean old = t.getTick() < 280;
            speed.setBaseValue(old ? 0.27 : now);
            if (lord.onGround() && t.getTick() != 280) {
                if (from[0] == null || walked[0] == 20) {
                    if (from[0] != null) {
                        double way = lord.position().distanceTo(from[0]);
                        if (way > 2) paces.get(old ? 0 : 1).add(way); // less: she stood still or turned
                    }
                    from[0] = lord.position();
                    walked[0] = 0;
                }
                walked[0]++;
            } else {
                from[0] = null;
                walked[0] = 0;
            }
            boolean high = lord.getY() > middle.y + 6;
            if (high && !up[0]) smashes.add(t.getTick());
            up[0] = high;
            if (smashes.size() == 4) {
                List<Long> gaps = new ArrayList<>();
                for (int i = 1; i < 4; i++) gaps.add(smashes.get(i) - smashes.get(i - 1));
                double[] best = new double[2]; // the median: a slide after a landing is not walking
                for (int i = 0; i < 2; i++) best[i] = paces.get(i).stream().sorted().skip(paces.get(i).size() / 2).findFirst().orElse(0.0);
                LOG.info("[VR] Jenivia walks {} blocks per second, before {}; ticks between smashes {}", String.format("%.1f", best[1]), String.format("%.1f", best[0]), gaps);
                t.assertTrue(best[0] > 1 && best[1] > best[0] * 1.25, "speed " + best[0] + " -> " + best[1]);
                for (long gap : gaps) t.assertTrue(gap >= 280 && gap <= 380, "ticks between smashes " + gaps);
                clear(t);
                pass(t);
            }
        });
    }

    /** Cozy Warmth: a heal every 10 seconds, unless she lost at least 35 health in them. */
    @GameTest(template = "empty", batch = "warmth", timeoutTicks = 1200)
    public static void jeniviaWarmth(GameTestHelper t) {
        open(t);
        var lord = t.spawn(ModEntities.JENIVIA.get(), new BlockPos(8, 2, 5));
        var victim = dummy(t);
        lord.setHealth(500);
        float[] last = {500};
        long[] healedAt = {0, 0}; // time of the latest heal, number of heals
        long[] strong = {0};
        t.onEachTick(() -> {
            if (lord.exile().isActive()) lord.exile().cancel(); // has a test of its own
            lord.babies(t.getLevel()).forEach(net.minecraft.world.entity.Entity::discard); // so do they
            lord.setTarget(victim);
            victim.setHealth(1000);
            long now = t.getTick();
            boolean healed = Math.abs(lord.getHealth() - last[0] - lord.getMaxHealth() * 0.1F) < 0.5F;
            if (healed) {
                long gap = now - healedAt[0];
                healedAt[0] = now;
                healedAt[1]++;
                if (healedAt[1] == 2) {
                    t.assertTrue(gap == 200, "ticks between two heals: " + gap);
                    warm(t, lord, 35);
                    strong[0] = now;
                } else if (healedAt[1] == 3) {
                    t.assertTrue(gap == 400, "35 damage did not stop exactly one heal, ticks: " + gap);
                    clear(t);
                    pass(t);
                }
            }
            if (strong[0] > 0 && now == strong[0] + 210) warm(t, lord, 34);
            last[0] = lord.getHealth();
        });
    }

    private static void warm(GameTestHelper t, LivingEntity lord, float damage) {
        float before = lord.getHealth();
        lord.invulnerableTime = 0;
        lord.hurt(lord.damageSources().magic(), damage);
        t.assertTrue(Math.abs(before - lord.getHealth() - damage) < 0.01F, "lost " + (before - lord.getHealth()) + " of " + damage);
    }
    @GameTest(template = "empty", batch = "lord2", timeoutTicks = 1500)
    public static void voidSkills(GameTestHelper t) {
        open(t);
        var lord = t.spawn(ModEntities.VOID.get(), new BlockPos(8, 2, 5));
        t.onEachTick(() -> { if (lord.starfall().isActive()) lord.starfall().cancel(); }); // has a test of its own
        var victim = dummy(t);
        Set<String> seen = new java.util.TreeSet<>();
        lord.setHealth(lord.getMaxHealth() * 0.5F);
        double[] lastZ = {victim.getZ(), victim.getX()};
        int[] warned = {0};
        t.runAfterDelay(3, () -> {
            t.assertTrue(lord.shields() == 5 && !lord.shieldsUnbreakable(), "shields at half health: " + lord.shields());
            float health = lord.getHealth();
            for (int i = 0; i < 10; i++) {
                victim.setHealth(1000);
                victim.invulnerableTime = 0;
                t.assertTrue(lord.shields() == 5 - i / 2, "hit " + i + " with shields " + lord.shields());
                lord.hurt(lord.damageSources().mobAttack(victim), 20);
                t.assertTrue(victim.getHealth() == 992, "reflected " + (1000 - victim.getHealth()));
            }
            t.assertTrue(lord.shields() == 0 && lord.getHealth() == health, "shields left " + lord.shields() + ", health " + lord.getHealth());
            lord.setHealth(lord.getMaxHealth() * 0.1F);
        });
        t.runAfterDelay(6, () -> {
            t.assertTrue(lord.shields() == 3 && lord.shieldsUnbreakable(), "shields at a tenth: " + lord.shields());
            lord.invulnerableTime = 0;
            t.assertTrue(!lord.hurt(lord.damageSources().mobAttack(victim), 10), "melee went through the last shields");
            int through = 0;
            for (int i = 0; i < 72; i++) {
                var arrow = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, t.getLevel());
                arrow.setPos(lord.getX() + Math.cos(i * Math.PI / 36) * 2, lord.getY() + 1, lord.getZ() + Math.sin(i * Math.PI / 36) * 2);
                lord.setHealth(lord.getMaxHealth() * 0.1F);
                lord.invulnerableTime = 0;
                if (lord.hurt(lord.damageSources().arrow(arrow, victim), 5)) through++;
            }
            LOG.info("[VR] arrows through the gaps: {} of 72", through);
            t.assertTrue(through >= 32 && through <= 40, "arrows through the gaps: " + through + " of 72");
            lord.setHealth(lord.getMaxHealth() * 0.1F);
            victim.setHealth(1000);
        });
        t.onEachTick(() -> {
            if (lord.tickCount < 10 || !victim.isAlive()) {
                if (!victim.isAlive()) seen.add("one hit kill");
                return;
            }
            lord.setTarget(victim);
            if (lord.isInvisible()) seen.add("vanished");
            else if (seen.contains("vanished")) seen.add("came back");
            if (Math.hypot(victim.getZ() - lastZ[0], victim.getX() - lastZ[1]) > 3) seen.add("pulled");
            if (lord.forceSign() < 0) {
                warned[0]++;
                t.assertTrue(!lord.isCurrentlyGlowing(), "kills while it still warns");
            }
            if (lord.isCurrentlyGlowing()) {
                seen.add("eternal force");
                if (warned[0] >= 25 && lord.forceSign() > 0) seen.add("warned before");
            } else if (seen.contains("eternal force") && lord.forceSign() == 0) seen.add("sign goes away");
            if (lord.isPulling() && lord.hole().distanceTo(victim.position().add(0, 1, 0)) < 1.6) seen.add("in the black hole");
            victim.setHealth(1000);
        });
        t.runAfterDelay(1100, () -> {
            need(t, seen, "vanished", "came back", "pulled", "eternal force", "one hit kill", "warned before", "in the black hole");
            LOG.info("[VR] Void warned for {} ticks, saw {}", warned[0], seen);
            clear(t);
            pass(t);
        });
    }

    /** Everybody who joins makes the boss stronger, beyond the game's own limit of 1024 health, and wounds stay wounds. */
    @GameTest(template = "empty", batch = "party", timeoutTicks = 200)
    public static void bossParty(GameTestHelper t) {
        floor(t);
        var king = t.spawn(ModEntities.HOLLOW_KING.get(), new BlockPos(8, 2, 8));
        king.beginAwakening(t.absolutePos(new BlockPos(8, 2, 8)));
        float alone = king.getMaxHealth();
        double[] blow = {0}; // measured once he holds his sword
        List<ServerPlayer> players = new ArrayList<>();
        Runnable join = () -> {
            ServerPlayer player = t.makeMockServerPlayerInLevel();
            player.setGameMode(GameType.SURVIVAL);
            player.moveTo(king.position().add(4, 0, players.size() - 2));
            players.add(player);
        };
        join.run();
        t.runAfterDelay(22, () -> {
            blow[0] = king.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            t.assertTrue(king.party() == 1 && king.getMaxHealth() == alone, "one player: party " + king.party() + " health " + king.getMaxHealth());
            join.run();
            join.run();
            king.setHealth(alone / 2);
        });
        t.runAfterDelay(44, () -> {
            near(t, "health for three", king.getMaxHealth(), alone * 2.2);
            near(t, "half stays half", king.getHealth(), alone * 1.1);
            for (int i = 0; i < 4; i++) join.run();
        });
        t.runAfterDelay(66, () -> {
            t.assertTrue(king.party() == 5, "party of " + king.party());
            near(t, "health for five", king.getMaxHealth(), alone * 3.4);
            t.assertTrue(king.getMaxHealth() > 1024, "health limit is still " + king.getMaxHealth());
            near(t, "damage for five", (float) king.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), blow[0] * 1.4);
            // saved and loaded again
            CompoundTag tag = king.saveWithoutId(new CompoundTag());
            var again = ModEntities.HOLLOW_KING.get().create(t.getLevel());
            again.load(tag);
            t.assertTrue(again.party() == 5 && again.getMaxHealth() == king.getMaxHealth() && again.getHealth() == king.getHealth(), "after loading: party " + again.party() + " health " + again.getHealth() + " of " + again.getMaxHealth());
            LOG.info("[VR] king health: one player {}, five players {}", alone, king.getMaxHealth());
            players.forEach(ServerPlayer::discard);
            king.discard();
            clear(t);
            pass(t);
        });
    }

    // ---------------------------------------------------------------- 0.14.0: the balance between the bosses
    /** Everything somebody has to take from a boss, all of its lives together. */
    private static double allHealth(com.veilrealms.entity.boss.RealmBoss boss) {
        double one = boss.getMaxHealth();
        return boss instanceof com.veilrealms.entity.boss.Pandea ? one * 3 : boss instanceof com.veilrealms.entity.boss.Vech ? one * 2 : one;
    }

    /** The last boss of every realm has far more health than the others, and all four last bosses have the same. */
    @GameTest(template = "empty", batch = "balance", timeoutTicks = 200)
    public static void finalsHarder(GameTestHelper t) {
        double before = 0;
        for (Realm realm : Realm.values()) {
            double most = 0;
            for (Realm.Boss each : realm.bosses) {
                var boss = each.type().get().create(t.getLevel());
                double health = allHealth(boss);
                boolean last = each == realm.finalBoss();
                LOG.info("[VR] {} {} health {} blow {} final {}", realm, each.type().get().toShortString(), health, boss.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), boss.isFinalBoss());
                t.assertTrue(boss.isFinalBoss() == last, each.lair() + " final: " + boss.isFinalBoss());
                if (last) {
                    t.assertTrue(health >= most * 1.5, each.lair() + " has " + health + ", another one " + most);
                    t.assertTrue(before == 0 || health == before, each.lair() + " has " + health + " health, the final boss of another realm " + before);
                    t.assertTrue(boss.getArmorValue() == com.veilrealms.entity.boss.RealmBoss.FINAL_ARMOR, each.lair() + " has armour " + boss.getArmorValue());
                    before = health;
                }
                most = Math.max(most, health);
                boss.discard();
            }
        }
        pass(t);
    }

    /** The lairs of the Moonlit Realm: nearly every cell of their grid has one, never close to a crypt, and good places of older versions have not moved. */
    @GameTest(template = "empty", batch = "balance", timeoutTicks = 200)
    public static void lairsApart(GameTestHelper t) {
        var sets = t.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
        var lairs = (com.veilrealms.world.ApartPlacement) sets.get(Veilrealms.id("lairs")).placement();
        var crypts = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) sets.get(Veilrealms.id("hollow_crypt")).placement();
        var before = new net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement(lairs.spacing(), lairs.separation(), net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType.LINEAR, 482108229);
        int cells = 0, old = 0, now = 0;
        for (long seed : new long[] {1, 20261230, -77}) for (int cx = -20; cx < 20; cx++) for (int cz = -20; cz < 20; cz++, cells++) {
            var first = before.getPotentialStructureChunk(seed, cx * 20, cz * 20);
            var place = lairs.getPotentialStructureChunk(seed, cx * 20 + 7, cz * 20 + 3);
            boolean wasGood = near(crypts, seed, first) > 14, good = near(crypts, seed, place) > 14;
            t.assertTrue(lairs.applyAdditionalChunkRestrictions(place.x, place.z, seed) == good, "a place next to a crypt is used: " + place);
            t.assertTrue(!wasGood || place.equals(first), "an old lair has moved from " + first + " to " + place);
            t.assertTrue(Math.floorDiv(place.x, 20) == cx && Math.floorDiv(place.z, 20) == cz && Math.floorMod(place.x, 20) < 9 && Math.floorMod(place.z, 20) < 9, "outside its cell: " + place);
            if (wasGood) old++;
            if (good) now++;
        }
        LOG.info("[VR] lairs in {} cells: {} before, {} now", cells, old, now);
        t.assertTrue(now > old * 1.5, "hardly more lairs: " + old + " and " + now);
        pass(t);
    }

    /** Chunks to the nearest crypt, the longer way of the two axes. */
    private static int near(net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement crypts, long seed, net.minecraft.world.level.ChunkPos at) {
        int best = 99;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            var c = crypts.getPotentialStructureChunk(seed, at.x + dx * 26, at.z + dz * 26);
            best = Math.min(best, Math.max(Math.abs(c.x - at.x), Math.abs(c.z - at.z)));
        }
        return best;
    }

    /** Swords grow with the realms: health lost per second against no armour, without what they do besides. */
    @GameTest(template = "empty", batch = "balance", timeoutTicks = 200)
    public static void swordsGrow(GameTestHelper t) {
        double before = 0;
        for (String s : List.of("moonsilver_sword", "hollow_blade", "frostite_sword", "stormite_sword", "sporite_sword", "astral_blade")) {
            double[] v = {1, 4};
            stack(s).getAttributeModifiers().forEach(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attribute, modifier) -> {
                if (attribute.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) v[0] += modifier.amount();
                if (attribute.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED)) v[1] += modifier.amount();
            });
            LOG.info("[VR] {} {} damage, {} a second", s, v[0], v[0] * v[1]);
            t.assertTrue(v[0] * v[1] >= before - 0.01, s + " is weaker than the sword before it: " + v[0] * v[1] + " after " + before);
            before = v[0] * v[1];
        }
        pass(t);
    }

    /** Every boss has a whole page, its drops are really in its loot, and what a player has beaten survives the way to the client. */
    @GameTest(template = "empty", batch = "balance", timeoutTicks = 200)
    public static void encyclopedia(GameTestHelper t) throws Exception {
        com.google.gson.JsonObject texts;
        try (var in = Veilrealms.class.getResourceAsStream("/assets/veilrealms/lang/en_us.json")) {
            texts = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        }
        int pages = 0, skills = 0;
        for (Realm realm : Realm.values()) {
            t.assertTrue(texts.has("guide.veilrealms.realm." + realm.name().toLowerCase(java.util.Locale.ROOT)), "no name for " + realm);
            for (Realm.Boss each : realm.bosses) {
                String id = com.veilrealms.realm.Bestiary.id(each.type().get()), key = "guide.veilrealms." + id + ".";
                var entry = com.veilrealms.realm.Bestiary.of(each.type().get());
                t.assertTrue(entry != null, "no entry for " + id);
                for (String s : List.of(key + "about", key + "tip", key + "skill1", key + "skill2", "structure.veilrealms." + each.lair(), "entity.veilrealms." + id)) t.assertTrue(texts.has(s), "no text " + s);
                for (int i = 1; texts.has(key + "skill" + i); i++, skills++) t.assertTrue(texts.has(key + "skill" + i + ".desc"), "no text " + key + "skill" + i + ".desc");
                String loot;
                try (var in = Veilrealms.class.getResourceAsStream("/data/veilrealms/loot_table/entities/" + id + ".json")) {
                    loot = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                }
                for (String drop : entry.drops()) t.assertTrue(loot.contains("\"" + drop + "\""), id + " never drops " + drop);
                t.assertTrue(entry.stacks().stream().noneMatch(net.minecraft.world.item.ItemStack::isEmpty), id + " has an unknown drop");
                var boss = each.type().get().create(t.getLevel());
                near(t, "health of all lives of " + id, entry.lives().stream().mapToDouble(l -> l * boss.getMaxHealth()).sum(), allHealth(boss));
                boss.discard();
                pages++;
            }
        }
        LOG.info("[VR] encyclopedia: {} bosses, {} skills", pages, skills);
        near(t, "health against five", com.veilrealms.entity.boss.RealmBoss.partyHealth(5), 3.4);

        var beaten = Set.of(Veilrealms.id("yeti"), Veilrealms.id("void"));
        var buffer = io.netty.buffer.Unpooled.buffer();
        com.veilrealms.entity.boss.BossProgress.Sync.CODEC.encode(buffer, new com.veilrealms.entity.boss.BossProgress.Sync(beaten));
        var player = survivor(t);
        com.veilrealms.entity.boss.BossProgress.Sync.CODEC.decode(buffer).receive(player);
        for (Realm realm : Realm.values()) for (Realm.Boss each : realm.bosses) {
            var type = each.type().get();
            t.assertTrue(com.veilrealms.entity.boss.BossProgress.hasDefeated(player, type) == (type == ModEntities.YETI.get() || type == ModEntities.VOID.get()), "wrong progress for " + each.lair());
        }
        com.veilrealms.entity.boss.BossProgress.credit(player, ModEntities.YETI.get());
        com.veilrealms.entity.boss.BossProgress.credit(player, ModEntities.VECH.get());
        t.assertTrue(com.veilrealms.entity.boss.BossProgress.hasDefeated(player, ModEntities.VECH.get()), "Vech was not noted");
        player.discard();
        pass(t);
    }

    /** The King marks the ground below and around his foe, one place more in every phase, and whoever stays there is hurt when it bursts. */
    @GameTest(template = "empty", batch = "moonfall", timeoutTicks = 900)
    public static void kingMoonfall(GameTestHelper t) {
        open(t);
        var king = t.spawn(ModEntities.HOLLOW_KING.get(), new BlockPos(8, 2, 5));
        var victim = dummy(t);
        var post = victim.position();
        Set<Integer> marked = new java.util.TreeSet<>();
        int[] clock = {0}, hits = {0};
        t.onEachTick(() -> {
            if (clock[0] < 0) return;
            clock[0]++;
            king.setTarget(victim);
            if (clock[0] == 300) king.setHealth(king.getMaxHealth() * 0.3F);
            keep(victim, post, 2);
            int places = circles(t, MagicCircle.Kind.BURST).size();
            if (places > 0) marked.add(places);
            if (about(1000 - victim.getHealth(), 6 * 1.3 * HollowKing.MIGHT)) hits[0]++;
            victim.setHealth(1000);
            victim.invulnerableTime = 0;
            if (clock[0] < 700) return;
            clock[0] = -1;
            LOG.info("[VR] moonfall marked {} places at once and hit {} times", marked, hits[0]);
            t.assertTrue(marked.contains(4) && marked.contains(6), "moonfall marked " + marked);
            t.assertTrue(hits[0] >= 2, "moonfall hit " + hits[0] + " times");
            clear(t);
            pass(t);
        });
    }

    /** Not a check but a measurement: what every boss does to somebody who only stands there, without armor. One hit counts at most a whole player. */
    @GameTest(template = "empty", batch = "measure", timeoutTicks = 40000)
    public static void bossDamage(GameTestHelper t) {
        var all = java.util.Arrays.stream(Realm.values()).flatMap(r -> r.bosses.stream()).toList();
        com.veilrealms.entity.boss.RealmBoss[] boss = {null};
        LivingEntity[] victim = {null};
        int[] clock = {0}, kills = {0, 0};
        float[] done = {0, 0};
        int[] index = {-1};
        double[] far = {0};
        t.onEachTick(() -> {
            int at = clock[0]++ % 1300, n = (clock[0] - 1) / 1300;
            if (n >= all.size()) {
                if (index[0] < 99) { index[0] = 99; clear(t); pass(t); }
                return;
            }
            if (at == 0) {
                open(t);
                index[0] = n;
                done[0] = done[1] = kills[0] = kills[1] = 0;
                BlockPos floor = t.absolutePos(new BlockPos(8, 1, 8));
                if (n == 0) for (BlockPos p : BlockPos.betweenClosed(floor.offset(-40, 0, -40), floor.offset(40, 0, 40))) t.getLevel().setBlock(p, Blocks.STONE.defaultBlockState(), 2); // nobody falls off and cannot get back
                boss[0] = t.spawn(all.get(n).type().get(), new BlockPos(8, 2, 5));
                boss[0].beginAwakening(floor.above());
                victim[0] = dummy(t);
                far[0] = 0;
            }
            var who = victim[0];
            if (at == 650) boss[0].setHealth(boss[0].getMaxHealth() * 0.3F);
            if (boss[0] instanceof com.veilrealms.entity.boss.Pandea p) { p.masquerade().cancel(); p.vigil().cancel(); }
            if (boss[0] instanceof com.veilrealms.entity.boss.Jenivia p) p.exile().cancel();
            if (boss[0] instanceof com.veilrealms.entity.boss.TheVoid p) p.starfall().cancel();
            if (boss[0] instanceof com.veilrealms.entity.boss.Magician p) p.curtain().cancel();
            if (!who.isAlive()) {
                kills[at < 650 ? 0 : 1]++;
                done[at < 650 ? 0 : 1] += 20;
                who.discard();
                victim[0] = who = dummy(t);
            }
            float lost = 1000 - who.getHealth();
            done[at < 650 ? 0 : 1] += Math.min(20, lost);
            who.setHealth(1000);
            keep(who, t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 13.5)), 6);
            boss[0].setTarget(who);
            far[0] += boss[0].distanceTo(who) / 1300;
            if (at == 1299) {
                LOG.info("[VR] damage in ten seconds: {} {} healthy {} wounded {} kills {} {} distance {}", all.get(n).lair(), boss[0].isFinalBoss() ? "FINAL" : "", String.format("%.0f", done[0] / 3.25), String.format("%.0f", done[1] / 3.25), kills[0], kills[1], String.format("%.1f", far[0]));
                boss[0].discard();
                clear(t);
            }
        });
    }

    /**
     * The four final bosses against somebody with the 20 health of a player, first without armour, then in diamond. In the second half they are
     * wounded; Pandea is in her second life then. Everything that takes a share of the health counts as it would for a player.
     */
    @GameTest(template = "empty", batch = "finalsequal", timeoutTicks = 60000)
    public static void finalsEqual(GameTestHelper t) {
        final int half = 900, rounds = 2;
        var finals = java.util.Arrays.stream(Realm.values()).map(Realm::finalBoss).toList();
        com.veilrealms.entity.boss.RealmBoss[] boss = {null};
        LivingEntity[] victim = {null};
        int[] clock = {0};
        double[][] sum = new double[finals.size()][4];
        var sources = new java.util.TreeMap<String, Double>();
        t.onEachTick(() -> {
            if (clock[0] < 0) return;
            int at = clock[0] % (2 * half), n = clock[0] / (2 * half), who = n % finals.size(), armour = n / finals.size() % 2;
            clock[0]++;
            if (n >= finals.size() * 2 * rounds) {
                clock[0] = -1;
                for (int i = 0; i < finals.size(); i++) LOG.info("[VR] final {}: bare {} wounded {} diamond {} wounded {}", finals.get(i).lair(), Math.round(sum[i][0]), Math.round(sum[i][1]), Math.round(sum[i][2]), Math.round(sum[i][3]));
                clear(t);
                // bare and in diamond, each over the whole fight: nobody is far from the middle
                for (int k = 0; k < 4; k += 2) {
                    int kind = k;
                    double middle = java.util.Arrays.stream(sum).mapToDouble(d -> d[kind] + d[kind + 1]).average().orElseThrow();
                    for (int i = 0; i < finals.size(); i++) t.assertTrue(Math.abs((sum[i][k] + sum[i][k + 1]) / middle - 1) < 0.25, finals.get(i).lair() + (k == 0 ? " bare " : " in diamond ") + Math.round(sum[i][k] + sum[i][k + 1]) + ", the middle of all four is " + Math.round(middle));
                }
                pass(t);
                return;
            }
            if (at == 0) {
                open(t);
                BlockPos floor = t.absolutePos(new BlockPos(8, 1, 8));
                if (n == 0) for (BlockPos p : BlockPos.betweenClosed(floor.offset(-40, 0, -40), floor.offset(40, 0, 40))) t.getLevel().setBlock(p, Blocks.STONE.defaultBlockState(), 2);
                boss[0] = t.spawn(finals.get(who).type().get(), new BlockPos(8, 2, 5));
                boss[0].beginAwakening(floor.above());
                sources.clear();
            }
            var b = boss[0];
            if (at == half) {
                if (b instanceof com.veilrealms.entity.boss.Pandea) b.hurt(b.damageSources().mobAttack(b), 100000);
                b.setHealth(b.getMaxHealth() * 0.3F);
            }
            if (b instanceof com.veilrealms.entity.boss.Pandea p) { p.masquerade().cancel(); p.vigil().cancel(); }
            if (b instanceof com.veilrealms.entity.boss.Jenivia p) p.exile().cancel();
            if (b instanceof com.veilrealms.entity.boss.TheVoid p) p.starfall().cancel();
            if (victim[0] == null || !victim[0].isAlive() || victim[0].isRemoved() || at == 0) {
                if (victim[0] != null && at > 0) hit(sources, sum[who], at >= half, armour, 20, victim[0], half * rounds);
                if (victim[0] != null) victim[0].discard();
                victim[0] = dummy(t);
                victim[0].getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(20);
                victim[0].getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(20 * armour);
                victim[0].getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(8 * armour);
            } else if (victim[0].getHealth() < 20) hit(sources, sum[who], at >= half, armour, 20 - victim[0].getHealth(), victim[0], half * rounds);
            victim[0].setHealth(20);
            keep(victim[0], t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 13.5)), 6);
            b.setTarget(victim[0]);
            if (at == 2 * half - 1) {
                LOG.info("[VR] sources {} {}: {}", finals.get(who).lair(), armour == 0 ? "bare" : "diamond", sources);
                clear(t);
                victim[0] = null;
            }
        });
    }

    /** Damage in ten seconds: 200 of the ticks that are measured. */
    private static void hit(java.util.Map<String, Double> sources, double[] sum, boolean wounded, int armour, float lost, LivingEntity victim, int ticks) {
        sum[armour * 2 + (wounded ? 1 : 0)] += lost * 200.0 / ticks;
        var source = victim.getLastDamageSource();
        sources.merge((wounded ? "2 " : "1 ") + (source == null ? "?" : source.getMsgId() + (source.getDirectEntity() == null ? "" : " by " + source.getDirectEntity().getType().toShortString())) + (lost >= 20 ? " KILL" : ""), (double) Math.round(lost), Double::sum);
    }

    private static void checkCrypt(GameTestHelper t, ServerLevel level, BlockPos at) {
        Structure type = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(Veilrealms.id("hollow_crypt"));
        StructureStart start = level.structureManager().getStartForStructure(net.minecraft.core.SectionPos.of(at), type, level.getChunk(at.getX() >> 4, at.getZ() >> 4, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS));
        t.assertTrue(start != null && start.isValid(), "no valid start at " + at);
        BoundingBox box = start.getBoundingBox();
        for (int cx = (box.minX() >> 4) - 1; cx <= (box.maxX() >> 4) + 1; cx++) for (int cz = (box.minZ() >> 4) - 1; cz <= (box.maxZ() >> 4) + 1; cz++) level.getChunk(cx, cz);

        List<BlockPos> thrones = new ArrayList<>(), seals = new ArrayList<>(), sigils = new ArrayList<>();
        int chests = 0, spawners = 0;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            var state = level.getBlockState(p);
            if (state.is(ModBlocks.HOLLOW_THRONE)) thrones.add(p.immutable());
            if (state.is(ModBlocks.MOON_SEAL)) seals.add(p.immutable());
            t.assertTrue(!state.is(net.neoforged.neoforge.common.Tags.Blocks.ORES) || start.getPieces().stream().noneMatch(piece -> piece.getBoundingBox().isInside(p) && p.getY() <= piece.getBoundingBox().minY() + 8 && (piece.getBoundingBox().getXSpan() < 40 || p.distSqr(piece.getBoundingBox().getCenter().atY(p.getY())) < 28 * 28)), "ore inside the crypt at " + p);
            if (state.is(Blocks.CHEST)) {
                chests++;
                CompoundTag tag = ((ChestBlockEntity) level.getBlockEntity(p)).saveWithoutMetadata(level.registryAccess());
                t.assertTrue(tag.getString("LootTable").startsWith("veilrealms:"), "chest without loot at " + p);
                if (tag.getString("LootTable").equals("veilrealms:chests/crypt_sigil")) sigils.add(p.immutable());
            }
            if (level.getBlockEntity(p) instanceof SpawnerBlockEntity s && state.is(Blocks.SPAWNER) && p.getY() < box.minY() + 14) {
                spawners++;
                t.assertTrue(s.saveWithoutMetadata(level.registryAccess()).getCompound("SpawnData").contains("custom_spawn_rules"), "spawner rules were not applied at " + p);
            }
        }
        LOG.info("[VR] crypt {} box {} chests {} spawners {} seals {}", at, box, chests, spawners, seals.size());
        t.assertTrue(thrones.size() == 1 && seals.size() == 12 && sigils.size() == 1, "thrones " + thrones.size() + " seals " + seals.size() + " sigil chests " + sigils.size());
        t.assertTrue(spawners >= 1, "no spawners");

        // walk it like a player: down the stairs to the sigil and the gate, and back up again
        int floor = thrones.get(0).getY();
        BlockPos top = new BlockPos(box.minX() + 13, box.maxY() - 10, thrones.get(0).getZ());
        t.assertTrue(standable(level, top), "tower door is blocked at " + top);
        Set<BlockPos> down = walk(level, top, box);
        BlockPos sigil = sigils.get(0);
        BlockPos gate = new BlockPos(seals.get(0).getX() - 1, floor, thrones.get(0).getZ());
        t.assertTrue(near(down, sigil), "sigil chest cannot be reached at " + sigil);
        t.assertTrue(down.contains(gate), "gate cannot be reached at " + gate);
        t.assertTrue(!near(down, thrones.get(0)), "throne reachable without opening the gate");
        t.assertTrue(walk(level, gate, box).contains(top), "no way back up from the gate");
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) for (int y = 0; y < 8; y++) if (Math.hypot(x, z) < 7.5 && (x != 0 || z != 0)) t.assertTrue(level.getBlockState(thrones.get(0).offset(x, y, z)).isAir(), "the King's hall is blocked at " + thrones.get(0).offset(x, y, z));
        for (BlockPos p : seals) level.removeBlock(p, false);
        t.assertTrue(near(walk(level, gate, box), thrones.get(0)), "throne cannot be reached after opening the gate");
    }

    private static boolean near(Set<BlockPos> set, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -2, -2), p.offset(2, 1, 2))) if (set.contains(q)) return true;
        return false;
    }
    private static boolean free(ServerLevel l, BlockPos p) {
        return l.getBlockState(p).getCollisionShape(l, p).isEmpty() || l.getBlockState(p).is(Blocks.LADDER);
    }
    /** Feet can be in p: free head room, and support from below or a slab / ladder inside p. */
    static boolean standable(ServerLevel l, BlockPos p) {
        if (!free(l, p.above()) || l.getBlockState(p).is(Blocks.COBWEB)) return false;
        double h = l.getBlockState(p).getCollisionShape(l, p).max(Direction.Axis.Y);
        if (l.getBlockState(p).is(Blocks.LADDER)) return true;
        if (h > 0 && h <= 0.5) return true;
        return free(l, p) && !l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty() && l.getBlockState(p.below()).getCollisionShape(l, p.below()).max(Direction.Axis.Y) <= 1.0;
    }
    static Set<BlockPos> walk(ServerLevel l, BlockPos from, BoundingBox box) {
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            List<BlockPos> next = new ArrayList<>();
            if (l.getBlockState(p).is(Blocks.LADDER)) next.add(p.above());
            if (l.getBlockState(p.below()).is(Blocks.LADDER)) next.add(p.below());
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos q = p.relative(d);
                for (int dy = 1; dy >= -3; dy--) {
                    if (dy == 1 && !free(l, p.above(2))) continue;
                    if (standable(l, q.above(dy))) { next.add(q.above(dy)); break; }
                    if (dy <= 0 && !free(l, q.above(dy))) break;
                }
                if (free(l, q) && free(l, q.above()) && free(l, q.above(2))) next.add(q.relative(d)); // jump over a one block gap
            }
            for (BlockPos q : next) if (box.isInside(q) && standable(l, q) && seen.add(q)) queue.add(q);
        }
        return seen;
    }

    @GameTest(template = "empty", batch = "portal", timeoutTicks = 400)
    public static void portalRoundTrip(GameTestHelper t) {
        for (int x = 4; x <= 7; x++) for (int z = 4; z <= 7; z++) {
            boolean pool = (x == 5 || x == 6) && (z == 5 || z == 6);
            t.setBlock(x, 1, z, Blocks.STONE);
            t.setBlock(x, 2, z, pool ? Blocks.WATER : Blocks.STONE);
        }
        ServerLevel over = t.getLevel();
        BlockPos pool = t.absolutePos(new BlockPos(6, 2, 5));
        t.assertTrue(VeilPortalBlock.light(over, pool, Realm.MOONLIT), "portal did not light");
        t.assertTrue(!VeilPortalBlock.light(over, pool.offset(3, 0, 0), Realm.MOONLIT), "portal lit without a pool");
        t.assertBlockPresent(ModBlocks.MOONLIT_PORTAL.get(), new BlockPos(5, 2, 6));
        var pig = t.spawn(EntityType.PIG, 6, 4, 2);
        var block = (VeilPortalBlock) ModBlocks.MOONLIT_PORTAL.get();
        DimensionTransition go = block.getPortalDestination(over, pig, pool);
        t.assertTrue(go != null && go.newLevel().dimension() == Realm.MOONLIT.dimension, "portal does not lead to the realm");
        BlockPos arrive = BlockPos.containing(go.pos()).below();
        t.assertTrue(go.newLevel().getBlockState(arrive).is(block), "no return portal at " + arrive);
        DimensionTransition again = block.getPortalDestination(over, pig, pool);
        t.assertTrue(again.pos().equals(go.pos()), "second trip built another portal");
        DimensionTransition back = block.getPortalDestination(go.newLevel(), pig, arrive);
        t.assertTrue(back.newLevel().dimension() == Level.OVERWORLD && back.pos().distanceTo(pool.getCenter()) < 4, "return trip ends at " + back.pos());
        // breaking the rim must drain the portal
        t.setBlock(4, 2, 5, Blocks.AIR);
        t.assertBlockNotPresent(ModBlocks.MOONLIT_PORTAL.get(), new BlockPos(5, 2, 5));
        pass(t);
    }

    private static void floor(GameTestHelper t) {
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) t.setBlock(x, 1, z, Blocks.STONE);
    }

    @GameTest(template = "empty", batch = "magic", timeoutTicks = 200)
    public static void magic(GameTestHelper t) {
        floor(t);
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(8, 2, 2)));
        player.setYRot(0);
        player.setXRot(0);
        t.assertTrue(Magic.get(player).known().equals(List.of(Spell.MOON_BOLT)), "wrong starting spells");
        var target = t.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(8, 2, 9));
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
        float before = target.getHealth();
        t.assertTrue(Magic.cast(player, 0), "bolt was not cast");
        t.assertTrue(Magic.get(player).mana() == 92, "mana after bolt " + Magic.get(player).mana());
        Magic.set(player, Magic.get(player).learn(Spell.SHADOW_STEP).learn(Spell.LUNAR_WARD));
        t.assertTrue(Magic.get(player).next().next().next().selected().orElseThrow() == Spell.MOON_BOLT, "spells do not cycle");
        t.runAfterDelay(20, () -> {
            t.assertTrue(target.getHealth() < before, "bolt did no damage");
            Magic.cast(player, 2); // lunar ward
            t.assertTrue(player.getAbsorptionAmount() > 0, "ward gave no absorption");
            Magic.set(player, Magic.get(player).withMana(3));
            t.assertTrue(!Magic.cast(player, 1), "cast without mana");
            Magic.set(player, Magic.get(player).withMana(100));
            double z = player.getZ(), x = player.getX();
            t.assertTrue(Magic.cast(player, 1), "shadow step failed");
            t.assertTrue(Math.hypot(player.getZ() - z, player.getX() - x) > 3, "shadow step did not move");
            var tag = MagicData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, Magic.get(player)).getOrThrow();
            t.assertTrue(MagicData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow().equals(Magic.get(player)), "magic does not survive saving");
            player.discard();
            pass(t);
        });
    }

    @GameTest(template = "empty", batch = "boss", timeoutTicks = 500)
    public static void bossFight(GameTestHelper t) {
        floor(t);
        BlockPos throne = new BlockPos(8, 2, 8);
        t.setBlock(throne, ModBlocks.HOLLOW_THRONE.get());
        ModBlocks.HOLLOW_THRONE.get().awaken(t.getLevel(), t.absolutePos(throne), t.getBlockState(throne));
        t.assertBlockProperty(throne, BossAltarBlock.SPENT, true);
        HollowKing king = t.findOneEntity(ModEntities.HOLLOW_KING.get());
        king.hurt(king.damageSources().generic(), 50);
        t.assertTrue(king.getHealth() == king.getMaxHealth(), "king was hurt while awakening");
        var victim = t.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(8, 2, 14));
        victim.setHealth(victim.getMaxHealth());
        t.runAfterDelay(70, () -> {
            king.setTarget(victim);
            king.setHealth(king.getMaxHealth() * 0.5F);
        });
        t.runAfterDelay(75, () -> {
            t.assertTrue(king.phase() == 2, "phase is " + king.phase());
            t.assertTrue(t.getEntities(ModEntities.SHADE.get()).size() == 3, "shades: " + t.getEntities(ModEntities.SHADE.get()).size());
            king.setHealth(king.getMaxHealth() * 0.17F);
        });
        t.runAfterDelay(80, () -> {
            t.assertTrue(king.phase() == 3, "phase is " + king.phase());
            t.assertTrue(!t.getEntities(ModEntities.GRAVEBOUND_KNIGHT.get()).isEmpty(), "no knight in phase 3");
        });
        t.runAfterDelay(200, () -> {
            t.assertTrue(!victim.isAlive() || victim.getHealth() < victim.getMaxHealth(), "king never hurt his target in 6 seconds");
            ServerPlayer hero = t.makeMockServerPlayerInLevel();
            hero.moveTo(king.position());
            t.assertTrue(!com.veilrealms.entity.boss.BossProgress.hasDefeated(hero, king.getType()), "credit before the kill");
            king.hurt(king.damageSources().genericKill(), 10000);
            t.assertTrue(com.veilrealms.entity.boss.BossProgress.hasDefeated(hero, king.getType()), "no credit for the kill");
            hero.discard();
        });
        t.runAfterDelay(230, () -> {
            var drops = t.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(t.absolutePos(throne)).inflate(30)).stream().map(e -> e.getItem().getItem()).toList();
            LOG.info("[VR] king dropped {}", drops);
            t.assertTrue(drops.contains(ModItems.HOLLOW_BLADE.get()) && drops.contains(ModItems.HOLLOW_CROWN_SHARD.get()), "missing boss loot: " + drops);
            for (LivingEntity e : t.getLevel().getEntitiesOfClass(LivingEntity.class, new AABB(t.absolutePos(throne)).inflate(30))) e.discard();
            pass(t);
        });
    }

    @GameTest(template = "empty", batch = "data")
    public static void recipesAndLoot(GameTestHelper t) {
        var server = t.getLevel().getServer();
        long recipes = server.getRecipeManager().getRecipeIds().filter(r -> r.getNamespace().equals(Veilrealms.MODID)).count();
        long advancements = server.getAdvancements().getAllAdvancements().stream().filter(a -> a.id().getNamespace().equals(Veilrealms.MODID)).count();
        LOG.info("[VR] recipes {} advancements {}", recipes, advancements);
        t.assertTrue(recipes == 160, "recipes loaded: " + recipes);
        t.assertTrue(advancements == 55, "advancements loaded: " + advancements);
        pass(t);
    }

    // ---------------------------------------------------------------- 0.4.0: ores, gear, spells, loadouts, accessories
    static net.minecraft.world.item.Item item(String name) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.get(Veilrealms.id(name));
    }

    private static net.minecraft.world.item.ItemStack stack(String name) {
        return item(name).getDefaultInstance();
    }

    static void near(GameTestHelper t, String what, double actual, double expected) {
        t.assertTrue(Math.abs(actual - expected) < 0.02, what + " is " + actual + ", expected " + expected);
    }

    static ServerPlayer survivor(GameTestHelper t) {
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(t.absoluteVec(new net.minecraft.world.phys.Vec3(8.5, 2, 2.5)), 0, 0);
        return player;
    }

    private static final net.minecraft.world.entity.EquipmentSlot[] BODY = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};

    private static void wear(ServerPlayer player, String... pieces) {
        for (int i = 0; i < 4; i++) player.setItemSlot(BODY[i], pieces[i].contains(":") ? net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(pieces[i])).getDefaultInstance() : stack(pieces[i]));
        player.doTick(); // applies the attributes of what is worn
    }

    static float hit(ServerPlayer player, net.minecraft.world.damagesource.DamageSource source, float damage) {
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        player.hurt(source, damage);
        return player.getMaxHealth() - player.getHealth();
    }

    @GameTest(template = "empty", batch = "gear", timeoutTicks = 200)
    public static void gear(GameTestHelper t) {
        floor(t);
        ServerPlayer player = survivor(t);
        t.runAfterDelay(80, () -> { // new players cannot be hurt for three seconds
            var protection = com.veilrealms.registry.ModAttributes.MAGIC_PROTECTION;
            var magic = player.damageSources().magic();
            var hellfire = com.veilrealms.registry.ModDamage.of(t.getLevel(), com.veilrealms.registry.ModDamage.HELLFIRE, null);
            var shadow = com.veilrealms.registry.ModDamage.of(t.getLevel(), com.veilrealms.registry.ModDamage.SHADOW, null);
            var truth = com.veilrealms.registry.ModDamage.of(t.getLevel(), com.veilrealms.registry.ModDamage.TRUE, null);
            near(t, "magic damage without armour", hit(player, magic, 10), 10);

            wear(player, "minecraft:diamond_helmet", "minecraft:diamond_chestplate", "minecraft:diamond_leggings", "minecraft:diamond_boots");
            near(t, "diamond protection", player.getAttributeValue(protection), 0.12);
            wear(player, "moonsilver_helmet", "moonsilver_chestplate", "moonsilver_leggings", "moonsilver_boots");
            near(t, "moonsilver protection", player.getAttributeValue(protection), 0.16);
            near(t, "moonsilver mana", Magic.maxMana(player), 160);
            wear(player, "frostite_helmet", "frostite_chestplate", "frostite_leggings", "frostite_boots");
            near(t, "frostite protection", player.getAttributeValue(protection), 0.28);
            near(t, "frostite armour", player.getArmorValue(), 20);
            near(t, "magic damage in frostite", hit(player, magic, 10), 7.2);
            near(t, "hellfire in frostite", hit(player, hellfire, 10), 4.32);
            near(t, "true damage in frostite", hit(player, truth, 10), 10);
            wear(player, "sporite_helmet", "sporite_chestplate", "sporite_leggings", "sporite_boots");
            near(t, "sporite health", player.getMaxHealth(), 24);
            near(t, "shadow damage in sporite", hit(player, shadow, 10), 10 * 0.76 * 0.6);
            wear(player, "stormite_helmet", "stormite_chestplate", "stormite_leggings", "stormite_boots");
            player.setHealth(player.getMaxHealth());
            player.invulnerableTime = 0;
            player.causeFallDamage(15, 1, player.damageSources().fall());
            near(t, "health after a fall in stormite", player.getHealth(), 20);
            near(t, "stormite power", player.getAttributeValue(com.veilrealms.registry.ModAttributes.SPELL_POWER), 1.2);
            wear(player, "arcane_hood", "arcane_robe", "arcane_leggings", "arcane_boots");
            near(t, "robe protection", player.getAttributeValue(protection), 0.40);
            near(t, "robe mana", Magic.maxMana(player), 220);
            t.assertTrue(Magic.cost(player, Spell.LUNAR_WARD) == 30, "robes do not lower the cost");
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack("stormite_staff"));
            player.doTick();
            near(t, "power with robes and staff", player.getAttributeValue(com.veilrealms.registry.ModAttributes.SPELL_POWER), 1.62);

            var husk = t.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 2, 5));
            stack("frostite_sword").hurtEnemy(husk, player);
            t.assertTrue(husk.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "frostite sword does not slow");
            husk.discard();
            player.discard();
            pass(t);
        });
    }

    @GameTest(template = "empty", batch = "spells", timeoutTicks = 200)
    public static void spells(GameTestHelper t) {
        floor(t);
        ServerPlayer player = survivor(t);
        List<LivingEntity> husks = new ArrayList<>();
        for (BlockPos p : List.of(new BlockPos(8, 2, 6), new BlockPos(8, 2, 8), new BlockPos(10, 2, 7))) husks.add(t.spawnWithNoFreeWill(EntityType.HUSK, p));
        var villager = t.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(6, 2, 5));
        for (Spell s : Spell.values()) Magic.set(player, Magic.get(player).learn(s));
        t.assertTrue(Magic.get(player).known().size() == 9 && Magic.get(player).slots().stream().allMatch(java.util.Optional::isPresent), "learning does not fill the slots");
        t.runAfterDelay(5, () -> {
            for (Spell s : List.of(Spell.GLACIAL_LANCE, Spell.FROST_NOVA, Spell.CHAIN_LIGHTNING, Spell.SPORE_BURST, Spell.LIFE_BLOOM, Spell.GALE_LEAP)) {
                for (LivingEntity h : husks) { h.setHealth(20); h.invulnerableTime = 0; h.removeAllEffects(); }
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, husks.get(0).getBoundingBox().getCenter());
                player.setHealth(5);
                Magic.set(player, Magic.get(player).withMana(100).assign(0, java.util.Optional.of(s)));
                t.assertTrue(Magic.cast(player, 0), s + " was not cast");
                near(t, s + " mana", Magic.get(player).mana(), 100 - s.cost);
                Magic.set(player, Magic.get(player).withMana(100));
                t.assertTrue(!Magic.cast(player, 0), s + " ignores its cooldown");
                long hurt = husks.stream().filter(h -> h.getHealth() < 20).count();
                LOG.info("[VR] {} hurt {}, player health {}, speed {}", s, hurt, player.getHealth(), player.getDeltaMovement());
                switch (s) {
                    case GLACIAL_LANCE -> t.assertTrue(husks.get(0).getHealth() < 14 && husks.get(1).getHealth() < 14, "lance does not pierce");
                    case FROST_NOVA, CHAIN_LIGHTNING -> t.assertTrue(hurt == 3, s + " hurt only " + hurt);
                    case SPORE_BURST -> t.assertTrue(hurt == 3 && husks.get(0).hasEffect(net.minecraft.world.effect.MobEffects.WITHER), "no rot");
                    case LIFE_BLOOM -> near(t, "health after life bloom", player.getHealth(), 11);
                    default -> t.assertTrue(player.getDeltaMovement().y > 0.4, "no leap");
                }
            }
            t.assertTrue(villager.getHealth() == villager.getMaxHealth(), "spells hurt a villager");
            clear(t);
            player.discard();
            pass(t);
        });
    }

    @GameTest(template = "empty", batch = "loadout")
    public static void loadout(GameTestHelper t) {
        var ops = net.minecraft.nbt.NbtOps.INSTANCE;
        // a player saved by 0.3.0
        CompoundTag old = new CompoundTag();
        old.putFloat("mana", 50);
        var known = new net.minecraft.nbt.ListTag();
        for (String s : List.of("moon_bolt", "shadow_step")) known.add(net.minecraft.nbt.StringTag.valueOf(s));
        old.put("known", known);
        old.putString("selected", "shadow_step");
        MagicData data = MagicData.CODEC.parse(ops, old).getOrThrow();
        t.assertTrue(data.mana() == 50 && data.slots().get(0).orElseThrow() == Spell.MOON_BOLT && data.slots().get(1).orElseThrow() == Spell.SHADOW_STEP, "old save lost its spells: " + data);

        data = data.assign(0, java.util.Optional.of(Spell.SHADOW_STEP));
        t.assertTrue(data.slots().get(0).orElseThrow() == Spell.SHADOW_STEP && data.slots().get(1).orElseThrow() == Spell.MOON_BOLT, "spells did not trade places");
        t.assertTrue(data.assign(2, java.util.Optional.of(Spell.LIFE_BLOOM)).equals(data), "an unknown spell was accepted");
        t.assertTrue(data.assign(9, java.util.Optional.empty()).equals(data), "a slot that does not exist was accepted");
        MagicData second = data.withLoadout(1).assign(3, java.util.Optional.of(Spell.MOON_BOLT)).withCooldown(Spell.MOON_BOLT, 1000);
        t.assertTrue(second.slots().get(0).isEmpty() && second.withLoadout(0).slots().equals(data.slots()), "loadouts are not separate");
        t.assertTrue(second.cooldown(Spell.MOON_BOLT, 1003) == 5 && second.cooldown(Spell.MOON_BOLT, 1008) == 0, "cooldown");
        t.assertTrue(MagicData.CODEC.parse(ops, MagicData.CODEC.encodeStart(ops, second).getOrThrow()).getOrThrow().equals(second), "loadouts do not survive saving");
        pass(t);
    }

    @GameTest(template = "empty", batch = "accessories", timeoutTicks = 200)
    public static void accessories(GameTestHelper t) {
        floor(t);
        ServerPlayer player = survivor(t);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        String[] wanted = {"moonsilver_ring", "moonsilver_ring", "sporite_ring", "frostite_ring", "sporite_amulet", "hollow_heart"};
        boolean[] accepted = {true, false, true, false, true, true}; // no second ring of a kind, no third ring
        for (int i = 0; i < wanted.length; i++) {
            player.setItemInHand(hand, stack(wanted[i]));
            player.getMainHandItem().use(t.getLevel(), player, hand);
            t.assertTrue(player.getMainHandItem().isEmpty() == accepted[i], wanted[i] + " number " + i + " worn: " + !accepted[i]);
        }
        var worn = com.veilrealms.accessory.Accessories.worn(player);
        t.assertTrue(worn.getStackInSlot(1).is(item("moonsilver_ring")) && worn.getStackInSlot(2).is(item("sporite_ring")), "the same ring was worn twice");
        near(t, "health with accessories", player.getMaxHealth(), 26);
        near(t, "mana with accessories", Magic.maxMana(player), 175);
        near(t, "power with accessories", player.getAttributeValue(com.veilrealms.registry.ModAttributes.SPELL_POWER), 1.2);

        // the menu: shift-click takes the ring off and puts it back on
        com.veilrealms.accessory.AccessoryMenu.open(player);
        t.assertTrue(player.containerMenu instanceof com.veilrealms.accessory.AccessoryMenu, "menu did not open");
        player.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
        player.containerMenu.quickMoveStack(player, 1);
        near(t, "mana without the ring", Magic.maxMana(player), 150);
        int at = -1;
        for (int i = 4; i < player.containerMenu.slots.size(); i++) if (player.containerMenu.getSlot(i).getItem().is(item("moonsilver_ring"))) at = i;
        t.assertTrue(at > 0, "the ring did not arrive in the inventory");
        player.containerMenu.quickMoveStack(player, at);
        near(t, "mana with the ring again", Magic.maxMana(player), 175);

        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        t.assertTrue(saved.toString().contains("veilrealms:hollow_heart"), "accessories are not saved");
        t.runAfterDelay(80, () -> {
            player.hurt(player.damageSources().genericKill(), 10000);
            var drops = t.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(8)).stream().map(e -> e.getItem().getItem()).toList();
            LOG.info("[VR] died and dropped {}", drops);
            for (String s : List.of("moonsilver_ring", "sporite_ring", "sporite_amulet", "hollow_heart")) t.assertTrue(java.util.Collections.frequency(drops, item(s)) == 1, s + " dropped " + java.util.Collections.frequency(drops, item(s)) + " times");
            t.assertTrue(worn.getStackInSlot(0).isEmpty(), "accessories were kept and dropped");
            player.discard();
            pass(t);
        });
    }

    @GameTest(template = "empty", batch = "ores", timeoutTicks = 200)
    public static void ores(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        var registries = level.registryAccess();
        var biomes = registries.registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var features = registries.registryOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE);
        for (var e : java.util.Map.of("frostite", List.of("snowy_plains", "ice_spikes", "frozen_ocean"), "stormite", List.of("jagged_peaks", "windswept_hills", "meadow"), "sporite", List.of("lush_caves", "swamp", "jungle", "dark_forest")).entrySet()) {
            var feature = features.getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.PLACED_FEATURE, Veilrealms.id("ore_" + e.getKey())));
            for (String b : e.getValue()) t.assertTrue(biomes.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(b)).getGenerationSettings().features().stream().anyMatch(set -> set.stream().anyMatch(h -> h.value() == feature)), "no " + e.getKey() + " in " + b);
            t.assertTrue(biomes.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace("desert")).getGenerationSettings().features().stream().noneMatch(set -> set.stream().anyMatch(h -> h.value() == feature)), e.getKey() + " in the desert");

            for (String rock : List.of("", "deepslate_")) {
                BlockPos.betweenClosedStream(t.absolutePos(new BlockPos(1, 1, 1)), t.absolutePos(new BlockPos(14, 12, 14))).forEach(p -> level.setBlock(p, (rock.isEmpty() ? Blocks.STONE : Blocks.DEEPSLATE).defaultBlockState(), 2));
                var ore = registries.registryOrThrow(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE).get(Veilrealms.id("ore_" + e.getKey()));
                for (int i = 0; i < 6; i++) ore.place(level, level.getChunkSource().getGenerator(), level.random, t.absolutePos(new BlockPos(8, 6, 8)));
                var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(Veilrealms.id(rock + e.getKey() + "_ore"));
                long count = BlockPos.betweenClosedStream(t.absolutePos(new BlockPos(1, 1, 1)), t.absolutePos(new BlockPos(14, 12, 14))).filter(p -> level.getBlockState(p).is(block)).count();
                LOG.info("[VR] {} placed {}", block, count);
                t.assertTrue(count > 0, "no " + block + " placed");
                var drops = net.minecraft.world.level.block.Block.getDrops(block.defaultBlockState(), level, t.absolutePos(new BlockPos(8, 6, 8)), null, null, net.minecraft.world.item.Items.IRON_PICKAXE.getDefaultInstance());
                t.assertTrue(drops.size() == 1 && drops.get(0).is(item(e.getKey())), block + " drops " + drops);
                t.assertTrue(net.minecraft.world.item.Items.IRON_PICKAXE.getDefaultInstance().isCorrectToolForDrops(block.defaultBlockState()) && !net.minecraft.world.item.Items.STONE_PICKAXE.getDefaultInstance().isCorrectToolForDrops(block.defaultBlockState()), "wrong tool level for " + block);
            }
        }
        BlockPos.betweenClosedStream(t.absolutePos(new BlockPos(1, 1, 1)), t.absolutePos(new BlockPos(14, 12, 14))).forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
        pass(t);
    }

    /** Everything that is not found or dropped can be made, and everything has a name. */
    @GameTest(template = "empty", batch = "crafting")
    public static void crafting(GameTestHelper t) throws Exception {
        var made = new HashSet<net.minecraft.world.item.Item>();
        for (var r : t.getLevel().getRecipeManager().getRecipes()) if (r.id().getNamespace().equals(Veilrealms.MODID)) made.add(r.value().getResultItem(t.getLevel().registryAccess()).getItem());
        String names;
        try (var in = Veilrealms.class.getResourceAsStream("/assets/veilrealms/lang/en_us.json")) {
            names = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        var missing = new java.util.TreeSet<String>();
        for (var holder : ModItems.ITEMS.getEntries()) {
            t.assertTrue(names.contains("\"" + holder.get().getDescriptionId() + "\""), "no name for " + holder.getId());
            if (!made.contains(holder.get())) missing.add(holder.getId().getPath());
        }
        LOG.info("[VR] no recipe: {}", missing);
        for (String s : missing) t.assertTrue(!s.matches(".*(frostite|stormite|sporite|arcane|tome|ring|amulet|charm|staff|cloth|heart).*") || s.endsWith("_ore") || s.equals("colossus_heartstone") || s.equals("ember_heart") || s.equals("plague_heart") || s.equals("astral_heart") || s.equals("thornheart"), "cannot be made: " + s);
        for (Spell s : Spell.values()) t.assertTrue(names.contains("\"spell.veilrealms." + s.getSerializedName() + ".desc\""), "no text for " + s);
        pass(t);
    }
}
