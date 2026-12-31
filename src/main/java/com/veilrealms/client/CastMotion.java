package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.magic.SpellShow;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * How a player moves while casting. Up to Expert one arm does it; a Master uses both, a Grandmaster turns with the spell, and a
 * Sorcerer Supreme rises into the air. Only the picture moves: the player stands where they stood.
 */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
public final class CastMotion {
    private enum Move { THRUST, DASH, SPREAD, SLAM, CALL }

    private record Cast(Move move, int rank, int start) {
        /** Ticks since it began, and how long it goes on. */
        float age(float partial) {
            return SpellFx.clock() - start + partial;
        }

        int length() {
            return 9 + rank * 5;
        }

        /** 1 while it goes on, soft at both ends. */
        float weight(float partial) {
            float age = age(partial);
            return Mth.clamp(Math.min(age / 2, (length() - age) / 5), 0, 1);
        }
    }

    private static final Map<Integer, Cast> CASTS = new HashMap<>();
    private static float shake;
    private static int shaken;

    static void begin(SpellShow show, int clock) {
        int rank = show.rank().ordinal();
        CASTS.values().removeIf(c -> clock - c.start > 60);
        if (show.kind() == SpellShow.STRIKE) {
            shake(show.from(), rank * 0.35F, clock);
            return;
        }
        Move move = show.kind() == SpellShow.RISE ? Move.SPREAD : switch (show.spell()) {
            case MOON_BOLT, GLACIAL_LANCE -> Move.THRUST;
            case SHADOW_STEP -> Move.DASH;
            case LUNAR_WARD, GALE_LEAP, LIFE_BLOOM -> Move.SPREAD;
            case FROST_NOVA, SPORE_BURST -> Move.SLAM;
            case CHAIN_LIGHTNING -> Move.CALL;
        };
        CASTS.put(show.caster(), new Cast(move, show.kind() == SpellShow.RISE ? 5 : rank, clock));
        if (rank >= 3 && (move == Move.SLAM || move == Move.CALL)) shake(show.from(), (rank - 2) * 0.55F, clock + 5);
    }

    /** The ground trembles for whoever is near. */
    private static void shake(Vec3 at, float strength, int when) {
        var player = Minecraft.getInstance().player;
        if (player == null || strength <= 0) return;
        shake = strength * (float) Mth.clamp(1 - player.position().distanceTo(at) / 28, 0, 1);
        shaken = when;
    }

    /** Called by the mixin after the game has posed the model. */
    public static void pose(LivingEntity player, PlayerModel<?> model) {
        Cast cast = CASTS.get(player.getId());
        if (cast == null) return;
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), w = cast.weight(partial), age = cast.age(partial);
        if (w <= 0) return;
        boolean both = cast.rank >= 3;
        float t = Mth.clamp(age / (both ? 6 : 3), 0, 1), hit = Arcane.ease(t), look = model.head.xRot, wave = Mth.sin(age * 0.45F) * 0.08F;
        switch (cast.move) {
            case THRUST -> { // drawn back to the hip, then both palms forward
                float x = Mth.lerp(hit, both ? 0.7F : -0.4F, -1.55F + look);
                turn(model.rightArm, w, x, Mth.lerp(hit, 0.5F, both ? -0.28F : -0.05F), both ? 0.1F : 0);
                if (both) {
                    turn(model.leftArm, w, x, Mth.lerp(hit, -0.5F, 0.28F), -0.1F);
                    model.body.xRot = Mth.lerp(w, model.body.xRot, Mth.lerp(hit, -0.18F, 0.16F));
                    turn(model.rightLeg, w * 0.8F, 0.45F, 0.1F, 0.08F);
                    turn(model.leftLeg, w * 0.8F, -0.35F, -0.1F, -0.08F);
                }
            }
            case DASH -> { // low and fast, the arms behind
                turn(model.rightArm, w, 1.25F, 0.2F, 0.35F);
                if (both) turn(model.leftArm, w, Mth.lerp(hit, -1.9F, 1.25F), -0.2F, -0.35F);
                model.body.xRot = Mth.lerp(w, model.body.xRot, both ? 0.5F : 0.25F);
            }
            case SPREAD -> { // the arms open like wings
                float up = Mth.lerp(hit, 0.35F, both ? 1.95F : 1.35F) + wave;
                turn(model.rightArm, w, -0.25F, 0, up);
                if (both) turn(model.leftArm, w, -0.25F, 0, -up);
                if (both) model.head.xRot = model.hat.xRot = Mth.lerp(w * 0.7F, look, -0.5F);
                if (cast.rank == 5) { // hanging in the air
                    turn(model.rightLeg, w, 0.3F + wave, 0, 0.06F);
                    turn(model.leftLeg, w, 0.08F - wave, 0, -0.06F);
                }
            }
            case SLAM -> { // high above the head, then down
                float down = Arcane.ease((age - (both ? 4 : 1)) / 3), x = Mth.lerp(down, -2.95F, -0.55F);
                turn(model.rightArm, w, x, -0.15F, 0.1F);
                if (both) {
                    turn(model.leftArm, w, x, 0.15F, -0.1F);
                    model.body.xRot = Mth.lerp(w, model.body.xRot, Mth.lerp(down, -0.2F, 0.42F));
                    turn(model.rightLeg, w * down, -0.9F, 0, 0.1F);
                    turn(model.leftLeg, w * down, 0.75F, 0, -0.1F);
                }
            }
            case CALL -> { // one hand calls the sky, the other throws what comes
                float down = Arcane.ease((age - (both ? 5 : 2)) / 3);
                turn(model.rightArm, w, Mth.lerp(down, -3.05F, -1.5F + look), 0, 0.12F);
                if (both) turn(model.leftArm, w, Mth.lerp(down, -0.4F, -2.7F), 0, Mth.lerp(down, -1.2F, -0.35F));
            }
        }
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);
        model.rightPants.copyFrom(model.rightLeg);
        model.jacket.copyFrom(model.body);
        model.hat.copyFrom(model.head);
    }

    private static void turn(ModelPart part, float weight, float x, float y, float z) {
        part.xRot = Mth.lerp(weight, part.xRot, x);
        part.yRot = Mth.lerp(weight, part.yRot, y);
        part.zRot = Mth.lerp(weight, part.zRot, z);
    }

    @SubscribeEvent
    static void onPlayer(RenderPlayerEvent.Pre event) {
        Cast cast = CASTS.get(event.getEntity().getId());
        if (cast == null || cast.rank < 4) return;
        float partial = event.getPartialTick(), w = cast.weight(partial), age = cast.age(partial);
        if (w <= 0) return;
        PoseStack pose = event.getPoseStack();
        if (cast.rank == 5) pose.translate(0, (0.75 + Math.sin(age * 0.16) * 0.12) * w, 0);
        else pose.translate(0, 0.55 * Math.sin(Mth.clamp(age / 9, 0, 1) * Math.PI), 0);
        // one full turn, and it ends where it began
        if (cast.move != Move.DASH) pose.mulPose(Axis.YP.rotationDegrees(360 * smooth(age / (cast.rank == 5 ? 12 : 8))));
        else pose.mulPose(Axis.YP.rotationDegrees(720 * smooth(age / 10)));
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** The own hand, seen by its owner. */
    @SubscribeEvent
    static void onHand(RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        Cast cast = player == null || event.getHand() != InteractionHand.MAIN_HAND ? null : CASTS.get(player.getId());
        if (cast == null) return;
        float partial = event.getPartialTick(), w = cast.weight(partial), age = cast.age(partial), power = 0.6F + cast.rank * 0.12F;
        if (w <= 0) return;
        float hit = Arcane.ease(age / (cast.rank >= 3 ? 6 : 3));
        PoseStack pose = event.getPoseStack();
        switch (cast.move) {
            case THRUST -> {
                pose.translate(-0.18 * w * hit, 0.10 * w * hit, Mth.lerp(hit, 0.35, -0.45) * w * power);
                pose.mulPose(Axis.XP.rotationDegrees(-22 * w * hit));
            }
            case DASH -> {
                pose.translate(0.25 * w, -0.15 * w, 0.35 * w * power);
                pose.mulPose(Axis.ZP.rotationDegrees(-35 * w));
            }
            case SPREAD -> {
                pose.translate(0.22 * w * hit, 0.24 * w * hit, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(-28 * w * hit * power));
            }
            case SLAM, CALL -> {
                float down = Arcane.ease((age - (cast.rank >= 3 ? 4 : 1)) / 3);
                pose.translate(0, Mth.lerp(down, 0.4, -0.12) * w * power, -0.1 * w);
                pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(down, 45, -55) * w * power));
            }
        }
    }

    @SubscribeEvent
    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        float age = SpellFx.clock() - shaken + (float) event.getPartialTick(), s = shake * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        if (s <= 0 || age < 0 || age > 14) return;
        float now = s * (1 - age / 14) * (1 - age / 14);
        event.setPitch(event.getPitch() + Mth.sin(age * 2.7F) * now);
        event.setYaw(event.getYaw() + Mth.sin(age * 3.3F + 1) * now * 0.7F);
        event.setRoll(event.getRoll() + Mth.sin(age * 2.1F + 2) * now * 1.2F);
    }

    @SubscribeEvent
    static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        CASTS.clear();
        shake = 0;
    }

    private CastMotion() {}
}