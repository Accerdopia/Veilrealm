package com.veilrealms.client;

import static com.veilrealms.client.Arcane.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.astra.Astra;
import com.veilrealms.entity.astra.AstralEcho;
import com.veilrealms.entity.astra.AstralObject;
import com.veilrealms.entity.astra.Elysara;
import com.veilrealms.entity.astra.Skill;
import com.veilrealms.entity.astra.Witch;
import com.veilrealms.registry.ModEntities;
import java.util.List;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Astra, her afterimages, the Four Witches, and the things of their fights. */
final class AstraClient {
    private static final int GOLD = 0xFFDF9A, VIOLET = 0xB48CFF, BLUE = 0x9FC8FF, WHITE = 0xFFFFFF;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final ModelLayerLocation ASTRA = new ModelLayerLocation(Veilrealms.id("astra"), "main");
    private static final ModelLayerLocation[] WITCHES = new ModelLayerLocation[4];

    static {
        for (Witch.Order o : Witch.Order.values()) WITCHES[o.ordinal()] = new ModelLayerLocation(Veilrealms.id(name(o)), "main");
    }

    private static String name(Witch.Order order) {
        return order.name().toLowerCase(java.util.Locale.ROOT);
    }

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ASTRA, AstraClient::astra);
        for (Witch.Order o : Witch.Order.values()) event.registerLayerDefinition(WITCHES[o.ordinal()], () -> witch(o));
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ASTRA.get(), AstraRenderer::new);
        event.registerEntityRenderer(ModEntities.ASTRAL_ECHO.get(), EchoRenderer::new);
        event.registerEntityRenderer(ModEntities.ASTRAL_OBJECT.get(), ObjectRenderer::new);
        event.registerEntityRenderer(ModEntities.VELGRIA.get(), c -> new WitchRenderer<>(c, Witch.Order.VELGRIA, 1.32F));
        event.registerEntityRenderer(ModEntities.RAVENNA.get(), c -> new WitchRenderer<>(c, Witch.Order.RAVENNA, 1.18F));
        event.registerEntityRenderer(ModEntities.ELYSARA.get(), c -> new WitchRenderer<>(c, Witch.Order.ELYSARA, 1.14F));
        event.registerEntityRenderer(ModEntities.SERAPHINE.get(), c -> new WitchRenderer<>(c, Witch.Order.SERAPHINE, 1.14F));
    }

    // ---------------------------------------------------------------- bodies
    private static CubeListBuilder cube(int u, int v, float x, float y, float z, float w, float h, float d) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
    }

    private static LayerDefinition astra() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot(), body = root.getChild("body"), head = root.getChild("head");
        noLegs(root);
        PartDefinition robe = body.addOrReplaceChild("robe", cube(64, 16, -5, 0, -3, 10, 8, 6), PartPose.offset(0, 11, 0));
        robe.addOrReplaceChild("hem", cube(64, 32, -7, 0, -5, 14, 7, 10), PartPose.offset(0, 7, 0));
        head.addOrReplaceChild("hair", cube(64, 0, -4.5F, 0, 0, 9, 14, 2), PartPose.offset(0, -5, 3));
        head.addOrReplaceChild("crown", cube(0, 48, -4.5F, -9, -4.5F, 9, 3, 9), PartPose.ZERO);
        body.addOrReplaceChild("collar", cube(0, 32, -5, -2.5F, -1.5F, 10, 5, 5), PartPose.rotation(0.25F, 0, 0));
        root.getChild("right_arm").addOrReplaceChild("pad", cube(96, 0, -4.5F, -3, -2.5F, 5, 3, 5), PartPose.rotation(0, 0, -0.25F));
        root.getChild("left_arm").addOrReplaceChild("pad", CubeListBuilder.create().texOffs(96, 0).mirror().addBox(-0.5F, -3, -2.5F, 5, 3, 5), PartPose.rotation(0, 0, 0.25F));
        return LayerDefinition.create(mesh, 128, 64);
    }

    private static void noLegs(PartDefinition root) {
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12, 0));
    }

    /** Four silhouettes: a wall, a beast, a hat, a veil. */
    private static LayerDefinition witch(Witch.Order order) {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot(), body = root.getChild("body"), head = root.getChild("head"), right = root.getChild("right_arm"), left = root.getChild("left_arm");
        if (order != Witch.Order.ELYSARA) body.addOrReplaceChild("cape", cube(64, 96, -6, 0, 0, 12, order == Witch.Order.RAVENNA ? 17 : 20, 1), PartPose.offset(0, 0, 2.6F));
        switch (order) {
            case VELGRIA -> {
                body.addOrReplaceChild("breast", cube(0, 96, -4.5F, 0, -3, 9, 7, 6), PartPose.ZERO);
                body.addOrReplaceChild("robe", cube(64, 16, -5, 0, -3, 10, 6, 6), PartPose.offset(0, 10, 0));
                right.addOrReplaceChild("pad", cube(0, 64, -5, -4.5F, -4, 7, 6, 8), PartPose.rotation(0, 0, -0.12F));
                left.addOrReplaceChild("pad", CubeListBuilder.create().texOffs(0, 64).mirror().addBox(-2, -4.5F, -4, 7, 6, 8), PartPose.rotation(0, 0, 0.12F));
                head.addOrReplaceChild("crest", cube(96, 64, -1, -13, -5, 2, 5, 10), PartPose.ZERO);
                left.addOrReplaceChild("shield", cube(32, 64, 3, -4, -7, 2, 18, 12), PartPose.ZERO);
                PartDefinition mace = right.addOrReplaceChild("weapon", cube(64, 64, -0.5F, -15, -0.5F, 1, 18, 1), PartPose.offsetAndRotation(-1, 9, 0, 1.45F, 0, 0));
                mace.addOrReplaceChild("top", cube(72, 64, -2.5F, -20, -2.5F, 5, 5, 5), PartPose.ZERO);
            }
            case RAVENNA -> {
                body.addOrReplaceChild("robe", cube(64, 16, -4.5F, 0, -2.5F, 9, 7, 5), PartPose.offset(0, 10, 0));
                for (int s = -1; s <= 1; s += 2) {
                    PartDefinition horn = head.addOrReplaceChild(s < 0 ? "horn_r" : "horn_l", cube(0, 64, -1, -5, -1, 2, 5, 2), PartPose.offsetAndRotation(s * 3.4F, -7, 0, -0.35F, 0, s * 0.75F));
                    horn.addOrReplaceChild("tip", cube(8, 64, -0.75F, -4, -0.75F, 1.5F, 4, 1.5F), PartPose.offsetAndRotation(0, -4.6F, 0, -0.25F, 0, s * -0.75F));
                }
                right.addOrReplaceChild("pad", cube(0, 96, -4, -3.5F, -3, 5, 4, 6), PartPose.rotation(0, 0, -0.35F));
                PartDefinition sword = right.addOrReplaceChild("weapon", cube(16, 64, -0.5F, -30, -2.5F, 1, 26, 5), PartPose.offsetAndRotation(-1, 9, 0, 1.5F, 0, 0));
                sword.addOrReplaceChild("guard", cube(32, 64, -1, -4, -5.5F, 2, 2, 11), PartPose.ZERO);
                sword.addOrReplaceChild("grip", cube(32, 80, -0.5F, -2, -0.5F, 1, 7, 1), PartPose.ZERO);
            }
            case ELYSARA -> {
                noLegs(root);
                body.addOrReplaceChild("robe", cube(64, 16, -5, 0, -3, 10, 8, 6), PartPose.offset(0, 11, 0)).addOrReplaceChild("hem", cube(64, 40, -6.5F, 0, -4.5F, 13, 6, 9), PartPose.offset(0, 7, 0));
                PartDefinition hat = head.addOrReplaceChild("brim", cube(0, 64, -8, -1, -8, 16, 1, 16), PartPose.offsetAndRotation(0, -7, 0, -0.12F, 0, 0.06F));
                PartDefinition one = hat.addOrReplaceChild("one", cube(64, 64, -4.5F, -4, -4.5F, 9, 4, 9), PartPose.offset(0, -1, 0));
                PartDefinition two = one.addOrReplaceChild("two", cube(64, 80, -3, -4, -3, 6, 4, 6), PartPose.offsetAndRotation(0, -3.6F, 0, -0.25F, 0, 0.1F));
                two.addOrReplaceChild("three", cube(100, 64, -1.5F, -5, -1.5F, 3, 5, 3), PartPose.offsetAndRotation(0, -3.4F, 0, -0.5F, 0, 0.15F));
                right.addOrReplaceChild("sleeve", cube(64, 96, -4, 5, -3, 6, 6, 6), PartPose.ZERO);
                left.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(64, 96).mirror().addBox(-2, 5, -3, 6, 6, 6), PartPose.ZERO);
                for (int i = 0; i < 3; i++) body.addOrReplaceChild("book" + i, cube(0, 96, -2.5F, -3.5F, -1, 5, 7, 2), PartPose.ZERO);
            }
            case SERAPHINE -> {
                noLegs(root);
                body.addOrReplaceChild("robe", cube(64, 16, -5, 0, -3, 10, 8, 6), PartPose.offset(0, 11, 0)).addOrReplaceChild("hem", cube(64, 40, -6.5F, 0, -4.5F, 13, 6, 9), PartPose.offset(0, 7, 0));
                head.addOrReplaceChild("veil", cube(0, 64, -5, 0, 0, 10, 18, 1), PartPose.offset(0, -8.3F, 4.2F));
                right.addOrReplaceChild("sleeve", cube(64, 64, -4, 4, -3, 6, 7, 6), PartPose.ZERO);
                left.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(64, 64).mirror().addBox(-2, 4, -3, 6, 7, 6), PartPose.ZERO);
                right.addOrReplaceChild("weapon", cube(32, 64, -0.5F, -20, -0.5F, 1, 28, 1), PartPose.offsetAndRotation(-1, 9, -1, 0.9F, 0, 0));
            }
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** She floats: her robe trails behind her, and her hands speak. */
    static class AstraModel<T extends Mob> extends HumanoidModel<T> {
        private final ModelPart robe, hem, hair;

        AstraModel(ModelPart root) {
            super(root, RenderType::entityTranslucent);
            robe = body.getChild("robe");
            hem = robe.getChild("hem");
            hair = head.getChild("hair");
        }

        @Override
        public void setupAnim(T mob, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(mob, limbSwing, 0, age, headYaw, headPitch);
            float wave = Mth.sin(age * 0.07F), drift = Math.min(1, limbSwingAmount);
            robe.xRot = 0.08F + drift * 0.35F + wave * 0.04F;
            hem.xRot = 0.10F + drift * 0.35F + Mth.sin(age * 0.07F - 0.8F) * 0.07F;
            hair.xRot = 0.10F + drift * 0.4F + wave * 0.05F - head.xRot * 0.5F;
            rightArm.xRot = -0.25F + wave * 0.06F;
            leftArm.xRot = -0.25F - wave * 0.06F;
            rightArm.zRot = 0.42F + wave * 0.05F;
            leftArm.zRot = -0.42F - wave * 0.05F;
            if (!(mob instanceof Astra astra)) return;
            float part = age - mob.tickCount;
            Skill great = astra.greatSkill();
            if (mob.isDeadOrDying()) arms(-0.4F, 1.35F);
            else if (great == Skill.ABSOLUTE_ZERO) { // both hands to the sky, and when they fall, so does the light
                float fall = Mth.clamp((astra.sinceGreat(part) - 142) / 8, 0, 1);
                arms(Mth.lerp(fall, -2.95F, -0.3F), 0.25F);
            } else if (great == Skill.STILLNESS || great == Skill.FINAL_EQUATION) arms(-0.55F, 0.12F);
            else if (great != null) arms(-2.65F + wave * 0.08F, 0.45F);
            else if (astra.sinceSkill(part) < 24) {
                float t = astra.sinceSkill(part) / 24, up = Mth.sin(t * Mth.PI);
                boolean right = astra.skill() == null || astra.skill().ordinal() % 2 == 0;
                ModelPart arm = right ? rightArm : leftArm;
                arm.xRot = Mth.lerp(up, arm.xRot, -1.75F);
                arm.zRot = Mth.lerp(up, arm.zRot, right ? -0.2F : 0.2F);
            }
        }

        private void arms(float x, float z) {
            rightArm.xRot = leftArm.xRot = x;
            rightArm.zRot = z;
            leftArm.zRot = -z;
        }
    }

    static class WitchModel<T extends Witch> extends HumanoidModel<T> {
        private final Witch.Order order;
        private final ModelPart body;

        WitchModel(ModelPart root, Witch.Order order) {
            super(root, RenderType::entityCutoutNoCull);
            this.order = order;
            this.body = root.getChild("body");
        }

        @Override
        public void setupAnim(T witch, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(witch, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            float wave = Mth.sin(age * 0.08F), run = Math.min(1, limbSwingAmount);
            if (body.hasChild("robe")) body.getChild("robe").xRot = 0.04F + run * 0.25F + wave * 0.03F;
            if (body.hasChild("cape")) body.getChild("cape").xRot = 0.10F + run * 0.9F + wave * 0.04F;
            boolean rite = witch.has(Witch.Ward.CHANNEL) || witch.isCasting();
            switch (order) {
                case VELGRIA -> {
                    leftArm.xRot = witch.has(Witch.Ward.WALL) ? -1.45F : -0.55F + leftArm.xRot * 0.2F;
                    leftArm.yRot = witch.has(Witch.Ward.WALL) ? 0.5F : 0.35F;
                    if (attackTime <= 0) rightArm.xRot = rightArm.xRot * 0.4F - 0.15F;
                }
                case RAVENNA -> {
                    body.xRot = 0.16F + run * 0.2F;
                    if (attackTime <= 0) {
                        rightArm.xRot = 0.35F + wave * 0.05F;
                        rightArm.zRot = 0.35F;
                    }
                }
                case ELYSARA -> {
                    rightArm.xRot = -1.25F + wave * 0.15F;
                    leftArm.xRot = -0.9F - wave * 0.15F;
                    rightArm.zRot = 0.25F;
                    leftArm.zRot = -0.45F;
                    for (int i = 0; i < 3; i++) {
                        ModelPart book = body.getChild("book" + i);
                        float t = age * 0.05F + i * Mth.TWO_PI / 3;
                        book.setPos(Mth.cos(t) * 14, 2 + Mth.sin(age * 0.09F + i * 2) * 2.5F, Mth.sin(t) * 14);
                        book.yRot = -t + Mth.HALF_PI;
                        book.xRot = 0.25F;
                    }
                }
                case SERAPHINE -> {
                    leftArm.xRot = -0.75F + wave * 0.08F;
                    leftArm.zRot = -0.3F;
                    rightArm.xRot = -0.9F + wave * 0.04F;
                    head.getChild("veil").xRot = 0.12F + run * 0.4F - head.xRot * 0.6F;
                }
            }
            if (!rite) return;
            leftArm.xRot = rightArm.xRot = -2.6F + wave * 0.1F;
            rightArm.zRot = 0.35F;
            leftArm.zRot = -0.35F;
        }
    }

    // ---------------------------------------------------------------- Astra
    /** Halo and wings, which only the real one wears in gold; those of a fake turn the other way. */
    private static void splendour(Arcane a, Mob who, Vec3 at, float partial, boolean grand, boolean real, float strength) {
        float age = who.tickCount + partial, yaw = Mth.rotLerp(partial, who.yBodyRotO, who.yBodyRot) * Mth.DEG_TO_RAD, turn = (real ? 1 : -1) * age * 0.035F;
        Vec3 front = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), side = front.cross(UP);
        int gold = real ? GOLD : 0xDCD3BC, seed = who.getId() & 31;
        Vec3 head = at.add(0, 2.72, 0).subtract(front.scale(0.5));
        float r = grand ? 1.35F : 1;
        a.plane(SIGIL, grand ? 5 : 4, 0, seed, head, side.scale(r), UP.scale(r), gold, strength);
        int rays = grand ? 16 : 10;
        for (int i = 0; i < rays; i++) {
            double t = turn + i * Mth.TWO_PI / rays;
            Vec3 dir = side.scale(Math.cos(t)).add(UP.scale(Math.sin(t)));
            a.blade(CRYSTAL, 0, 7, head.add(dir.scale(r * 1.02)), dir, dir.cross(front), i % 2 == 0 ? 0.5F * r : 0.28F * r, 0.07F, gold, strength);
        }
        a.glow(head, 2.2F * r, gold, 0.4F * strength);
        // wings of light
        Vec3 back = at.add(0, 2.05, 0).subtract(front.scale(0.38));
        int pairs = grand ? 3 : 2;
        for (int pair = 0; pair < pairs; pair++) for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 7; i++) {
            float flap = Mth.sin(age * 0.07F - i * 0.25F + pair) * 0.10F, lift = 0.95F - pair * 0.75F - i * 0.17F + flap;
            Vec3 dir = side.scale(s * Mth.cos(lift)).add(UP.scale(Mth.sin(lift))).subtract(front.scale(0.22 + i * 0.02)).normalize();
            float length = (grand ? 2.9F : 2.1F) * (1 - pair * 0.18F) * (1 - Math.abs(i - 2) * 0.09F);
            int color = pair == 0 ? i % 2 == 0 ? VIOLET : 0xD9C4FF : pair == 1 ? BLUE : gold;
            a.blade(FEATHER | (grand && real ? PRISM : 0), 0, seed + i, back.add(dir.scale(0.12)), dir, dir.cross(front).normalize(), length, 0.26F, color, 0.85F * strength);
        }
        for (int i = 0; i < (grand ? 16 : 9); i++) { // little stars that follow her
            double t = age * 0.03 + i * 2.4, y = (i * 0.37 + age * 0.008) % 1;
            a.spark(at.add(Math.cos(t) * (0.9 + i % 3 * 0.35), y * 3.2, Math.sin(t) * (0.9 + i % 3 * 0.35)), 0.24F, i, i % 3 == 0 ? gold : i % 3 == 1 ? VIOLET : BLUE, (float) Math.sin(y * Math.PI) * strength);
        }
        a.flat(SIGIL, grand ? 5 : 3, 0, seed, at.add(0, -0.25, 0), 1.5F * r, 0, grand ? gold : VIOLET, 0.45F * strength);
    }

    private static final Block[] DEBRIS = {Blocks.OBSIDIAN, Blocks.QUARTZ_BLOCK, Blocks.GOLD_BLOCK, Blocks.AMETHYST_BLOCK, Blocks.BLACKSTONE, Blocks.CRYING_OBSIDIAN};

    static class AstraRenderer extends MobRenderer<Astra, AstraModel<Astra>> {
        static final ResourceLocation TEXTURE = Veilrealms.id("textures/entity/astra.png");
        private final BlockRenderDispatcher blocks;

        AstraRenderer(EntityRendererProvider.Context c) {
            super(c, new AstraModel<>(c.bakeLayer(ASTRA)), 0.6F);
            addLayer(new ClientSetup.GlowLayer<>(this, "astra_eyes"));
            blocks = c.getBlockRenderDispatcher();
        }

        @Override
        protected void scale(Astra astra, PoseStack pose, float partial) {
            float size = astra.isTrueForm() ? 1.68F : 1.5F;
            if (astra.isDeadOrDying()) size *= Math.max(0, 1 - Mth.square((astra.deathTime + partial) / 70));
            pose.scale(size, size, size);
        }

        @Override
        protected float getFlipDegrees(Astra astra) {
            return 0;
        }

        /** Her light fills the whole arena, so she is drawn even when nobody looks at her. */
        @Override
        public boolean shouldRender(Astra astra, Frustum frustum, double x, double y, double z) {
            return astra.greatSkill() != null || astra.scene() != Astra.Scene.NONE || super.shouldRender(astra, frustum, x, y, z);
        }

        @Override
        public void render(Astra astra, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
            super.render(astra, yaw, partial, pose, buffer, LightTexture.FULL_BRIGHT);
            Vec3 at = astra.getPosition(partial), middle = Vec3.atBottomCenterOf(astra.space());
            Arcane a = new Arcane(pose, buffer, at);
            float age = astra.tickCount + partial;
            if (astra.isDeadOrDying()) {
                dying(a, at, astra.deathTime + partial, age);
                return;
            }
            splendour(a, astra, at, partial, astra.isTrueForm(), true, 1);
            if (astra.scene() == Astra.Scene.SPACE || astra.scene() == Astra.Scene.EMPTY) a.flat(GALAXY, 0, 0, 3, middle.add(0, 0.03, 0), Astra.RADIUS, 0, VIOLET, 0.55F);
            for (int i = 0; i < astra.barrier(); i++) {
                a.board(ORB, HEXES, i * 11, at.add(0, 1.6, 0), 2.5F + i * 0.45F, 0, i == 0 ? GOLD : i == 1 ? BLUE : VIOLET, 0.75F);
            }
            for (Witch.Order o : Witch.Order.values()) if (astra.hasPillar(o)) {
                double t = age * 0.04 + o.ordinal() * Math.PI / 2;
                Vec3 star = at.add(Math.cos(t) * 1.7, 1.7 + Math.sin(age * 0.06 + o.ordinal()) * 0.3, Math.sin(t) * 1.7);
                a.board(ORB, PLASMA, o.ordinal() * 9, star, 0.3F, 0, o.color, 1);
                a.glow(star, 0.8F, o.color, 0.6F);
            }
            if (astra.isWeak()) {
                for (int i = 0; i < 5; i++) a.strip(BOLT, i * 9, at.add(Math.sin(i * 2.1 + age) * 0.9, 0.3 + i * 0.6, Math.cos(i * 2.1 + age) * 0.9), at.add(Math.cos(i * 1.7 - age) * 0.9, 0.6 + i * 0.55, Math.sin(i * 1.7 - age) * 0.9), 0.35F, 0xFF6A8A, 0.9F);
                a.flat(Arcane.WAVE, 0, age % 20 / 20, 4, at.add(0, 0.05, 0), 3, 0, 0x7CFFB0, 1 - age % 20 / 20);
            }
            field(a, astra, middle, age);
            Skill great = astra.greatSkill();
            if (great != null) great(astra, great, astra.sinceGreat(partial), a, at, middle, age, pose, buffer);
        }

        /** The burning edge of the fifth phase. */
        private static void field(Arcane a, Astra astra, Vec3 middle, float age) {
            if (astra.stage() != 5) return;
            float r = astra.field();
            a.tube(AURORA, 40, 5, middle, r + 0.4F, r + 1.4F, 5, 0xFF6A2A, 0.9F);
            for (int i = 0; i < 30; i++) {
                double t = i * Mth.TWO_PI / 30 + age * 0.003;
                a.upright(FIRE, 0, i * 7, middle.add(Math.cos(t) * (r + 1), -0.1, Math.sin(t) * (r + 1)), UP, 2.2F + i % 3 * 0.8F, 1.2F, 0xFF7A22, 0.9F);
            }
        }

        private void great(Astra astra, Skill great, float t, Arcane a, Vec3 at, Vec3 middle, float age, PoseStack pose, MultiBufferSource buffer) {
            Vec3 heart = at.add(0, 1.7, 0);
            switch (great) {
                case ASTRAL_OVERFLOW -> {
                    float open = Mth.clamp(t / 34, 0, 1);
                    boolean on = t >= 34;
                    int arms = astra.overflowArms();
                    double turn = Astra.overflowTurn(t);
                    for (int i = 0; i < arms; i++) {
                        double w = turn + i * Mth.TWO_PI / arms;
                        Vec3 from = middle.add(0, 0.9, 0), to = from.add(Math.cos(w) * Astra.RADIUS, 0, Math.sin(w) * Astra.RADIUS);
                        if (on) {
                            a.strip(BEAM, i * 9, from, to, 2.2F, i % 2 == 0 ? BLUE : VIOLET, 1);
                            a.strip(BEAM, i * 9 + 4, from, to, 1.1F, GOLD, 0.9F);
                        }
                        a.lane(LANE, open, middle.add(0, 0.08, 0), middle.add(Math.cos(w) * Astra.RADIUS, 0.08, Math.sin(w) * Astra.RADIUS), 0.95F, on ? VIOLET : BLUE, on ? 0.5F : 1);
                    }
                    a.board(ORB, COSMOS, 3, heart, 1.5F + open, 0, BLUE, 0.8F);
                }
                case CELESTIAL_JUDGMENT -> {
                    float drawn = ease(t / 60);
                    a.board(RAYS, 0, 5, heart, 5 * drawn, 0, GOLD, 0.8F);
                    for (int i = 0; i < 6; i++) { // light climbs from her hands to the circle
                        double w = i * 1.047 + age * 0.03;
                        a.strip(STREAM, i * 9, heart, middle.add(Math.cos(w) * 12, 17, Math.sin(w) * 12), 0.3F, GOLD, drawn);
                    }
                    a.flat(SIGIL, 4, 0, 9, middle.add(0, 17.4, 0), 12 * drawn, 0, WHITE, drawn);
                    a.flat(RAYS, 0, 0, 9, middle.add(0, 16.6, 0), 20 * drawn, 0, GOLD, drawn);
                }
                case ETERNAL_ECLIPSE -> {
                    float full = Mth.clamp(t / 120, 0, 1);
                    a.board(ORB, ECLIPSE, 3, heart, 2.5F + 7 * full, 0, 0x9A5CFF, 1);
                    converge(a, heart, 14, 16, t, 0x9A5CFF, full);
                }
                case GENESIS -> {
                    if (t > 60) return;
                    float grow = t / 60;
                    a.board(ORB, SUN, 3, heart, 1.5F + 9 * grow * grow, 0, 0xFFF0C8, 1);
                    a.board(RAYS, 0, 7, heart, 6 + 26 * grow, 0, 0xFFF6DC, 1);
                    a.glow(heart, 4 + 22 * grow, WHITE, grow);
                }
                case OMNIVERSAL_COLLAPSE -> collapse(a, heart, middle, t, age, pose, buffer, at);
                case ABSOLUTE_ZERO -> zero(a, heart, middle, t, age);
                case STAR_ALIGNMENT, FINAL_EQUATION -> {
                    boolean stars = great == Skill.STAR_ALIGNMENT;
                    a.board(ORB, BUBBLE, 3, heart, 2.6F, 0, stars ? BLUE : GOLD, 0.7F);
                    a.flat(SIGIL, 5, 0, 5, middle.add(0, 0.06, 0), stars ? 14.5F : 10.5F, 0, stars ? 0x5C8CFF : 0xD9B45A, 0.35F);
                }
                default -> {}
            }
        }

        private static void converge(Arcane a, Vec3 to, int count, double far, float t, int color, float strength) {
            for (int i = 0; i < count; i++) {
                double y = (i + 0.5) / count * 2 - 1, flat = Math.sqrt(1 - y * y), w = i * 2.39996;
                Vec3 dir = new Vec3(Math.cos(w) * flat, y * 0.7 + 0.25, Math.sin(w) * flat);
                float p = (t * 0.03F + i * 0.618F) % 1;
                double r = far * (1 - p);
                a.strip(STREAM, i * 7, to.add(dir.scale(r)), to.add(dir.scale(r + 4 * (1 - p) + 0.5)), 0.28F, color, strength * Math.min(1, p * 4));
            }
        }

        private void collapse(Arcane a, Vec3 heart, Vec3 middle, float t, float age, PoseStack pose, MultiBufferSource buffer, Vec3 at) {
            if (t > 25 && t < 300) {
                float pull = Mth.clamp((t - 230) / 70, 0, 1);
                pose.pushPose();
                pose.translate(middle.x - at.x, middle.y - at.y, middle.z - at.z);
                for (int i = 0; i < 90; i++) { // everything that stood here
                    double w = i * 2.39996 + t * (0.002 + pull * 0.03), r = Math.sqrt((i + 0.5) / 90) * 25 * (1 - pull * pull * 0.95);
                    double rise = Math.max(0, t - 28 - i % 9 * 3) * (0.05 + i % 5 * 0.012), y = Mth.lerp(pull * pull, Math.min(rise, 5 + i % 13), heart.y - middle.y);
                    if (rise <= 0) continue;
                    float size = (0.45F + i % 7 * 0.22F) * (1 - pull * 0.6F);
                    pose.pushPose();
                    pose.translate(Math.cos(w) * r, y, Math.sin(w) * r);
                    pose.mulPose(Axis.YP.rotationDegrees(t * (1 + i % 3) + i * 40));
                    pose.mulPose(Axis.XP.rotationDegrees(t * (0.7F + i % 4 * 0.4F) + i * 70));
                    pose.scale(size, size, size);
                    pose.translate(-0.5, -0.5, -0.5);
                    blocks.renderSingleBlock(DEBRIS[i % DEBRIS.length].defaultBlockState(), pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                }
                pose.popPose();
            }
            if (t > 60 && t < 300) {
                float full = Mth.clamp((t - 90) / 210, 0, 1);
                a.board(HOLE, 0, 3, heart, 3 + 15 * full * full, 0.2F, 0xC07BFF, 1);
                converge(a, heart, 26, 26, t, VIOLET, 0.5F + full * 0.5F);
                converge(a, heart, 14, 22, t + 9, GOLD, full);
                for (int i = 0; i < 7; i++) a.strip(BOLT, i * 11, heart, middle.add(Math.cos(i * 0.9 + (int) (age / 4)) * 20, 14, Math.sin(i * 0.9 + (int) (age / 4)) * 20), 0.9F, i % 2 == 0 ? 0xE07BFF : BLUE, full);
            }
            if (t >= 300) {
                float p = Mth.clamp((t - 300) / 30, 0, 1);
                a.board(ORB, SUN, 3, heart, 4 + 40 * ease(p), 0, 0xC9A0FF, 1 - p);
                a.board(RAYS, 0, 3, heart, 50, 0, WHITE, 1 - p);
            }
        }

        private static void zero(Arcane a, Vec3 heart, Vec3 middle, float t, float age) {
            float open = ease(t / 60), left = 1 - Mth.clamp((t - 150) / 40, 0, 1);
            Vec3 sun = heart.add(0, 7.5, 0);
            a.board(RAYS, 0, 3, sun, 26 * open, 0, GOLD, 0.9F * left);
            a.board(ORB, SUN, 3, sun, 9.5F * open, 0, 0xFFC95A, left);
            for (int i = 0; i < 3; i++) { // its orbits
                double w = age * 0.012 * (i % 2 == 0 ? 1 : -1) + i * 1.05, lean = 0.5 + i * 0.45;
                Vec3 side = new Vec3(Math.cos(w), 0, Math.sin(w)), up = new Vec3(-Math.sin(w) * Math.cos(lean), Math.sin(lean), Math.cos(w) * Math.cos(lean));
                float r = (8 + i * 2.4F) * open;
                a.plane(SIGIL, i == 1 ? 5 : 4, 0, 5 + i, sun, side.scale(r), up.scale(r), GOLD, left);
            }
            a.flat(SIGIL, 4, 0, 11, middle.add(0, 18, 0), 24 * open, 0, GOLD, 0.8F * left);
            if (t > 20 && t < 150) converge(a, heart, 40, 26, t, GOLD, 0.9F);
        }

        private static void dying(Arcane a, Vec3 at, float t, float age) {
            float p = Mth.clamp(t / 70, 0, 1);
            Vec3 heart = at.add(0, 1.7, 0);
            a.board(RAYS, 0, 3, heart, 4 + 22 * p, 0, GOLD, 1);
            a.board(ORB, SUN, 3, heart, 1.2F + 3.4F * Mth.sin(p * Mth.PI), 0, 0xFFE9B8, 1);
            a.strip(BEAM, 3, heart.subtract(0, 3, 0), heart.add(0, 60, 0), 1 + 3 * p, GOLD, 1);
            a.glow(heart, 3 + 9 * p, WHITE, p);
            for (int i = 0; i < 70; i++) { // she becomes stars again
                double y = (i + 0.5) / 70 * 2 - 1, flat = Math.sqrt(1 - y * y), w = i * 2.39996 + age * 0.01, r = 14 * p * (0.4 + i % 5 * 0.2);
                a.spark(heart.add(Math.cos(w) * flat * r, y * r + p * p * 6, Math.sin(w) * flat * r), 0.5F, i, i % 3 == 0 ? GOLD : i % 3 == 1 ? VIOLET : BLUE, 1 - p * 0.5F);
            }
        }

        @Override
        public ResourceLocation getTextureLocation(Astra astra) {
            return TEXTURE;
        }
    }

    static class EchoRenderer extends MobRenderer<AstralEcho, AstraModel<AstralEcho>> {
        private static final ResourceLocation GHOST = Veilrealms.id("textures/entity/astral_echo.png");

        EchoRenderer(EntityRendererProvider.Context c) {
            super(c, new AstraModel<>(c.bakeLayer(ASTRA)), 0.4F);
        }

        @Override
        protected void scale(AstralEcho echo, PoseStack pose, float partial) {
            float size = echo.isTrueForm() ? 1.68F : 1.5F;
            pose.scale(size, size, size);
        }

        @Override
        public void render(AstralEcho echo, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
            super.render(echo, yaw, partial, pose, buffer, LightTexture.FULL_BRIGHT);
            Vec3 at = echo.getPosition(partial);
            splendour(new Arcane(pose, buffer, at), echo, at, partial, echo.isTrueForm(), false, echo.pretends() ? 1 : 0.45F);
        }

        @Override
        public ResourceLocation getTextureLocation(AstralEcho echo) {
            return echo.pretends() ? AstraRenderer.TEXTURE : GHOST;
        }
    }

    // ---------------------------------------------------------------- the witches
    static class WitchRenderer<T extends Witch> extends BossRenderers.BossRenderer<T, WitchModel<T>> {
        private final Witch.Order order;

        WitchRenderer(EntityRendererProvider.Context c, Witch.Order order, float scale) {
            super(c, new WitchModel<>(c.bakeLayer(WITCHES[order.ordinal()]), order), name(order), scale, 0.6F);
            this.order = order;
        }

        @Override
        public boolean shouldRender(T witch, Frustum frustum, double x, double y, double z) {
            return witch.has(Witch.Ward.DOMINION) || witch.has(Witch.Ward.MOON) || super.shouldRender(witch, frustum, x, y, z);
        }

        @Override
        public void render(T witch, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
            super.render(witch, yaw, partial, pose, buffer, light);
            if (witch.isDeadOrDying()) return;
            Vec3 at = witch.getPosition(partial), heart = at.add(0, witch.getBbHeight() * 0.55, 0);
            Arcane a = new Arcane(pose, buffer, at);
            float age = witch.tickCount + partial, body = Mth.rotLerp(partial, witch.yBodyRotO, witch.yBodyRot) * Mth.DEG_TO_RAD;
            Vec3 front = new Vec3(-Mth.sin(body), 0, Mth.cos(body)), side = front.cross(UP);
            switch (order) {
                case VELGRIA -> a.flat(SIGIL, 2, 0, 3, at.add(0, 0.05, 0), 1.3F, 0, order.color, 0.5F);
                case RAVENNA -> {
                    for (int i = 0; i < 5; i++) a.upright(FIRE, 0, i * 9, at.add(Math.cos(i * 1.26 + age * 0.02) * 0.55, 0, Math.sin(i * 1.26 + age * 0.02) * 0.55), UP, 0.7F + i % 2 * 0.3F, 0.35F, order.color, 0.5F);
                }
                case ELYSARA -> {
                    a.flat(SIGIL, 3, 0, 5, at.add(0, 0.05, 0), 1.5F, 0, order.color, 0.5F);
                    for (int i = 0; i < 3; i++) {
                        double t = age * 0.07 + i * 2.094;
                        a.board(ORB, PLASMA, i * 9, at.add(Math.cos(t) * 1.1, 2.5 + Math.sin(age * 0.1 + i) * 0.2, Math.sin(t) * 1.1), 0.16F, 0, i == 0 ? 0xFF7A3A : i == 1 ? 0x9FE4FF : 0xFFE27A, 1);
                    }
                }
                case SERAPHINE -> {
                    Vec3 head = at.add(0, 2.25, 0).subtract(front.scale(0.3));
                    a.plane(SIGIL, 1, 0, 3, head, side.scale(0.62), UP.scale(0.62), order.color, 1);
                    Vec3 back = at.add(0, 1.6, 0).subtract(front.scale(0.3));
                    for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 6; i++) {
                        float lift = 0.8F - i * 0.24F + Mth.sin(age * 0.08F - i * 0.3F) * 0.1F;
                        Vec3 dir = side.scale(s * Mth.cos(lift)).add(UP.scale(Mth.sin(lift))).subtract(front.scale(0.25)).normalize();
                        a.blade(FEATHER, 0, i, back, dir, dir.cross(front).normalize(), 1.5F - Math.abs(i - 2) * 0.12F, 0.2F, 0xFFF2CC, 0.85F);
                    }
                }
            }
            wards(witch, a, at, heart, front, side, age);
        }

        private void wards(T witch, Arcane a, Vec3 at, Vec3 heart, Vec3 front, Vec3 side, float age) {
            int steel = Witch.Order.VELGRIA.color, light = Witch.Order.SERAPHINE.color, red = Witch.Order.RAVENNA.color;
            if (order == Witch.Order.VELGRIA && witch.has(Witch.Ward.DOMINION)) {
                a.board(ORB, HEXES, 3, at.add(0, 0.6, 0), 6.2F, 0, steel, 0.65F);
                a.flat(SIGIL, 4, 0, 3, at.add(0, 0.06, 0), 6.2F, 0, steel, 0.55F);
                a.wall(at, 6, 0.6F, steel, 0.8F);
            }
            if (witch.has(Witch.Ward.WALL)) {
                Vec3 wall = at.add(front.scale(2.2)).add(0, 1.6, 0);
                a.plane(SIGIL, 4, 0, 7, wall, side.scale(2.5), UP.scale(2.5), steel, 1);
                a.plane(ORB, HEXES, 0, 7, wall.add(front.scale(0.1)), side.scale(2.7), UP.scale(2.1), steel, 0.9F);
            }
            if (witch.has(Witch.Ward.REFLECT)) for (int i = 0; i < 6; i++) {
                double t = i * 1.047 - age * 0.12;
                Vec3 out = new Vec3(Math.cos(t), 0, Math.sin(t));
                a.gate(SIGIL, CURSE, i, heart.add(out.scale(1.25)), out, 0.42F, 0xFF6A9A, 0.95F);
            }
            if (witch.has(Witch.Ward.FORTRESS)) {
                a.board(ORB, HEXES, 9, heart, 1.9F, 0, steel, 0.8F);
                a.tube(AURORA, 8, 9, at, 1.6F, 1.8F, 3, steel, 0.6F);
            }
            if (witch.has(Witch.Ward.AEGIS)) {
                a.board(ORB, HEXES, 5, heart, 2.1F, 0, 0xFFD257, 1);
                a.board(RAYS, 0, 5, heart, 3.4F, 0, 0xFFD257, 0.8F);
            }
            if (witch.has(Witch.Ward.SACRED)) a.board(ORB, BUBBLE, 5, heart, 1.8F, 0, light, 0.95F);
            if (witch.has(Witch.Ward.BENEDICTION)) {
                a.strip(BEAM, 3, at.add(0, 14, 0), at, 1.1F, light, 0.55F);
                a.flat(SIGIL, 5, 0, 3, at.add(0, 0.07, 0), 2, 0, light, 0.6F);
            }
            if (witch.has(Witch.Ward.BLESSED)) for (int i = 0; i < 8; i++) {
                double p = (age * 0.02 + i * 0.125) % 1, t = i * 2.4 + p * 3;
                a.board(PETAL, 0, i, at.add(Math.cos(t) * 0.9, p * 2.8, Math.sin(t) * 0.9), 0.16F, (float) t, light, (float) Math.sin(p * Math.PI));
            }
            if (witch.has(Witch.Ward.FRENZY)) for (int i = 0; i < 6; i++) a.upright(FIRE, 0, i * 7 + 3, at.add(Math.cos(i * 1.05 - age * 0.05) * 0.6, 0.1, Math.sin(i * 1.05 - age * 0.05) * 0.6), UP, 1.9F, 0.45F, red, 0.6F);
            if (witch.has(Witch.Ward.OVERDRIVE)) {
                for (int i = 0; i < 4; i++) a.strip(BOLT, i * 13, heart.add(Math.cos(i * 1.6) * 1.2, -0.9, Math.sin(i * 1.6) * 1.2), heart.add(-Math.cos(i * 1.6) * 1.1, 1, Math.sin(i * 2.6) * 1.1), 0.45F, red, 1);
                a.glow(heart, 2.4F, red, 0.7F);
            }
            if (witch.has(Witch.Ward.MOON)) {
                Vec3 moon = at.add(front.scale(-9)).add(0, 17, 0);
                a.board(ORB, MOON, 3, moon, 5.5F, 0, 0xFF2A35, 1);
                a.glow(moon, 15, 0xFF2A35, 0.5F);
                a.flat(GLOW, 0, 0, 0, at.add(0, 0.06, 0), 14, 0, 0xFF2A35, 0.35F);
            }
            if (witch.has(Witch.Ward.CHANNEL)) {
                a.strip(BEAM, 5, at, at.add(0, 40, 0), 1.6F, light, 1);
                a.board(RAYS, 0, 5, heart, 4, 0, light, 0.9F);
                a.flat(SIGIL, 3, 0, 1, at.add(0, 3.2, 0), 1.9F, 0, light, 0.6F);
            }
        }
    }

    // ---------------------------------------------------------------- what can be touched
    static class ObjectRenderer extends EntityRenderer<AstralObject> {
        private static final int[] RUNES = {0xFF7A7A, 0x7AC8FF, 0xFFE07A, 0xC58CFF}, POWERS = {0xFF6A4A, 0x7AE8FF, 0xFF8CC8, 0xFFD257, 0xB48CFF}, FIELDS = {0xFF5A4A, 0x5A9CFF, 0xFFD257, 0xB04CFF};

        ObjectRenderer(EntityRendererProvider.Context c) {
            super(c);
        }

        @Override
        public void render(AstralObject o, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
            Vec3 at = o.getPosition(partial), foot = at.add(0, 0.07, 0);
            Arcane a = new Arcane(pose, buffer, at);
            float age = o.tickCount + partial, open = ease(age / 12);
            int n = o.number(), seed = o.getId() * 13 & 127;
            boolean lit = o.state() != AstralObject.DARK;
            switch (o.kind()) {
                case DEVICE -> {
                    int color = o.state() == AstralObject.WRONG ? 0xFF4A4A : o.state() == AstralObject.RIGHT ? 0x8CFFB8 : lit ? 0xFFF0B0 : 0x3E66B8;
                    Vec3 star = at.add(0, 1.2 + Math.sin(age * 0.06 + n) * 0.1, 0);
                    a.flat(SIGIL, 3, 0, n * 9, foot, 1.5F * open, 0, color, 1);
                    a.wall(foot, 1.45F * open, lit ? 2.4F : 0.7F, color, lit ? 1 : 0.8F);
                    a.board(ORB, lit ? SUN : COSMOS, seed, star, lit ? 1.25F : 0.55F, 0, color, 1);
                    a.spark(star, lit ? 2.4F : 1.1F, seed, lit ? WHITE : color, 1);
                    if (lit) a.strip(BEAM, seed, foot, foot.add(0, 26, 0), 0.9F, color, 0.8F);
                    if (o.state() != AstralObject.RIGHT) return;
                    for (AstralObject other : near(o, 26)) if (other.getId() > o.getId() && other.state() == AstralObject.RIGHT) a.strip(BEAM, seed, star, other.position().add(0, 1.2, 0), 0.35F, 0xBFFFD8, 0.9F);
                }
                case RUNE -> {
                    int color = o.state() == AstralObject.WRONG ? 0xFF3030 : RUNES[n % 4];
                    Vec3 stone = at.add(0, 0.2 + Math.sin(age * 0.05 + n) * 0.08, 0);
                    a.crystal(lit ? PRISM : 0, 20 + n * 7, stone, UP, 2.2F, 0.5F, color, lit ? 1 : 0.55F);
                    a.flat(SIGIL, n % 4 == 3 ? 7 : n % 4, 0, n * 11, foot, 1.5F * open, 0, color, lit ? 1 : 0.5F);
                    if (!lit) return;
                    a.glow(at.add(0, 1.3, 0), 2.6F, color, 1);
                    a.board(RAYS, 0, seed, at.add(0, 1.3, 0), 3, 0, color, 1);
                    a.strip(BEAM, seed, foot, foot.add(0, 24, 0), 1.1F, color, 1);
                }
                case FRAGMENT -> {
                    int color = POWERS[n % 5];
                    Vec3 p = at.add(0, 0.7 + Math.sin(age * 0.1) * 0.15, 0);
                    a.strip(BEAM, seed, foot, foot.add(0, 9, 0), 0.4F, color, 0.7F);
                    a.crystal(0, seed, p.subtract(0, 0.35, 0), UP, 0.8F, 0.2F, color, 1);
                    a.spark(p, 1.3F, seed, color, 1);
                    a.glow(p, 1.2F, color, 0.8F);
                    a.flat(SIGIL, 0, 0, seed, foot, 0.9F, 0, color, 0.9F);
                }
                case FIELD -> {
                    int color = FIELDS[n % 4];
                    a.flat(SIGIL, 4, 0, n * 9, foot, 5.7F * open, 0, color, 0.45F);
                    a.flat(GLOW, 0, 0, 0, foot, 7, 0, color, 0.45F);
                    a.wall(foot, 5.6F * open, 0.6F, color, 0.7F);
                    Vec3 star = at.add(0, 5 + Math.sin(age * 0.05 + n) * 0.3, 0);
                    a.board(ORB, SUN, seed, star, 2.6F * open, 0, color, 1);
                    a.strip(BEAM, seed, star, foot, 0.5F, color, 0.5F);
                }
                case CHAIN -> {
                    a.flat(SIGIL, 2, 0, seed, foot, 1.5F, 0, GOLD, 1);
                    a.board(ORB, PLASMA, seed, at.add(0, 0.5, 0), 0.6F, 0, GOLD, 1);
                    Entity victim = o.link();
                    if (victim == null) return;
                    Vec3 from = at.add(0, 0.5, 0), to = victim.getPosition(partial).add(0, victim.getBbHeight() * 0.5, 0), way = to.subtract(from);
                    int links = Math.max(3, (int) (way.length() * 2.6));
                    Vec3 dir = way.normalize(), side = side(dir), up = side.cross(dir).normalize();
                    a.strip(BEAM, seed, from, to, 0.22F, GOLD, 0.6F);
                    for (int i = 0; i < links; i++) { // one link flat, the next one upright
                        Vec3 p = from.add(way.scale((i + 0.5) / links)).add(0, -Math.sin((i + 0.5) / links * Math.PI) * 0.25, 0), wide = i % 2 == 0 ? side : up;
                        a.plane(SIGIL, 0, 0, i, p, wide.scale(0.17), dir.scale(0.27), GOLD, 1);
                    }
                    a.flat(SIGIL, 1, 0, seed, to.add(0, -0.2, 0), 0.8F, 0, GOLD, 0.9F);
                }
                case GOAL -> {
                    a.gate(RIFT, 1, seed, at.add(0, 1.8, 0), new Vec3(1, 0, 0), 2, GOLD, 1);
                    a.gate(SIGIL, 5, seed, at.add(-0.1, 1.8, 0), new Vec3(1, 0, 0), 2.7F, GOLD, 1);
                    a.board(RAYS, 0, seed, at.add(0.1, 1.8, 0), 5, 0, GOLD, 0.8F);
                    a.strip(BEAM, seed, foot, foot.add(0, 30, 0), 1.6F, GOLD, 0.8F);
                }
                case NODE -> {
                    int color = 0x8A6CFF;
                    float whole = 1 - o.state() * 0.25F;
                    Vec3 p = at.add(0, 0.9, 0);
                    a.flat(SIGIL, 3, 0, seed, foot, 1.3F * open, 0, color, whole);
                    a.board(SIGIL, 1, seed, p, 0.75F * open, age * 0.03F, 0xC9B4FF, whole);
                    a.board(ORB, PLASMA, seed, p, 0.35F, 0, color, whole);
                    List<AstralObject> all = near(o, Elysara.REACH);
                    if (all.size() < 2) return;
                    for (AstralObject other : all) if (other.getId() > o.getId()) {
                        a.strip(BEAM, seed, p, other.position().add(0, 0.9, 0), 0.4F, color, 0.9F);
                        a.lane(LANE, 1, foot, other.position().add(0, 0.07, 0), 0.5F, color, 0.6F);
                    }
                }
            }
        }

        private static List<AstralObject> near(AstralObject o, double far) {
            return o.level().getEntitiesOfClass(AstralObject.class, o.getBoundingBox().inflate(far), e -> e != o && e.kind() == o.kind() && e.distanceTo(o) < far);
        }

        @Override
        public ResourceLocation getTextureLocation(AstralObject o) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    private AstraClient() {}
}