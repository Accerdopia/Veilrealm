package com.veilrealms.map;

import com.veilrealms.Veilrealms;
import com.veilrealms.item.VeilMapItem;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tells whoever carries a Veil Map which places of this mod are near. Only land that is loaded counts: the map helps to look around, finding a lair is the work of the realm's key. */
@EventBusSubscriber(modid = Veilrealms.MODID)
public final class MapMarks {
    private static final int REACH = 10, EVERY = 40;

    /** A structure, by its name, and its middle. Not exact while the chunk it starts in is not loaded. */
    public record Mark(String place, int x, int z, boolean exact) {
        static final StreamCodec<ByteBuf, Mark> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Mark::place, ByteBufCodecs.VAR_INT, Mark::x, ByteBufCodecs.VAR_INT, Mark::z, ByteBufCodecs.BOOL, Mark::exact, Mark::new);
    }

    /** What the server told this game last. Only the client reads it. */
    public static volatile Sync latest = new Sync(Level.OVERWORLD, List.of());

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && (player.tickCount + player.getId()) % EVERY == 0 && VeilMapItem.carries(player)) send(player);
    }

    public static void send(ServerPlayer player) {
        if (player.connection != null && player.connection.hasChannel(Sync.TYPE)) PacketDistributor.sendToPlayer(player, new Sync(player.level().dimension(), near(player.serverLevel(), player.blockPosition())));
    }

    public static List<Mark> near(ServerLevel level, BlockPos at) {
        var names = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ChunkPos middle = new ChunkPos(at);
        Set<String> seen = new HashSet<>();
        List<Mark> marks = new ArrayList<>();
        for (int x = middle.x - REACH; x <= middle.x + REACH; x++) for (int z = middle.z - REACH; z <= middle.z + REACH; z++) {
            var chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            for (var e : chunk.getAllReferences().entrySet()) {
                var name = names.getKey(e.getKey());
                if (name == null || !name.getNamespace().equals(Veilrealms.MODID)) continue;
                for (long from : e.getValue()) {
                    if (!seen.add(name.getPath() + from)) continue;
                    ChunkPos start = new ChunkPos(from);
                    var home = level.getChunkSource().getChunk(start.x, start.z, ChunkStatus.STRUCTURE_STARTS, false);
                    var built = home == null ? null : home.getStartForStructure(e.getKey());
                    // the first piece is the boss's own hall, the others are the fortress around it
                    BlockPos center = built != null && built.isValid() ? built.getPieces().get(0).getBoundingBox().getCenter() : start.getMiddleBlockPosition(0);
                    marks.add(new Mark(name.getPath(), center.getX(), center.getZ(), built != null && built.isValid()));
                }
            }
        }
        return marks;
    }

    public record Sync(ResourceKey<Level> dimension, List<Mark> marks) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(Veilrealms.id("map_marks"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(ResourceKey.streamCodec(Registries.DIMENSION), Sync::dimension, Mark.CODEC.apply(ByteBufCodecs.list()), Sync::marks, Sync::new);

        public void receive(Player player) {
            latest = this;
        }

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }

    private MapMarks() {}
}
