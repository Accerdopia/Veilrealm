package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.HollowKing;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class HollowKingRenderer extends HumanoidMobRenderer<HollowKing, HollowKingModel> {
    private static final ResourceLocation TEXTURE = Veilrealms.id("textures/entity/hollow_king.png");

    public HollowKingRenderer(EntityRendererProvider.Context context) {
        super(context, new HollowKingModel(context.bakeLayer(ClientSetup.KING)), 0.9F);
        addLayer(new ClientSetup.GlowLayer<>(this, "hollow_king_eyes"));
    }

    @Override
    protected void scale(HollowKing king, PoseStack pose, float partialTick) {
        pose.scale(1.65F, 1.65F, 1.65F);
    }

    @Override
    public ResourceLocation getTextureLocation(HollowKing king) {
        return TEXTURE;
    }
}