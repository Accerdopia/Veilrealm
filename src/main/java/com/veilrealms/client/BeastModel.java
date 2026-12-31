package com.veilrealms.client;

import com.veilrealms.Veilrealms;
import com.veilrealms.entity.wild.Animals;
import com.veilrealms.entity.wild.Beast;
import com.veilrealms.entity.wild.Drake;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** The bodies of all animals and dragons. Their shapes are in assets/veilrealms/beasts, written by tools/GenBeasts.java; how they move is here. */
class BeastModel<T extends Beast> extends HierarchicalModel<T> {
    /** Which part hangs on which, for every body. */
    private static final Map<String, Map<String, String>> PARENTS = new HashMap<>();

    private final ModelPart root;
    private final Map<String, ModelPart> parts = new HashMap<>();
    private final String kind;

    BeastModel(ModelPart root, String kind) {
        this.root = root;
        this.kind = kind;
        parts.put("root", root);
        PARENTS.get(kind).forEach((name, parent) -> parts.put(name, parts.get(parent).getChild(name)));
    }

    static LayerDefinition read(String name) {
        MeshDefinition mesh = new MeshDefinition();
        Map<String, PartDefinition> made = new HashMap<>();
        Map<String, String> parents = new LinkedHashMap<>();
        made.put("root", mesh.getRoot());
        int width = 64, height = 64;
        try (var in = Veilrealms.class.getResourceAsStream("/assets/veilrealms/beasts/" + name + ".txt")) {
            if (in == null) throw new IOException("no body for " + name);
            var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String[] part = null;
            CubeListBuilder cubes = CubeListBuilder.create();
            for (String line = reader.readLine(); ; line = reader.readLine()) {
                String[] a = line == null ? new String[] {"end"} : line.trim().split("\\s+");
                if (part != null && (a[0].equals("part") || a[0].equals("end"))) {
                    made.put(part[1], made.get(part[2]).addOrReplaceChild(part[1], cubes, PartPose.offsetAndRotation(f(part[3]), f(part[4]), f(part[5]), f(part[6]) * Mth.DEG_TO_RAD, f(part[7]) * Mth.DEG_TO_RAD, f(part[8]) * Mth.DEG_TO_RAD)));
                    parents.put(part[1], part[2]);
                    cubes = CubeListBuilder.create();
                }
                switch (a[0]) {
                    case "size" -> {
                        width = Integer.parseInt(a[1]);
                        height = Integer.parseInt(a[2]);
                    }
                    case "part" -> part = a;
                    case "box" -> cubes.texOffs(Integer.parseInt(a[1]), Integer.parseInt(a[2])).addBox(f(a[3]), f(a[4]), f(a[5]), f(a[6]), f(a[7]), f(a[8]), new CubeDeformation(f(a[9])));
                    default -> {}
                }
                if (line == null) break;
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        PARENTS.put(name, parents);
        return LayerDefinition.create(mesh, width, height);
    }

    private static float f(String number) {
        return Float.parseFloat(number);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    // ---------------------------------------------------------------- small helpers
    private boolean has(String name) {
        return parts.containsKey(name);
    }

    /** Turns a part on top of how it was built. Parts that a body does not have are skipped. */
    private void turn(String name, float x, float y, float z) {
        ModelPart p = parts.get(name);
        if (p == null) return;
        p.xRot += x;
        p.yRot += y;
        p.zRot += z;
    }

    /** The same on both sides, mirrored. */
    private void both(String name, float x, float y, float z) {
        turn(name + "_l", x, y, z);
        turn(name + "_r", x, -y, -z);
    }

    private void show(String name, boolean on) {
        if (has(name)) parts.get(name).visible = on;
    }

    private void walk(float swing, float amount, float wide) {
        float a = Mth.cos(swing * 0.6662F) * wide * amount;
        turn("leg0_l", a, 0, 0);
        turn("leg0_r", -a, 0, 0);
        turn("leg1_l", -a, 0, 0);
        turn("leg1_r", a, 0, 0);
        // the lower half bends while the leg comes forward
        float l = Math.max(0, Mth.sin(swing * 0.6662F)) * amount, r = Math.max(0, -Mth.sin(swing * 0.6662F)) * amount;
        turn("shin0_l", l * 0.8F, 0, 0);
        turn("shin0_r", r * 0.8F, 0, 0);
        turn("shin1_l", r * 0.8F, 0, 0);
        turn("shin1_r", l * 0.8F, 0, 0);
    }

    /** Lying down with the legs below the body. */
    private void lie(float down) {
        root.y += down;
        both("leg0", -1.45F, -0.15F, 0);
        both("leg1", -1.35F, -0.25F, 0);
        both("shin0", 0.2F, 0, 0);
        both("shin1", 0.1F, 0, 0);
    }

    private void tail(float age, float speed, float wide) {
        turn("tail", 0, Mth.sin(age * speed) * wide, 0);
        turn("tail2", 0, Mth.sin(age * speed - 0.8F) * wide * 1.2F, 0);
        turn("tail3", 0, Mth.sin(age * speed - 1.6F) * wide * 1.4F, 0);
    }

    // ---------------------------------------------------------------- the movements
    @Override
    public void setupAnim(T beast, float swing, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(p -> {
            p.resetPose();
            p.visible = true;
        });
        float part = Mth.clamp(age - beast.tickCount, 0, 1), air = Mth.lerp(part, beast.airO, beast.air), flap = Mth.lerp(part, beast.flapO, beast.flap);
        float yaw = headYaw * Mth.DEG_TO_RAD, pitch = headPitch * Mth.DEG_TO_RAD, breath = Mth.sin(age * 0.07F) * 0.04F;
        float happy = beast.petted > 0 ? Mth.sin(age * 0.9F) * Math.min(1, (beast.petted - part) / 8F) : 0, trick = beast.trick > 0 ? Mth.sin((beast.trick - part) / 30F * Mth.PI) : 0;
        boolean sits = beast.isInSittingPose();
        amount = Math.min(1, amount);
        show("saddle", beast.isSaddled() || beast instanceof Animals.SkyWhale && beast.isTame());
        if (beast instanceof Drake drake) {
            dragon(drake, swing, amount, age, yaw, pitch, air, flap, breath, happy);
            return;
        }
        turn("head", pitch, yaw, happy * 0.18F);
        both("ear", 0, 0, happy * 0.25F + (Mth.sin(age * 0.11F) > 0.96F ? 0.35F : 0));
        switch (kind) {
            case "mossback" -> {
                walk(swing, amount, 0.8F);
                turn("neck", breath, yaw * 0.3F, 0);
                var turtle = (Animals.Mossback) beast;
                for (String g : new String[] {"garden", "garden_flower", "garden_flower2", "garden_flower3"}) show(g, turtle.hasGarden());
                if (sits) { // legs and head go into the shell
                    root.y += 4;
                    for (String leg : new String[] {"leg0_l", "leg0_r", "leg1_l", "leg1_r"}) show(leg, false);
                    parts.get("neck").z += 3;
                }
            }
            case "magpie", "lunar_owl" -> {
                boolean owl = kind.equals("lunar_owl");
                both("wing", 0, 0, Mth.lerp(air, 1.35F, -0.25F - Mth.sin(flap * (owl ? 1.6F : 2.6F)) * 0.85F));
                turn("body", Mth.lerp(air, breath, owl ? 0.75F : 0.15F), 0, 0);
                turn("head", Mth.lerp(air, 0, owl ? -0.75F : -0.15F), 0, 0);
                both("leg", air * 1.1F, 0, 0);
                show("prize", !beast.getMainHandItem().isEmpty());
                if (owl) turn("head", 0, trick * 2.4F, 0); // all the way around
            }
            case "highland_elk" -> {
                walk(swing, amount, 0.9F);
                turn("neck", 0.05F * Mth.sin(swing * 0.6662F) * amount + breath, yaw * 0.3F, 0);
                turn("tail", 0, Mth.sin(age * 0.2F) * 0.2F, 0);
                if (sits) lie(10);
                else if (!beast.onGround()) {
                    both("leg0", -0.7F, 0, 0);
                    both("shin0", 1.0F, 0, 0);
                    both("leg1", 0.6F, 0, 0);
                }
            }
            case "ember_fox" -> {
                walk(swing, amount, 1.2F);
                tail(age, 0.12F + (happy != 0 ? 0.4F : 0), 0.25F);
                if (sits) {
                    lie(4);
                    turn("tail", 0, 0.9F, 0);
                    turn("tail2", 0, 0.9F, 0);
                }
            }
            case "magma_snail" -> {
                float push = Mth.sin(swing * 0.8F) * amount;
                parts.get("body").zScale = 1 + push * 0.08F;
                turn("neck", (sits ? 0.7F : 0) + breath, yaw * 0.3F, 0);
                both("stalk", Mth.sin(age * 0.08F) * 0.12F, 0, Mth.cos(age * 0.06F) * 0.1F + happy * 0.2F);
                boolean works = ((Animals.MagmaSnail) beast).isWorking();
                show("smoke", works);
                if (works) parts.get("shell").xScale = parts.get("shell").yScale = 1 + Mth.sin(age * 0.6F) * 0.035F;
            }
            case "void_ray" -> {
                float w = flap * 0.45F;
                both("wing", 0, 0, -0.1F - Mth.sin(w) * 0.32F);
                both("tip", 0, 0, -Mth.sin(w - 0.9F) * 0.42F);
                both("tip2", 0, 0, -Mth.sin(w - 1.8F) * 0.5F);
                turn("body", 0, 0, Mth.lerp(part, beast.bankO, beast.bank) * Mth.DEG_TO_RAD);
                tail(age, 0.07F, 0.16F);
            }
            case "blink_gecko" -> {
                float a = Mth.cos(swing * 0.9F) * amount * 0.7F;
                turn("leg0_l", 0, a, 0);
                turn("leg0_r", 0, a, 0);
                turn("leg1_l", 0, -a, 0);
                turn("leg1_r", 0, -a, 0);
                turn("body", 0, a * 0.18F, 0);
                turn("tail", 0, -a * 0.4F + Mth.sin(age * 0.09F) * 0.2F, 0);
                turn("tail2", happy * 0.1F, Mth.sin(age * 0.09F - 1) * 0.2F, 0);
            }
            case "moon_hare" -> {
                float jump = beast.onGround() ? 0 : 1;
                both("leg1", jump * 0.9F, 0, 0);
                both("leg0", -jump * 0.7F, 0, 0);
                both("ear", jump * -0.5F + Mth.sin(age * 0.05F) * 0.08F, 0, 0);
                turn("body", trick * 0.6F, 0, 0); // digging
                if (trick > 0) {
                    turn("leg0_l", Mth.sin(age * 1.4F) * 0.9F, 0, 0);
                    turn("leg0_r", -Mth.sin(age * 1.4F) * 0.9F, 0, 0);
                }
            }
            case "frost_mammoth" -> {
                walk(swing, amount, 0.55F);
                float t = age * 0.05F;
                turn("trunk", Mth.sin(t) * 0.08F - happy * 0.3F, Mth.cos(t * 0.8F) * 0.08F, 0);
                turn("trunk2", Mth.sin(t - 0.7F) * 0.12F, 0, 0);
                turn("trunk3", Mth.sin(t - 1.4F) * 0.18F - Math.abs(happy) * 0.8F, 0, 0);
                both("ear", 0, Mth.sin(age * 0.06F) * 0.12F, 0);
                turn("tail", 0, Mth.sin(age * 0.1F) * 0.25F, 0);
                both("chest", 0, 0, 0);
                show("chest_l", ((Animals.FrostMammoth) beast).hasChest());
                show("chest_r", ((Animals.FrostMammoth) beast).hasChest());
                if (sits) lie(11);
            }
            case "penguin" -> {
                boolean slides = ((Animals.Penguin) beast).isSliding() && amount > 0.25F;
                show("scarf", beast.isTame());
                turn("tail", 0, happy * 0.4F, 0);
                if (slides) {
                    root.xRot = 1.45F;
                    root.y += 21;
                    root.z += -20;
                    turn("head", -1.2F, 0, 0);
                    both("wing", 0, 0, -0.6F);
                } else {
                    float waddle = Mth.sin(swing * 1.1F) * amount;
                    root.zRot = waddle * 0.16F;
                    turn("leg_l", Mth.cos(swing * 1.1F) * amount * 0.8F, 0, 0);
                    turn("leg_r", -Mth.cos(swing * 1.1F) * amount * 0.8F, 0, 0);
                    both("wing", 0, 0, -0.15F - Math.abs(waddle) * 0.35F - Math.abs(happy) * 0.8F - trick * Math.abs(Mth.sin(age * 0.8F)));
                    if (sits) root.y += 1.5F;
                }
            }
            case "cloud_sheep" -> {
                float bob = Mth.sin(age * 0.08F);
                root.y += bob * 1.2F * air;
                both("leg0", 0.25F * air + Mth.sin(age * 0.1F) * 0.18F * air, 0, 0);
                both("leg1", 0.3F * air + Mth.sin(age * 0.1F + 1.5F) * 0.18F * air, 0, 0);
                if (air < 0.5F) walk(swing, amount, 0.9F);
                boolean wool = !((Animals.CloudSheep) beast).isSheared();
                show("wool", wool);
                show("cap", wool);
                turn("tail", 0, happy * 0.6F, 0);
                parts.get("wool").xScale = parts.get("wool").yScale = 1 + bob * 0.02F;
            }
            case "sky_whale" -> {
                float w = flap * 0.28F;
                both("wing", 0, 0, -Mth.sin(w) * 0.32F);
                both("tip", 0, 0, -Mth.sin(w - 0.9F) * 0.35F);
                turn("tail", Mth.sin(w - 1) * 0.12F, 0, 0);
                turn("tail2", Mth.sin(w - 1.8F) * 0.2F, 0, 0);
                turn("body", 0, 0, Mth.lerp(part, beast.bankO, beast.bank) * 0.5F * Mth.DEG_TO_RAD);
                turn("head", -pitch * 0.7F, -yaw * 0.7F, 0); // hardly any neck
                turn("jaw", 0.04F + trick * 0.4F + Math.abs(happy) * 0.2F, 0, 0);
                show("spout", trick > 0.25F);
            }
            case "bounce_toad" -> {
                float jump = beast.onGround() ? 0 : 1;
                parts.get("sac").yScale = parts.get("sac").zScale = 1 + Math.max(0, Mth.sin(age * 0.13F)) * 0.35F;
                both("leg1", jump * 0.9F, 0, 0);
                both("shin", jump * 0.8F, 0, 0);
                both("leg0", -jump * 0.6F, 0, 0);
                turn("body", -jump * 0.15F - trick * 0.12F, 0, 0);
                if (jump == 0) walk(swing, amount, 0.45F);
                if (sits) root.y += 1.5F;
            }
            case "glimmerfly" -> {
                float beat = Mth.sin(age * 1.7F);
                both("wing", 0, 0, -0.35F * air - beat * 0.75F * air);
                both("tip", 0, 0, -0.25F * air - Mth.sin(age * 1.7F - 0.5F) * 0.6F * air);
                root.y += Mth.sin(age * 0.15F) * 1.5F * air;
                parts.get("glow").xScale = parts.get("glow").yScale = 1 + Mth.sin(age * 0.12F) * 0.08F;
            }
            default -> walk(swing, amount, 1);
        }
    }

    private void dragon(Drake d, float swing, float amount, float age, float yaw, float pitch, float air, float flap, float breath, float happy) {
        boolean breathing = d.isBreathing(), tired = d.isExhausted(), sits = d.isInSittingPose();
        float bite = Mth.sin(attackTime * Mth.PI);
        // the neck is an S: up, then level again, so the head looks where the dragon looks
        float n = Mth.lerp(air, tired ? 0.35F : sits ? -0.35F : -0.55F, breathing ? -0.05F : -0.2F) + breath + bite * 0.6F, n2 = Mth.lerp(air, tired ? 0.05F : sits ? -0.2F : -0.4F, -0.1F) + breath;
        turn("neck", n, yaw * 0.4F, 0);
        turn("neck2", n2, yaw * 0.3F, 0);
        turn("head", -n - n2 + (tired ? 0.25F : pitch), yaw * 0.3F, happy * 0.22F);
        turn("jaw", breathing ? 0.65F : 0.05F + bite * 0.6F + (tired ? 0.25F + Mth.sin(age * 0.2F) * 0.1F : 0), 0, 0);
        if (d.getAgeScale() < 0.99F) { // a big head on a small body
            ModelPart head = parts.get("head");
            head.xScale = head.yScale = head.zScale = Mth.lerp(d.getAgeScale(), 1.75F, 1);
        }

        float ground = 1 - air;
        if (sits) lie(8.5F * ground);
        else walk(swing, amount * ground, 0.8F);
        both("leg0", air * 1.0F, 0, 0);
        both("leg1", air * 1.15F, 0, 0);
        both("shin0", air * 0.5F, 0, 0);
        both("shin1", air * 0.4F, 0, 0);

        turn("tail", Mth.lerp(air, -0.22F, 0.02F) + breath, Mth.sin(age * 0.06F) * 0.14F, 0);
        turn("tail2", 0.1F * ground, Mth.sin(age * 0.06F - 0.8F) * 0.2F + (sits ? 0.35F : 0), 0);
        turn("tail3", 0.14F * ground, Mth.sin(age * 0.06F - 1.6F) * 0.24F + (sits ? 0.45F : 0), 0);

        float beat = Mth.sin(flap), late = Mth.sin(flap - 1);
        // folded on the ground: up and back, with the outer half bent down again
        float lift = Mth.lerp(air, tired ? 0.05F : 0.75F + breath, 0.22F + beat * 0.62F), sweep = Mth.lerp(air, tired ? 0.5F : 0.95F, 0.05F), tip = Mth.lerp(air, tired ? -0.05F : -1.35F, late * 0.5F);
        both("wing", 0, -sweep, -lift);
        both("tip", 0, Mth.lerp(air, -0.5F, 0), -tip);
        both("wing2", 0, -sweep, -Mth.lerp(air, 0.45F, 0.12F - late * 0.5F));
        both("tip2", 0, Mth.lerp(air, -0.4F, 0), Mth.lerp(air, 1.1F, -Mth.sin(flap - 2) * 0.45F));

        turn("orbit", 0, age * 0.05F, 0);
        both("whisker", 0, Mth.sin(age * 0.09F) * 0.15F, Mth.sin(age * 0.07F) * 0.12F);
        both("ear", 0, 0, happy * 0.2F);
        both("vine", Mth.sin(age * 0.08F) * 0.12F, 0, 0);
        both("plume0", 0, 0, Mth.sin(age * 0.06F) * 0.06F);
    }
}