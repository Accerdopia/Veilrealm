package com.veilrealms.magic;

import com.veilrealms.Veilrealms;
import com.veilrealms.entity.boss.BossProgress;
import com.veilrealms.accessory.AccessoryMenu;
import com.veilrealms.item.MoonweaveStaffItem;
import com.veilrealms.entity.wild.BeastFriends;
import com.veilrealms.quest.Quests;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.registry.ModAttributes;
import com.veilrealms.registry.ModEffects;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Mana, casting and everything about magic that travels between client and server. */
@EventBusSubscriber(modid = Veilrealms.MODID)
public final class Magic {
    private static final int REGEN_INTERVAL = 10;

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Veilrealms.MODID);
    public static final Supplier<AttachmentType<MagicData>> DATA = ATTACHMENTS.register("magic",
            () -> AttachmentType.builder(() -> MagicData.DEFAULT).serialize(MagicData.CODEC).copyOnDeath().build());

    /** Server to client: the receiving player's own magic state. */
    public record Sync(MagicData data) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(Veilrealms.id("magic_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = MagicData.STREAM_CODEC.map(Sync::new, Sync::data);

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }

    /**
     * Client to server: a key press or a click in the spellbook.
     *
     * @param kind  one of the constants below
     * @param index slot, loadout or, for GUIDE, the number of the world
     * @param spell for ASSIGN and RISE: the spell's name. ASSIGN clears the slot when it is empty. For GUIDE "camp" or nothing, for HAND_IN the quest
     */
    public record Action(int kind, int index, String spell) implements CustomPacketPayload {
        public static final int CAST = 0, ASSIGN = 1, LOADOUT = 2, ACCESSORIES = 3, RISE = 4, GUIDE = 5, HAND_IN = 6;
        public static final Type<Action> TYPE = new Type<>(Veilrealms.id("magic_action"));
        public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Action::kind, ByteBufCodecs.VAR_INT, Action::index, ByteBufCodecs.stringUtf8(64), Action::spell, Action::new);

        @Override
        public Type<Action> type() {
            return TYPE;
        }
    }

    public static MagicData get(Player player) {
        return player.getData(DATA);
    }

    public static void set(Player player, MagicData data) {
        player.setData(DATA, data);
        if (player instanceof ServerPlayer server && server.connection != null && server.connection.hasChannel(Sync.TYPE)) PacketDistributor.sendToPlayer(server, new Sync(data));
    }

    public static float maxMana(Player player) {
        return (float) player.getAttributeValue(ModAttributes.MAX_MANA);
    }

    public static int cost(Player player, Spell spell) {
        return Mth.floor(Math.round(spell.cost * SetBonuses.costFactor(player)) * Mastery.of(player, spell).thrift + 0.001F); // down, or Moon Bolt would stay at 8
    }

    public static boolean holdsStaff(Player player) {
        return player.isHolding(s -> s.getItem() instanceof MoonweaveStaffItem);
    }

    /** Selects a slot of the active loadout and casts its spell. Returns whether something was cast. */
    public static boolean cast(ServerPlayer player, int slot) {
        MagicData data = get(player).withSlot(slot);
        if (data.slot() != get(player).slot()) set(player, data);
        Spell spell = data.selected().orElse(null);
        if (spell == null) {
            player.displayClientMessage(Component.translatable("message.veilrealms.empty_slot"), true);
            return false;
        }
        long now = player.level().getGameTime();
        if (data.cooldown(spell, now) > 0 || ModEffects.isStunned(player)) return false;
        boolean free = player.getAbilities().instabuild;
        int cost = cost(player, spell);
        if (!free && data.mana() < cost) {
            player.displayClientMessage(Component.translatable("message.veilrealms.no_mana"), true);
            return false;
        }
        spell.worth = 0;
        Spell.MARKS.clear();
        Vec3 from = player.position(), look = player.getLookAngle();
        if (!spell.cast(player.serverLevel(), player)) return false;
        set(player, data.withMana(free ? data.mana() : data.mana() - cost).withCooldown(spell, now, Mastery.cooldown(player, spell)));
        SpellShow.of(SpellShow.CAST, spell, Mastery.of(player, spell), player.getId(), from, look, Spell.MARKS).send(player.serverLevel());
        Mastery.practise(player, spell, spell.worth);
        return true;
    }

    private static void handle(Action action, ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        MagicData data = get(player);
        switch (action.kind()) {
            case Action.CAST -> {
                if (!holdsStaff(player)) player.displayClientMessage(Component.translatable("message.veilrealms.need_staff"), true);
                else if (cast(player, action.index())) player.swing(player.getMainHandItem().getItem() instanceof MoonweaveStaffItem ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND, true);
            }
            case Action.ASSIGN -> {
                Optional<Spell> spell = Spell.byName(action.spell());
                if (spell.isPresent() || action.spell().isEmpty()) set(player, data.assign(action.index(), spell));
            }
            case Action.LOADOUT -> {
                set(player, data.withLoadout(action.index()));
                player.displayClientMessage(Component.translatable("message.veilrealms.loadout", get(player).loadout() + 1), true);
            }
            case Action.ACCESSORIES -> AccessoryMenu.open(player);
            case Action.RISE -> Spell.byName(action.spell()).ifPresent(s -> Mastery.rise(player, s));
            case Action.GUIDE -> {
                if (action.index() >= 0 && action.index() < TrialWorld.values().length) Quests.guide(player, TrialWorld.values()[action.index()], action.spell().equals("camp"));
            }
            case Action.HAND_IN -> com.veilrealms.quest.Quest.byId(action.spell()).filter(q -> q.kind() == com.veilrealms.quest.Quest.Kind.GATHER).ifPresent(q -> Quests.handIn(player, q));
            default -> {}
        }
    }

    // ---------------------------------------------------------------- events
    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % REGEN_INTERVAL != 0) return;
        MagicData data = get(player);
        double perSecond = player.getAttributeValue(ModAttributes.MANA_REGEN) + SetBonuses.extraRegen(player);
        float mana = Math.min(maxMana(player), data.mana() + (float) perSecond * REGEN_INTERVAL / 20);
        if (mana != data.mana()) set(player, data.withMana(mana));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        set(event.getEntity(), get(event.getEntity()));
        BossProgress.sync(event.getEntity());
        Quests.sync(event.getEntity());
        BeastFriends.sync(event.getEntity());
        // show how everything is made in the recipe book
        if (event.getEntity() instanceof ServerPlayer player) player.awardRecipes(player.server.getRecipeManager().getRecipes().stream().filter(r -> r.id().getNamespace().equals(Veilrealms.MODID)).toList());
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        set(event.getEntity(), get(event.getEntity()));
        BossProgress.sync(event.getEntity());
        Quests.sync(event.getEntity());
        BeastFriends.sync(event.getEntity());
    }

    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        set(event.getEntity(), get(event.getEntity()));
        BossProgress.sync(event.getEntity());
        Quests.sync(event.getEntity());
        BeastFriends.sync(event.getEntity());
    }

    @EventBusSubscriber(modid = Veilrealms.MODID, bus = EventBusSubscriber.Bus.MOD)
    static final class Network {
        @SubscribeEvent
        static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("9").playToClient(Push.TYPE, Push.CODEC, (payload, context) -> context.player().push(payload.speed().x, payload.speed().y, payload.speed().z)).playToClient(Sync.TYPE, Sync.CODEC, (payload, context) -> context.player().setData(DATA, payload.data()))
                    .playToClient(BossProgress.Sync.TYPE, BossProgress.Sync.CODEC, (payload, context) -> payload.receive(context.player()))
                    .playToClient(Quests.Sync.TYPE, Quests.Sync.STREAM, (payload, context) -> payload.receive(context.player()))
                    .playToClient(BeastFriends.Sync.TYPE, BeastFriends.Sync.CODEC, (payload, context) -> payload.receive(context.player()))
                    .playToClient(com.veilrealms.map.MapMarks.Sync.TYPE, com.veilrealms.map.MapMarks.Sync.CODEC, (payload, context) -> payload.receive(context.player()))
                    .playToServer(BeastFriends.Reins.TYPE, BeastFriends.Reins.CODEC, (payload, context) -> payload.receive(context.player()))
                    .playToClient(SpellShow.TYPE, SpellShow.CODEC, (payload, context) -> com.veilrealms.client.SpellFx.show(payload))
                    .playToServer(Action.TYPE, Action.CODEC, (payload, context) -> handle(payload, (ServerPlayer) context.player()));
        }
    }

    private Magic() {}
}
