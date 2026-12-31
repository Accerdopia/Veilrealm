package com.veilrealms.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.veilrealms.Veilrealms;
import java.io.IOException;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/**
 * Draws magic: surfaces that the shader (shaders/core/arcane.fsh) fills with moving light. Used by the player's spells, by every
 * boss and by the particles, so that all of it looks alike. All places are in the world.
 */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class Arcane {
    // The numbers are those in the shader
    static final int GLOW = 1, SPARK = 2, BEAM = 3, BOLT = 4, ORB = 5, SIGIL = 6, GALAXY = 7, HOLE = 8, FIRE = 9, SMOKE = 10, PETAL = 11, WAVE = 12, AURORA = 13, CRYSTAL = 14, RIFT = 15, WIND = 16,
            FEATHER = 17, CRACK = 18, SECTOR = 19, LANE = 20, POOL = 21, WHIRL = 22, CRESCENT = 23, TILE = 24, STARDUST = 25, FLAKE = 26, RAYS = 27, SWORD = 28, STREAM = 29, SKY = 30, DOTS = 31, WALL = 32, PIXEL = 33;
    /** Add to a style: its colour runs through the rainbow. */
    static final int PRISM = 64;
    /** Variants of {@link #ORB}. */
    static final int BUBBLE = 0, HEXES = 1, PLASMA = 2, MOON = 3, ECLIPSE = 4, COSMOS = 5, SUN = 6, ICE = 7, VENOM = 8, COLD = 9;
    /** Variants of {@link #SIGIL}; 0 to 5 are the ranks of the spells. */
    static final int DANGER = 6, FROST = 7, CURSE = 8;

    private static ShaderInstance shader;

    @SubscribeEvent
    static void onShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), Veilrealms.id("arcane"), DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP), loaded -> shader = loaded);
    }

    private static final class Type extends RenderType {
        static final RenderType MAGIC = create("veilrealms_arcane", DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 65536, false, false, CompositeState.builder()
                .setShaderState(new ShaderStateShard(() -> shader))
                .setTransparencyState(new TransparencyStateShard("veilrealms_light", Type::blend, () -> {
                    RenderSystem.disableBlend();
                    RenderSystem.defaultBlendFunc();
                })).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

        /** Hides what is behind it from everything that is drawn later. */
        static final RenderType SPACE = create("veilrealms_space", DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS, 65536, false, false, CompositeState.builder()
                .setShaderState(new ShaderStateShard(() -> shader))
                .setTransparencyState(new TransparencyStateShard("veilrealms_light", Type::blend, () -> {
                    RenderSystem.disableBlend();
                    RenderSystem.defaultBlendFunc();
                })).setCullState(NO_CULL).setWriteMaskState(COLOR_DEPTH_WRITE).createCompositeState(false));

        static void blend() {
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
        }

        private Type() {
            super("", DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
        }
    }

    /** The same light for particles. */
    static final ParticleRenderType PARTICLES = new ParticleRenderType() {
        @Override
        public BufferBuilder begin(Tesselator tesselator, TextureManager textures) {
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            Type.blend();
            RenderSystem.setShader(() -> shader);
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP);
        }

        @Override
        public String toString() {
            return "VEILREALMS_ARCANE";
        }
    };

    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    private final Vec3 origin, eye, right, up;
    /** Everything drawn is multiplied with this. */
    float fade = 1;
    /** Magic circles, galaxies on the ground and rims of light are also multiplied with this, so that they can go before the rest. */
    float circles = 1;

    /** @param origin the place in the world where the pose stack stands */
    Arcane(PoseStack pose, MultiBufferSource buffer, Vec3 origin) {
        this(pose.last(), buffer.getBuffer(Type.MAGIC), origin, Minecraft.getInstance().gameRenderer.getMainCamera());
    }

    /** For a pose stack that stands somewhere in the world and was only moved, never turned. */
    static Arcane here(PoseStack pose, MultiBufferSource buffer) {
        var m = pose.last().pose();
        return new Arcane(pose, buffer, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().add(m.m30(), m.m31(), m.m32()));
    }

    Vec3 origin() {
        return origin;
    }

    Arcane(PoseStack.Pose pose, VertexConsumer out, Vec3 origin, Camera camera) {
        this.pose = pose;
        this.out = out;
        this.origin = origin;
        this.eye = camera.getPosition();
        this.right = new Vec3(camera.getLeftVector()).scale(-1);
        this.up = new Vec3(camera.getUpVector());
    }

    Vec3 eye() {
        return eye;
    }

    // ---------------------------------------------------------------- shapes
    /** Any flat surface: the middle and the way to the middle of its right and its upper side. */
    void plane(int style, int variant, float part, int seed, Vec3 at, Vec3 right, Vec3 up, int color, float strength) {
        if ((style & 63) == SIGIL || (style & 63) == GALAXY) strength *= circles;
        int paint = paint(color, strength);
        if (paint == 0) return;
        if ((style & 63) == SIGIL) variant = variant & 15 | grid(up.length()) << 4;
        int a = style | (variant & 255) << 7, b = seed & 127 | (int) (Mth.clamp(part, 0, 1) * 255) << 7 | (shade ? 32768 : 0);
        point(at.subtract(right).subtract(up), -1, -1, paint, a, b);
        point(at.add(right).subtract(up), 1, -1, paint, a, b);
        point(at.add(right).add(up), 1, 1, paint, a, b);
        point(at.subtract(right).add(up), -1, 1, paint, a, b);
    }

    /** Turned to the camera. Size: from the middle to the edge. */
    void board(int style, int variant, int seed, Vec3 at, float size, float turn, int color, float strength) {
        double c = Math.cos(turn) * size, s = Math.sin(turn) * size;
        plane(style, variant, 0, seed, at, right.scale(c).add(up.scale(s)), up.scale(c).subtract(right.scale(s)), color, strength);
    }

    void glow(Vec3 at, float size, int color, float strength) {
        board(GLOW, 0, 0, at, size, 0, color, strength);
    }

    void spark(Vec3 at, float size, int seed, int color, float strength) {
        board(SPARK, 0, seed, at, size, 0, color, strength);
    }

    /** On the ground. The turn is in radians, and 0 lets the upper side of the picture point to +z. */
    void flat(int style, int variant, float part, int seed, Vec3 at, float size, float turn, int color, float strength) {
        double c = Math.cos(turn) * size, s = Math.sin(turn) * size;
        Vec3 right = new Vec3(c, 0, -s), up = new Vec3(s, 0, c);
        if ((style & 63) == SIGIL) { // its lines are as thick as they are wide, like blocks
            double thick = size / (16 + grid(size) * 4);
            shade = true;
            for (int i = 0; i < 2; i++) plane(style, variant, 0, seed, at.add(0, thick * i / 2, 0), right, up, color, strength);
            shade = false;
            at = at.add(0, thick, 0);
        }
        plane(style, variant, part, seed, at, right, up, color, strength);
    }

    /** Only the dark sides of a magic circle are drawn. */
    private boolean shade;

    /** The pixels of a magic circle are those of a block, 16 to the metre; a very large one has larger pixels. The shader reads 16 + 4 x this. */
    private static int grid(double size) {
        return Mth.clamp((int) Math.round(size * 4 - 4), 0, 14);
    }

    /** Light on the ground in square pixels. */
    void dots(Vec3 at, float size, int color, float strength) {
        flat(DOTS, Mth.clamp((int) (size * 12), 6, 96), 0, 0, at, size, 0, color, strength);
    }

    /** Columns of square pixels that rise from a ring. */
    void wall(Vec3 foot, float radius, float tall, int color, float strength) {
        wall(0, foot, radius, radius, tall, color, strength);
    }

    void wall(int prism, Vec3 foot, float low, float high, float tall, int color, float strength) {
        double pixel = low > 1 ? 0.125 : 0.0625;
        tube(WALL | prism, Mth.clamp((int) (low * Mth.TWO_PI / pixel / 4), 4, 255), Mth.clamp((int) (tall / pixel), 3, 120), foot, low, high, tall, color, strength * circles);
    }

    /** One square pixel in the air. */
    void pixel(Vec3 at, float size, int color, float strength) {
        board(PIXEL, 0, 0, at, size / 2, 0, color, strength);
    }

    /** Upright like a gate that one walks through in this direction. */
    void gate(int style, int variant, int seed, Vec3 at, Vec3 dir, float size, int color, float strength) {
        Vec3 side = side(dir), top = side.cross(dir).normalize();
        plane(style, variant, 0, seed, at, side.scale(size), top.scale(size), color, strength);
    }

    /** From foot to tip, standing on its lower edge. */
    void blade(int style, int variant, int seed, Vec3 foot, Vec3 dir, Vec3 side, float length, float wide, int color, float strength) {
        plane(style, variant, 0, seed, foot.add(dir.scale(length / 2)), side.scale(wide), dir.scale(length / 2), color, strength);
    }

    /** Like a blade, but always with its broad side to the camera. */
    void upright(int style, int variant, int seed, Vec3 foot, Vec3 dir, float length, float wide, int color, float strength) {
        Vec3 side = dir.cross(eye.subtract(foot.add(dir.scale(length / 2))));
        if (side.lengthSqr() < 1.0E-8) return;
        blade(style, variant, seed, foot, dir, side.normalize(), length, wide, color, strength);
    }

    /** A strip from a to b that turns its broad side to the camera. The variant is its length unless told otherwise. */
    void strip(int style, int seed, Vec3 a, Vec3 b, float wide, int color, float strength) {
        int paint = paint(color, strength);
        Vec3 s = b.subtract(a).cross(eye.subtract(a.lerp(b, 0.5)));
        if (paint == 0 || s.lengthSqr() < 1.0E-8) return;
        s = s.normalize().scale(wide);
        int x = style | Mth.clamp((int) a.distanceTo(b), 1, 255) << 7, y = seed & 127;
        point(a.subtract(s), 0, -1, paint, x, y);
        point(b.subtract(s), 1, -1, paint, x, y);
        point(b.add(s), 1, 1, paint, x, y);
        point(a.add(s), 0, 1, paint, x, y);
    }

    /** A path of strips that belong together. */
    void path(int style, int seed, Vec3[] points, float from, float to, int color, float strength) {
        int paint = paint(color, strength), n = points.length - 1;
        if (paint == 0 || n < 1) return;
        double length = 0;
        for (int i = 0; i < n; i++) length += points[i].distanceTo(points[i + 1]);
        int x = style | Mth.clamp((int) length, 1, 255) << 7, y = seed & 127;
        Vec3 last = null;
        for (int i = 0; i <= n; i++) {
            Vec3 way = points[Math.min(n, i + 1)].subtract(points[Math.max(0, i - 1)]), s = way.cross(eye.subtract(points[i]));
            s = s.lengthSqr() < 1.0E-8 ? Vec3.ZERO : s.normalize().scale(Mth.lerp(i / (float) n, from, to));
            if (last != null) {
                float u = (i - 1) / (float) n, v = i / (float) n;
                point(points[i - 1].subtract(last), u, -1, paint, x, y);
                point(points[i].subtract(s), v, -1, paint, x, y);
                point(points[i].add(s), v, 1, paint, x, y);
                point(points[i - 1].add(last), u, 1, paint, x, y);
            }
            last = s;
        }
    }

    /** A wall around the foot, with other radii below and above. */
    void tube(int style, int variant, int seed, Vec3 foot, float low, float high, float tall, int color, float strength) {
        int paint = paint(color, strength), parts = Mth.clamp((int) (Math.max(low, high) * 8), 16, 64), x = style | (variant & 255) << 7, y = seed & 127;
        if (paint == 0) return;
        for (int i = 0; i < parts; i++) {
            float u = i / (float) parts, v = (i + 1) / (float) parts, a = u * Mth.TWO_PI, b = v * Mth.TWO_PI;
            point(foot.add(Mth.cos(a) * low, 0, Mth.sin(a) * low), u, -1, paint, x, y);
            point(foot.add(Mth.cos(b) * low, 0, Mth.sin(b) * low), v, -1, paint, x, y);
            point(foot.add(Mth.cos(b) * high, tall, Mth.sin(b) * high), v, 1, paint, x, y);
            point(foot.add(Mth.cos(a) * high, tall, Mth.sin(a) * high), u, 1, paint, x, y);
        }
    }

    /** A lane on the ground: y runs from 0 at a to 1 at b. */
    void lane(int style, float part, Vec3 a, Vec3 b, float wide, int color, float strength) {
        int paint = paint(color, strength), x = style | Mth.clamp((int) a.distanceTo(b), 1, 255) << 7, y = (int) (Mth.clamp(part, 0, 1) * 255) << 7;
        if (paint == 0) return;
        Vec3 s = side(b.subtract(a).normalize()).scale(wide);
        point(a.subtract(s), -1, 0, paint, x, y);
        point(b.subtract(s), -1, 1, paint, x, y);
        point(b.add(s), 1, 1, paint, x, y);
        point(a.add(s), 1, 0, paint, x, y);
    }

    /** Two crystals through each other. */
    void crystal(int prism, int seed, Vec3 foot, Vec3 dir, float length, float wide, int color, float strength) {
        Vec3 side = side(dir);
        blade(CRYSTAL | prism, 0, seed, foot, dir, side, length, wide, color, strength);
        blade(CRYSTAL | prism, 0, seed + 5, foot, dir, side.cross(dir).normalize(), length, wide, color, strength);
    }

    /** The inside of a great egg around somebody, painted with one of the skies of Astra. The pose stack stands at the eye. */
    static void sky(PoseStack pose, MultiBufferSource.BufferSource buffer, Vec3 eye, Vec3 middle, float wide, float high, int scene, float strength) {
        VertexConsumer out = buffer.getBuffer(Type.SPACE);
        int rows = 24, parts = 48, paint = (int) (255 * Mth.clamp(strength, 0, 1)) << 24 | 0xFFFFFF, what = SKY | scene << 7;
        for (int row = 0; row < rows; row++) for (int i = 0; i < parts; i++) for (int k = 0; k < 4; k++) {
            float u = (i + (k == 1 || k == 2 ? 1 : 0)) / (float) parts, v = (row + (k > 1 ? 1 : 0)) * 2F / rows - 1, a = u * Mth.TWO_PI, b = v * Mth.HALF_PI;
            out.addVertex(pose.last(), (float) (middle.x - eye.x) + Mth.cos(b) * Mth.cos(a) * wide, (float) (middle.y - eye.y) + Mth.sin(b) * high, (float) (middle.z - eye.z) + Mth.cos(b) * Mth.sin(a) * wide)
                    .setColor(paint).setUv(u, v).setUv2(what, 0);
        }
        buffer.endBatch(Type.SPACE);
    }

    static Vec3 side(Vec3 dir) {
        return Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize();
    }

    /** Fast at first, then slower: 0 to 1. */
    static float ease(float part) {
        float t = 1 - Mth.clamp(part, 0, 1);
        return 1 - t * t * t;
    }

    private int paint(int color, float strength) {
        return (int) (255 * Mth.clamp(strength * fade, 0, 1)) << 24 | color & 0xFFFFFF;
    }

    private void point(Vec3 p, float u, float v, int paint, int a, int b) {
        out.addVertex(pose, (float) (p.x - origin.x), (float) (p.y - origin.y), (float) (p.z - origin.z)).setColor(paint).setUv(u, v).setUv2(a, b);
    }
}