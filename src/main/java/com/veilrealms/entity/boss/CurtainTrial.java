package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.WildCard;
import com.veilrealms.registry.ModDamage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Curtain Call. Everybody is dragged onto the stage and a curtain falls around it. Three boxes: death, illusion and
 * rebirth. From afar the pictures above them lie, close up they tell the truth, and every few seconds the boxes change
 * places. What is not broken in time happens. All three broken: the Magician stands there without a trick.
 */
public final class CurtainTrial extends LordTrial<Magician> {
    /** Twenty-five seconds. */
    public static final int TIME = 500, SWAP = 130;
    public static final double RADIUS = 17;
    static final float REBIRTH = 0.2F;
    private static final int DRAG = 30, BLOWS = 8, MORE_BLOWS = 3, THROW = 45, FALLING = 60;
    private static final double RING = 9.5, NEAR = 3.6;

    private final List<MagicBox> boxes = new ArrayList<>();
    @Nullable
    private StageCurtain curtain;
    private double turn;

    CurtainTrial(Magician boss) {
        super(boss, "curtain", BossEvent.BossBarColor.PURPLE);
    }

    public List<MagicBox> boxes() {
        return boxes;
    }

    boolean owns(MagicBox box) {
        return boxes.contains(box);
    }

    @Override
    protected void start(ServerLevel level) {
        boss.emptyStage();
        curtain = StageCurtain.place(level, boss, middle);
        turn = boss.getRandom().nextDouble() * 2 * Math.PI;
        List<MagicBox.Content> contents = new ArrayList<>(List.of(MagicBox.Content.values()));
        Collections.shuffle(contents, new java.util.Random(boss.getRandom().nextLong()));
        for (int i = 0; i < contents.size(); i++) boxes.add(MagicBox.place(level, this, contents.get(i), BLOWS + MORE_BLOWS * (boss.party() - 1), spot(level, i)));
        for (MagicBox box : boxes) level.sendParticles(ModParticles.MIST.get(), box.getX(), box.getY() + 1, box.getZ(), 30, 0.7, 0.7, 0.7, 0.05);
        boss.playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 4, 0.7F);
        boss.playSound(SoundEvents.WOOL_BREAK, 4, 0.5F);
    }

    private Vec3 spot(ServerLevel level, double place) {
        double a = turn + place * 2 * Math.PI / MagicBox.Content.values().length;
        return RealmBoss.ground(level, middle.x + Math.cos(a) * RING, middle.y, middle.z + Math.sin(a) * RING);
    }

    @Override
    protected void play(ServerLevel level) {
        hover(6.5);
        List<LivingEntity> foes = boss.foes(level, RANGE);
        for (LivingEntity foe : foes) hold(level, foe);
        for (MagicBox box : boxes) box.show(foes.stream().anyMatch(f -> f.position().distanceTo(box.position()) < NEAR));
        if (ticks % SWAP == 0) swap(level);
        if (ticks > DRAG + 15 && ticks % THROW == 0 && !foes.isEmpty()) throwCard(level, foes.get(boss.getRandom().nextInt(foes.size())));
        if (ticks > DRAG + 15 && ticks % FALLING == 20) for (LivingEntity foe : foes)
            MagicCircle.place(level, boss, MagicCircle.Kind.CARD, RealmBoss.ground(level, foe.getX(), foe.getY(), foe.getZ()), 2.2, 24, boss.skill(5));
        if (ticks % 5 == 1) show(level, 1 - ticks / (float) TIME);
        if (ticks % 10 == 1 && ticks > 40) tell(level, text("left", boxes.size(), Mth.positiveCeilDiv(TIME - ticks, 20)).withStyle(ticks > TIME - 120 ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE));
        if (ticks % 20 == 0 && ticks > TIME - 120) boss.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 3, 1.6F);
        if (ticks >= TIME) finale(level);
    }

    /** First everybody is dragged onto the stage, then nobody gets out through the curtain. */
    private void hold(ServerLevel level, LivingEntity foe) {
        Vec3 out = foe.position().subtract(middle).multiply(1, 0, 1);
        double far = out.length();
        if (ticks > DRAG && far > RADIUS + 1.5) {
            Vec3 at = middle.add(out.normalize().scale(RADIUS - 4));
            at = RealmBoss.ground(level, at.x, middle.y, at.z);
            foe.teleportTo(at.x, at.y, at.z);
            return;
        }
        double line = ticks <= DRAG ? 12 : RADIUS - 1.2;
        if (far <= line) return;
        Vec3 pull = out.normalize().scale(ticks <= DRAG ? -Math.min(1.1, 0.25 + (far - line) * 0.09) : -0.5);
        foe.setDeltaMovement(pull.x, ticks <= DRAG && foe.onGround() ? 0.25 : foe.getKnownMovement().y, pull.z);
        foe.hurtMarked = true;
        if (ticks > DRAG) level.sendParticles(ModParticles.SHADE.get(), foe.getX(), foe.getY() + 1, foe.getZ(), 6, 0.3, 0.5, 0.3, 0);
    }

    /** Every box goes on to the next place; what somebody has just seen is worth nothing any more. */
    private void swap(ServerLevel level) {
        if (boxes.isEmpty()) return;
        turn += Math.PI / 3 + boss.getRandom().nextDouble() * 0.6;
        List<Integer> places = new ArrayList<>(List.of(0, 1, 2));
        Collections.shuffle(places, new java.util.Random(boss.getRandom().nextLong()));
        for (int i = 0; i < boxes.size(); i++) {
            MagicBox box = boxes.get(i);
            level.sendParticles(ModParticles.SHADE.get(), box.getX(), box.getY() + 1, box.getZ(), 40, 0.6, 0.7, 0.6, 0.1);
            Vec3 to = spot(level, places.get(i));
            box.setPos(to.x, to.y, to.z);
            box.show(false);
            level.sendParticles(ModParticles.MIST.get(), to.x, to.y + 1, to.z, 30, 0.7, 0.7, 0.7, 0.05);
        }
        boss.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 4, 1);
    }

    private void throwCard(ServerLevel level, LivingEntity foe) {
        Vec3 from = boss.getEyePosition(), way = foe.getBoundingBox().getCenter().subtract(from);
        boss.getLookControl().setLookAt(foe, 60, 60);
        level.addFreshEntity(new WildCard(boss, ticks / THROW % 2 == 0 ? WildCard.Suit.DAMAGE : WildCard.Suit.STUN, boss.skill(7), from, way, 0.85F));
        boss.playSound(SoundEvents.BOOK_PAGE_TURN, 3, 0.7F);
    }

    /** Called by a box when its last blow has fallen. */
    void broken(ServerLevel level, MagicBox box) {
        if (!isPlaying() || !boxes.remove(box)) return;
        level.sendParticles(ModParticles.GOLD.get(), box.getX(), box.getY() + 1, box.getZ(), 60, 0.5, 0.6, 0.5, 0.5);
        box.playSound(SoundEvents.WITHER_BREAK_BLOCK, 1.5F, 1.4F);
        box.playSound(SoundEvents.PLAYER_LEVELUP, 2, 1.3F);
        box.discard();
        tell(level, text("broken_" + name(box)).withStyle(ChatFormatting.GREEN));
        if (boxes.isEmpty()) win(level, RealmBoss.ground(level, middle.x + 2, middle.y, middle.z));
    }

    private static String name(MagicBox box) {
        return box.content().name().toLowerCase(java.util.Locale.ROOT);
    }

    /** What is still in a box comes out of it. Then the curtain closes, and he is gone. */
    private void finale(ServerLevel level) {
        List<MagicBox> left = List.copyOf(boxes);
        for (MagicBox box : left) {
            level.sendParticles(ModParticles.GREAT_BLAST.get(), box.getX(), box.getY() + 1, box.getZ(), 1, 0, 0, 0, 0);
            switch (box.content()) {
                case DEATH -> {
                    boss.playSound(SoundEvents.WITHER_SPAWN, 3, 0.8F);
                    for (LivingEntity foe : boss.foes(level, RADIUS + 12)) {
                        level.sendParticles(ModParticles.DUSK.get(), foe.getX(), foe.getY() + 1, foe.getZ(), 40, 0.5, 0.8, 0.5, 0.1);
                        foe.invulnerableTime = 0;
                        foe.hurt(ModDamage.of(level, ModDamage.SHADOW, boss), boss.skill(17));
                    }
                }
                case ILLUSION -> boss.illusion(level, middle);
                case REBIRTH -> {
                    boss.heal(boss.getMaxHealth() * REBIRTH);
                    level.sendParticles(ModParticles.SPORE.get(), boss.getX(), boss.getY() + 1, boss.getZ(), 80, 1, 1.2, 1, 0.2);
                }
            }
        }
        boss.say(level, "message.veilrealms.magician.end");
        cancel();
        boss.vanish(level);
    }

    @Override
    protected void clean() {
        boxes.forEach(MagicBox::discard);
        boxes.clear();
        if (curtain != null) curtain.close();
        curtain = null;
    }
}
