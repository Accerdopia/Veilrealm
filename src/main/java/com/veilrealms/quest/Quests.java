package com.veilrealms.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.veilrealms.Veilrealms;
import com.veilrealms.item.RealmKeyItem;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.MagicData;
import com.veilrealms.magic.Mastery;
import com.veilrealms.magic.Spell;
import com.veilrealms.registry.ModDamage;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * How far a player is with the quests of every world, and which trials their spells have passed.
 *
 * @param hunted   enemies beaten with spells in each world
 * @param found    worlds whose proving ground was found
 * @param beaten   how often each semi-boss was beaten
 * @param trials   "spell:world" for every trial passed since that spell's last rank
 * @param progress how much of the quests about crafting and slaying is done, by {@link Quest#id}
 * @param finished ids of all finished quests but those that the first three fields tell about
 */
public record Quests(Map<TrialWorld, Integer> hunted, List<TrialWorld> found, Map<TrialWorld, Integer> beaten, List<String> trials, Map<String, Integer> progress, List<String> finished) {
    public static final Quests NONE = new Quests(Map.of(), List.of(), Map.of(), List.of(), Map.of(), List.of());
    static final int FIRST_WIN_XP = 200, SHARE = 2;
    private static final String CASTS = "trial:";

    public static final Codec<Quests> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(TrialWorld.CODEC, Codec.INT).optionalFieldOf("hunted", Map.of()).forGetter(Quests::hunted),
            TrialWorld.CODEC.listOf().optionalFieldOf("found", List.of()).forGetter(Quests::found),
            Codec.unboundedMap(TrialWorld.CODEC, Codec.INT).optionalFieldOf("beaten", Map.of()).forGetter(Quests::beaten),
            Codec.STRING.listOf().optionalFieldOf("trials", List.of()).forGetter(Quests::trials),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("progress", Map.of()).forGetter(Quests::progress),
            Codec.STRING.listOf().optionalFieldOf("finished", List.of()).forGetter(Quests::finished)
    ).apply(i, Quests::new));

    private static final Supplier<AttachmentType<Quests>> DATA = Magic.ATTACHMENTS.register("quests", () -> AttachmentType.builder(() -> NONE).serialize(CODEC).copyOnDeath().build());

    /** Called from the mod constructor so the attachment is registered in time. */
    public static void init() {}

    /** Server to client: the receiving player's own quests. */
    public record Sync(Quests quests) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(Veilrealms.id("quests"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM = ByteBufCodecs.<Quests>fromCodecWithRegistries(Quests.CODEC).map(Sync::new, Sync::quests);

        public void receive(Player player) {
            player.setData(DATA, quests);
        }

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }

    public static Quests get(Player player) {
        return player.getData(DATA);
    }

    public static void set(Player player, Quests quests) {
        player.setData(DATA, quests);
        sync(player);
    }

    public static void sync(Player player) {
        if (player instanceof ServerPlayer server && server.connection != null && server.connection.hasChannel(Sync.TYPE)) PacketDistributor.sendToPlayer(server, new Sync(get(player)));
    }

    // ---------------------------------------------------------------- asking
    public int hunted(TrialWorld world) {
        return Math.min(world.hunt, hunted.getOrDefault(world, 0));
    }

    public boolean hasHunted(TrialWorld world) {
        return hunted(world) >= world.hunt;
    }

    public int beaten(TrialWorld world) {
        return beaten.getOrDefault(world, 0);
    }

    public boolean passed(Spell spell, TrialWorld world) {
        return trials.contains(trial(spell, world));
    }

    public boolean done(Quest quest) {
        return switch (quest.kind()) {
            case HUNT -> hasHunted(quest.world());
            case FIND -> found.contains(quest.world());
            case WIN -> beaten(quest.world()) > 0;
            default -> finished.contains(quest.id());
        };
    }

    /** Whether everything that has to come first is done. A quest about other quests is open from the start. */
    public boolean open(Quest quest) {
        return quest.kind() == Quest.Kind.CHAIN || quest.before().stream().allMatch(this::done);
    }

    /** How much of the quest is done, up to {@link Quest#count}. Items that only have to be there are not counted here. */
    public int progress(Quest quest) {
        if (done(quest)) return quest.count();
        return switch (quest.kind()) {
            case HUNT -> hunted(quest.world());
            case CHAIN -> (int) quest.before().stream().filter(this::done).count();
            default -> Math.min(quest.count(), progress.getOrDefault(quest.id(), 0));
        };
    }

    public int done(TrialWorld world) {
        return (int) Quest.of(world).stream().filter(this::done).count();
    }

    /** All worlds together. The ranks of the spells ask for this. */
    public int done() {
        return (int) Quest.all().stream().filter(this::done).count();
    }

    private static String trial(Spell spell, TrialWorld world) {
        return spell.getSerializedName() + ":" + world.getSerializedName();
    }

    /** Good casts from fights that were won, while they are too few for the trial. They are kept beside the counts of the quests. */
    public int casts(Spell spell, TrialWorld world) {
        return progress.getOrDefault(CASTS + trial(spell, world), 0);
    }

    // ---------------------------------------------------------------- changing
    public Quests withHunted(TrialWorld world, int count) {
        Map<TrialWorld, Integer> map = new HashMap<>(hunted);
        map.put(world, count);
        return new Quests(Map.copyOf(map), found, beaten, trials, progress, finished);
    }

    public Quests withFound(TrialWorld world) {
        Set<TrialWorld> set = new HashSet<>(found);
        set.add(world);
        return new Quests(hunted, List.copyOf(set), beaten, trials, progress, finished);
    }

    public Quests withWin(TrialWorld world) {
        Map<TrialWorld, Integer> map = new HashMap<>(beaten);
        map.merge(world, 1, Integer::sum);
        return new Quests(hunted, found, Map.copyOf(map), trials, progress, finished);
    }

    public Quests withTrial(Spell spell, TrialWorld world) {
        Set<String> set = new HashSet<>(trials);
        set.add(trial(spell, world));
        return new Quests(hunted, found, beaten, List.copyOf(set), without(CASTS + trial(spell, world)), finished);
    }

    public Quests withCasts(Spell spell, TrialWorld world, int count) {
        Map<String, Integer> map = new HashMap<>(progress);
        map.put(CASTS + trial(spell, world), count);
        return new Quests(hunted, found, beaten, trials, Map.copyOf(map), finished);
    }

    /** What is counted, but nothing that begins like this. */
    private Map<String, Integer> without(String start) {
        Map<String, Integer> map = new HashMap<>(progress);
        map.keySet().removeIf(k -> k.startsWith(start));
        return Map.copyOf(map);
    }

    /** The spell has risen: its next rank wants new trials. */
    public Quests withoutTrials(Spell spell) {
        return new Quests(hunted, found, beaten, trials.stream().filter(t -> !t.startsWith(spell.getSerializedName() + ":")).toList(), without(CASTS + spell.getSerializedName() + ":"), finished);
    }

    public Quests withProgress(Quest quest, int count) {
        Map<String, Integer> map = new HashMap<>(progress);
        map.put(quest.id(), count);
        return new Quests(hunted, found, beaten, trials, Map.copyOf(map), finished);
    }

    public Quests withFinished(Quest quest) {
        Map<String, Integer> map = new HashMap<>(progress);
        map.remove(quest.id());
        Set<String> set = new HashSet<>(finished);
        set.add(quest.id());
        return new Quests(hunted, found, beaten, trials, Map.copyOf(map), List.copyOf(set));
    }

    // ---------------------------------------------------------------- what happens in the world
    /** The hunt: an enemy that falls to a spell, or to other magic of the player. */
    private static void onKill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        TrialWorld world = TrialWorld.of(player.level());
        if (world == null) return;
        Quest slay = Quest.of(world, "slay");
        if (event.getEntity().getType() == slay.prey()) advance(player, slay, 1);
        Quests quests = get(player);
        if (!(event.getEntity() instanceof Enemy) || !event.getSource().is(ModDamage.IS_MAGIC) || quests.hasHunted(world)) return;
        int count = quests.hunted(world) + 1;
        set(player, quests.withHunted(world, count));
        if (count < world.hunt) {
            player.displayClientMessage(Component.translatable("message.veilrealms.quest.hunt", world.displayName(), count, world.hunt), true);
            return;
        }
        finish(player, Quest.of(world, "hunt"));
    }

    private static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getCrafting().isEmpty()) return;
        for (Quest quest : Quest.all()) if (quest.kind() == Quest.Kind.CRAFT && event.getCrafting().is(quest.item())) advance(player, quest, event.getCrafting().getCount());
    }

    /** Counts something for a quest that is open. */
    private static void advance(ServerPlayer player, Quest quest, int by) {
        Quests quests = get(player);
        if (quests.done(quest) || !quests.open(quest)) return;
        int count = quests.progress(quest) + by;
        if (count >= quest.count()) {
            finish(player, quest);
            return;
        }
        set(player, quests.withProgress(quest, count));
        player.displayClientMessage(Component.translatable("message.veilrealms.quest.count", quest.title(), count, quest.count()), true);
    }

    /** Whether the player has with them what this quest is about. */
    public static boolean carries(Player player, Quest quest) {
        return player.getAbilities().instabuild || player.getInventory().countItem(quest.item()) >= quest.count();
    }

    /** Takes the items of a quest that wants some, and finishes it. */
    public static boolean handIn(ServerPlayer player, Quest quest) {
        Quests quests = get(player);
        if (quests.done(quest) || !quests.open(quest) || !carries(player, quest)) return false;
        if (!player.getAbilities().instabuild) player.getInventory().clearOrCountMatchingItems(s -> s.is(quest.item()), quest.count(), player.inventoryMenu.getCraftSlots());
        finish(player, quest);
        return true;
    }

    /** The traveler of this world got away unharmed while the player was there. */
    public static void rescued(ServerPlayer player, TrialWorld world) {
        Quest quest = Quest.of(world, "rescue");
        if (!get(player).done(quest)) finish(player, quest);
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 0) return;
        TrialWorld world = TrialWorld.of(player.level());
        if (world == null || get(player).found().contains(world)) return;
        var structure = player.serverLevel().registryAccess().registryOrThrow(Registries.STRUCTURE).get(world.structure());
        if (structure == null || !player.serverLevel().structureManager().getStructureWithPieceAt(player.blockPosition(), structure).isValid()) return;
        set(player, get(player).withFound(world));
        finish(player, Quest.of(world, "find"));
    }

    /** Everybody who was there gets a share of their own. */
    public static void won(ServerPlayer player, TrialWorld world, Map<Spell, Integer> used) {
        boolean first = get(player).beaten(world) == 0;
        Quests quests = get(player).withWin(world);
        for (var entry : used.entrySet()) {
            Spell spell = entry.getKey();
            Mastery next = Mastery.of(player, spell).next();
            if (Mastery.of(player, spell) == Mastery.SUPREME || !next.worlds.contains(world) || quests.passed(spell, world)) continue;
            // strong spells end a fight before there were enough casts: the next fight goes on from here
            int casts = quests.casts(spell, world) + entry.getValue();
            if (casts < next.casts(spell)) {
                quests = quests.withCasts(spell, world, casts);
                player.sendSystemMessage(Component.translatable("message.veilrealms.trial.kept", spell.displayName(), casts, next.casts(spell), world.boss.get().getDescription()));
                continue;
            }
            quests = quests.withTrial(spell, world);
            player.sendSystemMessage(Component.translatable("message.veilrealms.trial.passed", spell.displayName(), next.displayName()));
        }
        set(player, quests);
        if (first) finish(player, Quest.of(world, "win"));
        else give(player, new ItemStack(world.essence(), SHARE));
    }

    /** Writes it down, says so and pays for it. Then looks whether a quest about other quests is done now as well. */
    private static void finish(ServerPlayer player, Quest quest) {
        if (!get(player).done(quest)) set(player, get(player).withFinished(quest));
        player.sendSystemMessage(Component.translatable("message.veilrealms.quest.done", quest.title()).withStyle(ChatFormatting.GOLD));
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.4F);
        for (Mastery.Price reward : quest.rewards()) give(player, new ItemStack(reward.item(), reward.count()));
        MagicData data = Magic.get(player);
        for (Spell spell : data.known()) data = data.withXp(spell, Math.min(Mastery.SUPREME.xp, data.xp(spell) + quest.xp()));
        Magic.set(player, data);
        player.sendSystemMessage(Component.translatable("message.veilrealms.quest.xp", quest.xp()).withStyle(ChatFormatting.GRAY));
        chains(player, quest.world());
    }

    private static void chains(ServerPlayer player, TrialWorld world) {
        for (Quest quest : Quest.of(world)) if (quest.kind() == Quest.Kind.CHAIN && !get(player).done(quest) && quest.before().stream().allMatch(get(player)::done)) finish(player, quest);
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack);
    }

    /** Shows the way to the proving ground, or the camp, of the world the player is in. */
    public static void guide(ServerPlayer player, TrialWorld world, boolean camp) {
        if (player.level().dimension() != world.dimension) {
            player.displayClientMessage(Component.translatable("message.veilrealms.quest.elsewhere", world.displayName()), true);
            return;
        }
        long now = player.level().getGameTime(), last = player.getPersistentData().getLong("VeilGuide");
        if (now >= last && now - last < 60) return; // the search is expensive
        player.getPersistentData().putLong("VeilGuide", now);
        var structures = player.serverLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        RealmKeyItem.point(player.serverLevel(), player, HolderSet.direct(structures.getHolderOrThrow(world.structure(camp))));
    }

    @EventBusSubscriber(modid = Veilrealms.MODID)
    static final class Events {
        @SubscribeEvent
        static void kill(LivingDeathEvent event) {
            onKill(event);
        }

        @SubscribeEvent
        static void craft(PlayerEvent.ItemCraftedEvent event) {
            onCraft(event);
        }

        @SubscribeEvent
        static void tick(PlayerTickEvent.Post event) {
            onTick(event);
        }
    }
}