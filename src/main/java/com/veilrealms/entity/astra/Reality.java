package com.veilrealms.entity.astra;

import com.veilrealms.Veilrealms;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * The ground that Astra bends. Every block she changes is remembered, saved with her, and comes back when the fight is over.
 * Chests and everything else with contents, and what cannot be broken, she leaves alone.
 */
@EventBusSubscriber(modid = Veilrealms.MODID)
final class Reality {
    /** Neighbours do not notice: no torch falls off, no sand comes down, no water runs in. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** Where blocks are only borrowed, by level. */
    private static final Map<Level, Set<Reality>> ACTIVE = new WeakHashMap<>();

    private final Map<BlockPos, BlockState> before = new LinkedHashMap<>(), now = new HashMap<>();

    boolean isEmpty() {
        return before.isEmpty();
    }

    int size() {
        return before.size();
    }

    boolean set(ServerLevel level, BlockPos at, BlockState state) {
        if (level.isOutsideBuildHeight(at) || !level.isLoaded(at)) return false;
        BlockState old = level.getBlockState(at);
        if (old == state || old.hasBlockEntity() || old.getDestroySpeed(level, at) < 0) return false;
        BlockPos p = at.immutable();
        if (before.isEmpty()) ACTIVE.computeIfAbsent(level, l -> new java.util.HashSet<>()).add(this);
        if (!before.containsKey(p)) before.put(p, old);
        else if (old != now.get(p)) Block.dropResources(old, level, p); // somebody has built here
        now.put(p, state);
        level.setBlock(p, state, FLAGS);
        return true;
    }

    /** Gives one place back. */
    void undo(ServerLevel level, BlockPos at) {
        BlockState old = before.remove(at);
        if (old == null) return;
        give(level, at, old);
    }

    private void give(ServerLevel level, BlockPos at, BlockState old) {
        BlockState mine = now.remove(at), there = level.getBlockState(at);
        if (mine != null && there != mine && !there.isAir()) {
            if (there.hasBlockEntity()) level.destroyBlock(at, true);
            else Block.dropResources(there, level, at);
        }
        level.setBlock(at, old, FLAGS);
    }

    /** The world as it was. */
    void restore(ServerLevel level) {
        if (before.isEmpty()) return;
        AABB box = null;
        List<Map.Entry<BlockPos, BlockState>> all = new ArrayList<>(before.entrySet());
        before.clear();
        for (var e : all) {
            box = box == null ? new AABB(e.getKey()) : box.minmax(new AABB(e.getKey()));
            give(level, e.getKey(), e.getValue());
        }
        now.clear();
        Set<Reality> active = ACTIVE.get(level);
        if (active != null) active.remove(this);
        if (box != null) lift(level, box.inflate(1));
    }

    /** Nobody is left inside a wall. */
    static void lift(ServerLevel level, AABB box) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            for (int i = 0; i < 48 && !level.noCollision(e, e.getBoundingBox().deflate(0.05)); i++) e.teleportTo(e.getX(), Math.floor(e.getY()) + 1, e.getZ());
        }
    }

    CompoundTag save() {
        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        long[] places = new long[before.size()];
        int[] states = new int[2 * before.size()];
        int i = 0;
        for (var e : before.entrySet()) {
            places[i] = e.getKey().asLong();
            states[2 * i] = number(palette, e.getValue());
            states[2 * i++ + 1] = number(palette, now.getOrDefault(e.getKey(), Blocks.AIR.defaultBlockState()));
        }
        ListTag list = new ListTag();
        for (BlockState state : palette.keySet()) list.add(NbtUtils.writeBlockState(state));
        CompoundTag tag = new CompoundTag();
        tag.put("Palette", list);
        tag.putLongArray("Places", places);
        tag.putIntArray("States", states);
        return tag;
    }

    private static int number(Map<BlockState, Integer> palette, BlockState state) {
        Integer known = palette.get(state);
        if (known == null) palette.put(state, known = palette.size());
        return known;
    }

    void load(Level level, CompoundTag tag) {
        before.clear();
        now.clear();
        var blocks = level.holderLookup(Registries.BLOCK);
        List<BlockState> palette = new ArrayList<>();
        for (Tag t : tag.getList("Palette", Tag.TAG_COMPOUND)) palette.add(NbtUtils.readBlockState(blocks, (CompoundTag) t));
        long[] places = tag.getLongArray("Places");
        int[] states = tag.getIntArray("States");
        for (int i = 0; i < places.length && 2 * i + 1 < states.length; i++) {
            BlockPos p = BlockPos.of(places[i]);
            before.put(p, palette.get(states[2 * i]));
            now.put(p, palette.get(states[2 * i + 1]));
        }
        if (!before.isEmpty()) ACTIVE.computeIfAbsent(level, l -> new java.util.HashSet<>()).add(this);
    }

    private boolean borrowed(BlockPos at) {
        return before.containsKey(at);
    }

    // ---------------------------------------------------------------- borrowed blocks are not for taking
    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof Level level)) return;
        for (Reality r : ACTIVE.getOrDefault(level, Set.of())) if (r.borrowed(event.getPos()) && r.now.get(event.getPos()) == event.getState()) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        for (Reality r : ACTIVE.getOrDefault(event.getLevel(), Set.of())) event.getAffectedBlocks().removeIf(r::borrowed);
    }
}