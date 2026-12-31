package com.veilrealms.entity.wild;

import com.mojang.serialization.Codec;
import com.veilrealms.Veilrealms;
import com.veilrealms.magic.Magic;
import io.netty.buffer.ByteBuf;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.network.PacketDistributor;

/** Which kinds of animals a player has made friends with. The journal shows it. */
public final class BeastFriends {
    private static final Codec<Set<ResourceLocation>> CODEC = ResourceLocation.CODEC.listOf().xmap(HashSet::new, List::copyOf);
    private static final Supplier<AttachmentType<Set<ResourceLocation>>> FRIENDS = Magic.ATTACHMENTS.register("beast_friends",
            () -> AttachmentType.<Set<ResourceLocation>>builder(() -> new HashSet<>()).serialize(CODEC).copyOnDeath().build());

    /** Called from the mod constructor so the attachment is registered in time. */
    public static void init() {}

    public static void add(Player player, EntityType<?> type) {
        Set<ResourceLocation> updated = new HashSet<>(player.getData(FRIENDS));
        if (!updated.add(BuiltInRegistries.ENTITY_TYPE.getKey(type))) return;
        player.setData(FRIENDS, updated);
        sync(player);
    }

    public static boolean has(Player player, EntityType<?> type) {
        return player.getData(FRIENDS).contains(BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    public static void sync(Player player) {
        if (player instanceof ServerPlayer server && server.connection != null && server.connection.hasChannel(Sync.TYPE)) PacketDistributor.sendToPlayer(server, new Sync(server.getData(FRIENDS)));
    }

    public record Sync(Set<ResourceLocation> friends) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(Veilrealms.id("beast_friends"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = ResourceLocation.STREAM_CODEC.<Set<ResourceLocation>>apply(ByteBufCodecs.collection(HashSet::new)).map(Sync::new, Sync::friends);

        public void receive(Player player) {
            player.setData(FRIENDS, friends);
        }

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }

    /** Client to server: what the rider of a dragon holds down. */
    public record Reins(boolean breath, boolean fast) implements CustomPacketPayload {
        public static final Type<Reins> TYPE = new Type<>(Veilrealms.id("reins"));
        public static final StreamCodec<ByteBuf, Reins> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Reins::breath, ByteBufCodecs.BOOL, Reins::fast, Reins::new);

        public void receive(Player player) {
            if (player.getVehicle() instanceof Drake drake && drake.getControllingPassenger() == player) drake.hold(breath, fast);
        }

        @Override
        public Type<Reins> type() {
            return TYPE;
        }
    }

    private BeastFriends() {}
}
