package com.veilrealms.magic;

import com.veilrealms.Veilrealms;
import com.veilrealms.entity.boss.BossProgress;
import com.veilrealms.entity.boss.RealmBoss;
import com.veilrealms.entity.semi.SemiBoss;
import com.veilrealms.quest.Quests;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.realm.Realm;
import com.veilrealms.registry.ModEntities;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.entity.PartEntity;
import org.joml.Vector3f;

/**
 * How well a player knows one spell. A spell rises in the mastery screen, and only when five things are done:
 * enough experience (a useful cast gives as much as the spell costs mana, three times as much against a boss),
 * the bosses of the spell ({@link #bosses}), its trials (enough useful casts of it in a won fight against the semi-boss
 * of a world, {@link TrialWorld}; every rank has more of them), quests of the worlds, and a price in items. Every rank asks for far more than
 * the one before it.
 */
public enum Mastery {
    NOVICE(0, 1.0F, 1.0F, 0x9A93BE, 0, 0, List.of()),
    APPRENTICE(150, 1.1F, 0.95F, 0x7EDB8A, 80, 4, List.of(TrialWorld.OVERWORLD),
            Price.of("thornheart", 1), Price.of("moon_dust", 4), Price.of("minecraft:amethyst_shard", 8)),
    EXPERT(800, 1.2F, 0.9F, 0x6FA2F0, 120, 10, List.of(TrialWorld.NETHER, TrialWorld.MOONLIT),
            Price.of("cinder_core", 2), Price.of("keepers_flame", 2), Price.of("moonsilver_ingot", 8)),
    /** From here on every spell has a new effect, see {@link Spell}. */
    MASTER(3000, 1.35F, 0.85F, 0xB98CFF, 160, 20, List.of(TrialWorld.NETHER, TrialWorld.MOONLIT, TrialWorld.FROZEN),
            Price.of("rimeclaw_shell", 3), Price.of("frostite", 8), Price.of("blank_tome", 1)),
    GRANDMASTER(10000, 1.5F, 0.8F, 0xF2D675, 200, 35, List.of(TrialWorld.NETHER, TrialWorld.END, TrialWorld.MOONLIT, TrialWorld.FROZEN, TrialWorld.SKY),
            Price.of("starless_eye", 3), Price.of("storm_plume", 3), Price.of("stormite", 12)),
    /** The spell's last form: every final boss, and every world. */
    SUPREME(30000, 1.75F, 0.7F, 0xFF7A4D, 260, 60, List.of(TrialWorld.values()),
            Price.of("living_spore", 4), Price.of("thornheart", 1), Price.of("cinder_core", 1), Price.of("starless_eye", 1), Price.of("keepers_flame", 1),
            Price.of("rimeclaw_shell", 1), Price.of("storm_plume", 1), Price.of("sporite", 16), Price.of("minecraft:nether_star", 1));

    /** Something that is used up. */
    public record Price(ResourceLocation id, int count) {
        public static Price of(String id, int count) {
            return new Price(id.contains(":") ? ResourceLocation.parse(id) : Veilrealms.id(id), count);
        }

        public Item item() {
            return BuiltInRegistries.ITEM.get(id);
        }

        public boolean paid(Player player) {
            return player.getInventory().countItem(item()) >= count;
        }
    }

    private static final int BOSS_WORTH = 3, FEWEST = 3, MOST = 20;
    /** Experience needed in all, not on top of the rank before. */
    public final int xp;
    /** Multiplies damage and healing. */
    public final float power;
    /** Multiplies mana cost and cooldown. */
    public final float thrift;
    public final int color;
    /** Mana that has to go into the spell during its trial. */
    private final int trial;
    /** Quests of all worlds together that have to be done, see {@link com.veilrealms.quest.Quest}. */
    public final int quests;
    /** Whose semi-bosses are the trial. */
    public final List<TrialWorld> worlds;
    public final List<Price> prices;

    Mastery(int xp, float power, float thrift, int color, int trial, int quests, List<TrialWorld> worlds, Price... prices) {
        this.quests = quests;
        this.trial = trial;
        this.worlds = worlds;
        this.prices = List.of(prices);
        this.xp = xp;
        this.power = power;
        this.thrift = thrift;
        this.color = color;
    }

    /** Works on both sides, because everything is synced. */
    public static Mastery of(Player player, Spell spell) {
        return values()[Math.clamp(Magic.get(player).rank(spell), 0, values().length - 1)];
    }

    public Mastery next() {
        return values()[Math.min(ordinal() + 1, values().length - 1)];
    }

    /**
     * One lesser boss of every realm for each spell, in the order of the ranks. No two spells have the same four; two spells
     * never share more than one.
     */
    private static List<Supplier<? extends EntityType<? extends RealmBoss>>> foes(Spell spell) {
        return switch (spell) {
            case MOON_BOLT -> List.of(ModEntities.PALE_SEER, ModEntities.ICY_MONKEY, ModEntities.DARK_ANGEL, ModEntities.FORSAKEN_KNIGHT);
            case SHADOW_STEP -> List.of(ModEntities.SILK_MATRON, ModEntities.VECH, ModEntities.DRAGOON, ModEntities.MAGICIAN);
            case LUNAR_WARD -> List.of(ModEntities.CRAG_COLOSSUS, ModEntities.YETI, ModEntities.TORNADO_WITCH, ModEntities.SHADOW_SHARK);
            case GLACIAL_LANCE -> List.of(ModEntities.PALE_SEER, ModEntities.FROZEN_SORCERER, ModEntities.DRAGOON, ModEntities.SHADOW_SHARK);
            case FROST_NOVA -> List.of(ModEntities.MOONFANG_ALPHA, ModEntities.FROZEN_SORCERER, ModEntities.GHASTANIOUS, ModEntities.HYDRA);
            case CHAIN_LIGHTNING -> List.of(ModEntities.PALE_SEER, ModEntities.YETI, ModEntities.GHASTANIOUS, ModEntities.MAGICIAN);
            case GALE_LEAP -> List.of(ModEntities.MOONFANG_ALPHA, ModEntities.ICY_MONKEY, ModEntities.TORNADO_WITCH, ModEntities.MAGICIAN);
            case SPORE_BURST -> List.of(ModEntities.CRAG_COLOSSUS, ModEntities.VECH, ModEntities.GHASTANIOUS, ModEntities.FORSAKEN_KNIGHT);
            case LIFE_BLOOM -> List.of(ModEntities.SILK_MATRON, ModEntities.YETI, ModEntities.DARK_ANGEL, ModEntities.HYDRA);
        };
    }

    /** Who has to be beaten before this spell can reach this rank: a boss of its own, and for the last rank every final boss. */
    public List<Realm.Boss> bosses(Spell spell) {
        if (this == NOVICE) return List.of();
        if (this == SUPREME) return Arrays.stream(Realm.values()).map(Realm::finalBoss).toList();
        EntityType<?> foe = foes(spell).get(ordinal() - 1).get();
        return Arrays.stream(Realm.values()).flatMap(r -> r.bosses.stream()).filter(b -> b.type().get() == foe).toList();
    }

    /** Whether the player has beaten all bosses this rank asks for. */
    public boolean allowed(Player player, Spell spell) {
        return bosses(spell).stream().allMatch(b -> BossProgress.hasDefeated(player, b.type().get()));
    }

    public boolean atLeast(Mastery other) {
        return compareTo(other) >= 0;
    }

    public static int cooldown(Player player, Spell spell) {
        return Mth.floor(spell.cooldown * of(player, spell).thrift + 0.001F);
    }

    public MutableComponent displayName() {
        return Component.translatable("mastery.veilrealms." + name().toLowerCase(Locale.ROOT)).withColor(color);
    }

    // ---------------------------------------------------------------- practice
    /** What hitting this creature teaches: nothing, unless it is an enemy. */
    public static int worth(Player player, Entity victim) {
        if (victim instanceof PartEntity<?> part) victim = part.getParent();
        if (victim.getType().is(Tags.EntityTypes.BOSSES)) return BOSS_WORTH;
        return victim instanceof Enemy || victim instanceof Mob mob && mob.getTarget() == player ? 1 : 0;
    }

    /** What a spell that hurts nobody teaches: something only while the player is in a fight. */
    static int danger(ServerPlayer player) {
        int worth = 0;
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(40), m -> m.isAlive() && m.getTarget() != null)) {
            if (mob.getType().is(Tags.EntityTypes.BOSSES)) return BOSS_WORTH;
            if (mob.getTarget() == player && mob.distanceTo(player) < 16) worth = 1;
        }
        return worth;
    }

    /** @param worth from {@link #worth} or {@link #danger} */
    public static void practise(ServerPlayer player, Spell spell, int worth) {
        if (worth <= 0 || player.getAbilities().instabuild) return;
        MagicData data = Magic.get(player);
        Magic.set(player, data.withXp(spell, Math.min(SUPREME.xp, data.xp(spell) + spell.cost * worth)));
        if (worth == BOSS_WORTH) for (SemiBoss boss : player.serverLevel().getEntitiesOfClass(SemiBoss.class, player.getBoundingBox().inflate(48), LivingEntity::isAlive)) boss.witness(player, spell);
    }

    // ---------------------------------------------------------------- rising
    /** Useful casts that the trial for this rank wants, in one won fight or in several. Cheap spells need more of them. */
    public int casts(Spell spell) {
        return Math.clamp(Mth.ceil((float) trial / spell.cost), FEWEST, MOST);
    }

    /** Whether the spell can rise to this rank now. */
    public boolean ready(Player player, Spell spell) {
        if (!Magic.get(player).known().contains(spell) || of(player, spell).next() != this || of(player, spell) == this) return false;
        if (player.getAbilities().instabuild) return true;
        Quests quests = Quests.get(player);
        return Magic.get(player).xp(spell) >= xp && quests.done() >= this.quests && allowed(player, spell) && worlds.stream().allMatch(w -> quests.passed(spell, w)) && prices.stream().allMatch(p -> p.paid(player));
    }

    public static boolean rise(ServerPlayer player, Spell spell) {
        Mastery next = of(player, spell).next();
        if (!next.ready(player, spell)) return false;
        if (!player.getAbilities().instabuild) for (Price price : next.prices) {
            Item item = price.item();
            player.getInventory().clearOrCountMatchingItems(s -> s.is(item), price.count(), player.inventoryMenu.getCraftSlots());
        }
        Magic.set(player, Magic.get(player).withRank(spell, next.ordinal()));
        Quests.set(player, Quests.get(player).withoutTrials(spell));
        next.celebrate(player, spell);
        return true;
    }

    private void celebrate(ServerPlayer player, Spell spell) {
        player.sendSystemMessage(Component.translatable("message.veilrealms.mastery", spell.displayName(), displayName()));
        if (this == MASTER || this == SUPREME) player.sendSystemMessage(Component.translatable("message.veilrealms.mastery.form", spell.form(this)).withStyle(net.minecraft.ChatFormatting.GRAY));
        if (this == SUPREME) {
            Component news = Component.translatable("message.veilrealms.mastery.supreme", player.getDisplayName(), displayName(), spell.displayName());
            for (ServerPlayer other : player.server.getPlayerList().getPlayers()) if (other != player) other.sendSystemMessage(news);
        }
        player.connection.send(new ClientboundSetSubtitleTextPacket(spell.displayName()));
        player.connection.send(new ClientboundSetTitleTextPacket(displayName()));
        player.serverLevel().playSound(null, player.blockPosition(), atLeast(MASTER) ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
        for (int i = 0; i < 3; i++) halo(player, color, 1.2 + i * 0.3, 0.3 + i * 0.7);
        SpellShow.of(SpellShow.RISE, spell, this, player.getId(), player.position(), player.getLookAngle(), List.of()).send(player.serverLevel());
    }
    private static void halo(ServerPlayer player, int color, double radius, double height) {
        var dust = new DustParticleOptions(new Vector3f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F), 1.0F);
        Vec3 at = player.position();
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            player.serverLevel().sendParticles(dust, at.x + Math.cos(a) * radius, at.y + height, at.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }
}