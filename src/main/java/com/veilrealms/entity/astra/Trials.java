package com.veilrealms.entity.astra;

import com.veilrealms.registry.ModParticles;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The three games of Astra. While one is played nothing can hurt her. */
public final class Trials {
    abstract static class Trial extends Arts.Great {
        private final String name;
        private final ServerBossEvent bar;

        Trial(Astra a, String name, BossEvent.BossBarColor color) {
            super(a);
            this.name = name;
            this.bar = new ServerBossEvent(text("title"), color, BossEvent.BossBarOverlay.PROGRESS);
        }

        @Override
        final boolean untouchable() {
            return true;
        }

        final net.minecraft.network.chat.MutableComponent text(String key, Object... values) {
            return Component.translatable("message.veilrealms." + name + "." + key, values);
        }

        final void say(ServerLevel level, ChatFormatting color, String key, Object... values) {
            a.tell(level, color, name + "." + key, values);
        }

        /** Time that is left, 1 to 0. */
        final void time(ServerLevel level, float left) {
            bar.setProgress(Math.max(0, Math.min(1, left)));
            for (ServerPlayer p : level.players()) {
                if (p.position().distanceTo(a.middle()) < a.arena()) bar.addPlayer(p);
                else bar.removePlayer(p);
            }
        }

        @Override
        void end(ServerLevel level) {
            bar.removeAllPlayers();
        }
    }

    /** She lights stars or runes one after the other; the players touch them in the same order. */
    abstract static class Memory extends Trial {
        private static final int PAUSE = 34;
        final List<AstralObject> things = new ArrayList<>();
        private final List<Integer> order = new ArrayList<>();
        private boolean asking;
        private int round, clock, done, right;

        Memory(Astra a, String name, BossEvent.BossBarColor color) {
            super(a, name, color);
        }

        abstract int rounds();

        /** How many she lights in this round, from 0. */
        abstract int length(int round);

        /** Ticks from one light to the next. */
        abstract int beat(int round);

        abstract int seconds(int round);

        abstract void setUp(ServerLevel level);

        /** One round is over. */
        abstract void judged(ServerLevel level, boolean won);

        abstract void finished(ServerLevel level, int right);

        abstract double height();

        @Override
        final boolean tick(ServerLevel level) {
            if (later > 0 && --later == 0) for (AstralObject t : things) t.state(AstralObject.DARK);
            a.hover(a.middle().add(0, height(), 0), 0.6);
            if (age == 0) {
                setUp(level);
                for (AstralObject t : things) t.whenTouched(p -> touch(level, t, p));
                say(level, ChatFormatting.AQUA, "begin");
                a.playSound(SoundEvents.BEACON_ACTIVATE, 4, 0.8F);
                clock = -40;
            }
            clock++;
            if (asking) {
                float left = 1 - clock / (seconds(round) * 20F);
                time(level, left);
                if (left <= 0) judge(level, false);
            } else if (clock >= 0) {
                time(level, 1);
                if (clock == 0) {
                    order.clear();
                    for (int i = 0; i < things.size(); i++) order.add(i);
                    Collections.shuffle(order, new java.util.Random(a.random().nextLong()));
                    while (order.size() > length(round)) order.remove(order.size() - 1);
                    say(level, ChatFormatting.LIGHT_PURPLE, "watch", round + 1, rounds());
                }
                int beat = beat(round), i = clock / beat;
                if (i < order.size()) {
                    AstralObject t = things.get(order.get(i));
                    if (clock % beat == 0) {
                        t.state(AstralObject.SHOWN);
                        a.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 4, (float) Math.pow(2, (order.get(i) * 2 - 6) / 12.0));
                    }
                    if (clock % beat == beat - 3) t.state(AstralObject.DARK);
                } else {
                    asking = true;
                    clock = done = 0;
                    say(level, ChatFormatting.GREEN, "now");
                }
            }
            return round < rounds();
        }

        private void touch(ServerLevel level, AstralObject t, Player player) {
            if (!asking || t.state() == AstralObject.RIGHT) return;
            if (order.get(done) != t.number()) {
                level.sendParticles(ModParticles.BLAST.get(), t.getX(), t.getY() + 1, t.getZ(), 2, 0.3, 0.3, 0.3, 0);
                a.playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 1.4F);
                for (LivingEntity e : player == null ? a.enemies(level, t.position(), 4) : List.of(player)) a.strike(e, 5);
                judge(level, false);
                return;
            }
            t.state(AstralObject.RIGHT);
            a.playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 4, (float) Math.pow(2, (t.number() * 2 - 6) / 12.0));
            level.sendParticles(ModParticles.GOLD.get(), t.getX(), t.getY() + 1.2, t.getZ(), 20, 0.3, 0.5, 0.3, 0.2);
            if (++done == order.size()) judge(level, true);
        }

        private void judge(ServerLevel level, boolean won) {
            asking = false;
            round++;
            clock = -PAUSE;
            if (won) right++;
            else for (AstralObject t : things) t.state(AstralObject.WRONG);
            a.playSound(won ? SoundEvents.PLAYER_LEVELUP : SoundEvents.WITHER_HURT, 3, won ? 1.4F : 0.6F);
            say(level, won ? ChatFormatting.GREEN : ChatFormatting.RED, won ? "right" : "wrong");
            judged(level, won);
            if (round >= rounds()) finished(level, right);
            else later = 16;
        }

        /** Ticks until the colours of the last round fade. */
        private int later;

        @Override
        void end(ServerLevel level) {
            super.end(level);
            for (AstralObject t : things) a.disown(t);
        }

        /** For tests and for the bot: what to touch now, or null. */
        AstralObject wanted() {
            return asking ? things.get(order.get(done)) : null;
        }
    }

    /** 1. Star Alignment. Restores a constellation: every round that is won makes her weaker for a while. */
    static final class StarAlignment extends Memory {
        StarAlignment(Astra a) {
            super(a, "star_alignment", BossEvent.BossBarColor.BLUE);
        }

        @Override
        int rounds() {
            return 3;
        }

        @Override
        int length(int round) {
            return Math.min(6, 3 + round + (a.party() > 2 ? 1 : 0));
        }

        @Override
        int beat(int round) {
            return 18 - round * 2;
        }

        @Override
        int seconds(int round) {
            return 14 + round * 2;
        }

        @Override
        double height() {
            return 7;
        }

        @Override
        void setUp(ServerLevel level) {
            for (int i = 0; i < 6; i++) {
                Vec3 at = Celestial.around(a.middle(), i * Math.PI / 3, 11);
                things.add(AstralObject.place(level, a, AstralObject.Kind.DEVICE, i, a.land(level, at.x, at.z)));
            }
        }

        @Override
        void judged(ServerLevel level, boolean won) {}

        @Override
        void finished(ServerLevel level, int right) {
            a.aligned(level, right, rounds());
        }
    }

    /** 3. The Final Equation. Every round that is won breaks one of the last three walls around her. */
    static final class FinalEquation extends Memory {
        FinalEquation(Astra a) {
            super(a, "final_equation", BossEvent.BossBarColor.WHITE);
        }

        @Override
        int rounds() {
            return 3;
        }

        @Override
        int length(int round) {
            return 4;
        }

        @Override
        int beat(int round) {
            return 15 - round * 3;
        }

        @Override
        int seconds(int round) {
            return 12 - round;
        }

        @Override
        double height() {
            return 2.5;
        }

        @Override
        void setUp(ServerLevel level) {
            for (int i = 0; i < 4; i++) {
                Vec3 at = Celestial.around(a.middle(), i * Math.PI / 2 + Math.PI / 4, 8);
                things.add(AstralObject.place(level, a, AstralObject.Kind.RUNE, i, a.land(level, at.x, at.z)));
            }
        }

        @Override
        void judged(ServerLevel level, boolean won) {
            if (won) a.solved(level);
        }

        @Override
        void finished(ServerLevel level, int right) {}
    }

    /** 2. The Fractured Dimension: over platforms that come and go to the light at the other end, while gravity changes. */
    static final class FracturedDimension extends Trial {
        static final int SECONDS = 45, OUT = 110, ON = 76, WARNING = 20, LAW = 110;
        private static final int LENGTH = 18, STEPS = 6;
        private final Map<LivingEntity, Vec3> players = new LinkedHashMap<>();
        private BlockPos base = BlockPos.ZERO;
        private AstralObject goal;
        private boolean won, over;

        FracturedDimension(Astra a) {
            super(a, "fractured_dimension", BossEvent.BossBarColor.PURPLE);
        }

        /** How far one platform is to the side. */
        private static int bend(int i) {
            return new int[] {2, -1, -3, 0, 3, 1}[i];
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) open(level);
            time(level, 1 - age / (SECONDS * 20F));
            Vec3 middle = Vec3.atBottomCenterOf(base);
            a.setPos(middle.x, middle.y + 9, middle.z + 11);
            a.setDeltaMovement(Vec3.ZERO);
            a.face(middle);
            platforms(level);
            int law = age / LAW % 4;
            if (age % LAW == 0) say(level, ChatFormatting.GOLD, "law" + law);
            List<LivingEntity> all = new ArrayList<>(players.keySet());
            for (LivingEntity e : all) {
                if (!e.isAlive() || e.isRemoved() || e.level() != level) {
                    players.remove(e);
                    continue;
                }
                a.bend(e, law == 1 ? 0.35 : 1, 1);
                if (law >= 2 && age % 2 == 0 && !e.onGround()) com.veilrealms.magic.Push.at(e, new Vec3(0, 0, law == 2 ? 0.035 : -0.035));
                if (e.getY() < base.getY() - 5 || Celestial.across(e.position(), middle) > LENGTH + 8) { // fell off: again from the start
                    a.strike(e, 3);
                    start(e);
                }
                if (goal.distanceTo(e) < 2.6) won = true;
            }
            if (won) over = true;
            if (age >= SECONDS * 20 || players.isEmpty()) over = true;
            return !over;
        }

        private void open(ServerLevel level) {
            BlockPos home = BlockPos.containing(a.middle());
            int y = Math.min(home.getY() + 62, level.getMaxBuildHeight() - 18);
            base = new BlockPos(home.getX(), y, home.getZ());
            for (BlockPos p : BlockPos.betweenClosed(base.offset(-LENGTH - 4, -4, -9), base.offset(LENGTH + 4, 10, 12))) if (!level.getBlockState(p).isAir()) a.reality.set(level, p, Blocks.AIR.defaultBlockState());
            slab(level, -LENGTH, 0, 2, Blocks.QUARTZ_BLOCK);
            slab(level, LENGTH, 0, 2, Blocks.GOLD_BLOCK);
            goal = AstralObject.place(level, a, AstralObject.Kind.GOAL, 0, Vec3.atBottomCenterOf(base.offset(LENGTH, 0, 0))).whenTouched(p -> won = true);
            for (LivingEntity e : a.enemies(level)) {
                players.put(e, e.position());
                start(e);
            }
            a.scene(Astra.Scene.FRACTURE);
            a.space(base);
            a.flash();
            a.playSound(SoundEvents.END_PORTAL_SPAWN, 4, 1.2F);
            say(level, ChatFormatting.AQUA, "begin");
        }

        private void start(LivingEntity e) {
            e.teleportTo(base.getX() - LENGTH + 0.5, base.getY(), base.getZ() + 0.5);
            e.setYRot(-90);
            Celestial.shove(e, Vec3.ZERO);
            e.resetFallDistance();
        }

        private void slab(ServerLevel level, int x, int z, int half, Block block) {
            for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) a.reality.set(level, base.offset(x + dx, -1, z + dz), block.defaultBlockState());
        }

        /** Neighbours are never away at the same time for long. */
        private void platforms(ServerLevel level) {
            for (int i = 0; i < STEPS; i++) {
                int t = Math.floorMod(age + (i % 2 == 0 ? 0 : OUT / 2), OUT), x = -LENGTH + 5 + i * 5 + (i > 2 ? 1 : 0);
                Block block = t == 0 || age == 0 && t < ON ? Blocks.AMETHYST_BLOCK : t == ON - WARNING ? Blocks.ORANGE_STAINED_GLASS : t == ON || age == 0 ? Blocks.AIR : null;
                if (block != null) slab(level, x, bend(i), 1, block);
            }
        }

        Vec3 goal() {
            return goal == null ? null : goal.position(); // not opened yet
        }

        @Override
        void end(ServerLevel level) {
            super.end(level);
            a.straighten();
            if (goal != null) a.disown(goal);
            players.forEach((e, at) -> {
                e.teleportTo(at.x, at.y + 0.2, at.z);
                Celestial.shove(e, Vec3.ZERO);
                e.resetFallDistance();
            });
            for (BlockPos p : BlockPos.betweenClosed(base.offset(-LENGTH - 4, -4, -9), base.offset(LENGTH + 4, 10, 12))) a.reality.undo(level, p);
            Reality.lift(level, new AABB(BlockPos.containing(a.middle())).inflate(Astra.RADIUS + 1, 5, Astra.RADIUS + 1));
            a.space(BlockPos.containing(a.middle()));
            a.sceneOfPhase();
            a.flash();
            a.appear(level, a.middle().add(0, 2, 0));
            if (over) a.fractured(level, won);
            if (over && !won) for (LivingEntity e : players.keySet()) a.strike(e, 9);
        }
    }

    private Trials() {}
}