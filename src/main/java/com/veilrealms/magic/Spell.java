package com.veilrealms.magic;

import com.veilrealms.registry.ModParticles;
import com.mojang.serialization.Codec;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MoonBolt;
import com.veilrealms.registry.ModAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Every castable spell: name, mana cost, cooldown in ticks, colour.
 * To add one: a constant here, an icon and a tome texture (tools/GenTextures.java), names and a recipe
 * (tools/GenData.java), and its tome in ModItems. As Master and as Sorcerer Supreme it needs something new as well,
 * with a text for each ("spell.veilrealms.<name>.master" and ".supreme").
 */
public enum Spell implements StringRepresentable {
    MOON_BOLT("moon_bolt", 8, 8, 0xBFD0FF) {
        @Override
        protected boolean cast(ServerLevel level, ServerPlayer player) {
            // Master: two weaker bolts beside it. Supreme: every bolt bursts
            for (int side = master(player) ? -1 : 0; side <= (master(player) ? 1 : 0); side++) {
                MoonBolt bolt = new MoonBolt(level, player, (side == 0 ? 7.0F : 3.5F) * power(player)).fromSpell(side == 0, supreme(player) ? 3 : 0, Mastery.of(player, this));
                bolt.shootFromRotation(player, player.getXRot(), player.getYRot() + side * 9, 0.0F, 1.8F, 0.3F);
                level.addFreshEntity(bolt);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 1.3F);
            return true;
        }
    },
    SHADOW_STEP("shadow_step", 25, 20, 0xB98CFF) {
        private static final double RANGE = 14.0, PER_RANK = 2.0;

        @Override
        protected boolean cast(ServerLevel level, ServerPlayer player) {
            Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
            double reach = sight(level, player, RANGE + PER_RANK * Mastery.of(player, this).ordinal()).distanceTo(eye);
            // walk back from the far end until the player's body fits
            for (double d = reach; d > 1.0; d -= 0.5) {
                Vec3 feet = eye.add(look.scale(d)).subtract(0, player.getEyeHeight() * 0.5, 0);
                if (!level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(feet))) continue;
                puff(level, player);
                if (master(player)) blast(level, player);
                MARKS.add(feet);
                player.teleportTo(feet.x, feet.y, feet.z);
                player.resetFallDistance();
                puff(level, player);
                if (master(player)) blast(level, player);
                if (supreme(player)) player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 10, 4, false, false)); // half a second untouchable
                usedInFight(player);
                level.playSound(null, BlockPos.containing(feet), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.2F);
                return true;
            }
            return false;
        }

        /** Master: shadows tear at everything where the caster leaves and arrives. */
        private void blast(ServerLevel level, ServerPlayer player) {
            for (LivingEntity e : foes(level, player, player.getBoundingBox().inflate(3))) strike(player, e, 6);
            ring(level, player.position().add(0, 0.3, 0), 3, ModParticles.SHADE.get());
        }

        private void puff(ServerLevel level, ServerPlayer player) {
            level.sendParticles(ModParticles.DUSK.get(), player.getX(), player.getY() + 1, player.getZ(), 40, 0.3, 0.8, 0.3, 0.05);
        }
    },
    LUNAR_WARD("lunar_ward", 40, 100, 0x6FA2F0) {
        @Override
        protected boolean cast(ServerLevel level, ServerPlayer player) {
            // Master: everybody close by is shielded too. Supreme: the shield holds back twice as much
            List<Player> friends = master(player) ? level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(6), p -> p.isAlive() && !p.isSpectator()) : List.of(player);
            for (Player p : friends) {
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 240, 1 + Mastery.of(player, this).ordinal() / 2, false, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 120, supreme(player) ? 1 : 0, false, false, true));
                if (p != player) ring(level, p.position().add(0, 0.4, 0), 1, ModParticles.HOLY.get());
            }
            usedInFight(player);
            for (LivingEntity e : foes(level, player, player.getBoundingBox().inflate(5))) {
                strike(player, e, 4);
                e.knockback(1.4, player.getX() - e.getX(), player.getZ() - e.getZ());
            }
            ring(level, player.position().add(0, 0.4, 0), 3, ModParticles.HOLY.get());
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.5F);
            return true;
        }
    },
    GLACIAL_LANCE("glacial_lance", 20, 30, 0x8FE3FF) {
        private static final double RANGE = 24;

        /** Hits everything on a straight line up to the first wall. */
        @Override
        protected boolean cast(ServerLevel level, ServerPlayer player) {
            Vec3 eye = player.getEyePosition();
            List<LivingEntity> hit = new ArrayList<>();
            // Supreme: three lances side by side
            for (int side = supreme(player) ? -1 : 0; side <= (supreme(player) ? 1 : 0); side++) {
                Vec3 end = sight(level, player, player.getLookAngle().yRot(side * 0.2F), RANGE);
                for (LivingEntity e : foes(level, player, new AABB(eye, end).inflate(1))) {
                    if (hit.contains(e) || e.getBoundingBox().inflate(0.4).clip(eye, end).isEmpty() && !e.getBoundingBox().inflate(0.4).contains(eye)) continue;
                    hit.add(e);
                    strike(player, e, 10);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), player);
                }
                MARKS.add(end);
            }
            if (master(player)) splinter(level, player, hit);
            level.playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 1.6F);
            return true;
        }

        /** Master: ice splinters fly from everybody hit into those beside them. */
        private void splinter(ServerLevel level, ServerPlayer player, List<LivingEntity> hit) {
            List<LivingEntity> done = new ArrayList<>(hit);
            for (LivingEntity from : hit) {
                level.sendParticles(ModParticles.FROST.get(), from.getX(), from.getY() + 1, from.getZ(), 25, 0.6, 0.5, 0.6, 0.2);
                for (LivingEntity e : foes(level, player, from.getBoundingBox().inflate(3))) {
                    if (done.contains(e)) continue;
                    done.add(e);
                    strike(player, e, 5);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), player);
                }
            }
        }
    },
    FROST_NOVA("frost_nova", 35, 120, 0x63C8F2) {
        @Override
        protected boolean cast(ServerLevel level, ServerPlayer player) {
            // Master: reaches farther. Supreme: whoever is slowed already shatters
            int reach = master(player) ? 10 : 7;
            for (LivingEntity e : foes(level, player, player.getBoundingBox().inflate(reach, 3, reach))) {
                if (e.distanceTo(player) > reach) continue;
                strike(player, e, supreme(player) && e.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) ? 12 : 6);
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3), player);
                level.sendParticles(ModParticles.FROST.get(), e.getX(), e.getY() + 1, e.getZ(), 15, 0.3, 0.5, 0.3, 0.1);
            }
            for (int r = 2; r < reach; r += 2) ring(level, player.position().add(0, 0.3, 0), r, ModParticles.FROST.get());
            player.clearFire();
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.2F, 0.7F);
            return true;
        }
    },
    CHAIN_LIGHTNING("chain_lightning", 30, 50, 0xFFE066) {
        private static final int JUMPS = 5, MASTER_JUMPS = 9;

        /** Needs a target near the crosshair, then jumps to others close by, weaker each time. */
        @Override
        protected boolean cast(ServerLevel level, ServerPlayer player) {
            LivingEntity target = aimedAt(level, player, 20);
            if (target == null) {
                player.displayClientMessage(Component.translatable("message.veilrealms.no_target"), true);
                return false;
            }
            Vec3 from = player.getEyePosition().subtract(0, 0.3, 0);
            float damage = 9;
            List<LivingEntity> hit = new ArrayList<>();
            while (target != null && hit.size() < (master(player) ? MASTER_JUMPS : JUMPS)) {
                MARKS.add(target.getBoundingBox().getCenter());
                strike(player, target, damage);
                if (!supreme(player)) damage *= 0.8F;
                hit.add(target);
                from = target.getBoundingBox().getCenter();
                LivingEntity last = target;
                target = foes(level, player, last.getBoundingBox().inflate(6)).stream().filter(e -> !hit.contains(e) && e.hasLineOfSight(last)).min(Comparator.comparingDouble(e -> e.distanceToSqr(last))).orElse(null);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.6F, 1.8F);
            return true;
        }
    },
    GALE_LEAP("gale_leap", 15, 40, 0xCFE8FF) {
        @Override
        protected boolean cast(ServerLevel level, ServerPlayer player) {
            Vec3 look = player.getLookAngle();
            double far = supreme(player) ? 2.1 : 1.5;
            if (master(player)) gust(level, player);
            player.setDeltaMovement(look.x * far, Math.max(0.6, look.y * 1.2 + 0.4), look.z * far);
            player.hurtMarked = true; // sends the new speed to the client
            player.resetFallDistance();
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 50, 0, false, false));
            if (supreme(player)) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 1, false, false, true));
            usedInFight(player);
            level.sendParticles(ModParticles.MIST.get(), player.getX(), player.getY() + 0.2, player.getZ(), 25, 0.4, 0.1, 0.4, 0.08);
            level.playSound(null, player.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 1.2F);
            return true;
        }

        /** Master: the take-off throws everybody around away. */
        private void gust(ServerLevel level, ServerPlayer player) {
            for (LivingEntity e : foes(level, player, player.getBoundingBox().inflate(4))) {
                strike(player, e, 5);
                e.knockback(1.6, player.getX() - e.getX(), player.getZ() - e.getZ());
            }
            level.sendParticles(ModParticles.MIST.get(), player.getX(), player.getY() + 0.5, player.getZ(), 6, 1.5, 0.2, 1.5, 0);
        }
    },
    SPORE_BURST("spore_burst", 35, 100, 0x8FE05A) {
        /** Bursts where you look, up to 20 blocks away. Rots its victims; that works on undead as well, unlike poison. */
        @Override
        protected boolean cast(ServerLevel level, ServerPlayer player) {
            LivingEntity aimed = aimedAt(level, player, 20);
            Vec3 at = aimed != null ? aimed.position() : sight(level, player, 20);
            MARKS.add(at);
            // Master: a wider cloud. Supreme: a stronger rot that feeds the caster
            double wide = master(player) ? 7 : 4.5;
            for (LivingEntity e : foes(level, player, new AABB(at, at).inflate(wide))) {
                strike(player, e, 5);
                if (supreme(player)) player.heal(1);
                e.addEffect(new MobEffectInstance(MobEffects.WITHER, 120, supreme(player) ? 2 : 1), player);
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0), player);
            }
            level.sendParticles(ModParticles.SPORE.get(), at.x, at.y + 1, at.z, 80, wide / 2, 1, wide / 2, 0.05);
            level.sendParticles(ModParticles.SPORE.get(), at.x, at.y + 1, at.z, 40, wide / 2, 1, wide / 2, 0.05);
            level.playSound(null, BlockPos.containing(at), SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.PLAYERS, 1.2F, 0.7F);
            return true;
        }
    },
    LIFE_BLOOM("life_bloom", 45, 240, 0xF2A6D8) {
        /** Heals the caster and every player close by. */
        @Override
        protected boolean cast(ServerLevel level, ServerPlayer player) {
            // Master: also cleans wounds. Supreme: reaches twice as far and leaves a shield
            for (Player p : level.getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(supreme(player) ? 12 : 6), p -> p.isAlive() && !p.isSpectator())) {
                if (p.getHealth() < p.getMaxHealth()) worth = Math.max(worth, Math.max(1, Mastery.danger(player)));
                p.heal(6 * power(player));
                if (master(player)) for (var harm : List.of(MobEffects.POISON, MobEffects.WITHER, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS)) p.removeEffect(harm);
                if (supreme(player)) p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1, false, false, true), player);
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, false, false, true), player);
                if (p != player) level.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.6, p.getZ(), 6, 0.4, 0.3, 0.4, 0); // the caster has a lotus, and hearts in front of the eyes
            }
            ring(level, player.position().add(0, 0.3, 0), 3, ModParticles.SPORE.get());
            level.playSound(null, player.blockPosition(), SoundEvents.CHERRY_LEAVES_PLACE, SoundSource.PLAYERS, 1.4F, 1.2F);
            return true;
        }
    };

    public static final Codec<Spell> CODEC = StringRepresentable.fromEnum(Spell::values);

    private final String name;
    public final int cost;
    public final int cooldown;
    public final int color;
    /** Places the cast that is running has reached, for {@link SpellShow}. Only used on the server's own thread. */
    static final List<Vec3> MARKS = new ArrayList<>();
    /** Practice from the cast that is running, see {@link Mastery#worth}. Only used on the server's own thread. */
    int worth;

    Spell(String name, int cost, int cooldown, int color) {
        this.name = name;
        this.cost = cost;
        this.cooldown = cooldown;
        this.color = color;
    }

    /** Runs the spell on the server. Returns false when it fizzled and must cost nothing. */
    protected abstract boolean cast(ServerLevel level, ServerPlayer player);

    // ---------------------------------------------------------------- building blocks for spells
    protected float power(Player player) {
        return (float) player.getAttributeValue(ModAttributes.SPELL_POWER) * Mastery.of(player, this).power;
    }

    protected void strike(ServerPlayer player, LivingEntity victim, float damage) {
        Blows.spell(player, victim, this);
        if (victim.hurt(player.damageSources().indirectMagic(player, player), damage * power(player))) worth = Math.max(worth, Mastery.worth(player, victim));
    }

    /** For spells that hurt nobody: they count as practice while somebody is after the player. */
    protected void usedInFight(ServerPlayer player) {
        worth = Math.max(worth, Mastery.danger(player));
    }

    protected boolean master(Player player) {
        return Mastery.of(player, this).atLeast(Mastery.MASTER);
    }

    protected boolean supreme(Player player) {
        return Mastery.of(player, this) == Mastery.SUPREME;
    }

    /** Monsters, and any other mob that is after this player. Pets, villagers and other players are safe. */
    public static List<LivingEntity> foes(ServerLevel level, ServerPlayer player, AABB area) {
        return level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && (e instanceof Enemy || e instanceof Mob mob && mob.getTarget() == player));
    }

    /** Where the player's view ends: the first block, or the full range. */
    public static Vec3 sight(ServerLevel level, ServerPlayer player, double range) {
        return sight(level, player, player.getLookAngle(), range);
    }

    protected static Vec3 sight(ServerLevel level, ServerPlayer player, Vec3 look, double range) {
        Vec3 eye = player.getEyePosition(), end = eye.add(look.scale(range));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    /** The visible foe closest to the crosshair, within about 15 degrees. */
    public static LivingEntity aimedAt(ServerLevel level, ServerPlayer player, double range) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        LivingEntity best = null;
        double closest = 0.966;
        for (LivingEntity e : foes(level, player, player.getBoundingBox().inflate(range))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double angle = to.normalize().dot(look);
            if (to.length() <= range && angle > closest && player.hasLineOfSight(e)) {
                closest = angle;
                best = e;
            }
        }
        return best;
    }

    protected static void line(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions particle) {
        int steps = (int) (from.distanceTo(to) * 3);
        for (int i = 2; i <= steps; i++) {
            Vec3 p = from.lerp(to, i / (double) steps);
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0.03, 0.03, 0.03, 0);
        }
    }

    protected static void ring(ServerLevel level, Vec3 center, double radius, ParticleOptions particle) {
        int count = (int) (radius * 16);
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count;
            level.sendParticles(particle, center.x + Math.cos(a) * radius, center.y, center.z + Math.sin(a) * radius, 1, 0, 0.2, 0, 0.02);
        }
    }

    // ---------------------------------------------------------------- names
    public static Optional<Spell> byName(String name) {
        for (Spell s : values()) if (s.name.equals(name)) return Optional.of(s);
        return Optional.empty();
    }

    public ResourceLocation icon() {
        return Veilrealms.id("textures/gui/spell/" + name + ".png");
    }

    public MutableComponent displayName() {
        return Component.translatable("spell.veilrealms." + name).withColor(color);
    }

    public Component description() {
        return Component.translatable("spell.veilrealms." + name + ".desc").withStyle(ChatFormatting.GRAY);
    }

    /** What the spell gains as Master and as Sorcerer Supreme. */
    public MutableComponent form(Mastery rank) {
        return Component.translatable("spell.veilrealms." + name + (rank == Mastery.SUPREME ? ".supreme" : ".master"));
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
