package com.veilrealms.magic;

import com.veilrealms.Veilrealms;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server to client: something pulls gently at the player. It is added to the speed they have: only their own client knows that
 * speed, and setting it from the server would stop every jump in the air.
 */
public record Push(Vec3 speed) implements CustomPacketPayload {
    public static final Type<Push> TYPE = new Type<>(Veilrealms.id("push"));
    public static final StreamCodec<ByteBuf, Push> CODEC = StreamCodec.composite(ByteBufCodecs.DOUBLE, p -> p.speed.x, ByteBufCodecs.DOUBLE, p -> p.speed.y, ByteBufCodecs.DOUBLE, p -> p.speed.z,
            (x, y, z) -> new Push(new Vec3(x, y, z)));

    public static void at(LivingEntity who, Vec3 speed) {
        if (who instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player, new Push(speed));
        else who.push(speed.x, speed.y, speed.z);
    }

    @Override
    public Type<Push> type() {
        return TYPE;
    }
}