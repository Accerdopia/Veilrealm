package com.veilrealms.entity.boss;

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

/** Remembers, per player, which bosses were beaten. Final bosses use this to decide whether they appear. */
public final class BossProgress {
    private static final Codec<Set<ResourceLocation>> CODEC = ResourceLocation.CODEC.listOf().xmap(HashSet::new, List::copyOf);
    private static final Supplier<AttachmentType<Set<ResourceLocation>>> DEFEATED = Magic.ATTACHMENTS.register("defeated_bosses",
            () -> AttachmentType.<Set<ResourceLocation>>builder(() -> new HashSet<>()).serialize(CODEC).copyOnDeath().build());

    /** Called from the mod constructor so the attachment is registered in time. */
    public static void init() {}

    public static void credit(Player player, EntityType<?> boss) {
        Set<ResourceLocation> updated = new HashSet<>(player.getData(DEFEATED));
        if (!updated.add(BuiltInRegistries.ENTITY_TYPE.getKey(boss))) return;
        player.setData(DEFEATED, updated);
        sync(player);
    }

    public static boolean hasDefeated(Player player, EntityType<?> boss) {
        return player.getData(DEFEATED).contains(BuiltInRegistries.ENTITY_TYPE.getKey(boss));
    }

    /** Tells the player's own game, which needs it for the encyclopedia. */
    public static void sync(Player player) {
        if (player instanceof ServerPlayer server && server.connection != null && server.connection.hasChannel(Sync.TYPE)) PacketDistributor.sendToPlayer(server, new Sync(server.getData(DEFEATED)));
    }

    /** Server to client: the bosses the receiving player has beaten. */
    public record Sync(Set<ResourceLocation> defeated) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(Veilrealms.id("defeated_bosses"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = ResourceLocation.STREAM_CODEC.<Set<ResourceLocation>>apply(ByteBufCodecs.collection(HashSet::new)).map(Sync::new, Sync::defeated);

        public void receive(Player player) {
            player.setData(DEFEATED, defeated);
        }

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }

    private BossProgress() {}
}