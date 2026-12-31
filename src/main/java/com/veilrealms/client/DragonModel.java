package com.veilrealms.client;

import com.veilrealms.entity.boss.BabyDragon;
import com.veilrealms.entity.boss.Dragoon;
import com.veilrealms.entity.boss.RealmBoss;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;

/** Jenivia and the Dragoon: four legs, a two-part neck, a three-part tail, and wings that fold on the ground and beat in the air. */
class DragonModel<T extends Mob> extends HierarchicalModel<T> {
    private final ModelPart root, neck, upperNeck, head, jaw, tail, midTail, endTail, leftWing, leftTip, rightWing, rightTip;
    private final ModelPart[] legs = new ModelPart[4];

    DragonModel(ModelPart root) {
        this.root = root;
        neck = root.getChild("neck");
        upperNeck = neck.getChild("upper_neck");
        head = upperNeck.getChild("head");
        jaw = head.getChild("jaw");
        tail = root.getChild("tail");
        midTail = tail.getChild("mid");
        endTail = midTail.getChild("end");
        leftWing = root.getChild("left_wing");
        leftTip = leftWing.getChild("tip");
        rightWing = root.getChild("right_wing");
        rightTip = rightWing.getChild("tip");
        for (int i = 0; i < 4; i++) legs[i] = root.getChild("leg" + i);
    }

    static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeListBuilder body = CubeListBuilder.create().texOffs(0, 0).addBox(-5, -5, -10, 10, 10, 20);
        for (int i = 0; i < 4; i++) body.texOffs(104, 32).addBox(-0.5F, -8, -8 + i * 5, 1, 3, 2);
        root.addOrReplaceChild("body", body, PartPose.offset(0, 10, 0));

        PartDefinition neck = root.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(0, 32).addBox(-2.5F, -2.5F, -10, 5, 5, 10)
                .texOffs(104, 32).addBox(-0.5F, -5, -4, 1, 3, 2).texOffs(104, 32).addBox(-0.5F, -5, -8, 1, 3, 2), PartPose.offset(0, 8, -8));
        PartDefinition upper = neck.addOrReplaceChild("upper_neck", CubeListBuilder.create().texOffs(30, 32).addBox(-2, -2, -9, 4, 4, 9)
                .texOffs(104, 32).addBox(-0.5F, -4.5F, -4, 1, 3, 2).texOffs(104, 32).addBox(-0.5F, -4.5F, -8, 1, 3, 2), PartPose.offset(0, 0, -9));
        PartDefinition head = upper.addOrReplaceChild("head", CubeListBuilder.create().texOffs(64, 0).addBox(-3.5F, -3, -7, 7, 5, 7)
                .texOffs(64, 12).addBox(-2.5F, -1, -13, 5, 3, 6), PartPose.offset(0, 0, -8));
        head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(88, 12).addBox(-2.5F, 0, -7, 5, 1, 7), PartPose.offset(0, 2, -5.5F));
        head.addOrReplaceChild("left_horn", CubeListBuilder.create().texOffs(96, 0).addBox(-1, -1, 0, 2, 2, 9), PartPose.offsetAndRotation(2.5F, -2.5F, -1, 0.5F, 0.35F, 0));
        head.addOrReplaceChild("right_horn", CubeListBuilder.create().texOffs(96, 0).mirror().addBox(-1, -1, 0, 2, 2, 9), PartPose.offsetAndRotation(-2.5F, -2.5F, -1, 0.5F, -0.35F, 0));

        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 48).addBox(-2.5F, -2.5F, 0, 5, 5, 11)
                .texOffs(104, 32).addBox(-0.5F, -5, 3, 1, 3, 2), PartPose.offset(0, 8, 9));
        PartDefinition mid = tail.addOrReplaceChild("mid", CubeListBuilder.create().texOffs(32, 48).addBox(-1.5F, -1.5F, 0, 3, 3, 11), PartPose.offset(0, 0, 10.5F));
        mid.addOrReplaceChild("end", CubeListBuilder.create().texOffs(60, 48).addBox(-1, -1, 0, 2, 2, 11).texOffs(88, 48).addBox(-4, 0, 8, 8, 0, 6), PartPose.offset(0, 0, 10.5F));

        for (int i = 0; i < 4; i++) root.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(56, 32).addBox(-2, -2, -2.5F, 4, 10, 5)
                .texOffs(78, 32).addBox(-2.5F, 8, -4, 5, 2, 6), PartPose.offset(i % 2 == 0 ? -5.5F : 5.5F, 14, i < 2 ? -6.5F : 7));

        PartDefinition left = root.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(0, 64).addBox(0, -1, -1, 16, 2, 2).texOffs(0, 70).addBox(0, 0, 1, 16, 0, 20), PartPose.offset(4, 6, -6));
        left.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(40, 64).addBox(0, -0.5F, -0.5F, 16, 1, 1).texOffs(0, 92).addBox(0, 0, 0.5F, 16, 0, 20), PartPose.offset(16, 0, 0));
        PartDefinition right = root.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 64).mirror().addBox(-16, -1, -1, 16, 2, 2).texOffs(0, 70).mirror().addBox(-16, 0, 1, 16, 0, 20), PartPose.offset(-4, 6, -6));
        right.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(40, 64).mirror().addBox(-16, -0.5F, -0.5F, 16, 1, 1).texOffs(0, 92).mirror().addBox(-16, 0, 0.5F, 16, 0, 20), PartPose.offset(-16, 0, 0));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(T dragon, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        boolean flapping = dragon instanceof Dragoon storm && storm.isFlapping();
        boolean flying = !dragon.onGround();
        boolean diving = flying && dragon.getDeltaMovement().y < -0.8;
        boolean breathing = dragon instanceof RealmBoss boss && boss.isCasting() && !flying;
        if (dragon instanceof BabyDragon baby) { // a big head on a small body
            head.xScale = head.yScale = head.zScale = 1.7F;
            breathing = baby.isBreathing();
        }
        float breath = Mth.sin(age * 0.07F) * 0.04F;
        float bite = Mth.sin(attackTime * Mth.PI);

        // the neck is an S: up, then level again, so the head looks where the boss looks
        neck.xRot = (diving ? 0.5F : -0.6F) + breath + bite * 0.6F;
        upperNeck.xRot = (diving ? 0 : -0.45F) + breath;
        head.xRot = -neck.xRot - upperNeck.xRot + headPitch * Mth.DEG_TO_RAD;
        neck.yRot = headYaw * Mth.DEG_TO_RAD * 0.4F;
        upperNeck.yRot = headYaw * Mth.DEG_TO_RAD * 0.3F;
        head.yRot = headYaw * Mth.DEG_TO_RAD * 0.3F;
        jaw.xRot = breathing ? 0.6F : 0.06F + bite * 0.6F;

        for (int i = 0; i < 4; i++) legs[i].xRot = flying ? 0.9F : Mth.cos(limbSwing * 0.5F + (i == 0 || i == 3 ? 0 : Mth.PI)) * 0.9F * limbSwingAmount;
        if (dragon instanceof Dragoon && bite > 0) legs[dragon.swingingArm == InteractionHand.MAIN_HAND ? 0 : 1].xRot = -bite * 1.9F;
        tail.xRot = -0.25F + breath;
        midTail.xRot = 0.1F;
        endTail.xRot = 0.15F;
        tail.yRot = Mth.sin(age * 0.06F) * 0.15F;
        midTail.yRot = Mth.sin(age * 0.06F - 0.8F) * 0.2F;
        endTail.yRot = Mth.sin(age * 0.06F - 1.6F) * 0.25F;

        float lift, sweep, tip;
        if (diving) {
            lift = 1.1F;
            sweep = 0.7F;
            tip = 0.2F;
        } else if (flying || flapping) {
            float beat = age * (flapping ? 0.8F : 0.45F);
            lift = 0.25F + Mth.sin(beat) * 0.75F;
            sweep = 0;
            tip = Mth.sin(beat - 1) * 0.5F;
        } else {
            lift = breathing ? 0.9F : 0.6F + breath;
            sweep = 0.35F;
            tip = breathing ? -0.3F : -0.9F;
        }
        leftWing.zRot = -lift;
        leftWing.yRot = -sweep;
        leftTip.zRot = -tip;
        rightWing.zRot = lift;
        rightWing.yRot = sweep;
        rightTip.zRot = tip;
    }
}