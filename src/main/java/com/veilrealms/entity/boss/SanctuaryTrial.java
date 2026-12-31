package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.SkyMissile;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Three sanctuaries, one for every phase of the Dark Angel. Each one that is saved takes a part of his shield away; one
 * that falls makes him whole again, and its phase has to be fought once more. No phase ends before its sanctuary is safe.
 */
public final class SanctuaryTrial {
    public static final int SHRINES = 3;
    /** Where the building puts them: distance from the altar, and the direction of the first in degrees. */
    public static final double SHRINE_RING = 26, FIRST_ANGLE = 60;
    /** How much of all damage he shrugs off after 0, 1, 2 and 3 saved sanctuaries. */
    public static final float[] REDUCTION = {0.8F, 0.5F, 0.3F, 0};
    /** How long each of them has to be held, in ticks. */
    public static final int[] DEFEND = {500, 600, 700};
    private static final int BEFORE = 160, WAVE = 120, SHOT = 100;
    private static final int[] SERVANTS = {3, 4, 5};
    private static final float SHOT_DAMAGE = 6;
    /** The least health he can have while the next sanctuary is not safe: just above the next phase, and in the last one a tenth. */
    private static final float[] FLOOR = {2 / 3F, 1 / 3F, 0.1F, 0};

    private final DarkAngel boss;
    private final List<Sanctuary> shrines = new ArrayList<>();
    private Vec3 middle = Vec3.ZERO;
    private int saved, ticks, wait = BEFORE;
    private boolean active;

    SanctuaryTrial(DarkAngel boss) {
        this.boss = boss;
    }

    public int saved() {
        return saved;
    }

    void setSaved(int count) {
        saved = Math.max(0, Math.min(SHRINES, count));
    }

    public List<Sanctuary> shrines() {
        return shrines;
    }

    public boolean isActive() {
        return active;
    }

    float leastHealth() {
        return saved >= SHRINES ? 0 : boss.getMaxHealth() * FLOOR[saved] + 1;
    }

    // ---------------------------------------------------------------- one after the other
    void tick(ServerLevel level, @Nullable LivingEntity target) {
        if (shrines.size() < SHRINES || shrines.stream().anyMatch(Sanctuary::isRemoved)) {
            if (active) lose(level);
            if (target == null) return;
            raise(level);
        }
        if (!active) {
            if (target != null && saved < boss.phase() && saved < SHRINES && !boss.inGreatMove() && --wait <= 0) begin(level);
            return;
        }
        Sanctuary shrine = shrines.get(saved);
        ticks++;
        if (shrine.state() == Sanctuary.State.BROKEN) lose(level);
        else if (ticks >= DEFEND[saved]) save(level);
        else {
            if (ticks % WAVE == 10 && ticks < DEFEND[saved] - 60) wave(level, shrine);
            if (ticks % SHOT == 50) shoot(level, shrine);
            if (ticks % 10 == 0) {
                int left = (DEFEND[saved] - ticks + 19) / 20;
                tell(level, Component.translatable("message.veilrealms.sanctuary.left", left).withStyle(shrine.getHealth() < shrine.getMaxHealth() * 0.35F ? ChatFormatting.RED : ChatFormatting.GOLD));
            }
        }
    }

    /** The attack on the next sanctuary starts now. */
    public void begin(ServerLevel level) {
        if (saved >= SHRINES) return;
        if (shrines.size() < SHRINES) raise(level);
        if (shrines.size() < SHRINES) return;
        active = true;
        ticks = 0;
        shrines.get(saved).become(Sanctuary.State.ATTACKED);
        boss.playSound(SoundEvents.BELL_BLOCK, 5, 0.5F);
        tell(level, Component.translatable("message.veilrealms.sanctuary.begin", saved + 1, SHRINES).withStyle(ChatFormatting.GOLD));
    }

    /** Held long enough: a part of the shield is gone for good. */
    public void save(ServerLevel level) {
        if (saved >= SHRINES) return;
        active = false;
        wait = BEFORE;
        if (saved < shrines.size()) {
            Sanctuary shrine = shrines.get(saved);
            shrine.become(Sanctuary.State.SAVED);
            level.sendParticles(ModParticles.HOLY.get(), shrine.getX(), shrine.getY() + 1.5, shrine.getZ(), 120, 0.5, 1, 0.5, 0.4);
        }
        int before = Math.round(REDUCTION[saved] * 100);
        saved++;
        level.sendParticles(ModParticles.SHADE.get(), boss.getX(), boss.getY() + 1.4, boss.getZ(), 120, 1, 1.2, 1, 0.8);
        boss.playSound(SoundEvents.SHIELD_BREAK, 5, 0.6F);
        boss.playSound(SoundEvents.GLASS_BREAK, 4, 0.5F);
        tell(level, (saved == SHRINES ? Component.translatable("message.veilrealms.sanctuary.shield_gone") : Component.translatable("message.veilrealms.sanctuary.saved", before, Math.round(REDUCTION[saved] * 100))).withStyle(ChatFormatting.GREEN));
    }

    /** He is whole again, and the same sanctuary has to be held once more. */
    private void lose(ServerLevel level) {
        active = false;
        wait = BEFORE;
        if (saved < shrines.size()) {
            Sanctuary shrine = shrines.get(saved);
            shrine.become(Sanctuary.State.BROKEN);
            level.sendParticles(ModParticles.GREAT_BLAST.get(), shrine.getX(), shrine.getY() + 1, shrine.getZ(), 2, 0.5, 0.5, 0.5, 0);
            DarkAngel.plumes(level, shrine.position().add(0, 1.5, 0), 80, 1, 1, 0.3);
        }
        boss.setHealth(boss.getMaxHealth());
        level.sendParticles(ModParticles.SHADE.get(), boss.getX(), boss.getY() + 1.4, boss.getZ(), 100, 0.8, 1.2, 0.8, 0.5);
        boss.playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 0.6F);
        boss.playSound(SoundEvents.WITHER_SPAWN, 3, 0.8F);
        tell(level, Component.translatable("message.veilrealms.sanctuary.lost").withStyle(ChatFormatting.RED));
    }

    void reset() {
        clear();
        saved = 0;
        wait = BEFORE;
    }

    void clear() {
        active = false;
        shrines.forEach(Sanctuary::discard);
        shrines.clear();
    }

    void tell(ServerLevel level, Component text) {
        for (Player player : level.players()) if (player.distanceTo(boss) < 48) player.displayClientMessage(text, true);
    }

    // ---------------------------------------------------------------- the attackers
    private void wave(ServerLevel level, Sanctuary shrine) {
        int count = SERVANTS[saved] + 2 * (boss.party() - 1);
        for (int i = 0; i < count; i++) FallenOne.send(level, boss, shrine, start(level, shrine.position()));
    }

    /** Eight to thirteen blocks away, with nothing in between: nobody climbs out on the wrong side of a wall. */
    private Vec3 start(ServerLevel level, Vec3 shrine) {
        for (int i = 0; i < 60; i++) {
            double a = boss.getRandom().nextDouble() * 2 * Math.PI, r = 8 + boss.getRandom().nextDouble() * 5;
            Vec3 at = shrine.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            if (isFree(level, at, 0, 2) && inSight(level, shrine, at)) return at;
        }
        return middle;
    }

    /** A slow orb straight at the sanctuary. Whoever stands in its way takes the blow instead. */
    private void shoot(ServerLevel level, Sanctuary shrine) {
        Vec3 from = boss.hands();
        level.addFreshEntity(new SkyMissile(boss, SkyMissile.Kind.ORB, SHOT_DAMAGE, from, shrine.getBoundingBox().getCenter().subtract(from), 1.0F).follow(shrine, 0.2));
        boss.playSound(SoundEvents.WITHER_SHOOT, 2, 0.5F);
    }

    // ---------------------------------------------------------------- where they stand
    /** Always finds the same places, so that they are where they were after the world was closed and opened. */
    private void raise(ServerLevel level) {
        clear();
        if (boss.home() != null) middle = Vec3.atBottomCenterOf(boss.home().below());
        else if (middle == Vec3.ZERO) middle = DarkAngel.ground(level, boss.getX(), boss.getY(), boss.getZ());
        List<Vec3> built = built(level);
        for (int i = 0; i < SHRINES; i++) {
            Sanctuary shrine = Sanctuary.place(level, boss, built != null ? built.get(i) : place(level, i * 2 * Math.PI / SHRINES));
            if (shrine == null) return;
            if (i < saved) shrine.become(Sanctuary.State.SAVED);
            shrines.add(shrine);
        }
    }

    /** The three lodestones in the floor of his arena, however it is turned; null anywhere else. */
    @Nullable
    private List<Vec3> built(ServerLevel level) {
        for (int turn = 0; turn < 4; turn++) {
            List<Vec3> found = new ArrayList<>();
            for (int i = 0; i < SHRINES; i++) {
                double a = Math.toRadians(FIRST_ANGLE + i * 120 + turn * 90);
                BlockPos p = BlockPos.containing(middle).offset((int) Math.round(Math.cos(a) * SHRINE_RING), 0, (int) Math.round(Math.sin(a) * SHRINE_RING));
                if (level.getBlockState(p.below()).is(Blocks.LODESTONE)) found.add(Vec3.atBottomCenterOf(p));
            }
            if (found.size() == SHRINES) return found;
        }
        return null;
    }

    private Vec3 place(ServerLevel level, double angle) {
        for (int turn = 0; turn < 22; turn++) for (double r : new double[] {15, 14, 16, 13, 12, 17, 11, 10}) {
            double a = angle + Math.toRadians((turn % 2 == 0 ? 2.5 : -2.5) * turn);
            Vec3 at = Vec3.atBottomCenterOf(BlockPos.containing(middle.add(Math.cos(a) * r, 0, Math.sin(a) * r)));
            if (isFree(level, at, 1, 4) && inSight(level, middle, at)) return at;
        }
        return DarkAngel.ground(level, middle.x + Math.cos(angle) * 7, middle.y, middle.z + Math.sin(angle) * 7);
    }

    /** Solid ground and enough air above it, this far to every side. */
    private static boolean isFree(ServerLevel level, Vec3 at, int side, int high) {
        BlockPos base = BlockPos.containing(at);
        for (int x = -side; x <= side; x++) for (int z = -side; z <= side; z++) for (int y = -1; y < high; y++) {
            BlockPos p = base.offset(x, y, z);
            if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() != y >= 0) return false;
        }
        return true;
    }

    private boolean inSight(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from.add(0, 1.6, 0), to.add(0, 1.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getType() == HitResult.Type.MISS;
    }
}