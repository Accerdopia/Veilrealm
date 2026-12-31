package com.veilrealms.magic;

import com.veilrealms.Veilrealms;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server to client: a spell was cast, struck, or rose to a new rank. The client draws the light of it (client/SpellFx),
 * the richer the higher the rank. Only for the eyes: nothing depends on it.
 *
 * @param code   kind, spell and rank in one number
 * @param caster entity id
 * @param from   where the caster stood
 * @param marks  what the spell reached: ends of lances, victims of the lightning, the middle of a cloud
 */
public record SpellShow(int code, int caster, Vec3 from, Vec3 look, List<Vec3> marks) implements CustomPacketPayload {
    public static final int CAST = 0, STRIKE = 1, RISE = 2;
    private static final int RANKS = 10, KINDS = 3, MOST = 32;
    private static final double SEEN = 72;
    public static final Type<SpellShow> TYPE = new Type<>(Veilrealms.id("spell_show"));
    private static final StreamCodec<ByteBuf, Vec3> PLACE = StreamCodec.composite(ByteBufCodecs.DOUBLE, v -> v.x, ByteBufCodecs.DOUBLE, v -> v.y, ByteBufCodecs.DOUBLE, v -> v.z, Vec3::new);
    public static final StreamCodec<ByteBuf, SpellShow> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SpellShow::code, ByteBufCodecs.VAR_INT, SpellShow::caster,
            PLACE, SpellShow::from, PLACE, SpellShow::look, PLACE.apply(ByteBufCodecs.list(MOST)), SpellShow::marks, SpellShow::new);

    public static SpellShow of(int kind, Spell spell, Mastery rank, int caster, Vec3 from, Vec3 look, List<Vec3> marks) {
        return new SpellShow((spell.ordinal() * RANKS + rank.ordinal()) * KINDS + kind, caster, from, look, List.copyOf(marks.size() > MOST ? marks.subList(0, MOST) : marks));
    }

    public int kind() {
        return code % KINDS;
    }

    public Mastery rank() {
        return Mastery.values()[Math.min(code / KINDS % RANKS, Mastery.values().length - 1)];
    }

    public Spell spell() {
        return Spell.values()[Math.min(code / KINDS / RANKS, Spell.values().length - 1)];
    }

    public void send(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (player.connection != null && player.position().distanceTo(from) < SEEN && player.connection.hasChannel(TYPE)) PacketDistributor.sendToPlayer(player, this);
        }
    }

    @Override
    public Type<SpellShow> type() {
        return TYPE;
    }
}