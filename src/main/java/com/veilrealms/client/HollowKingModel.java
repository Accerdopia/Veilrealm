package com.veilrealms.client;

import com.veilrealms.entity.HollowKing;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Humanoid with a spiked crown, pauldrons and a cape. Raises both arms while casting. */
public class HollowKingModel extends HumanoidModel<HollowKing> {
    private final ModelPart cape;

    public HollowKingModel(ModelPart root) {
        super(root);
        this.cape = body.getChild("cape");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot();
        CubeListBuilder crown = CubeListBuilder.create().texOffs(64, 24).addBox(-4.5F, -10.0F, -4.5F, 9, 3, 9);
        for (int[] spike : new int[][] {{-4, -4}, {-1, -4}, {2, -4}, {-4, 2}, {-1, 2}, {2, 2}}) {
            crown.texOffs(100, 24).addBox(spike[0], spike[1] == -4 && spike[0] == -1 ? -14.0F : -13.0F, spike[1], 2, 4, 2);
        }
        root.getChild("head").addOrReplaceChild("crown", crown, PartPose.ZERO);
        root.getChild("right_arm").addOrReplaceChild("right_pauldron", CubeListBuilder.create().texOffs(64, 40).addBox(-4.5F, -4.0F, -3.0F, 6, 5, 6), PartPose.ZERO);
        root.getChild("left_arm").addOrReplaceChild("left_pauldron", CubeListBuilder.create().texOffs(64, 40).mirror().addBox(-1.5F, -4.0F, -3.0F, 6, 5, 6), PartPose.ZERO);
        root.getChild("body").addOrReplaceChild("cape", CubeListBuilder.create().texOffs(64, 0).addBox(-7.0F, 0.0F, 0.0F, 14, 22, 1), PartPose.offset(0, 0, 2.2F));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(HollowKing king, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        super.setupAnim(king, limbSwing, limbSwingAmount, age, headYaw, headPitch);
        cape.xRot = 0.08F + limbSwingAmount * 0.5F + Mth.sin(age * 0.06F) * 0.03F;
        if (king.isCasting()) {
            float shake = Mth.sin(age * 0.6F) * 0.06F;
            rightArm.xRot = -2.6F + shake;
            leftArm.xRot = -2.6F - shake;
            rightArm.zRot = 0.35F;
            leftArm.zRot = -0.35F;
        }
    }
}