package com.veilrealms.item;

import com.veilrealms.entity.IceMissile;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.entity.boss.RealmBoss;
import com.veilrealms.magic.Blows;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.MagicData;
import com.veilrealms.magic.Spell;
import com.veilrealms.registry.ModAttributes;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/**
 * What the weapons and magic items of the bosses do. An Edge works on every hit, a Power on right-click for mana.
 * They are put together in ModItems; their texts are (item).edge and (item).power.
 */
public final class Relics {
    @FunctionalInterface
    public interface Edge {
        void hit(ServerLevel level, LivingEntity victim, Player holder);
    }

    @FunctionalInterface
    public interface Use {
        /** @return false if nothing happened; then it costs nothing */
        boolean use(ServerLevel level, ServerPlayer player, float might);
    }

    public record Power(int cost, int cooldown, Use use) {}

    /** Ticks between two hits that count for an Edge, so that clicking fast does not help. */
    private static final int BEAT = 8, FORGET = 60;

    static InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand, Power power) {
        ItemStack stack = player.getItemInHand(hand);
        if (power == null) return InteractionResultHolder.pass(stack);
        if (ModEffects.isStunned(player)) return InteractionResultHolder.fail(stack);
        MagicData data = Magic.get(player);
        boolean free = player.getAbilities().instabuild;
        if (!free && data.mana() < power.cost) {
            player.displayClientMessage(Component.translatable("message.veilrealms.no_mana"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer caster) {
            if (!power.use.use(server, caster, (float) player.getAttributeValue(ModAttributes.SPELL_POWER))) return InteractionResultHolder.fail(stack);
            if (!free) Magic.set(player, Magic.get(player).withMana(Magic.get(player).mana() - power.cost));
            if (stack.isDamageableItem()) stack.hurtAndBreak(2, player, LivingEntity.getSlotForHand(hand));
            player.getCooldowns().addCooldown(stack.getItem(), power.cooldown);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    static void describe(ItemStack stack, Edge edge, Power power, List<Component> lines) {
        if (edge != null) lines.add(Component.translatable(stack.getDescriptionId() + ".edge").withStyle(ChatFormatting.GRAY));
        if (power == null) return;
        lines.add(Component.translatable(stack.getDescriptionId() + ".power").withStyle(ChatFormatting.GRAY));
        if (power.cost > 0) lines.add(Component.translatable("item.veilrealms.relic.cost", power.cost, power.cooldown / 20).withStyle(ChatFormatting.BLUE));
        else lines.add(Component.translatable("item.veilrealms.relic.rest", power.cooldown / 20).withStyle(ChatFormatting.BLUE));
    }

    // ---------------------------------------------------------------- edges
    /** Counts the hits of somebody; true for every n-th in a row. */
    private static boolean combo(LivingEntity holder, int n) {
        var tag = holder.getPersistentData();
        long now = holder.level().getGameTime(), since = now - tag.getLong("veilrealms:last_hit");
        if (since >= 0 && since < BEAT) return false;
        int count = since < 0 || since > FORGET ? 1 : tag.getInt("veilrealms:hits") + 1;
        tag.putLong("veilrealms:last_hit", now);
        tag.putInt("veilrealms:hits", count >= n ? 0 : count);
        return count >= n;
    }

    private static void more(Player holder, LivingEntity victim, float damage, String name) {
        Blows.item(holder, victim, name);
        victim.hurt(holder.damageSources().playerAttack(holder), damage);
    }

    private static void magic(Player player, LivingEntity victim, float damage, String name) {
        Blows.item(player, victim, name);
        victim.hurt(player.damageSources().indirectMagic(player, player), damage);
    }

    /** Moonfang Sabre: every third hit bites a second time. */
    public static void bite(ServerLevel level, LivingEntity victim, Player holder) {
        if (!combo(holder, 3)) return;
        more(holder, victim, 3, "moonfang_sabre");
        level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 12, 0.3, 0.3, 0.3, 0.3);
        sound(level, victim.position(), SoundEvents.FOX_BITE, 1.2F, 0.7F);
    }

    /** Silk Rapier. */
    public static void stick(ServerLevel level, LivingEntity victim, Player holder) {
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0), holder);
    }

    /** Avalanche: three hits freeze. */
    public static void chill(ServerLevel level, LivingEntity victim, Player holder) {
        ModEffects.frostbite(victim, holder);
    }

    /** Tempest Edge: every fourth hit sends lightning through up to four monsters. */
    public static void spark(ServerLevel level, LivingEntity victim, Player holder) {
        if (!combo(holder, 4)) return;
        Vec3 from = holder.position().add(0, 1.2, 0);
        List<LivingEntity> foes = level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(5), e -> e.isAlive() && MagicCircle.isEnemy(holder, e));
        foes.sort(Comparator.comparingDouble(victim::distanceToSqr));
        for (LivingEntity e : foes.subList(0, Math.min(4, foes.size()))) {
            Vec3 to = e.getBoundingBox().getCenter();
            for (int i = 0; i <= 8; i++) {
                Vec3 p = from.lerp(to, i / 8.0);
                level.sendParticles(ModParticles.VOLT.get(), p.x, p.y, p.z, 1, 0.08, 0.08, 0.08, 0.02);
            }
            magic(holder, e, 6, "tempest_edge");
            from = to;
        }
        sound(level, victim.position(), SoundEvents.TRIDENT_THUNDER.value(), 0.5F, 1.8F);
    }

    /** Tidefang: it smells blood. */
    public static void hunt(ServerLevel level, LivingEntity victim, Player holder) {
        if (victim.getHealth() > victim.getMaxHealth() / 2 || !MagicCircle.isEnemy(holder, victim) || !combo(holder, 1)) return;
        more(holder, victim, 2.5F, "tidefang");
        holder.heal(1);
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, victim.getX(), victim.getY(0.6), victim.getZ(), 3, 0.2, 0.2, 0.2, 0.1);
    }

    // ---------------------------------------------------------------- powers of the swords
    /** Moonfang Sabre: the whole pack runs and strikes faster. */
    public static boolean howl(ServerLevel level, ServerPlayer player, float might) {
        for (Player p : level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(10), p -> p.isAlive() && !p.isSpectator())) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 1, false, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 120, 1, false, false, true));
            level.sendParticles(ModParticles.DUSK.get(), p.getX(), p.getY() + 0.3, p.getZ(), 14, 0.5, 0.1, 0.5, 0.04);
        }
        sound(level, player.position(), SoundEvents.WOLF_HOWL, 1.4F, 0.9F);
        return true;
    }

    /** Silk Rapier: a net over everything in front. */
    public static boolean web(ServerLevel level, ServerPlayer player, float might) {
        Vec3 look = player.getLookAngle();
        List<LivingEntity> foes = Spell.foes(level, player, player.getBoundingBox().inflate(9));
        foes.removeIf(e -> !player.hasLineOfSight(e) || e.distanceTo(player) > 9 || e.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize().dot(look) < 0.65);
        if (foes.isEmpty()) return nobody(player);
        for (LivingEntity e : foes) {
            magic(player, e, 4 * might, "silk_rapier");
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, e instanceof RealmBoss ? 1 : 6), player);
            level.sendParticles(ParticleTypes.ITEM_COBWEB, e.getX(), e.getY(0.5), e.getZ(), 40, e.getBbWidth() / 2, e.getBbHeight() / 4, e.getBbWidth() / 2, 0.03);
        }
        sound(level, player.position(), SoundEvents.COBWEB_PLACE, 2, 0.7F);
        return true;
    }

    /** Cragbreaker: strikes the ground. */
    public static boolean slam(ServerLevel level, ServerPlayer player, float might) {
        BlockPos below = player.blockPosition().below();
        BlockState ground = level.getBlockState(below).isAir() ? Blocks.STONE.defaultBlockState() : level.getBlockState(below);
        for (int r = 1; r <= 4; r++) for (int i = 0; i < r * 7; i++) {
            double a = i * Math.PI * 2 / (r * 7);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), player.getX() + Math.cos(a) * r, player.getY() + 0.1, player.getZ() + Math.sin(a) * r, 2, 0.1, 0.05, 0.1, 0.1);
        }
        for (LivingEntity e : Spell.foes(level, player, player.getBoundingBox().inflate(4.5, 1.5, 4.5))) {
            if (Math.hypot(e.getX() - player.getX(), e.getZ() - player.getZ()) > 4.5 + e.getBbWidth() / 2) continue;
            magic(player, e, 12 * might, "cragbreaker");
            move(e, e.getDeltaMovement().x, 0.6, e.getDeltaMovement().z);
        }
        sound(level, player.position(), SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2F, 0.7F);
        return true;
    }

    /** Avalanche: a snowball as big as its caster rolls ahead. */
    public static boolean roll(ServerLevel level, ServerPlayer player, float might) {
        Vec3 way = Vec3.directionFromRotation(0, player.getYRot());
        level.addFreshEntity(new IceMissile(player, IceMissile.Kind.SNOWBALL, 1.6F, 14 * might).from(player.position().add(way.scale(1.3)).add(0, 0.15, 0)).fly(way, 0.8F));
        sound(level, player.position(), SoundEvents.SNOW_GOLEM_SHOOT, 1.6F, 0.5F);
        return true;
    }

    /** Tempest Edge: lightning where you look. */
    public static boolean thunder(ServerLevel level, ServerPlayer player, float might) {
        MagicCircle.place(level, player, MagicCircle.Kind.THUNDER, floor(level, player, 22), 2.6, 12, 14 * might);
        sound(level, player.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8F, 1.4F);
        return true;
    }

    /** Nightwing Blade: seven feathers side by side. */
    public static boolean feathers(ServerLevel level, ServerPlayer player, float might) {
        Vec3 eye = player.getEyePosition().subtract(0, 0.3, 0);
        for (int i = -3; i <= 3; i++) {
            Vec3 way = Vec3.directionFromRotation(player.getXRot(), player.getYRot() + i * 9);
            level.addFreshEntity(new SkyMissile(player, SkyMissile.Kind.PLUME, 4 * might, eye.add(way.scale(0.7)), way, 1.3F));
        }
        sound(level, player.position(), SoundEvents.PHANTOM_FLAP, 1.4F, 1.3F);
        return true;
    }

    /** Tidefang: pulls everybody close. Bosses do not let themselves be moved. */
    public static boolean undertow(ServerLevel level, ServerPlayer player, float might) {
        List<LivingEntity> foes = Spell.foes(level, player, player.getBoundingBox().inflate(9, 3, 9));
        foes.removeIf(e -> e.distanceTo(player) > 9 || !player.hasLineOfSight(e));
        if (foes.isEmpty()) return nobody(player);
        for (LivingEntity e : foes) {
            magic(player, e, 4 * might, "tidefang_pull");
            Vec3 in = player.position().subtract(e.position()).multiply(1, 0, 1);
            double pull = Math.min(1.5, Math.max(0, in.length() - 1.6) * 0.24);
            in = in.normalize().scale(pull);
            move(e, in.x, 0.25, in.z);
            level.sendParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + 0.3, e.getZ(), 20, 0.4, 0.2, 0.4, 0.1);
        }
        MagicCircle.place(level, player, MagicCircle.Kind.WHIRL, player.position(), 6, 0, 0).lasting(26);
        sound(level, player.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1, 0.6F);
        return true;
    }

    /** Forsaken Greatsword: the golden wave of its first owner. */
    public static boolean wave(ServerLevel level, ServerPlayer player, float might) {
        Vec3 way = player.getLookAngle();
        level.addFreshEntity(new SkyMissile(player, SkyMissile.Kind.QI, 16 * might, player.getEyePosition().subtract(0, 0.5, 0).add(way), way, 1.1F));
        sound(level, player.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.5F);
        return true;
    }

    // ---------------------------------------------------------------- powers of the magic items
    /** Seer's Orb: shows every monster through the walls. */
    public static boolean reveal(ServerLevel level, ServerPlayer player, float might) {
        List<LivingEntity> foes = Spell.foes(level, player, player.getBoundingBox().inflate(40, 24, 40));
        for (LivingEntity e : foes) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false), player);
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false, true));
        player.displayClientMessage(Component.translatable("message.veilrealms.seer", foes.size()), true);
        sound(level, player.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6F, 0.6F);
        return true;
    }

    /** Storm Fan: a whirlwind runs ahead and throws everybody into the air. */
    public static boolean whirlwind(ServerLevel level, ServerPlayer player, float might) {
        Vec3 way = Vec3.directionFromRotation(0, player.getYRot());
        MagicCircle.place(level, player, MagicCircle.Kind.TORNADO, player.position().add(way.scale(2.2)), 1.7, 0, 5 * might).lasting(45).setDeltaMovement(way.scale(0.42));
        sound(level, player.position(), SoundEvents.BREEZE_SHOOT, 1.5F, 0.8F);
        return true;
    }

    /** Wild Card: one of the Magician's three cards, and nobody knows which. */
    public static boolean draw(ServerLevel level, ServerPlayer player, float might) {
        LivingEntity victim = Spell.aimedAt(level, player, 22);
        if (victim == null) return nobody(player);
        play(level, player, victim, player.getRandom().nextInt(3), might);
        return true;
    }

    /** @param card 0 damage, 1 stun, 2 heal */
    public static void play(ServerLevel level, ServerPlayer player, LivingEntity victim, int card, float might) {
        int color = new int[] {0xFF5A4A, 0xFFD84A, 0x7BE07A}[card];
        MagicCircle.place(level, player, MagicCircle.Kind.CARD, victim.position(), 2.4, card == 0 ? 10 : 4, new float[] {18, 5, 5}[card] * might).tint(color);
        if (card == 1) for (LivingEntity e : Spell.foes(level, player, victim.getBoundingBox().inflate(2))) {
            boolean boss = e instanceof RealmBoss;
            e.addEffect(new MobEffectInstance(boss ? MobEffects.MOVEMENT_SLOWDOWN : ModEffects.SPELLBOUND, 40, boss ? 1 : 0), player);
            if (!boss) e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 4, false, false), player);
        }
        if (card == 2) {
            player.heal(6);
            level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.8, player.getZ(), 4, 0.4, 0.2, 0.4, 0);
        }
        player.displayClientMessage(Component.translatable("message.veilrealms.card." + card).withColor(color), true);
        sound(level, player.position(), SoundEvents.BOOK_PAGE_TURN, 1.6F, 1.4F);
    }

    /** Hydra Skull: three mouths spit poison that stays on the ground. */
    public static boolean spit(ServerLevel level, ServerPlayer player, float might) {
        Vec3 eye = player.getEyePosition().subtract(0, 0.3, 0);
        for (int i = -1; i <= 1; i++) {
            Vec3 way = Vec3.directionFromRotation(player.getXRot(), player.getYRot() + i * 14);
            level.addFreshEntity(new SkyMissile(player, SkyMissile.Kind.VENOM, 7 * might, eye.add(way.scale(0.8)), way, 0.9F));
        }
        sound(level, player.position(), SoundEvents.LLAMA_SPIT, 1.6F, 0.6F);
        return true;
    }

    /** Pocket Rift: a black hole where you look. Bosses are only hurt, not pulled. */
    public static boolean rift(ServerLevel level, ServerPlayer player, float might) {
        MagicCircle.place(level, player, MagicCircle.Kind.GRAVITY, floor(level, player, 20), 5, 8, 4 * might).lasting(80);
        sound(level, player.position(), SoundEvents.PORTAL_TRIGGER, 0.6F, 1.7F);
        return true;
    }

    /** Moon Hourglass: every spell can be cast again at once. */
    public static boolean rewind(ServerLevel level, ServerPlayer player, float might) {
        long now = level.getGameTime();
        MagicData data = Magic.get(player);
        boolean any = false;
        for (Spell s : Spell.values()) if (data.cooldown(s, now) > 0) {
            data = data.withCooldown(s, now, 0);
            any = true;
        }
        if (!any) {
            player.displayClientMessage(Component.translatable("message.veilrealms.all_ready"), true);
            return false;
        }
        Magic.set(player, data);
        level.sendParticles(ModParticles.HOLY.get(), player.getX(), player.getY() + 1, player.getZ(), 24, 0.5, 0.7, 0.5, 0.05);
        sound(level, player.position(), SoundEvents.BELL_RESONATE, 1, 1.8F);
        return true;
    }

    // ---------------------------------------------------------------- helpers
    private static boolean nobody(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.veilrealms.no_target"), true);
        return false;
    }

    private static void move(LivingEntity e, double x, double y, double z) {
        if (e instanceof RealmBoss) return;
        e.setDeltaMovement(x, y, z);
        e.hurtMarked = true;
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Below the monster at the crosshair, or below the end of the view. */
    private static Vec3 floor(ServerLevel level, ServerPlayer player, double range) {
        LivingEntity aimed = Spell.aimedAt(level, player, range);
        Vec3 at = aimed != null ? aimed.position().add(0, 0.3, 0) : Spell.sight(level, player, range).subtract(player.getLookAngle().scale(0.3));
        var hit = level.clip(new ClipContext(at, at.subtract(0, 12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? at : hit.getLocation();
    }

    private Relics() {}
}