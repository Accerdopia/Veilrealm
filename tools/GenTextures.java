import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Draws every texture of the mod from code.
 * Run: java tools/GenTextures.java src/generated/resources [contact-sheet.png]
 */
public class GenTextures {
    // light -> dark ramps
    static final int[] SILVER = {0xF4F8FF, 0xC9D6F2, 0x97A6D0, 0x5F6C9C, 0x2C3258};
    static final int[] VIOLET = {0xEBD9FF, 0xB98CFF, 0x7E4FE0, 0x4A2A9A, 0x22124F};
    static final int[] WOOD = {0xE3E6F0, 0xBFC4D6, 0x9298B0, 0x666C86, 0x3E4359};
    static final int[] STONE = {0x8E96B4, 0x747C9C, 0x606788, 0x4C5272, 0x363B56};
    static final int[] VOID = {0x6A5C96, 0x443A6C, 0x2C2550, 0x1B1636, 0x0D0A1E};
    static final int[] GOLD = {0xFFF6C9, 0xF2D675, 0xC79B3B, 0x80591F, 0x40290F};
    static final int[] GRASS = {0x9FE0E6, 0x6FBFCB, 0x4B97AA, 0x337185, 0x1F4A5E};

    static final int[] FROST = {0xF6FFFF, 0xB8F2FF, 0x5FCBF0, 0x2B84C6, 0x103A66}, STORM = {0xEEF0FF, 0xAEB8FF, 0x6F78F2, 0x3F43B4, 0x1C1C5E}, SPORE = {0xEBFFC9, 0xA9E86A, 0x5CB04A, 0x2E6E38, 0x14331E};
    static final int[] ROBE = {0x8E6FD8, 0x6B4DB8, 0x4F3594, 0x38246C, 0x1D1140};
    static final int[] SPARK = {0xFFFBE0, 0xFFE066, 0xF2B632, 0xA86E1C, 0x4F3010}, PINK = {0xFFE0F5, 0xF29AD6, 0xCF5FB0, 0x8A3578, 0x451A3E};
    /** The elemental gems: name, main colours, accent colours. */
    static final Object[][] GEMS = {{"frostite", FROST, SILVER}, {"stormite", STORM, SPARK}, {"sporite", SPORE, PINK}};

    static Path tex;
    static final List<BufferedImage> sheet = new ArrayList<>();

    public static void main(String[] a) throws Exception {
        tex = Path.of(a[0], "assets/veilrealms/textures");
        blocks();
        items();
        spells();
        entities();
        armor();
        frozen();
        sky();
        fungal();
        fungalBosses();
        forsaken();
        hydra();
        semiBosses();
        travelers();
        celestials();
        ui();
        if (a.length > 1) contact(new File(a[1]));
        System.out.println(sheet.size() + " textures");
    }

    // ------------------------------------------------------------------ helpers
    static BufferedImage img(int w, int h) { return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); }
    static void p(BufferedImage i, int x, int y, int rgb) {
        if (x >= 0 && y >= 0 && x < i.getWidth() && y < i.getHeight()) i.setRGB(x, y, 0xFF000000 | rgb);
    }
    static void rect(BufferedImage i, int x, int y, int w, int h, int rgb) {
        for (int dy = 0; dy < h; dy++) for (int dx = 0; dx < w; dx++) p(i, x + dx, y + dy, rgb);
    }
    static boolean on(BufferedImage i, int x, int y) {
        return x >= 0 && y >= 0 && x < i.getWidth() && y < i.getHeight() && (i.getRGB(x, y) >>> 24) != 0;
    }
    static void line(BufferedImage i, int x0, int y0, int x1, int y1, int rgb) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int k = 0; k <= n; k++) {
            p(i, Math.round(x0 + (x1 - x0) * k / (float) Math.max(n, 1)), Math.round(y0 + (y1 - y0) * k / (float) Math.max(n, 1)), rgb);
        }
    }
    static void outline(BufferedImage i, int rgb) {
        BufferedImage c = img(i.getWidth(), i.getHeight());
        for (int y = 0; y < i.getHeight(); y++) for (int x = 0; x < i.getWidth(); x++)
            if (!on(i, x, y) && (on(i, x - 1, y) || on(i, x + 1, y) || on(i, x, y - 1) || on(i, x, y + 1))) p(c, x, y, rgb);
        i.getGraphics().drawImage(c, 0, 0, null);
    }
    /** ASCII art: '.' is transparent, digits 0-4 pick from ramp a, letters a-e from ramp b. */
    static BufferedImage art(int[] ra, int[] rb, String... rows) {
        BufferedImage i = img(16, 16);
        for (int y = 0; y < rows.length; y++) for (int x = 0; x < rows[y].length(); x++) {
            char c = rows[y].charAt(x);
            if (c >= '0' && c <= '4') p(i, x, y, ra[c - '0']);
            else if (c >= 'a' && c <= 'e') p(i, x, y, rb[c - 'a']);
        }
        return i;
    }
    static int mix(int c, int d, double t) {
        int r = (int) ((c >> 16 & 255) * (1 - t) + (d >> 16 & 255) * t);
        int g = (int) ((c >> 8 & 255) * (1 - t) + (d >> 8 & 255) * t);
        int b = (int) ((c & 255) * (1 - t) + (d & 255) * t);
        return r << 16 | g << 8 | b;
    }
    /** Tileable value noise in 0..1. */
    static double noise(long seed, double x, double y, int cell, int size) {
        int n = size / cell;
        double fx = x / cell, fy = y / cell;
        int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy);
        double tx = fx - ix, ty = fy - iy;
        tx = tx * tx * (3 - 2 * tx);
        ty = ty * ty * (3 - 2 * ty);
        double a = h(seed, ix, iy, n), b = h(seed, ix + 1, iy, n), c = h(seed, ix, iy + 1, n), d = h(seed, ix + 1, iy + 1, n);
        return (a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty;
    }
    static double h(long seed, int x, int y, int n) {
        return new Random(seed * 31 + Math.floorMod(x, n) * 7919L + Math.floorMod(y, n) * 104729L).nextInt(1000) / 999.0;
    }
    static int ramp(int[] r, double v) {
        return r[Math.max(0, Math.min(r.length - 1, (int) ((1 - v) * r.length)))];
    }
    static void save(BufferedImage i, String name) throws Exception {
        File f = tex.resolve(name + ".png").toFile();
        f.getParentFile().mkdirs();
        ImageIO.write(i, "png", f);
        sheet.add(i);
    }

    // ------------------------------------------------------------------ blocks
    static BufferedImage stone(long seed) { return stone(seed, STONE); }
    static BufferedImage stone(long seed, int[] colors) {
        BufferedImage i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double v = 0.55 * noise(seed, x, y, 4, 16) + 0.3 * noise(seed + 1, x, y * 2 % 16, 2, 16) + 0.15 * noise(seed + 2, x, y, 1, 16);
            p(i, x, y, ramp(colors, 0.15 + v * 0.7));
        }
        return i;
    }
    static BufferedImage bricks() { return bricks(STONE); }
    static BufferedImage bricks(int[] colors) {
        BufferedImage i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int row = y / 8, ox = (x + row * 8) % 16, by = y % 8;
            double v = 0.35 + 0.35 * noise(77 + row, x, y, 2, 16);
            int c = ramp(colors, v);
            if (by == 7 || ox == 15) c = colors[4];
            else if (by == 0 || ox == 0) c = colors[0];
            else if (by == 6 || ox == 14) c = colors[3];
            p(i, x, y, c);
        }
        return i;
    }
    static void blocks() throws Exception {
        BufferedImage stone = stone(5);
        save(stone, "block/moonstone");
        BufferedImage b = bricks();
        save(b, "block/moonstone_bricks");

        BufferedImage cr = bricks();
        int[][] crack = {{3, 0}, {4, 1}, {4, 2}, {5, 3}, {6, 4}, {6, 5}, {7, 6}, {5, 4}, {4, 5}, {11, 8}, {10, 9}, {10, 10}, {9, 11}, {8, 12}, {11, 10}, {12, 11}, {12, 12}, {13, 13}};
        for (int[] c : crack) { p(cr, c[0], c[1], VOID[3]); p(cr, c[0] + 1, c[1], STONE[3]); }
        save(cr, "block/cracked_moonstone_bricks");

        BufferedImage ch = stone(9);
        for (int k = 0; k < 16; k++) { p(ch, k, 0, STONE[0]); p(ch, 0, k, STONE[0]); p(ch, k, 15, STONE[4]); p(ch, 15, k, STONE[4]); }
        rect(ch, 2, 2, 12, 12, STONE[3]);
        for (int y = 3; y < 13; y++) for (int x = 3; x < 13; x++) { // crescent moon
            double d = Math.hypot(x - 7.5, y - 7.5), e = Math.hypot(x - 10, y - 6.5);
            p(ch, x, y, d < 4.7 && e > 3.9 ? (d < 3.6 ? 0xDDE8FF : 0xA9BAE8) : STONE[4]);
        }
        save(ch, "block/chiseled_moonstone");

        BufferedImage lamp = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5));
            double n = noise(12, x, y, 4, 16);
            p(lamp, x, y, d > 7 ? STONE[4] : d > 6 ? STONE[1] : mix(0xFFFFFF, 0x9FB8FF, Math.min(1, d / 7 * 0.7 + n * 0.45)));
        }
        for (int k = 1; k < 15; k++) { p(lamp, 7, k, 0x7C8FCB); p(lamp, 8, k, 0x7C8FCB); p(lamp, k, 7, 0x7C8FCB); p(lamp, k, 8, 0x7C8FCB); }
        save(lamp, "block/moon_lamp");

        BufferedImage log = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double v = 0.6 * noise(21, x, y / 4.0, 2, 16) + 0.4 * noise(22, x, y, 4, 16);
            p(log, x, y, ramp(WOOD, 0.3 + v * 0.7));
        }
        for (int[] m : new int[][] {{2, 3, 3}, {9, 6, 4}, {5, 11, 3}, {12, 13, 2}, {13, 1, 2}}) {
            rect(log, m[0], m[1], m[2], 1, WOOD[4]); p(log, m[0] + 1, m[1] + 1, WOOD[3]);
        }
        save(log, "block/silverwood_log");

        BufferedImage top = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5));
            p(top, x, y, d > 7 ? WOOD[3] : ((int) d % 2 == 0 ? WOOD[1] : WOOD[2]));
        }
        save(top, "block/silverwood_log_top");

        BufferedImage pl = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int r = y / 4;
            double v = noise(31 + r, x / 2.0, y, 1, 16);
            int c = y % 4 == 3 ? WOOD[3] : ramp(new int[] {0xD6DAE8, 0xC4C9DB, 0xB4BACF}, v);
            if (y % 4 != 3 && x == (r * 7 + 3) % 16) c = WOOD[3];
            p(pl, x, y, c);
        }
        save(pl, "block/silverwood_planks");

        BufferedImage lv = img(16, 16);
        int[] leaf = {0xDCEBFA, 0xC2D9F0, 0xA6C2E3, 0x8BA9D1, 0x7190BC};
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double v = 0.5 * noise(41, x, y, 2, 16) + 0.5 * noise(42, x, y, 1, 16);
            if (v > 0.3) p(lv, x, y, ramp(leaf, v));
        }
        save(lv, "block/silverwood_leaves");

        BufferedImage sap = art(leaf, WOOD,
            "................", "......01........", ".....0112.......", "....01.123..0...",
            "...012.23..012..", "....1231..0123..", "..0..32.3.123...", ".012..b3.23.....",
            "..123.b.b.......", "...23.bb........", "......bc........", "......bc........",
            "......bc........", ".....bbcd.......", "................", "................");
        save(sap, "block/silverwood_sapling");

        BufferedImage dirt = img(16, 16);
        int[] dr = {0x6B6280, 0x5A5270, 0x4B4460, 0x3C3650, 0x2E2940};
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p(dirt, x, y, ramp(dr, 0.5 * noise(51, x, y, 2, 16) + 0.5 * noise(52, x, y, 1, 16)));
        save(dirt, "block/lunar_dirt");
        BufferedImage gt = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p(gt, x, y, ramp(GRASS, 0.2 + 0.4 * noise(61, x, y, 4, 16) + 0.4 * noise(62, x, y, 1, 16)));
        save(gt, "block/lunar_grass_top");
        BufferedImage gs = img(16, 16);
        gs.getGraphics().drawImage(dirt, 0, 0, null);
        Random r = new Random(7);
        for (int x = 0; x < 16; x++) { int d = 2 + r.nextInt(3); for (int y = 0; y < d; y++) p(gs, x, y, gt.getRGB(x, y) & 0xFFFFFF); p(gs, x, d, GRASS[4]); }
        save(gs, "block/lunar_grass_side");

        BufferedImage fl = art(new int[] {0xFFFFFF, 0xCFE2FF, 0x8FB4FF, 0x5A7BE0, 0x2F418F}, GRASS,
            "................", "................", "......1.1.......", ".....10201......",
            "....2101012.....", ".....20002......", "....3100013.....", ".....32123......",
            "......3d3.......", ".......d........", "...cb..d........", "....cb.d.bc.....",
            ".....c.dbc......", "......cdc.......", ".......d........", ".......d........");
        save(fl, "block/nightbloom");
        BufferedImage tg = img(16, 16);
        r = new Random(19);
        for (int k = 0; k < 11; k++) { int x = 1 + r.nextInt(14), hh = 5 + r.nextInt(9), lean = r.nextInt(3) - 1; for (int y = 0; y < hh; y++) p(tg, x + (y > hh / 2 ? lean : 0), 15 - y, GRASS[Math.max(0, 4 - y * 5 / hh)]); }
        save(tg, "block/moon_grass");

        BufferedImage ore = stone(5);
        int[][] blobs = {{3, 3}, {10, 2}, {7, 7}, {12, 9}, {3, 11}, {9, 13}};
        for (int[] o : blobs) { p(ore, o[0], o[1], SILVER[0]); p(ore, o[0] + 1, o[1], SILVER[1]); p(ore, o[0], o[1] + 1, SILVER[2]); p(ore, o[0] + 1, o[1] + 1, VIOLET[1]); p(ore, o[0] + 2, o[1] + 1, STONE[4]); p(ore, o[0] + 1, o[1] + 2, STONE[4]); p(ore, o[0] - 1, o[1], STONE[4]); }
        save(ore, "block/moonsilver_ore");
        BufferedImage mb = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int c = (x + y) % 8 < 2 ? SILVER[0] : (x + y) % 8 < 5 ? SILVER[1] : 0xB4C2E4;
            if (x == 0 || y == 0) c = SILVER[0];
            if (x == 15 || y == 15) c = SILVER[3];
            if ((x == 1 || y == 1 || x == 14 || y == 14) && x > 0 && y > 0 && x < 15 && y < 15) c = SILVER[2];
            p(mb, x, y, c);
        }
        save(mb, "block/moonsilver_block");

        int[][] rock = {{0x909090, 0x828282, 0x767676, 0x6A6A6A}, {0x66666B, 0x57575C, 0x4A4A4F, 0x3B3B40}};
        for (int g = 0; g < 3; g++) {
            int[] c = (int[]) GEMS[g][1], a = (int[]) GEMS[g][2];
            for (int k = 0; k < 2; k++) {
                BufferedImage o = img(16, 16);
                for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p(o, x, y, ramp(rock[k], 0.5 * noise(500 + k, x, y * (k + 1) % 16, 4, 16) + 0.5 * noise(502 + k, x, y, 1, 16)));
                for (int[] at : new int[][] {{3, 2}, {11, 3}, {7, 6}, {2, 9}, {12, 9}, {6, 12}}) {
                    for (int[] q : new int[][] {{-1, 0}, {-1, 1}, {0, -1}, {1, -1}, {2, 0}, {2, 1}, {0, 2}, {1, 2}}) p(o, at[0] + q[0], at[1] + q[1], mix(rock[k][3], c[4], 0.5));
                    p(o, at[0], at[1], c[0]); p(o, at[0] + 1, at[1], c[1]); p(o, at[0], at[1] + 1, c[2]); p(o, at[0] + 1, at[1] + 1, g == 0 ? c[3] : a[1]);
                }
                save(o, "block/" + (k == 0 ? "" : "deepslate_") + GEMS[g][0] + "_ore");
            }
            BufferedImage gb = img(16, 16);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                double d = Math.abs(x - 7.5) + Math.abs(y - 7.5);
                int v = x == 0 || y == 0 ? 0 : x == 15 || y == 15 ? 3 : d < 3 ? 0 : d < 6 ? 1 : d < 7 ? 3 : (x + y) % 5 == 0 ? 1 : 2;
                p(gb, x, y, c[v]);
            }
            save(gb, "block/" + GEMS[g][0] + "_block");
        }

        BufferedImage seal = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p(seal, x, y, ramp(VOID, 0.2 + 0.5 * noise(71, x, y, 4, 16)));
        for (int k = 0; k < 16; k++) { p(seal, k, 0, VIOLET[2]); p(seal, 0, k, VIOLET[2]); p(seal, k, 15, VIOLET[4]); p(seal, 15, k, VIOLET[4]); }
        for (int y = 2; y < 14; y++) for (int x = 2; x < 14; x++) { double d = Math.hypot(x - 7.5, y - 7.5); if (d < 5.6 && d > 4.4) p(seal, x, y, VIOLET[1]); if (d < 1.6) p(seal, x, y, VIOLET[0]); }
        for (int k = 3; k < 13; k++) { if (k < 6 || k > 9) { p(seal, k, 7, VIOLET[2]); p(seal, k, 8, VIOLET[2]); p(seal, 7, k, VIOLET[2]); p(seal, 8, k, VIOLET[2]); } }
        save(seal, "block/moon_seal");
        for (boolean whole : new boolean[] {true, false}) { // a crystal behind a frame, and what is left of it
            BufferedImage w = img(16, 16);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                boolean frame = x == 0 || y == 0 || x == 15 || y == 15;
                double d = Math.abs(x - 7.5) * 1.35 + Math.abs(y - 7.5);
                boolean split = !whole && (Math.abs(x - 7.5 - 2 * Math.sin(y * 0.9)) < 0.9 || Math.abs(y - 8 - 2 * Math.sin(x * 1.1)) < 0.8);
                int c = frame ? VIOLET[(x + y) % 5 == 0 ? 2 : 4] : d < 2.4 ? 0xFFF2FF : d < 7.2 ? mix(VIOLET[0], VIOLET[2], d / 7.2) : ramp(VOID, 0.3 + 0.4 * noise(873, x, y, 4, 16));
                p(w, x, y, whole ? c : split ? 0x08060C : mix(c, 0x26222E, 0.8));
            }
            save(w, "block/ward_stone" + (whole ? "" : "_broken"));
        }

        for (boolean lit : new boolean[] {true, false}) {
            BufferedImage th = bricks();
            rect(th, 2, 2, 12, 12, VOID[3]);
            int[] g = lit ? VIOLET : STONE;
            for (int y = 2; y < 14; y++) for (int x = 2; x < 14; x++) { double d = Math.abs(x - 7.5) + Math.abs(y - 7.5); if (d < 2) p(th, x, y, g[0]); else if (d < 4) p(th, x, y, g[1]); else if (d < 6) p(th, x, y, g[3]); }
            save(th, lit ? "block/hollow_throne_top" : "block/hollow_throne_top_spent");
        }
        Object[][] altars = {{"howling_stone", SILVER}, {"silken_altar", new int[] {0xFFFFFF, 0xE9DDF5, 0xC3B0DA, 0x8C78A8, 0x4E4166}}, {"colossus_heartstone", GOLD}, {"seeing_stone", GRASS}};
        for (Object[] a : altars) for (boolean lit : new boolean[] {true, false}) {
            BufferedImage al = bricks();
            int[] g = lit ? (int[]) a[1] : STONE;
            for (int y = 2; y < 14; y++) for (int x = 2; x < 14; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                p(al, x, y, d > 5.8 ? VOID[3] : d > 4.4 ? g[2] : d > 3 ? VOID[3] : d > 1.5 ? g[1] : g[0]);
            }
            save(al, "block/" + a[0] + "_top" + (lit ? "" : "_spent"));
        }
        BufferedImage ts = bricks();
        rect(ts, 0, 0, 16, 3, STONE[0]); rect(ts, 0, 3, 16, 1, STONE[4]); rect(ts, 0, 13, 16, 3, STONE[1]);
        rect(ts, 6, 5, 4, 6, VOID[4]); rect(ts, 7, 6, 2, 4, VIOLET[2]);
        save(ts, "block/hollow_throne_side");

        int frames = 16;
        BufferedImage po = img(16, 16 * frames);
        for (int f = 0; f < frames; f++) for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double s = 0.6 * noise(81, (x + f) % 16, y, 4, 16) + 0.4 * noise(82, x, (y + f) % 16, 4, 16);
            int c = mix(0x1B1650, 0xBFD0FF, Math.max(0, Math.min(1, (s - 0.25) * 1.8)));
            po.setRGB(x, f * 16 + y, 0xC8000000 | c);
        }
        save(po, "block/veil_portal");
        Files.writeString(tex.resolve("block/veil_portal.png.mcmeta"), "{\"animation\":{\"frametime\":3,\"interpolate\":true}}");
    }

    // ------------------------------------------------------------------ the Frozen Underworld
    static final int[] RIME = {0xB9D9E6, 0x8DB3C8, 0x6A92AC, 0x49708C, 0x2B4761}, PINE = {0x7E93A8, 0x5F758C, 0x475C73, 0x34465A, 0x212F40}, EMBER = {0xFFF3B0, 0xFFB23E, 0xF0641E, 0xA32412, 0x3A0D0C}, SOUL = {0xE8FFFF, 0x9DF3F0, 0x4CC9D6, 0x23808F, 0x103C48};

    static void frozen() throws Exception {
        save(stone(305, RIME), "block/rimestone");
        save(bricks(RIME), "block/rimestone_bricks");
        BufferedImage i = bricks(RIME);
        for (int[] c : new int[][] {{12, 0}, {11, 1}, {11, 2}, {10, 3}, {9, 4}, {9, 5}, {8, 6}, {10, 4}, {11, 5}, {4, 8}, {5, 9}, {5, 10}, {6, 11}, {7, 12}, {4, 10}, {3, 11}, {3, 12}, {2, 13}}) { p(i, c[0], c[1], 0x16293C); p(i, c[0] + 1, c[1], RIME[3]); }
        save(i, "block/cracked_rimestone_bricks");
        i = stone(309, RIME);
        for (int k = 0; k < 16; k++) { p(i, k, 0, RIME[0]); p(i, 0, k, RIME[0]); p(i, k, 15, RIME[4]); p(i, 15, k, RIME[4]); }
        rect(i, 2, 2, 12, 12, RIME[4]);
        snowflake(i, 0xD9FAFF, 0x7FD0E8);
        save(i, "block/chiseled_rimestone");
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5));
            p(i, x, y, d > 7 ? RIME[4] : d > 6 ? RIME[1] : mix(0xFFFFFF, 0x6FD8F2, Math.min(1, d / 7 * 0.6 + noise(312, x, y, 4, 16) * 0.5)));
        }
        for (int k = 1; k < 15; k++) { p(i, k, k, 0x4F9FC0); p(i, 15 - k, k, 0x4F9FC0); }
        save(i, "block/frost_lamp");
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { // facets of a crystal
            double v = 0.5 + 0.5 * Math.sin((x + 2 * y) * 0.8 + 3 * noise(320, x, y, 4, 16));
            p(i, x, y, ramp(new int[] {0xFFFFFF, 0xC9FBFF, 0x8FEBFA, 0x5CD0EE, 0x3FAEDC}, v));
        }
        save(i, "block/frostglow");

        BufferedImage soil = img(16, 16), top = img(16, 16), side = img(16, 16);
        int[] frosty = {0x8FA3B0, 0x74889A, 0x5D7083, 0x495A6D, 0x364456}, moss = {0xDDF7F4, 0xB4E3E2, 0x8CCBD0, 0x68AEB9, 0x4A8C9C};
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            p(soil, x, y, ramp(frosty, 0.5 * noise(351, x, y, 2, 16) + 0.5 * noise(352, x, y, 1, 16)));
            p(top, x, y, ramp(moss, 0.2 + 0.4 * noise(361, x, y, 4, 16) + 0.4 * noise(362, x, y, 1, 16)));
        }
        save(soil, "block/permafrost");
        save(top, "block/frostmoss_top");
        side.getGraphics().drawImage(soil, 0, 0, null);
        Random r = new Random(307);
        for (int x = 0; x < 16; x++) { int d = 2 + r.nextInt(4); for (int y = 0; y < d; y++) p(side, x, y, top.getRGB(x, y) & 0xFFFFFF); p(side, x, d, moss[4]); }
        save(side, "block/frostmoss_side");

        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p(i, x, y, ramp(PINE, 0.15 + 0.6 * noise(371, x, y / 4.0, 2, 16) + 0.25 * noise(372, x, y, 1, 16)));
        for (int[] m : new int[][] {{3, 4}, {10, 9}, {6, 14}, {13, 2}}) { rect(i, m[0], m[1], 2, 1, 0xCFEAF2); p(i, m[0] + 1, m[1] - 1, 0xA9CEDD); } // rime in the bark
        save(i, "block/frostpine_log");
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5)); p(i, x, y, d > 7 ? PINE[3] : (int) d % 2 == 0 ? 0x8FA6BC : 0x7890A8); }
        save(i, "block/frostpine_log_top");
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p(i, x, y, y % 4 == 3 || x == (y / 4 * 7 + 3) % 16 ? 0x4E647C : ramp(new int[] {0x9CB2C8, 0x8AA1B8, 0x7990A8}, noise(331 + y / 4, x / 2.0, y, 1, 16)));
        save(i, "block/frostpine_planks");
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double v = 0.5 * noise(341, x, y, 2, 16) + 0.5 * noise(342, x, y, 1, 16); if (v > 0.27) p(i, x, y, ramp(new int[] {0xEAFBFF, 0x9FD3DC, 0x5FA3B4, 0x3F7F93, 0x2B5F74}, v)); }
        save(i, "block/frostpine_leaves");
        save(art(new int[] {0xEAFBFF, 0x9FD3DC, 0x5FA3B4, 0x3F7F93, 0x2B5F74}, PINE, "................", ".......0........", "......012.......", "......122.......", ".....01223......", "......123.......", ".....01223......", "....0112233.....", ".....11223......",
                "....0112233.....", "...011122333....", ".....1223.......", ".......b........", ".......b........", ".......c........", "................"), "block/frostpine_sapling");
        save(art(SOUL, new int[] {0x6FB0B0, 0x4C8A90, 0x35666E, 0x234850, 0x142C33}, "................", "................", ".......1........", "......101.......", "......1012......", ".....100121.....", ".....1000 12.....".replace(" ", ""), ".....2100122....",
                "......21122.....", ".......c2.......", ".......c........", "....b..c..b.....", ".....b.c.b......", "......bcb.......", ".......c........", ".......c........"), "block/soulbloom");
        i = img(16, 16);
        r = new Random(319);
        for (int k = 0; k < 10; k++) { int x = 1 + r.nextInt(14), hh = 6 + r.nextInt(8), lean = r.nextInt(3) - 1; for (int y = 0; y < hh; y++) { p(i, x + (y > hh / 2 ? lean : 0), 15 - y, moss[Math.max(0, 4 - y * 5 / hh)]); if (y > 2 && y % 3 == 0) p(i, x + (y > hh / 2 ? lean : 0) + 1, 15 - y, moss[1]); } }
        save(i, "block/rime_fern");

        i = stone(305, RIME);
        for (int[] at : new int[][] {{3, 2}, {11, 3}, {7, 6}, {2, 9}, {12, 9}, {6, 12}}) {
            for (int[] q : new int[][] {{-1, 0}, {-1, 1}, {0, -1}, {1, -1}, {2, 0}, {2, 1}, {0, 2}, {1, 2}}) p(i, at[0] + q[0], at[1] + q[1], 0x1F3C5C);
            p(i, at[0], at[1], FROST[0]); p(i, at[0] + 1, at[1], FROST[1]); p(i, at[0], at[1] + 1, FROST[2]); p(i, at[0] + 1, at[1] + 1, FROST[3]);
        }
        save(i, "block/rimestone_frostite_ore");

        int[] coal = {0x5A5056, 0x463D43, 0x342C32, 0x241E23, 0x151115};
        for (boolean lit : new boolean[] {true, false}) {
            i = bricks(coal);
            int[] g = lit ? EMBER : coal;
            for (int y = 1; y < 15; y++) for (int x = 1; x < 15; x++) {
                double dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy), eye = Math.hypot(dx, dy * 1.7), slit = Math.abs(dx) + Math.abs(dy) * 0.4; // a dragon's eye
                p(i, x, y, d > 6.8 ? coal[4] : eye > 6.6 ? coal[3] : eye > 5.6 ? g[3] : slit < 1.7 ? coal[4] : eye > 3.8 ? g[2] : eye > 2.2 ? g[1] : g[0]);
            }
            save(i, "block/ember_altar_top" + (lit ? "" : "_spent"));
        }
        i = bricks(coal);
        rect(i, 0, 0, 16, 2, EMBER[3]); rect(i, 0, 2, 16, 1, coal[4]); rect(i, 0, 13, 16, 3, coal[1]);
        for (int x = 2; x < 14; x++) { int hh = 2 + (int) (5 * noise(377, x, 0, 2, 16)); for (int y = 0; y < hh; y++) p(i, x, 12 - y, EMBER[Math.min(3, 1 + y * 3 / hh)]); }
        save(i, "block/ember_altar_side");

        int frames = 16;
        i = img(16, 16 * frames);
        for (int f = 0; f < frames; f++) for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double s = 0.6 * noise(381, (x + f) % 16, y, 4, 16) + 0.4 * noise(382, x, (y + 16 - f) % 16, 4, 16);
            i.setRGB(x, f * 16 + y, 0xD0000000 | mix(0x0C4A66, 0xE6FFFF, Math.max(0, Math.min(1, (s - 0.25) * 1.8))));
        }
        save(i, "block/frozen_portal");
        Files.writeString(tex.resolve("block/frozen_portal.png.mcmeta"), "{\"animation\":{\"frametime\":3,\"interpolate\":true}}");

        // items
        i = art(FROST, GOLD, "................", "..........0..0..", "........0.1.10..", ".........112....", "........1122110.", "..........211...", "........0.1.10..", "........ab0..0..", ".......ab.......", "......ab........", ".....ab.........", "....abc.........", "...ab.c.........", "..abc...........", "..b.c...........", "................");
        outline(i, FROST[4]); save(i, "item/frozen_key");
        i = img(16, 16);
        heart(i, new int[] {EMBER[0], EMBER[1], EMBER[2], EMBER[3], 0x6B1510});
        for (int[] q : new int[][] {{5, 6}, {6, 7}, {6, 8}, {7, 9}, {9, 5}, {10, 6}, {9, 7}, {9, 8}}) p(i, q[0], q[1], 0x3A0D0C);
        outline(i, 0x24060A); save(i, "item/ember_heart");
        for (Object[] e : new Object[][] {{"rimebound", 0x5F7F98, 0xD9FAFF}, {"frost_wraith", 0xBFEFF5, 0x23808F}, {"frost_giant", 0x3E6B8E, 0xF2FBFF}, {"icy_monkey", 0xA8CFE6, 0xF2D675}, {"frozen_sorcerer", 0x2B84C6, 0xF6FFFF}, {"yeti", 0xE6EEF2, 0x4A6D8A}, {"vech", 0x2B1A24, 0xC4283C}}) {
            i = img(16, 16);
            int base = (int) e[1];
            for (int y = 1; y < 15; y++) for (int x = 2; x < 14; x++) {
                double dx = (x - 7.5) / (y < 8 ? 4.6 + (y - 8) * 0.18 : 5.2), dy = (y - 8.5) / 6.4;
                if (dx * dx + dy * dy < 1) p(i, x, y, mix(noise(91, x, y, 2, 16) > 0.62 ? (int) e[2] : base, 0, Math.max(0, dx * 0.3)));
            }
            outline(i, mix(base, 0, 0.6)); save(i, "item/" + e[0] + "_spawn_egg");
        }

        frozenBosses();
        voidSigns();
        skyBosses();
        // creatures: skin, then what of it glows
        int[] dead = {0xA9C7D4, 0x82A3B5, 0x628396, 0x456174, 0x2B3F50}, hide = {0xC4DCE8, 0x93B6CC, 0x6B92AE, 0x4A6D8A, 0x2D4660}, fur = {0xFFFFFF, 0xE6EEF2, 0xC6D3DB, 0x9FB0BC, 0x6F818F};
        i = body(dead, PINE, PINE, 400);
        rect(i, 8, 8, 8, 2, FROST[1]); for (int x = 8; x < 16; x += 2) p(i, x, 10, FROST[1]); // a crown of ice over the brow
        rect(i, 9, 12, 2, 1, SOUL[1]); rect(i, 13, 12, 2, 1, SOUL[1]); rect(i, 10, 14, 4, 1, dead[4]);
        rect(i, 20, 20, 8, 1, FROST[2]); rect(i, 21, 22, 2, 5, FROST[1]); rect(i, 25, 24, 2, 5, FROST[2]); rect(i, 16, 29, 24, 1, 0x3B2F2A); rect(i, 40, 20, 16, 2, FROST[1]);
        eyes("rimebound", i, new int[][] {{9, 12, 2, 1}, {13, 12, 2, 1}});
        i = body(SOUL, SOUL, SOUL, 420);
        rect(i, 9, 11, 2, 3, 0x0B2A33); rect(i, 13, 11, 2, 3, 0x0B2A33); p(i, 10, 12, 0xFFFFFF); p(i, 13, 12, 0xFFFFFF); rect(i, 11, 15, 2, 1, 0x0B2A33);
        for (int x = 0; x < 16; x++) for (int y = 24; y < 32; y++) if ((x * 7 + y * 3) % 7 < y - 24) i.setRGB(x, y, 0); // the legs fade away
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) if (i.getRGB(x, y) >>> 24 != 0) i.setRGB(x, y, 0xB4000000 | i.getRGB(x, y) & 0xFFFFFF);
        eyes("frost_wraith", i, new int[][] {{10, 12, 1, 1}, {13, 12, 1, 1}});
        i = body(hide, fur, hide, 440);
        rect(i, 9, 11, 2, 1, FROST[0]); rect(i, 13, 11, 2, 1, FROST[0]); rect(i, 8, 10, 8, 1, hide[4]);
        box(i, 0, 0, 8, 1, 8, fur, 450, 0.05); // white hair and beard
        for (int x = 8; x < 16; x++) for (int y = 13; y < 16; y++) if (y > 13 || x < 10 || x > 13) p(i, x, y, fur[1 + (x + y) % 3]);
        rect(i, 16, 27, 24, 2, 0x4B3A30); rect(i, 23, 27, 2, 2, GOLD[2]); rect(i, 0, 26, 16, 6, fur[2]); for (int x = 0; x < 16; x += 2) p(i, x, 26, fur[4]);
        eyes("frost_giant", i, new int[][] {{9, 11, 2, 1}, {13, 11, 2, 1}});
    }
    // ------------------------------------------------------------------ the Sky Islands
    static final int[] GALE = {0xEDE6DA, 0xD6CCC0, 0xBBAFA6, 0x958A87, 0x5F5762}, MINT = {0xC9F0C0, 0x9BDDAE, 0x6FC29C, 0x4C9E86, 0x357A70}, BARK = {0xE9DFD2, 0xCBBBA9, 0xA89683, 0x7E6C5F, 0x55463F}, AMBER = {0xFFF0A8, 0xFFD25E, 0xF2AC3C, 0xC97C2C, 0x8F5323},
            LOAM = {0xD9C3A6, 0xC0A688, 0xA58A70, 0x86705E, 0x65544C}, PUFF = {0xFFFFFF, 0xF6F4FA, 0xE8E4F1, 0xD5CFE4, 0xB9B1D0}, GLOOM = {0x8F8BA8, 0x716D8C, 0x575374, 0x403C5C, 0x2B2843}, DUSK = {0xF3D4FF, 0xCF93FF, 0x9B5BF2, 0x6431BD, 0x2C145E};

    interface Dye { int at(int x, int y); }
    static BufferedImage fill(Dye dye) {
        BufferedImage i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { int c = dye.at(x, y); if (c >= 0) p(i, x, y, c); }
        return i;
    }

    static void sky() throws Exception {
        save(stone(605, GALE), "block/galestone");
        save(bricks(GALE), "block/galestone_bricks");
        BufferedImage i = bricks(GALE);
        for (int[] c : new int[][] {{3, 0}, {4, 1}, {4, 2}, {5, 3}, {6, 4}, {6, 5}, {7, 6}, {5, 4}, {4, 5}, {11, 8}, {10, 9}, {10, 10}, {9, 11}, {8, 12}, {11, 10}, {12, 11}, {12, 12}, {13, 13}}) { p(i, c[0], c[1], 0x3B3540); p(i, c[0] + 1, c[1], GALE[3]); }
        save(i, "block/cracked_galestone_bricks");
        i = stone(609, GALE);
        for (int k = 0; k < 16; k++) { p(i, k, 0, GALE[0]); p(i, 0, k, GALE[0]); p(i, k, 15, GALE[4]); p(i, 15, k, GALE[4]); }
        for (int y = 2; y < 14; y++) for (int x = 2; x < 14; x++) { // a whirl of wind
            double dx = x - 7.5, dy = y - 7.5, r = Math.hypot(dx, dy), s = Math.sin(Math.atan2(dy, dx) * 2 + r * 1.1);
            p(i, x, y, r > 6 ? GALE[3] : s > 0.35 ? STORM[2] : s > -0.1 ? GALE[4] : GALE[2]);
        }
        save(i, "block/chiseled_galestone");
        save(fill((x, y) -> {
            double d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5));
            return d > 7 ? GALE[4] : d > 6 ? GALE[1] : x == y || x == 15 - y ? AMBER[2] : mix(0xFFFDF0, 0xFFCF6B, Math.min(1, d / 7 * 0.7 + noise(612, x, y, 4, 16) * 0.4));
        }), "block/gale_lamp");
        save(fill((x, y) -> ramp(DUSK, 0.18 + 0.7 * (0.5 + 0.5 * Math.sin((2 * x + y) * 0.8 + 3 * noise(620, x, y, 4, 16))))), "block/stormglass");
        save(fill((x, y) -> ramp(PUFF, 0.35 + 0.5 * noise(630, x, y, 4, 16) + 0.15 * noise(631, x, y, 2, 16))), "block/cloud");
        save(fill((x, y) -> ramp(GLOOM, 0.25 + 0.5 * noise(634, x, y, 4, 16) + 0.2 * noise(635, x, y, 2, 16))), "block/storm_cloud");

        BufferedImage soil = fill((x, y) -> ramp(LOAM, 0.5 * noise(651, x, y, 2, 16) + 0.5 * noise(652, x, y, 1, 16))), top = fill((x, y) -> ramp(MINT, 0.2 + 0.4 * noise(661, x, y, 4, 16) + 0.4 * noise(662, x, y, 1, 16))), side = img(16, 16);
        save(soil, "block/sky_soil");
        save(top, "block/sky_grass_top");
        side.getGraphics().drawImage(soil, 0, 0, null);
        Random r = new Random(607);
        for (int x = 0; x < 16; x++) { int d = 2 + r.nextInt(4); for (int y = 0; y < d; y++) p(side, x, y, top.getRGB(x, y) & 0xFFFFFF); p(side, x, d, MINT[4]); }
        save(side, "block/sky_grass_side");

        i = fill((x, y) -> ramp(BARK, 0.15 + 0.6 * noise(671, x, y / 4.0, 2, 16) + 0.25 * noise(672, x, y, 1, 16)));
        for (int[] m : new int[][] {{2, 5}, {9, 2}, {12, 10}, {5, 13}}) rect(i, m[0], m[1], 3, 1, BARK[4]);
        save(i, "block/galewood_log");
        save(fill((x, y) -> { double d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5)); return d > 7 ? BARK[3] : (int) d % 2 == 0 ? 0xE8D3AE : 0xD3B98F; }), "block/galewood_log_top");
        save(fill((x, y) -> y % 4 == 3 || x == (y / 4 * 7 + 3) % 16 ? 0xA8865E : ramp(new int[] {0xEBD6B0, 0xDFC79D, 0xD1B689}, noise(631 + y / 4, x / 2.0, y, 1, 16))), "block/galewood_planks");
        save(fill((x, y) -> { double v = 0.5 * noise(641, x, y, 2, 16) + 0.5 * noise(642, x, y, 1, 16); return v > 0.27 ? ramp(AMBER, v) : -1; }), "block/galewood_leaves");
        save(art(AMBER, BARK, "................", "................", "......001.......", "....0011122.....", "...001112223....", "...011122233....", "....1122233.....", "......b23.......", "...01..b........", "...112.b........", ".....2bb..01....", ".......b.112....",
                ".......bb2......", ".......b........", ".......c........", "................"), "block/galewood_sapling");
        save(art(SPARK, MINT, "................", "......0..0......", ".....0100010....".substring(0, 16), "....011221110...".substring(0, 16), ".....1233210....", "....012344210...", "....012344210...", ".....1233210....",
                "....011221110...".substring(0, 16), "......0.10......", ".......c........", "....b..c..b.....", ".....b.c.b......", "......bcb.......", ".......c........", ".......d........"), "block/sunpetal");
        i = img(16, 16);
        r = new Random(619);
        for (int k = 0; k < 9; k++) { int x = 1 + r.nextInt(13), hh = 8 + r.nextInt(7); for (int y = 0; y < hh; y++) { int bend = y > hh * 2 / 3 ? 1 : 0; p(i, x + bend, 15 - y, y > hh - 4 ? AMBER[Math.min(3, hh - y)] : MINT[Math.max(1, 4 - y * 4 / hh)]); } }
        save(i, "block/wind_reed");
        i = stone(605, GALE);
        for (int[] at : new int[][] {{3, 2}, {11, 3}, {7, 6}, {2, 9}, {12, 9}, {6, 12}}) {
            for (int[] q : new int[][] {{-1, 0}, {-1, 1}, {0, -1}, {1, -1}, {2, 0}, {2, 1}, {0, 2}, {1, 2}}) p(i, at[0] + q[0], at[1] + q[1], 0x4A4268);
            p(i, at[0], at[1], STORM[0]); p(i, at[0] + 1, at[1], STORM[1]); p(i, at[0], at[1] + 1, STORM[2]); p(i, at[0] + 1, at[1] + 1, STORM[3]);
        }
        save(i, "block/galestone_stormite_ore");
        i = stone(609, GALE);
        for (int k = 0; k < 16; k++) { p(i, k, 0, GALE[0]); p(i, 0, k, GALE[0]); p(i, k, 15, GALE[4]); p(i, 15, k, GALE[4]); }
        rect(i, 2, 2, 12, 12, 0x23203A);
        for (int k = 3; k < 13; k += 2) { rect(i, 2, k, 12, 1, SILVER[2]); rect(i, 2, k + 1, 12, 1, 0x35305A); }
        rect(i, 7, 2, 2, 12, SILVER[3]);
        save(i, "block/gale_vent_top");
        i = bricks(GALE);
        rect(i, 3, 5, 10, 7, 0x23203A); for (int k = 6; k < 12; k += 2) rect(i, 3, k, 10, 1, SILVER[2]);
        save(i, "block/gale_vent_side");

        int[] black = {0x57505C, 0x3F3945, 0x2C2733, 0x1D1924, 0x100D16};
        for (boolean lit : new boolean[] {true, false}) {
            i = bricks(black);
            int[] g = lit ? DUSK : black;
            for (int y = 1; y < 15; y++) for (int x = 1; x < 15; x++) { // a drain in the floor of the world
                double dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy), s = Math.sin(Math.atan2(dy, dx) * 3 + d * 1.2);
                p(i, x, y, d > 6.8 ? black[4] : d < 1.8 ? 0x050308 : s > 0.4 ? g[d < 4 ? 0 : 1] : s > -0.2 ? g[2] : g[4]);
            }
            save(i, "block/rift_altar_top" + (lit ? "" : "_spent"));
        }
        i = bricks(black);
        rect(i, 0, 0, 16, 2, DUSK[3]); rect(i, 0, 2, 16, 1, black[4]); rect(i, 0, 13, 16, 3, black[1]);
        for (int x = 1; x < 15; x += 3) for (int y = 4; y < 12; y++) p(i, x + (y / 2 % 2), y, DUSK[y < 7 ? 1 : 2]);
        save(i, "block/rift_altar_side");

        int frames = 16;
        i = img(16, 16 * frames);
        for (int f = 0; f < frames; f++) for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double s = 0.6 * noise(681, (x + f) % 16, y, 4, 16) + 0.4 * noise(682, x, (y + 16 - f) % 16, 4, 16), v = Math.max(0, Math.min(1, (s - 0.25) * 1.8));
            i.setRGB(x, f * 16 + y, 0xD0000000 | (v < 0.5 ? mix(0x6A6FD0, 0xF7A36B, v * 2) : mix(0xF7A36B, 0xFFF6D0, v * 2 - 1)));
        }
        save(i, "block/sky_portal");
        Files.writeString(tex.resolve("block/sky_portal.png.mcmeta"), "{\"animation\":{\"frametime\":3,\"interpolate\":true}}");

        // items
        i = art(STORM, GOLD, "................", "..........0..0..", "........0.1.10..", ".........112....", "........1122110.", "..........211...", "........0.1.10..", "........ab0..0..", ".......ab.......", "......ab........", ".....ab.........", "....abc.........", "...ab.c.........", "..abc...........", "..b.c...........", "................");
        outline(i, STORM[4]); save(i, "item/sky_key");
        i = img(16, 16);
        for (int x = 1; x < 15; x++) { double t = (x - 7.5) / 7; int y0 = 3 + (int) Math.round(t * t * 3), y1 = 9 - (int) Math.round(Math.abs(t) * 2); for (int y = y0; y <= y1; y++) p(i, x, y, x % 4 == 3 ? 0x6F78F2 : ramp(PUFF, 0.9 - (y - y0) * 0.12)); }
        line(i, 2, 8, 7, 13, BARK[2]); line(i, 13, 8, 8, 13, BARK[3]); rect(i, 6, 13, 4, 1, BARK[3]); p(i, 7, 6, AMBER[1]); p(i, 8, 6, AMBER[2]);
        outline(i, 0x3A3557); save(i, "item/skysail");
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy), s = Math.sin(Math.atan2(dy, dx) * 2 + d * 1.1);
            if (d < 6.3) p(i, x, y, d < 2 ? 0x07040C : s > 0.3 ? DUSK[1] : s > -0.2 ? DUSK[2] : DUSK[4]);
        }
        p(i, 5, 4, 0xFFFFFF); p(i, 4, 5, DUSK[0]); outline(i, 0x160A30); save(i, "item/rift_core");
        for (Object[] e : new Object[][] {{"zephyr", 0xF1EEF8, 0x8F8BA8}, {"stormhawk", 0x4A4478, 0xFFD25E}, {"temple_sentinel", 0xBBAFA6, 0x6F78F2}}) {
            i = img(16, 16);
            int base = (int) e[1];
            for (int y = 1; y < 15; y++) for (int x = 2; x < 14; x++) {
                double dx = (x - 7.5) / (y < 8 ? 4.6 + (y - 8) * 0.18 : 5.2), dy = (y - 8.5) / 6.4;
                if (dx * dx + dy * dy < 1) p(i, x, y, mix(noise(91, x, y, 2, 16) > 0.62 ? (int) e[2] : base, 0, Math.max(0, dx * 0.3)));
            }
            outline(i, mix(base, 0, 0.6)); save(i, "item/" + e[0] + "_spawn_egg");
        }

        // creatures: skin, then what of it glows
        i = img(64, 64);
        box(i, 0, 0, 12, 9, 12, PUFF, 700, 0.05); box(i, 0, 21, 6, 6, 8, PUFF, 701, 0.1); box(i, 28, 21, 7, 4, 7, PUFF, 702, 0); box(i, 0, 35, 3, 5, 3, GLOOM, 703, 0);
        rect(i, 13, 14, 3, 1, GLOOM[3]); rect(i, 20, 14, 3, 1, GLOOM[3]); p(i, 16, 15, GLOOM[3]); p(i, 19, 15, GLOOM[3]); // a frown
        rect(i, 14, 15, 2, 2, STORM[2]); rect(i, 20, 15, 2, 2, STORM[2]); rect(i, 16, 18, 4, 2, GLOOM[4]);
        eyes("zephyr", i, new int[][] {{14, 15, 2, 2}, {20, 15, 2, 2}});
        i = img(64, 64);
        int[] feather = {0x7C74B8, 0x5D5696, 0x453F76, 0x302B57, 0x1D1A38};
        box(i, 0, 0, 6, 5, 12, feather, 710, 0); box(i, 36, 0, 5, 5, 5, feather, 711, 0); box(i, 36, 10, 2, 2, 3, SPARK, 712, 0.1); box(i, 0, 17, 10, 1, 8, feather, 713, 0); box(i, 0, 26, 9, 1, 6, feather, 714, 0.05); box(i, 0, 33, 6, 1, 7, feather, 715, 0);
        for (int x = 8; x < 28; x++) for (int y = 22; y < 25; y++) if ((x + y) % 3 == 0) p(i, x, y, SPARK[y == 24 ? 1 : 2]); // gold along the edge of the wings
        for (int x = 6; x < 24; x++) for (int y = 30; y < 32; y++) if ((x + y) % 3 == 0) p(i, x, y, SPARK[1]);
        rect(i, 41, 6, 1, 1, SPARK[0]); rect(i, 45, 6, 1, 1, SPARK[0]); rect(i, 40, 6, 1, 1, SPARK[0]); rect(i, 46, 6, 1, 1, SPARK[0]);
        eyes("stormhawk", i, new int[][] {{40, 6, 2, 1}, {45, 6, 2, 1}, {6, 30, 18, 2}});
        i = body(GALE, GALE, GALE, 720);
        rect(i, 8, 11, 8, 2, 0x2A2638); rect(i, 9, 11, 2, 2, STORM[1]); rect(i, 13, 11, 2, 2, STORM[1]); rect(i, 11, 8, 2, 8, GALE[0]);
        rect(i, 20, 20, 8, 1, GOLD[1]); rect(i, 16, 30, 24, 1, GOLD[2]); rect(i, 40, 20, 16, 2, GOLD[1]); rect(i, 40, 28, 16, 1, GOLD[2]); rect(i, 0, 28, 16, 1, GOLD[2]);
        for (int k = 0; k < 6; k++) { p(i, 21 + k, 22 + k, STORM[1]); p(i, 26 - k, 22 + k, STORM[1]); } // the storm shines through the cracks
        for (int[] q : new int[][] {{45, 23}, {46, 24}, {45, 25}, {46, 26}, {5, 21}, {6, 22}, {5, 23}, {6, 24}}) p(i, q[0], q[1], STORM[1]);
        eyes("temple_sentinel", i, new int[][] {{9, 11, 2, 2}, {13, 11, 2, 2}, {21, 22, 1, 1}, {22, 23, 1, 1}, {23, 24, 1, 1}, {24, 25, 1, 1}, {25, 26, 1, 1}, {26, 27, 1, 1}, {26, 22, 1, 1}, {25, 23, 1, 1}, {24, 24, 1, 1}, {23, 25, 1, 1}, {22, 26, 1, 1}, {21, 27, 1, 1}});
    }
    static final int[] BLOOD = {0xFFB3B3, 0xE8485A, 0xC4283C, 0x7E1424, 0x3A0A14};

    // ------------------------------------------------------------------ the Fungal Forest
    static final int[] SPOREROCK = {0x9FA8A0, 0x7F8C86, 0x66736F, 0x4E5A5A, 0x353F42}, HUMUS = {0x8A6A58, 0x6E5247, 0x563F3A, 0x42302F, 0x2D2023}, LICHEN = {0x9FF0C8, 0x5FCFA6, 0x3A9F88, 0x2A7470, 0x1C4F55},
            TEAL = {0xD8FFF4, 0x7DF5DE, 0x2FCDBB, 0x1A8F93, 0x105A68}, ROSE = {0xFFE3F4, 0xFF9AD5, 0xE858AE, 0xA83487, 0x621F5C}, MIRE = {0xF4FFC0, 0xC4F060, 0x86C93A, 0x54902F, 0x2F5A26}, BLIGHT = {0xB59BE0, 0x7F62B8, 0x573F8C, 0x3A2963, 0x221840},
            GILL = {0xFFF9DC, 0xFFE9AE, 0xF2CB86, 0xCB9A62, 0x8E6647}, STEM = {0xF3EAD8, 0xDCCFBC, 0xBFB09F, 0x998B80, 0x6D625D};

    /** A cap: dark skin, with round spots that let the light out. */
    static BufferedImage capTexture(int[] c, long seed, int[][] spots) {
        return fill((x, y) -> {
            double best = 9;
            for (int[] s : spots) best = Math.min(best, Math.hypot(Math.min(Math.abs(x - s[0]), 16 - Math.abs(x - s[0])), Math.min(Math.abs(y - s[1]), 16 - Math.abs(y - s[1]))) - s[2]);
            if (best < 0) return best < -1 ? c[0] : c[1];
            return best < 0.9 ? c[3] : ramp(new int[] {mix(c[1], c[2], 0.55), c[2], c[2], mix(c[2], c[3], 0.6)}, 0.15 + 0.6 * noise(seed, x, y, 4, 16) + 0.25 * noise(seed + 1, x, y, 1, 16));
        });
    }

    static void fungal() throws Exception {
        save(stone(805, SPOREROCK), "block/sporestone");
        save(bricks(SPOREROCK), "block/sporestone_bricks");
        BufferedImage i = bricks(SPOREROCK);
        for (int[] c : new int[][] {{3, 0}, {4, 1}, {4, 2}, {5, 3}, {6, 4}, {6, 5}, {7, 6}, {5, 4}, {11, 8}, {10, 9}, {10, 10}, {9, 11}, {8, 12}, {12, 11}, {13, 12}}) { p(i, c[0], c[1], 0x1E2A2C); p(i, c[0] + 1, c[1], LICHEN[2]); }
        save(i, "block/cracked_sporestone_bricks");
        i = stone(809, SPOREROCK);
        for (int k = 0; k < 16; k++) { p(i, k, 0, SPOREROCK[0]); p(i, 0, k, SPOREROCK[0]); p(i, k, 15, SPOREROCK[4]); p(i, 15, k, SPOREROCK[4]); }
        rect(i, 2, 2, 12, 12, SPOREROCK[3]);
        for (int x = 3; x < 13; x++) for (int y = 3; y < 9; y++) if (Math.hypot(x - 7.5, (y - 8.5) * 1.05) < 5.2) p(i, x, y, y < 5 ? TEAL[2] : TEAL[3]); // a mushroom
        rect(i, 6, 9, 4, 4, SPOREROCK[1]); rect(i, 9, 9, 1, 4, SPOREROCK[2]); p(i, 6, 5, TEAL[0]); p(i, 9, 6, TEAL[0]); p(i, 5, 7, TEAL[1]);
        save(i, "block/chiseled_sporestone");
        i = stone(805, SPOREROCK);
        for (int[] at : new int[][] {{3, 2}, {11, 3}, {7, 6}, {2, 9}, {12, 9}, {6, 12}}) {
            for (int[] q : new int[][] {{-1, 0}, {-1, 1}, {0, -1}, {1, -1}, {2, 0}, {2, 1}, {0, 2}, {1, 2}}) p(i, at[0] + q[0], at[1] + q[1], 0x26392F);
            p(i, at[0], at[1], SPORE[0]); p(i, at[0] + 1, at[1], SPORE[1]); p(i, at[0], at[1] + 1, SPORE[2]); p(i, at[0] + 1, at[1] + 1, PINK[2]);
        }
        save(i, "block/sporestone_sporite_ore");

        BufferedImage soil = fill((x, y) -> h(811, x, y, 16) > 0.955 ? LICHEN[1] : ramp(HUMUS, 0.5 * noise(812, x, y, 2, 16) + 0.5 * noise(813, x, y, 1, 16)));
        BufferedImage top = fill((x, y) -> h(821, x, y, 16) > 0.965 ? TEAL[0] : ramp(LICHEN, 0.1 + 0.45 * noise(822, x, y, 4, 16) + 0.35 * noise(823, x, y, 1, 16))), side = img(16, 16);
        save(soil, "block/fungal_soil");
        save(top, "block/spore_grass_top");
        side.getGraphics().drawImage(soil, 0, 0, null);
        Random r = new Random(807);
        for (int x = 0; x < 16; x++) { int d = 2 + r.nextInt(4); for (int y = 0; y < d; y++) p(side, x, y, top.getRGB(x, y) & 0xFFFFFF); p(side, x, d, LICHEN[4]); }
        save(side, "block/spore_grass_side");

        save(capTexture(TEAL, 830, new int[0][]), "block/glowcap"); save(capTexture(TEAL, 830, new int[][] {{8, 8, 5}, {1, 2, 1}}), "block/glowcap_spot");
        save(capTexture(ROSE, 834, new int[0][]), "block/rosecap"); save(capTexture(ROSE, 834, new int[][] {{8, 8, 5}, {1, 2, 1}}), "block/rosecap_spot");
        save(capTexture(MIRE, 838, new int[0][]), "block/mirecap"); save(capTexture(MIRE, 838, new int[][] {{8, 8, 5}, {1, 2, 1}}), "block/mirecap_spot");
        save(capTexture(BLIGHT, 842, new int[0][]), "block/blightcap"); save(capTexture(BLIGHT, 842, new int[][] {{8, 8, 5}, {1, 2, 1}}), "block/blightcap_spot");
        save(fill((x, y) -> { int c = Math.floorMod(x + (int) Math.round(Math.sin(y * Math.PI / 8) * 0.8), 4); return c == 3 ? GILL[4] : c == 0 ? GILL[1] : ramp(new int[] {GILL[0], GILL[1], GILL[2]}, noise(846, x, y, 2, 16)); }), "block/cap_gills");
        save(fill((x, y) -> { double d = Math.hypot(x - 7.5, y - 7.5); return d > 9.4 ? SPORE[4] : d > 7.6 ? SPORE[2] : mix(0xFDFFE8, SPORE[1], Math.min(1, d / 8 + 0.3 * noise(848, x, y, 4, 16) - 0.1)); }), "block/spore_lamp");
        i = fill((x, y) -> ramp(new int[] {STEM[0], STEM[1], STEM[1], STEM[2]}, 0.1 + 0.55 * noise(851, x, 0, 1, 16) + 0.2 * noise(852, x, y, 2, 16) + 0.12 * noise(853, x, y, 1, 16)));
        save(i, "block/fungal_stem");
        save(fill((x, y) -> { double d = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5)); return d > 7 ? STEM[3] : d > 5 ? STEM[1] : ramp(new int[] {GILL[0], STEM[0], STEM[1]}, noise(855, x, y, 2, 16)); }), "block/fungal_stem_top");
        save(fill((x, y) -> y % 4 == 3 || x == (y / 4 * 7 + 3) % 16 ? 0x7D6A72 : ramp(new int[] {0xD8C3C0, 0xC6AEB0, 0xB39A9F}, noise(858 + y / 4, x / 2.0, y, 1, 16))), "block/fungal_planks");

        // plants
        save(art(TEAL, STEM, "................", "................", "................", "................", "................", "......011.......", ".....01121......", "....0121123.....", "....1112233.....", "......bc........", "......bc........", "......bc...01...", ".......b..0112..",
                ".......bc..bb...", ".......bc..b....", ".......bc.bc...."), "block/glowcap_spore");
        save(art(TEAL, STEM, "................", "................", "................", "....0011........", "...011122.......", "..01121123......", "..11222233......", ".....bc.........", ".....bc....01...", ".....bc...0112..", ".....bc...1123..", "..0..b.....b....", ".012.bc....b....",
                "..b..bc...bc....", "..bc.bc...b.....", "...b.bc..bc....."), "block/glowshroom");
        save(art(ROSE, LICHEN, "................", "......cc........", ".....c..c.......", "....c...cc......", "....c....0......", "...00...011.....", "..0112..1112....", "..1122..1223....", "..1.2...2.3.....", ".......c........", "...c...c...c....", "....c..c..c.....",
                ".....c.c.c......", "......ccc.......", ".......d........", ".......d........"), "block/bellbloom");
        i = img(16, 16);
        r = new Random(819);
        for (int k = 0; k < 9; k++) { int x = 1 + r.nextInt(13), hh = 6 + r.nextInt(7), lean = r.nextInt(3) - 1; for (int y = 0; y < hh; y++) { int bend = y > hh / 2 ? lean : 0; p(i, x + bend, 15 - y, y == hh - 1 ? TEAL[1] : LICHEN[Math.max(1, 4 - y * 4 / hh)]); if (y % 3 == 2 && y < hh - 1) p(i, x + bend + (y % 2 == 0 ? 1 : -1), 15 - y, LICHEN[2]); } }
        save(i, "block/spore_fern");

        // Pandea's altar: a sick eye in a ring of roots
        for (boolean lit : new boolean[] {true, false}) {
            i = bricks(BLIGHT);
            int[] g = lit ? SPORE : SPOREROCK;
            for (int y = 1; y < 15; y++) for (int x = 1; x < 15; x++) {
                double dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy), s = Math.sin(Math.atan2(dy, dx) * 6 + d * 0.8);
                p(i, x, y, d > 6.8 ? BLIGHT[4] : d < 1.6 ? 0x0B0714 : d < 3.6 ? g[d < 2.7 ? 0 : 1] : s > 0.2 ? g[2] : BLIGHT[4]);
            }
            save(i, "block/plague_altar_top" + (lit ? "" : "_spent"));
        }
        i = bricks(BLIGHT);
        rect(i, 0, 0, 16, 2, SPORE[2]); rect(i, 0, 2, 16, 1, BLIGHT[4]); rect(i, 0, 13, 16, 3, BLIGHT[1]);
        for (int x = 1; x < 15; x += 2) { int len = 3 + x * 5 % 7; for (int y = 0; y < len; y++) p(i, x, 3 + y, SPORE[Math.min(3, y / 2 + 1)]); }
        save(i, "block/plague_altar_side");

        int frames = 16;
        i = img(16, 16 * frames);
        for (int f = 0; f < frames; f++) for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double s = 0.6 * noise(881, (x + f) % 16, y, 4, 16) + 0.4 * noise(882, x, (y + 16 - f) % 16, 4, 16), v = Math.max(0, Math.min(1, (s - 0.25) * 1.8));
            i.setRGB(x, f * 16 + y, 0xD0000000 | (v < 0.5 ? mix(0x4A2A7A, 0x2FCDBB, v * 2) : mix(0x2FCDBB, 0xEBFFC9, v * 2 - 1)));
        }
        save(i, "block/fungal_portal");
        Files.writeString(tex.resolve("block/fungal_portal.png.mcmeta"), "{\"animation\":{\"frametime\":3,\"interpolate\":true}}");

        // items
        i = art(TEAL, SPORE, "................", "..........000...", ".........01110..", "........0112112.", "........1122223.", "..........ab....", ".........ab.....", "........ab......", ".......ab.......", "......ab........", ".....ab.........", "....abc.........", "...ab.c.........", "..abc...........", "..b.c...........", "................");
        outline(i, TEAL[4]); save(i, "item/fungal_key");
        i = img(16, 16);
        for (int y = 2; y < 14; y++) for (int x = 1; x < 15; x++) {
            double dx = Math.abs(x - 7.5) / 6.2, dy = (y - 5.5) / 6.5, d = dx * dx + Math.pow(dy - Math.sqrt(dx) * 0.45 + 0.15, 2);
            if (d < 0.95) p(i, x, y, noise(891, x, y, 2, 16) > 0.68 ? SPORE[1] : d > 0.7 ? BLIGHT[3] : d > 0.35 ? BLIGHT[2] : BLIGHT[1]);
        }
        p(i, 4, 5, SPORE[0]); p(i, 5, 4, SPORE[0]); outline(i, 0x120A22); save(i, "item/plague_heart");
        for (Object[] e : new Object[][] {{"sporeling", 0xDCCFBC, 0x2FCDBB}, {"dusk_beetle", 0x3A2963, 0x86C93A}, {"myconid", 0xBFB09F, 0xE858AE}}) {
            i = img(16, 16);
            int base = (int) e[1];
            for (int y = 1; y < 15; y++) for (int x = 2; x < 14; x++) {
                double dx = (x - 7.5) / (y < 8 ? 4.6 + (y - 8) * 0.18 : 5.2), dy = (y - 8.5) / 6.4;
                if (dx * dx + dy * dy < 1) p(i, x, y, mix(noise(91, x, y, 2, 16) > 0.62 ? (int) e[2] : base, 0, Math.max(0, dx * 0.3)));
            }
            outline(i, mix(base, 0, 0.6)); save(i, "item/" + e[0] + "_spawn_egg");
        }

        // creatures: skin, then what of it glows
        i = img(64, 64);
        box(i, 0, 0, 6, 6, 6, STEM, 900, 0.05); box(i, 0, 14, 12, 5, 12, TEAL, 901, 0.12); box(i, 0, 32, 8, 3, 8, TEAL, 902, 0.05); box(i, 36, 0, 2, 3, 2, STEM, 903, 0.2);
        rect(i, 7, 9, 1, 2, 0x1A1420); rect(i, 10, 9, 1, 2, 0x1A1420); // eyes under the cap
        int[][] dots = {{15, 17, 2, 2}, {20, 21, 3, 2}, {13, 23, 2, 1}, {3, 27, 2, 2}, {15, 28, 2, 2}, {21, 27, 2, 2}, {28, 28, 2, 2}, {40, 27, 2, 2}, {11, 34, 2, 2}, {9, 41, 2, 1}};
        for (int[] q : dots) rect(i, q[0], q[1], q[2], q[3], TEAL[0]);
        eyes("sporeling", i, dots);
        i = img(64, 64);
        int[] shell = {0x8A78C8, 0x5F4E9C, 0x43357A, 0x2C2256, 0x181234};
        box(i, 0, 0, 12, 7, 16, shell, 910, 0.05); box(i, 0, 24, 8, 5, 5, shell, 911, 0.15); box(i, 28, 24, 2, 2, 7, GILL, 912, 0.1); box(i, 48, 24, 1, 6, 1, shell, 913, 0.3);
        rect(i, 21, 0, 2, 16, shell[4]); // the seam between the wings
        rect(i, 28, 0, 12, 16, HUMUS[2]); for (int y = 1; y < 16; y += 3) rect(i, 28, y, 12, 1, HUMUS[4]); // the soft belly
        int[][] marks = {{18, 3, 2, 2}, {24, 3, 2, 2}, {17, 8, 2, 3}, {25, 8, 2, 3}, {18, 13, 2, 1}, {24, 13, 2, 1}, {6, 30, 1, 2}, {11, 30, 1, 2}};
        for (int[] q : marks) rect(i, q[0], q[1], q[2], q[3], q[1] >= 30 ? SPARK[1] : MIRE[1]);
        eyes("dusk_beetle", i, marks);
        i = body(STEM, STEM, STEM, 920);
        rect(i, 9, 11, 2, 2, 0x231722); rect(i, 13, 11, 2, 2, 0x231722); p(i, 10, 12, ROSE[1]); p(i, 13, 12, ROSE[1]); rect(i, 10, 14, 4, 1, STEM[4]);
        for (int k = 0; k < 26; k++) p(i, (int) (h(921, k, 0, 64) * 56), 18 + (int) (h(921, k, 1, 64) * 13), LICHEN[1 + k % 3]);
        box(i, 0, 32, 14, 5, 14, ROSE, 922, 0.1); box(i, 0, 52, 8, 3, 8, ROSE, 923, 0.05);
        int[][] lights = {{10, 12, 1, 1}, {13, 12, 1, 1}, {16, 34, 3, 2}, {23, 39, 3, 3}, {17, 42, 2, 2}, {3, 47, 2, 2}, {16, 48, 3, 2}, {23, 47, 2, 2}, {33, 48, 3, 2}, {46, 47, 3, 2}, {10, 54, 2, 2}};
        for (int[] q : lights) if (q[1] > 20) rect(i, q[0], q[1], q[2], q[3], ROSE[0]);
        eyes("myconid", i, lights);
    }

    static final int[] CLOTH = {0xC98BFF, 0x9A4FE0, 0x6E2DB4, 0x451A7C, 0x230B45}, SUIT = {0x5A4A72, 0x3A2C52, 0x261B3A, 0x171026, 0x0A0614}, PALE = {0xFFF4EA, 0xEBD6CC, 0xC9AFAA, 0x927A80, 0x55454F};
    static final int[] HIDE = {0x4A6A74, 0x304C57, 0x1F3640, 0x13242C, 0x081217}, BELLY = {0xC4D2CC, 0x9DB0AC, 0x788E8C, 0x566B6B, 0x36484A}, DEEP = {0x8FF5E0, 0x35C7B4, 0x1B8079, 0x0F4A4B, 0x062224};

    /** The Magician and the Shadow Shark, and everything they bring along. */
    static void fungalBosses() throws Exception {
        BufferedImage i, e;
        for (boolean lit : new boolean[] {true, false}) {
            // a top hat seen from above, with a star in it
            i = bricks(SPOREROCK);
            for (int y = 1; y < 15; y++) for (int x = 1; x < 15; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5), a = Math.atan2(y - 7.5, x - 7.5);
                p(i, x, y, d > 7 ? CLOTH[3] : d > 5.4 ? SUIT[d > 6.3 ? 1 : 2] : d > 4.6 ? SPARK[lit ? 1 : 4] : d < 1.2 + 2.4 * Math.pow(Math.abs(Math.cos(a * 2)), 5) ? lit ? SPARK[0] : SUIT[1] : lit ? CLOTH[3] : SUIT[4]);
            }
            save(i, "block/magic_hat_top" + (lit ? "" : "_spent"));
            // an eye with a slit, and teeth around it
            i = stone(330, HIDE);
            for (int y = 1; y < 15; y++) for (int x = 1; x < 15; x++) {
                double dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy), a = Math.atan2(dy, dx);
                p(i, x, y, d > 7 ? HIDE[4] : d > 6.6 - 1.9 * Math.abs(Math.sin(a * 5)) ? BELLY[0] : d > 4.4 ? HIDE[4] : Math.abs(dx) < 1 && d < 4 ? 0x04080A : lit ? DEEP[d < 2.6 ? 0 : 1] : HIDE[2]);
            }
            save(i, "block/sunken_idol_top" + (lit ? "" : "_spent"));
        }
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p(i, x, y, y < 2 || y > 13 ? SPARK[y == 0 || y == 14 ? 1 : 2] : CLOTH[(int) Math.round(2 + 1.4 * Math.sin(x * 1.57))]);
        for (int[] q : new int[][] {{7, 5}, {8, 5}, {6, 6}, {7, 6}, {8, 6}, {9, 6}, {5, 7}, {6, 7}, {7, 7}, {8, 7}, {9, 7}, {10, 7}, {6, 8}, {7, 8}, {8, 8}, {9, 8}, {7, 9}, {8, 9}}) p(i, q[0], q[1], SPARK[1]);
        save(i, "block/magic_hat_side");
        i = stone(331, HIDE);
        rect(i, 0, 0, 16, 1, HIDE[0]); rect(i, 0, 13, 16, 3, HIDE[4]);
        for (int x = 0; x < 16; x++) { int up = 4 + (x % 4 < 2 ? x % 4 : 3 - x % 4) * 2, low = 12 - (x % 4 < 2 ? x % 4 : 3 - x % 4) * 2; for (int y = 4; y < 12; y++) p(i, x, y, y <= up || y >= low ? BELLY[y % 3 == 0 ? 1 : 0] : DEEP[4]); }
        for (int x = 1; x < 16; x += 4) { rect(i, x, 2, 2, 1, DEEP[1]); p(i, x, 13, LICHEN[2]); p(i, x + 1, 14, LICHEN[3]); }
        save(i, "block/sunken_idol_side");

        for (Object[] s : new Object[][] {{"magician", 0x451A7C, 0xFFE066}, {"shadow_shark", 0x1F3640, 0x35C7B4}}) {
            int base = (int) s[1];
            i = img(16, 16);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                double d = Math.hypot((x - 7.5) / (y < 8 ? 4.6 : 5.4), (y - 8.5) / 6.4);
                if (d < 1) p(i, x, y, h(660 + base % 97, x / 2, y / 2, 64) > 0.68 ? (int) s[2] : mix(base, x < 7 && y < 8 ? 0xFFFFFF : 0, 0.18));
            }
            outline(i, mix(base, 0, 0.6)); save(i, "item/" + s[0] + "_spawn_egg");
        }

        // the Magician, 128x64: half his face is a white mask, tail coat over a red waistcoat
        i = img(128, 64); e = img(128, 64);
        box(i, 0, 0, 8, 8, 8, PALE, 670, 0); box(i, 16, 16, 8, 12, 4, SUIT, 671, 0); box(i, 40, 16, 4, 12, 4, SUIT, 672, 0); box(i, 0, 16, 4, 12, 4, SUIT, 673, 0.15);
        box(i, 64, 0, 14, 21, 1, CLOTH, 674, 0.05); box(i, 64, 24, 14, 1, 14, SUIT, 675, 0.1); box(i, 0, 34, 9, 11, 9, SUIT, 676, 0.05);
        rect(i, 0, 0, 32, 10, SUIT[4]); rect(i, 0, 10, 8, 4, SUIT[4]); rect(i, 16, 10, 16, 4, SUIT[4]); // black hair
        rect(i, 12, 9, 4, 7, 0xFFFFFF); rect(i, 12, 15, 4, 1, 0xD8D0E8); // the mask
        rect(i, 9, 11, 2, 2, 0x2A1830); rect(i, 13, 11, 2, 2, 0x2A1830); rect(i, 13, 13, 1, 2, CLOTH[2]); // a tear below the eye
        rect(i, 9, 14, 6, 1, 0x7A2436); p(i, 8, 13, 0x7A2436); p(i, 15, 13, 0x7A2436); // the smile
        rect(i, 22, 20, 4, 9, 0xB4283C); rect(i, 22, 20, 1, 9, 0x7E1424); rect(i, 25, 20, 1, 9, 0x7E1424); for (int y = 22; y < 29; y += 2) p(i, 23, y, SPARK[1]);
        rect(i, 21, 20, 6, 1, 0xFFFFFF); rect(i, 22, 21, 4, 1, 0xE8485A); p(i, 20, 23, 0xE8485A); p(i, 27, 23, SPARK[1]);
        rect(i, 40, 28, 16, 4, 0xF4F0FF); rect(i, 40, 27, 16, 1, SPARK[2]); rect(i, 44, 16, 4, 4, CLOTH[2]); // white gloves
        rect(i, 0, 29, 16, 3, 0x0A0614); rect(i, 0, 28, 16, 1, SPARK[3]);
        rect(i, 0, 49, 36, 3, CLOTH[1]); rect(i, 0, 49, 36, 1, SPARK[1]); // the ribbon of the hat, a card behind it
        rect(i, 12, 46, 3, 5, 0xFFFFFF); p(i, 13, 48, 0xC4283C); rect(i, 78, 38, 14, 1, SPARK[2]);
        for (int x = 64; x < 94; x++) { int cut = x * 5 % 4; for (int y = 22 - cut; y < 22; y++) i.setRGB(x, y, 0); }
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            p(t, 10, 11, SPARK[1]); p(t, 13, 11, CLOTH[0]); p(t, 14, 11, CLOTH[0]);
            for (int k = 0; k < 9; k++) { int x = 66 + k * 5 % 26, y = 3 + k * 7 % 15; p(t, x, y, SPARK[1]); if (k % 2 == 0) { p(t, x + 1, y, SPARK[2]); p(t, x, y + 1, SPARK[2]); } } // stars on the cape
        }
        save(i, "entity/magician"); save(e, "entity/magician_eyes");
        ghost(i, "phantom_ghost", 0xB9A2FF, 0.62);

        // the Shadow Shark, 128x64: dark above, pale below, with veins that glow
        i = img(128, 64); e = img(128, 64);
        int[][] parts = {{0, 0, 12, 10, 18}, {60, 0, 10, 7, 10}, {100, 0, 8, 4, 6}, {60, 18, 8, 2, 12}, {104, 34, 2, 11, 7}, {66, 34, 11, 1, 6}, {0, 28, 8, 7, 12}, {40, 42, 4, 4, 9}, {0, 47, 1, 12, 5}, {14, 47, 1, 8, 4}};
        for (int k = 0; k < parts.length; k++) {
            int[] q = parts[k];
            box(i, q[0], q[1], q[2], q[3], q[4], HIDE, 680 + k, k == 4 || k > 7 ? 0.2 : 0);
            if (k == 4 || k > 7) continue;
            int u = q[0], v = q[1], w = q[2], hh = q[3], d = q[4];
            for (int y = 0; y < d; y++) for (int x = 0; x < w; x++) p(i, u + d + w + x, v + y, ramp(BELLY, 0.45 + 0.4 * noise(690 + k, x, y, 4, 64)));
            for (int x = 0; x < 2 * (w + d) && hh > 2; x++) for (int y = hh * 6 / 10 + (h(691, x / 2, k, 64) > 0.5 ? 1 : 0); y < hh; y++) p(i, u + x, v + d + y, ramp(BELLY, 0.3 + 0.4 * noise(690 + k, x, y, 2, 64)));
        }
        for (int s = 0; s < 3; s++) { rect(i, 14 - s * 2, 20, 1, 5, HIDE[4]); rect(i, 33 + s * 2, 20, 1, 5, HIDE[4]); } // gills
        rect(i, 72, 18, 8, 12, 0x5A1424); rect(i, 73, 19, 6, 11, 0x32080F);
        for (int x = 60; x < 100; x++) p(i, x, 30, x % 2 == 0 ? 0xF4F8F0 : 0x32080F);
        for (int x = 64; x < 87; x++) p(i, x, 16, x % 2 == 0 ? 0xF4F8F0 : HIDE[4]);
        for (int x = 100; x < 120; x++) p(i, x, 9, x % 2 == 0 ? 0xF4F8F0 : HIDE[4]);
        rect(i, 65, 11, 3, 3, HIDE[4]); rect(i, 82, 11, 3, 3, HIDE[4]);
        rect(i, 22, 6, 1, 9, HIDE[4]); rect(i, 26, 3, 1, 6, HIDE[4]); // old scars
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 66, 12, 2, 1, DEEP[0]); p(t, 67, 13, DEEP[1]); rect(t, 82, 12, 2, 1, DEEP[0]); p(t, 82, 13, DEEP[1]);
            for (int x = 1; x < 17; x++) { int y = 21 + (int) Math.round(Math.sin(x * 0.9) * 1.3); if (x % 5 != 0) { p(t, x, y - 1, DEEP[x % 3 == 0 ? 1 : 2]); p(t, 47 - x, y - 1, DEEP[x % 3 == 0 ? 1 : 2]); } }
            for (int x = 1; x < 11; x++) if (x % 4 != 0) { p(t, x, 42 + x % 2, DEEP[2]); p(t, 31 - x, 42 + x % 2, DEEP[2]); }
            for (int y = 42; y < 50; y += 2) { p(t, 106 + y % 3, y, DEEP[2]); p(t, 115 + y % 3, y, DEEP[2]); }
        }
        save(i, "entity/shadow_shark"); save(e, "entity/shadow_shark_eyes");
        // its shape from above, head at the top
        i = img(32, 64);
        for (int y = 1; y < 63; y++) for (int x = 0; x < 32; x++) {
            double t = y / 63.0, dx = Math.abs(x - 15.5), body = 6.2 * Math.pow(Math.sin(Math.PI * Math.pow(t, 0.62)), 0.8) + 0.5;
            double fin = y > 20 && y < 34 ? Math.max(0, 14 - Math.abs(y - 22 - dx * 0.55) * 3.2) : 0, tail = y > 52 ? Math.max(0, 9 - Math.abs(y - 54 - dx * 0.6) * 3) : 0;
            double edge = Math.max(body, Math.max(fin, tail)) - dx;
            if (edge > 0) i.setRGB(x, y, (int) (255 * Math.min(1, 0.35 + edge * 0.35)) << 24 | 0x03090B);
        }
        save(i, "entity/shark_shadow");
        i = img(64, 64);
        for (int x = 0; x < 64; x++) for (int y = 0; y < 64; y++) {
            double dx = x - 31.5, dy = y - 31.5, r = Math.hypot(dx, dy) / 32;
            if (r > 1) continue;
            double arm = 0.5 + 0.5 * Math.sin(Math.atan2(dy, dx) * 4 + r * 13), foam = Math.max(0, arm - 0.72) * 3.2;
            i.setRGB(x, y, (int) (255 * Math.min(1, (1 - r) * 3) * (0.55 + 0.4 * arm)) << 24 | mix(mix(0x04181C, 0x1B6A70, arm * r), 0xC8F4EC, foam * r) & 0xFFFFFF);
        }
        save(i, "entity/whirlpool");

        // the stage: cloth with a golden hem, falling signs, four sides of a card
        i = img(32, 32);
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            double v = 0.5 + 0.38 * Math.sin(x * Math.PI / 4) + 0.14 * (noise(695, x, y, 4, 32) - 0.5);
            p(i, x, y, y > 28 ? SPARK[y == 29 ? 0 : x % 2 == 0 ? 1 : 3] : y < 2 ? SPARK[2] : ramp(CLOTH, v));
        }
        save(i, "entity/stage_curtain");
        i = img(32, 48);
        for (int col = 0; col < 6; col++) {
            int head = (int) (h(701, col, 0, 64) * 6);
            for (int row = 0; row < 6; row++) {
                double bright = 1 - Math.floorMod(head - row, 6) / 7.0;
                for (int y = 0; y < 6; y++) for (int x = 0; x < 3; x++) if (h(702 + col * 7 + row, x, y, 64) > 0.42) i.setRGB(1 + col * 5 + x, row * 8 + 1 + y, (int) (255 * bright) << 24 | mix(0xB79CFF, 0xFFFFFF, bright > 0.95 ? 0.8 : 0));
            }
        }
        for (int y = 0; y < 48; y++) for (int x = 0; x < 32; x++) if (i.getRGB(x, y) >>> 24 == 0) i.setRGB(x, y, 0x70000000 | 0x3A1A6A);
        save(i, "entity/matrix");
        String[][] pictures = {{"card_damage", ".....#.....", "....###....", "...#####...", "..#######..", ".#########.", "###########", "###########", "####.#.####", ".##..#..##.", "....###....", "...#####..."},
                {"card_stun", "......###..", ".....###...", "....###....", "...###.....", "..#######..", "...#######.", ".....###...", "....###....", "...###.....", "..##.......", ".#........."},
                {"card_heal", ".###...###.", "#####.#####", "###########", "###########", "###########", ".#########.", "..#######..", "...#####...", "....###....", ".....#.....", "..........."}};
        int[] ink = {0xD4202C, 0xE0A400, 0x1E9E3C};
        for (int n = 0; n < 4; n++) {
            i = img(20, 28);
            rect(i, 0, 0, 20, 28, n == 3 ? CLOTH[3] : 0xFFFDF4);
            int frame = n == 3 ? SPARK[1] : ink[n];
            rect(i, 0, 0, 20, 1, frame); rect(i, 0, 27, 20, 1, frame); rect(i, 0, 0, 1, 28, frame); rect(i, 19, 0, 1, 28, frame);
            if (n == 3) for (int y = 2; y < 26; y++) for (int x = 2; x < 18; x++) { double d = Math.hypot(x - 9.5, y - 13.5); if ((x + y) % 4 == 0 || (x - y + 40) % 4 == 0) p(i, x, y, CLOTH[2]); if (d < 5) p(i, x, y, d > 4 ? SPARK[1] : d < 2 ? SPARK[0] : CLOTH[1]); }
            else {
                for (int y = 0; y < 11; y++) for (int x = 0; x < 11; x++) if (pictures[n][y + 1].charAt(x) == '#') p(i, 5 + x - (x > 9 ? 0 : 0), 9 + y, ink[n]);
                for (int[] q : new int[][] {{2, 2}, {15, 23}}) { rect(i, q[0], q[1], 3, 3, ink[n]); p(i, q[0] + 1, q[1] + 1, 0xFFFDF4); }
            }
            for (int[] q : new int[][] {{0, 0}, {19, 0}, {0, 27}, {19, 27}}) i.setRGB(q[0], q[1], 0);
            save(i, "entity/" + (n == 3 ? "card_back" : pictures[n][0]));
        }
    }

    static final int[] IRON = {0x716C78, 0x4C4852, 0x35323B, 0x222027, 0x100F14}, CRIMSON = {0xFF9A80, 0xF0402E, 0xB41C18, 0x6E0F12, 0x32060A};

    static final int[] SCALE = {0x8DB565, 0x567F43, 0x375B36, 0x233F2A, 0x0F2019}, PLATE = {0xE6DDA8, 0xC8B97C, 0xA18F5A, 0x736440, 0x40371F};

    /** Rows of scales over a rectangle, every second row shifted. */
    static void scales(BufferedImage i, int u, int v, int w, int h, int dark) {
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int row = y / 3, in = (x + row % 2 * 2) % 4;
            if (y % 3 == 2 ? in != 0 : in == 0) i.setRGB(u + x, v + y, 0xFF000000 | mix(i.getRGB(u + x, v + y) & 0xFFFFFF, dark, 0.38));
        }
    }

    /** A box with scales on it and pale plates below. */
    static void hide(BufferedImage i, int u, int v, int w, int h, int d, int[] ramp, long seed, double dark) {
        box(i, u, v, w, h, d, ramp, seed, dark);
        scales(i, u + d, v, w, d, ramp[4]);
        scales(i, u, v + d, 2 * (w + d), h, ramp[4]);
        for (int y = 0; y < d; y++) for (int x = 0; x < w; x++) p(i, u + d + w + x, v + y, PLATE[y % 4 == 3 ? 3 : x == 0 || x == w - 1 ? 2 : 1]);
        for (int x = 0; x < 2 * (w + d); x++) for (int y = Math.max(1, h * 4 / 5); y < h; y++) p(i, u + x, v + d + y, PLATE[x % 4 == 3 ? 3 : 2]);
    }

    /** A disc shaded from the upper left. */
    static void disc(BufferedImage i, double cx, double cy, double r, int[] ramp) {
        for (int y = 0; y < i.getHeight(); y++) for (int x = 0; x < i.getWidth(); x++) {
            double d = Math.hypot(x - cx, y - cy);
            if (d < r) p(i, x, y, ramp[Math.max(0, Math.min(4, (int) (1.9 + (x - cx + y - cy) / r * 1.8)))]);
        }
    }

    /** Windows, buttons, slots and bars. How they stretch is written in src/main/resources, next to each name with .mcmeta. */
    static void ui() throws Exception {
        int ink = 0x07050F;
        // a window: a double rim of gold and violet around a night sky, a gem in every corner
        BufferedImage i = img(64, 64);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            int cx = Math.min(x, 63 - x), cy = Math.min(y, 63 - y), e = Math.min(cx, cy);
            if (cx + cy < 4) continue;
            boolean lit = x + y < 63;
            int c = e == 0 || cx + cy == 4 ? ink : e == 1 || cx + cy == 5 ? GOLD[lit ? 1 : 3] : e == 2 ? GOLD[lit ? 2 : 4] : e == 3 ? ink : e == 4 ? 0x5A4A8C : mix(0x1E1840, 0x261F4C, noise(950, x, y, 16, 64));
            p(i, x, y, c);
        }
        Random r = new Random(951);
        for (int k = 0; k < 7; k++) p(i, 17 + r.nextInt(30), 17 + r.nextInt(30), k == 0 ? 0x5A4E90 : 0x3A3166); // faint, there is text on top
        for (int sx = 0; sx < 2; sx++) for (int sy = 0; sy < 2; sy++) for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int d = Math.abs(x - 6) + Math.abs(y - 6), px = sx == 0 ? x : 63 - x, py = sy == 0 ? y : 63 - y;
            if (d < 2) p(i, px, py, 0xF2E6FF);
            else if (d < 3) p(i, px, py, VIOLET[1]);
            else if (d < 4) p(i, px, py, VIOLET[3]);
            else if (d == 4) p(i, px, py, GOLD[1]);
            else if (d == 5) p(i, px, py, ink);
            else if (y == 6 && x > 10 || x == 6 && y > 10) p(i, px, py, GOLD[Math.min(4, (Math.max(x, y) - 9) / 2 + 1)]); // tendrils that fade out
            else if ((x == 13 && y == 8) || (x == 8 && y == 13)) p(i, px, py, GOLD[2]);
        }
        save(i, "gui/sprites/panel");
        // something sunk into the window
        i = img(32, 32);
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) { int e = Math.min(Math.min(x, 31 - x), Math.min(y, 31 - y)); p(i, x, y, e == 0 ? ink : e == 1 ? (x + y < 31 ? 0x3C3268 : 0x6B5BA5) : mix(0x0E0A20, 0x17112F, noise(952, x, y, 8, 32))); }
        for (int[] q : new int[][] {{1, 1}, {30, 1}, {1, 30}, {30, 30}}) p(i, q[0], q[1], GOLD[2]);
        save(i, "gui/sprites/inset");
        // buttons: at rest, under the mouse, switched off
        for (int k = 0; k < 3; k++) {
            i = img(40, 16);
            int rim = k == 0 ? 0x8B78C8 : k == 1 ? GOLD[0] : 0x3A3458, top = k == 0 ? 0x5B4A96 : k == 1 ? 0x7F66CC : 0x2A2542, low = k == 0 ? 0x2C2456 : k == 1 ? 0x44358A : 0x1C1830;
            for (int y = 0; y < 16; y++) for (int x = 0; x < 40; x++) {
                int cx = Math.min(x, 39 - x), cy = Math.min(y, 15 - y), e = Math.min(cx, cy);
                if (cx + cy < 2) continue;
                p(i, x, y, e == 0 || cx + cy == 2 ? ink : e == 1 || cx + cy == 3 ? mix(rim, 0, y > 8 ? 0.35 : 0) : y == 2 ? mix(top, 0xFFFFFF, 0.18) : mix(top, low, (y - 2) / 12.0));
            }
            if (k < 2) for (int x : new int[] {4, 35}) { p(i, x, 7, GOLD[1]); p(i, x, 8, GOLD[2]); }
            save(i, "gui/sprites/button" + new String[] {"", "_over", "_off"}[k]);
        }
        // a place for a spell or an item: 16 pixels with two around them
        for (int k = 0; k < 3; k++) {
            i = img(20, 20);
            int rim = k == 0 ? 0x5A4A8C : k == 1 ? GOLD[0] : 0xC9B8FF;
            for (int y = 0; y < 20; y++) for (int x = 0; x < 20; x++) {
                int cx = Math.min(x, 19 - x), cy = Math.min(y, 19 - y), e = Math.min(cx, cy);
                if (cx + cy == 0) continue;
                p(i, x, y, e == 0 ? ink : e == 1 ? (cx + cy <= 3 ? GOLD[k == 1 ? 0 : 2] : mix(rim, 0, x + y > 19 ? 0.35 : 0)) : mix(0x120E2A, 0x231B49, Math.hypot(x - 9.5, y - 9.5) / 12));
            }
            save(i, "gui/sprites/slot" + new String[] {"", "_on", "_over"}[k]);
        }
        // a slim bar for mana and for time that runs out
        i = img(32, 9);
        for (int y = 0; y < 9; y++) for (int x = 0; x < 32; x++) {
            int cx = Math.min(x, 31 - x), cy = Math.min(y, 8 - y), e = Math.min(cx, cy);
            if (cx + cy < 2) continue;
            p(i, x, y, e == 0 || cx + cy == 2 ? ink : e == 1 || cx + cy == 3 ? GOLD[y < 4 ? 1 : 3] : 0x120E22);
        }
        save(i, "gui/sprites/bar");
        // the boss bar: 240 x 20, two medals joined by a channel of 200 x 6 at 20, 7
        for (int k = 0; k < 2; k++) {
            i = img(240, 20);
            int[] metal = k == 0 ? new int[] {0xE4DDF7, 0xA79BC9, 0x70648F, 0x463D60, 0x231D35} : GOLD;
            for (int y = 3; y < 17; y++) for (int x = 14; x < 226; x++) {
                int cy = Math.min(y - 3, 16 - y);
                p(i, x, y, cy == 0 ? ink : cy == 1 ? metal[y < 10 ? 1 : 3] : cy == 2 ? metal[y < 10 ? 2 : 4] : cy == 3 ? ink : 0x100B1E);
            }
            for (int x : new int[] {70, 119, 120, 169}) for (int y : new int[] {2, 17}) { p(i, x, y, metal[1]); p(i, x - 1, y, metal[3]); p(i, x + 1, y, metal[3]); p(i, x, y < 9 ? 1 : 18, metal[2]); }
            for (int m : new int[] {10, 229}) for (int y = 0; y < 20; y++) for (int x = m - 10; x <= m + 10; x++) {
                if (x < 0 || x > 239) continue;
                double d = Math.hypot(x - m, y - 9.5);
                if (d < 9.9) p(i, x, y, d > 9 ? ink : d > 7.8 ? metal[x - m + y < 9 ? 0 : 2] : d > 7 ? metal[x - m + y < 9 ? 2 : 4] : mix(0x2B2150, 0x0D091C, d / 7));
            }
            save(i, "gui/boss_bar" + (k == 0 ? "" : "_final"));
        }
        // what fills all bars: white, gets its colour when it is drawn, and flows
        i = img(256, 6);
        double[] light = {0.95, 1, 0.84, 0.72, 0.58, 0.42};
        for (int y = 0; y < 6; y++) for (int x = 0; x < 256; x++) p(i, x, y, mix(0, 0xFFFFFF, Math.min(1, light[y] * (0.78 + 0.36 * noise(953, x, y, 32, 256)))));
        save(i, "gui/bar_fill");
        // little pictures for tooltips and the stats screen, 8x8 each. '1' is white and takes the colour of the text
        var paints = java.util.Map.ofEntries(java.util.Map.entry('1', 0xFFFFFF), java.util.Map.entry('W', 0xF4F8FF), java.util.Map.entry('g', 0xA9B4CC), java.util.Map.entry('G', 0x6B7694), java.util.Map.entry('r', 0xE8485A), java.util.Map.entry('R', 0x9E2436),
                java.util.Map.entry('p', 0xFFB0B8), java.util.Map.entry('b', 0x5FA8FF), java.util.Map.entry('B', 0x2F5FC0), java.util.Map.entry('c', 0xA8E4FF), java.util.Map.entry('y', 0xFFE07A), java.util.Map.entry('o', 0xE0A030),
                java.util.Map.entry('v', 0xC79BFF), java.util.Map.entry('V', 0x7A4BD0), java.util.Map.entry('n', 0x9BE06A), java.util.Map.entry('N', 0x4F9A3A), java.util.Map.entry('l', 0xC08A58), java.util.Map.entry('L', 0x7A5030));
        String[] icons = {
                "gW....Wg/gWWggWWg/gWWWWWWg/.gWWWWg./.gWWWgG./.gWWWgG./.GggggG.", // armor
                "...cc.../..cWcc../.cWccbb./cWccbbbB/.ccbbbB./..cbbB../...bB...", // toughness
                "...GG.../..G..G../..GggG../.gWgggG./.gggggG./gWggggGG/ggggggGG", // knockback
                "VvvvvvvV/VvWvvvvV/VvvWWvvV/VvvWWvVV/.VvvvvV./..VvvV../...VV...", // magic protection
                "...b..../...bb.../..cbbB../.ccbbbB./.cWbbbB./.bcbbBB./..bBBB..", // mana
                "...b..n./..cbBnnn/..cbB.n./.cWbbB../.cbbbB../.bbbBB../..bBB...", // mana per second
                "...y..../...y..../..yWy.../yyWWWyy./..yWy.../...y..../...y....", // spell power
                ".rr.rr../rprrrrR./rrrrrrR./rrrrrrR./.rrrrR../..rrR.../...R....", // health
                "...n..../..nnn.../.nnnnn../nnNnNnn./..nnn.../..nnn.../..NNN...", // jump
                ".....WW./....WWg./...WWgg./..WWgg../.WWgg.../.Wgg..../L.......", // fall
                "...lll../...lLl../WW.lLl../...lLl../.W.llLll/WW.llLLl/...LLLLL", // speed
                "......gW/.....gWg/....gWg./L..gWg../.LgWg.../..LL..../.LlL....", // damage
                "...yy.../..yyy.../.yyo..../yyyyyy../..yyo.../.yyo..../.yo.....", // attack speed
                "......../.....g../.....gg./WWWWWWWg/.....gg./.....g../........", // reach
                "o..y..o./.y.y.y../..yWy.../yyWWWyy./..yWy.../.y.y.y../o..y..o.", // damage per second
                "...b..../..cbB.../..cbBrrr/.cWbbB../.cbbbB../.bbbBB../..bBB...", // spell cost
                "......../.11111../1111111./1111111./11.1.11./11...11./........", // helmet
                "11...11./1111111./1111111./.11111../.11111../.11111../........", // chestplate
                ".11111../.11111../.11111../.11.11../.11.11../.11.11../........", // leggings
                "......../......../11..11../11..11../111.111./111.111./........", // boots
                "......../...1..../..111.../.11111../..111.../...1..../........", // star
                ".11111../1111111./1..1..1./1..1..1./1111111./.11111../.1.1.1.."}; // skull
        i = img(128, 16);
        for (int n = 0; n < icons.length; n++) { String[] rows = icons[n].split("/"); for (int y = 0; y < rows.length; y++) for (int x = 0; x < 8; x++) if (rows[y].charAt(x) != '.') p(i, n % 16 * 8 + x, n / 16 * 8 + y, paints.get(rows[y].charAt(x))); }
        save(i, "font/icons");
        // light for the spells
        i = img(64, 64);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) { double d = Math.hypot(x - 31.5, y - 31.5) / 32, v = d < 1 ? Math.pow(1 - d, 1.8) : 0; if (v > 0.004) i.setRGB(x, y, (int) (255 * Math.min(1, v * 1.15)) << 24 | 0xFFFFFF); }
        save(i, "entity/fx/glow");
        i = img(16, 32);
        for (int y = 0; y < 32; y++) for (int x = 0; x < 16; x++) { double d = Math.abs(x - 7.5) / 8, v = Math.pow(1 - d, 2.2) * (0.8 + 0.2 * Math.sin(y * Math.PI / 8)); i.setRGB(x, y, (int) (255 * Math.min(1, v * 1.2)) << 24 | 0xFFFFFF); }
        save(i, "entity/fx/streak");
        i = img(128, 128);
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) { // a band of runes
            double dx = x - 63.5, dy = y - 63.5, d = Math.hypot(dx, dy) / 64, a = (Math.atan2(dy, dx) + Math.PI) * 32 / Math.PI;
            int sector = (int) a % 64, letter = sector / 4;
            double v = Math.max(line(d, 0.97, 0.016), line(d, 0.76, 0.016));
            if (d > 0.79 && d < 0.94 && sector % 4 != 3 && h(960, letter * 3 + sector % 4, (int) ((d - 0.79) * 33), 64) > 0.38) v = 0.95;
            for (int k = 0; k < 8; k++) v = Math.max(v, line(Math.hypot(dx - Math.cos(k * Math.PI / 4) * 41, dy - Math.sin(k * Math.PI / 4) * 41), 5, 1.3));
            if (v > 0.03 && d < 1) i.setRGB(x, y, (int) (255 * Math.min(1, v)) << 24 | 0xFFFFFF);
        }
        save(i, "entity/fx/runes");
        i = img(128, 128);
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) { // a star of twelve points with rays outside
            double dx = x - 63.5, dy = y - 63.5, d = Math.hypot(dx, dy) / 64, v = Math.max(line(d, 0.72, 0.014), line(d, 0.3, 0.014)), a = Math.atan2(dy, dx);
            for (int k = 0; k < 12; k++) { double t = k * Math.PI / 6 + Math.PI / 12, far = Math.abs(dx * Math.cos(t) + dy * Math.sin(t)) / 64; if (d < 0.72) v = Math.max(v, line(far, 0.37, 0.009)); }
            double ray = Math.abs(Math.floorMod((int) Math.round(Math.toDegrees(a) * 10), 300) / 10.0 - 15), wide = (1 - d) * 26;
            if (d > 0.74 && ray < wide) v = Math.max(v, 0.9);
            if (v > 0.03 && d < 1) i.setRGB(x, y, (int) (255 * Math.min(1, v)) << 24 | 0xFFFFFF);
        }
        save(i, "entity/fx/star");
        i = img(32, 64);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 32; x++) { // a petal, its foot below
            double part = (63 - y) / 63.0, wide = 15.5 * Math.pow(Math.sin(Math.PI * Math.pow(part, 0.75)), 0.8), d = Math.abs(x - 15.5);
            if (d > wide) continue;
            double v = 0.4 + 0.45 * part + (d > wide - 1.6 ? 0.4 : 0) + (d < 0.8 ? 0.3 : 0) + (Math.floorMod((int) (d * 1.4 + y * 0.6), 7) == 0 ? 0.12 : 0);
            i.setRGB(x, y, (int) (255 * Math.min(1, v)) << 24 | 0xFFFFFF);
        }
        save(i, "entity/fx/petal");
        i = img(16, 64);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 16; x++) { // a splinter of ice, its foot below
            double part = (63 - y) / 63.0, wide = part < 0.25 ? 4 + part * 14 : 7.5 * (1 - (part - 0.25) / 0.75), d = x - 7.5;
            if (Math.abs(d) > wide) continue;
            int c = d < -wide * 0.3 ? 0xFFFFFF : d < wide * 0.35 ? 0xD8ECFF : 0x9FBFE8;
            i.setRGB(x, y, (Math.abs(d) > wide - 1 ? 255 : 215) << 24 | c);
        }
        save(i, "entity/fx/shard");

        // a crest for every world, 11 x 11 in the middle of 16 x 16
        String[][] crests = {
            {"moonlit", "0xE6DDFF", "....###....", "..####.....", ".####......", ".###.......", "###........", "###........", "###.......#", ".###.....##", ".#########.", "..#######..", "....###...."},
            {"frozen", "0xC9F4FF", ".....#.....", "..#..#..#..", "...#.#.#...", ".#..###..#.", "..#.###.#..", "###########", "..#.###.#..", ".#..###..#.", "...#.#.#...", "..#..#..#..", ".....#....."},
            {"sky", "0xFFE27A", "......###..", ".....###...", "....###....", "...###.....", "..#######..", ".....###...", "....###....", "...###.....", "...##......", "..##.......", "..#........"},
            {"fungal", "0xB9F07A", "...#####...", ".#########.", "###..###.##", "##########.", "#.######.##", "###########", "....###....", "....###....", "....###....", "...#####...", "..........."},
            {"overworld", "0x9BE07A", ".........##", "......####.", "....######.", "...######..", "..######...", ".#####.#...", ".####.##...", ".###.##....", ".##.#......", "..#........", ".#........."},
            {"nether", "0xFF9A4D", ".....#.....", "....##.....", "....###....", "..#.####...", ".##.####...", ".#######.#.", "########.##", "####.######", "###...####.", ".##...###..", "...#.##...."},
            {"celestial", "0xFFE9B8", ".....#.....", ".....#.....", "..#.###.#..", "...#####...", "..#######..", "###########", "..#######..", "...#####...", "..#.###.#..", ".....#.....", ".....#....."},
            {"end", "0xDDB2FF", ".....#.....", ".....#.....", "....###....", "....###....", "..#######..", "###########", "..#######..", "....###....", "....###....", ".....#.....", ".....#....."}};
        for (String[] q : crests) {
            i = img(16, 16);
            int base = Integer.decode(q[1]);
            for (int y = 0; y < 11; y++) for (int x = 0; x < 11; x++) if (q[y + 2].charAt(x) == '#') p(i, x + 2, y + 2, mix(base, 0x20143A, Math.max(0, (x + y - 8) / 26.0)));
            save(i, "gui/crest/" + q[0]);
        }
    }

    /** Lets a texture show through at its lower edge, so that cloth ends in tatters. */
    static void tatter(BufferedImage i, int u, int v, int w, int h, int deep, long seed) {
        for (int x = u; x < u + w; x++) { int cut = (int) (h(seed, x, 0, 1000) * deep); for (int y = v + h - cut; y < v + h; y++) i.setRGB(x, y, 0); }
    }

    /** Astra, her afterimage and the Four Witches; the sigil that calls them. */
    static void celestials() throws Exception {
        int[] pale = {0xFFF4EE, 0xFFE9E0, 0xF6D8CE, 0xDDB2AC, 0x9C7078}, night = {0x4A3F9A, 0x2F2870, 0x1D184E, 0x110D33, 0x07051A}, white = {0xFFFFFF, 0xF1EEFF, 0xD3CCF2, 0xA79DD6, 0x6F64A8}, hair = {0xFFFFFF, 0xE6E4FF, 0xBFC0F4, 0x8E90D8, 0x5A5AA8};
        // Astra: a robe of night with golden seams, white hair, a crown
        BufferedImage i = img(128, 64), e = img(128, 64);
        box(i, 0, 0, 8, 8, 8, pale, 900, 0); box(i, 32, 0, 8, 8, 8, hair, 901, 0); box(i, 16, 16, 8, 12, 4, night, 902, 0); box(i, 40, 16, 4, 12, 4, white, 903, 0.05);
        box(i, 64, 0, 9, 14, 2, hair, 904, 0.05); box(i, 64, 16, 10, 8, 6, night, 905, 0); box(i, 64, 32, 14, 7, 10, night, 906, 0.05); box(i, 96, 0, 5, 3, 5, GOLD, 907, 0); box(i, 0, 32, 10, 5, 5, white, 908, 0); box(i, 0, 48, 9, 3, 9, GOLD, 909, 0);
        for (int y = 9; y < 16; y++) for (int x = 41; x < 47; x++) i.setRGB(x, y, 0); // her face
        for (int x = 0; x < 36; x++) if (x % 3 != 1) for (int y = 57; y < 59; y++) if (y < 58 || x % 3 == 0) i.setRGB(x, y, 0); // the spikes of the crown
        rect(i, 44, 29, 12, 3, pale[1]);
        for (int x = 40; x < 56; x++) p(i, x, 28, GOLD[1]);
        tatter(i, 64, 0, 22, 16, 5, 911);
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 9, 12, 2, 1, 0xBFD8FF); rect(t, 13, 12, 2, 1, 0xBFD8FF); p(t, 9, 11, 0xFFFFFF); p(t, 14, 11, 0xFFFFFF); // eyes of light
            p(t, 11, 9, GOLD[0]); p(t, 12, 9, GOLD[0]); p(t, 11, 10, GOLD[1]); p(t, 12, 10, GOLD[1]);
            for (int y = 16; y < 52; y++) for (int x = 16; x < 112; x++) {
                boolean cloth = y < 32 && x >= 16 && x < 40 || x >= 64 && (y < 30 || y >= 32 && y < 49);
                if (cloth && i.getRGB(x, y) >>> 24 != 0 && h(912, x, y, 1000) > 0.94) p(t, x, y, h(913, x, y, 1000) > 0.6 ? 0xFFFFFF : h(914, x, y, 1000) > 0.5 ? 0xA8C4FF : 0xD9A8FF);
            }
            for (int y = 20; y < 32; y++) { p(t, 23, y, GOLD[1]); p(t, 24, y, GOLD[1]); } // the seam in front
            for (int x = 64; x < 112; x++) if (i.getRGB(x, 48) >>> 24 != 0) p(t, x, 48, GOLD[1]);
            for (int x = 64; x < 96; x++) p(t, x, 29, GOLD[2]);
            for (int k = 0; k < 8; k++) { double a = k * Math.PI / 4; p(t, (int) Math.round(23.5 + Math.cos(a) * 2.4), (int) Math.round(23.5 + Math.sin(a) * 2.4), GOLD[0]); }
        }
        save(i, "entity/astra"); save(e, "entity/astra_eyes");
        BufferedImage g = img(128, 64);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 128; x++) if (i.getRGB(x, y) >>> 24 != 0) g.setRGB(x, y, 0x82000000 | mix(i.getRGB(x, y) & 0xFFFFFF, 0xA8B8FF, 0.5) & 0xFFFFFF);
        save(g, "entity/astral_echo");

        // Velgria: steel from head to foot, a slit for the eyes
        int[] steel = {0xDCE6F6, 0xA9B8D2, 0x7687A6, 0x4B5A78, 0x262F46}, dark = {0x5B6A8C, 0x424F6E, 0x2E3852, 0x1E2539, 0x101421}, cloth = {0x5C7BC4, 0x3F5AA0, 0x2C4180, 0x1D2C5C, 0x101A3A};
        i = witchBase(steel, steel, dark, dark, 920); e = img(128, 128);
        box(i, 32, 0, 8, 8, 8, steel, 921, 0.05); box(i, 64, 16, 10, 6, 6, steel, 922, 0.1); box(i, 0, 64, 7, 6, 8, steel, 923, 0); box(i, 32, 64, 2, 18, 12, steel, 924, 0.05); box(i, 64, 64, 1, 18, 1, WOOD, 925, 0.2); box(i, 72, 64, 5, 5, 5, dark, 926, 0); box(i, 96, 64, 2, 5, 10, cloth, 927, 0); box(i, 0, 96, 9, 7, 6, steel, 928, 0); box(i, 64, 96, 12, 20, 1, cloth, 929, 0);
        tatter(i, 64, 96, 26, 21, 4, 930);
        rect(i, 40, 11, 8, 2, dark[4]); rect(i, 43, 13, 2, 3, dark[4]); // the slit of the helmet
        for (int x = 32; x < 64; x++) p(i, x, 8, GOLD[2]);
        for (int x = 0; x < 30; x++) p(i, x, 77, GOLD[2]);
        for (int y = 76; y < 94; y++) for (int x = 32; x < 60; x++) if (y == 76 || y == 93 || x == 32 || x == 43 || x == 46 || x == 57) p(i, x, y, GOLD[2]);
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 41, 12, 2, 1, 0x9FD8FF); rect(t, 45, 12, 2, 1, 0x9FD8FF);
            for (int side = 0; side < 2; side++) { int cx = side == 0 ? 38 : 52; for (int k = -4; k <= 4; k++) { p(t, cx, 84 + k, 0x9FD8FF); if (Math.abs(k) < 4) p(t, cx + k, 83, 0x9FD8FF); } }
            rect(t, 10, 104, 2, 2, 0xBFE6FF);
        }
        save(i, "entity/velgria"); save(e, "entity/velgria_eyes");

        // Ravenna: blood, black leather, burning eyes
        int[] blood = {0xFF6A5C, 0xD8283C, 0xA3142C, 0x6B0B20, 0x340512}, leather = {0x55404A, 0x3C2A34, 0x2A1C25, 0x1B1118, 0x0C070B}, ember = {0xFFE3B0, 0xFF8A4A, 0xE03A2A, 0x8E1420, 0x3E0812};
        i = witchBase(pale, leather, pale, leather, 940); e = img(128, 128);
        box(i, 32, 0, 8, 8, 8, blood, 941, 0.05); box(i, 64, 16, 9, 7, 5, blood, 942, 0.1); box(i, 0, 64, 2, 5, 2, leather, 943, 0); box(i, 8, 64, 2, 4, 2, ember, 944, 0.1); box(i, 16, 64, 1, 26, 5, ember, 945, 0.1); box(i, 32, 64, 2, 2, 11, leather, 946, 0); box(i, 32, 80, 1, 7, 1, blood, 947, 0.2); box(i, 64, 96, 12, 17, 1, blood, 948, 0); box(i, 0, 96, 5, 4, 6, leather, 949, 0);
        tatter(i, 64, 96, 26, 18, 9, 950); tatter(i, 64, 21, 28, 7, 5, 951); tatter(i, 32, 8, 32, 8, 5, 952);
        for (int y = 9; y < 16; y++) for (int x = 41; x < 47; x++) i.setRGB(x, y, 0);
        rect(i, 40, 25, 16, 2, blood[2]); rect(i, 0, 28, 16, 1, blood[2]);
        rect(i, 11, 14, 2, 1, blood[1]);
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 9, 12, 2, 1, 0xFF4030); rect(t, 13, 12, 2, 1, 0xFF4030); p(t, 10, 13, 0xFF7A50); p(t, 13, 13, 0xFF7A50);
            for (int y = 70; y < 95; y++) { p(t, 16 + 2 + (y % 3), y, 0xFFB060); p(t, 24 + (y % 3), y, 0xFFB060); if (y % 4 == 0) { p(t, 18, y, 0xFF5030); p(t, 26, y, 0xFF5030); } }
            for (int[] q : new int[][] {{22, 21}, {23, 22}, {24, 23}, {25, 24}, {25, 21}, {24, 22}, {23, 23}, {22, 24}}) p(t, q[0], q[1], 0xFF4030);
        }
        save(i, "entity/ravenna"); save(e, "entity/ravenna_eyes");

        // Elysara: deep violet, runes on every hem, a hat as wide as her opinion of herself
        i = witchBase(pale, ROBE, ROBE, ROBE, 960); e = img(128, 128);
        int[] lilac = {0xF3DEFF, 0xD0A6FF, 0xA173E8, 0x6C46B4, 0x3C2470};
        box(i, 32, 0, 8, 8, 8, lilac, 961, 0.05); box(i, 64, 16, 10, 8, 6, ROBE, 962, 0); box(i, 64, 40, 13, 6, 9, ROBE, 963, 0.1); box(i, 0, 64, 16, 1, 16, ROBE, 964, 0.15); box(i, 64, 64, 9, 4, 9, ROBE, 965, 0); box(i, 64, 80, 6, 4, 6, ROBE, 966, 0); box(i, 100, 64, 3, 5, 3, ROBE, 967, 0); box(i, 0, 96, 5, 7, 2, WOOD, 968, 0.3); box(i, 64, 96, 6, 6, 6, ROBE, 969, 0.05);
        for (int y = 9; y < 16; y++) for (int x = 41; x < 47; x++) i.setRGB(x, y, 0);
        for (int x = 64; x < 100; x++) p(i, x, 76, GOLD[1]);
        rect(i, 0, 98, 14, 7, 0x3A1F70); for (int x = 0; x < 14; x++) { p(i, x, 98, GOLD[2]); p(i, x, 104, GOLD[2]); }
        rect(i, 2, 96, 5, 2, 0xF6EEDC);
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 9, 12, 2, 1, 0xC79BFF); rect(t, 13, 12, 2, 1, 0xC79BFF);
            for (int x = 64; x < 108; x += 3) { p(t, x, 53, 0xC79BFF); p(t, x + 1, 52 - x % 2, 0xE0C4FF); }
            for (int x = 64; x < 88; x += 3) p(t, x, 106, 0xC79BFF);
            for (int k = 0; k < 6; k++) { double a = k * Math.PI / 3; p(t, (int) Math.round(23.5 + Math.cos(a) * 2.2), (int) Math.round(24 + Math.sin(a) * 2.2), 0xC79BFF); }
            rect(t, 4, 100, 2, 3, 0xE0C4FF);
            for (int x = 1; x < 64; x += 4) p(t, x, 80, 0xC79BFF);
        }
        save(i, "entity/elysara"); save(e, "entity/elysara_eyes");

        // Seraphine: white and gold, her eyes closed
        int[] cream = {0xFFFFFF, 0xFFF9EA, 0xF0E2C4, 0xCDB78E, 0x8D7650}, blonde = {0xFFF6CF, 0xF7DE96, 0xD9B45C, 0xA67F36, 0x64481C};
        i = witchBase(pale, cream, cream, cream, 980); e = img(128, 128);
        box(i, 32, 0, 8, 8, 8, blonde, 981, 0); box(i, 64, 16, 10, 8, 6, cream, 982, 0); box(i, 64, 40, 13, 6, 9, cream, 983, 0.05); box(i, 0, 64, 10, 18, 1, white, 984, 0); box(i, 32, 64, 1, 28, 1, GOLD, 985, 0); box(i, 64, 96, 12, 20, 1, new int[] {0xFFF3C4, 0xF6DC92, 0xE8C468, 0xC79B44, 0x8E6A2C}, 986, 0); box(i, 64, 64, 6, 7, 6, cream, 987, 0);
        for (int y = 9; y < 16; y++) for (int x = 41; x < 47; x++) i.setRGB(x, y, 0);
        rect(i, 9, 12, 2, 1, 0xA67F6A); rect(i, 13, 12, 2, 1, 0xA67F6A);
        for (int y = 20; y < 32; y++) { p(i, 22, y, GOLD[1]); p(i, 25, y, GOLD[1]); }
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            for (int x = 64; x < 108; x++) p(t, x, 54, x % 2 == 0 ? GOLD[0] : GOLD[1]);
            for (int x = 64; x < 88; x++) p(t, x, 76, GOLD[1]);
            p(t, 11, 9, GOLD[0]); p(t, 12, 9, GOLD[0]); p(t, 11, 10, GOLD[0]); p(t, 12, 10, GOLD[0]);
            for (int k = -2; k <= 2; k++) { p(t, 23, 24 + k, GOLD[0]); p(t, 24, 24 + k, GOLD[0]); p(t, 23 + k, 23, GOLD[0]); }
        }
        save(i, "entity/seraphine"); save(e, "entity/seraphine_eyes");

        for (Object[] s : new Object[][] {{"astra", 0x1D184E, 0xFFE9B8}, {"velgria", 0x7687A6, 0xF2D675}, {"ravenna", 0x2A1C25, 0xD8283C}, {"elysara", 0x4F3594, 0xE0C4FF}, {"seraphine", 0xFFF9EA, 0xD9B45C}}) {
            i = img(16, 16);
            int base = (int) s[1];
            for (int y = 1; y < 15; y++) for (int x = 2; x < 14; x++) {
                double dx = (x - 7.5) / (y < 8 ? 4.6 + (y - 8) * 0.18 : 5.2), dy = (y - 8.5) / 6.4;
                if (dx * dx + dy * dy < 1) p(i, x, y, mix(noise(97, x, y, 2, 16) > 0.62 ? (int) s[2] : base, 0, Math.max(0, dx * 0.3)));
            }
            outline(i, mix(base, 0, 0.6)); save(i, "item/" + s[0] + "_spawn_egg");
        }
        // the sigil: a black disc with a golden star and four stones
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double r = Math.hypot(x - 7.5, y - 7.5); if (r < 7.4) p(i, x, y, r > 6 ? GOLD[r > 6.7 ? 3 : 1] : night[(int) Math.min(4, 1 + r / 2)]); }
        for (int k = -4; k <= 4; k++) for (int w = -1; w <= 1; w++) if (Math.abs(w) <= (4 - Math.abs(k)) / 3) { p(i, 7 + w, 7 + k, GOLD[0]); p(i, 8 + w, 7 + k, GOLD[1]); p(i, 7 + k, 7 + w, GOLD[0]); p(i, 8 + k, 8 + w, GOLD[1]); }
        rect(i, 3, 3, 2, 2, 0x9FB4D8); rect(i, 11, 3, 2, 2, 0xFF3348); rect(i, 3, 11, 2, 2, 0xA98CFF); rect(i, 11, 11, 2, 2, 0xFFF3C8);
        save(i, "item/astral_sigil");
    }

    private static BufferedImage witchBase(int[] head, int[] chest, int[] arms, int[] legs, long seed) {
        BufferedImage i = img(128, 128);
        box(i, 0, 0, 8, 8, 8, head, seed, 0); box(i, 16, 16, 8, 12, 4, chest, seed + 11, 0.05); box(i, 40, 16, 4, 12, 4, arms, seed + 12, 0); box(i, 0, 16, 4, 12, 4, legs, seed + 13, 0.1);
        return i;
    }

    /** The seven semi-bosses, what they leave behind, and the stone that calls them. */
    static void semiBosses() throws Exception {
        int[] bark = {0x9A7B56, 0x775A3C, 0x59422B, 0x3E2D1D, 0x241910}, leaf = {0xB6D95E, 0x7FB23C, 0x55852C, 0x365C22, 0x1E3816}, slag = {0x6E5A58, 0x4E3E3E, 0x362A2C, 0x231A1D, 0x120D0F}, bone = {0xFBF3DD, 0xE6D7B2, 0xC2AE84, 0x8F7B58, 0x574934};
        int[] shell = {0xE9FBFF, 0xA9DDF0, 0x5FA9CF, 0x35749F, 0x173F63}, plume = {0xF4F6FF, 0xB9C3F4, 0x7480D8, 0x464FA6, 0x20245C}, cream = {0xFFF7E6, 0xF2E0C4, 0xD6BC9C, 0xA98B72, 0x6B5449}, rose = {0xFFD3EE, 0xF08CCB, 0xC9559F, 0x8A3276, 0x4B1945}, cloth = {0x6F7C9E, 0x4C5878, 0x343D58, 0x222840, 0x121628};

        // the trial stone: a gold ring around a dark eye that glows
        BufferedImage s = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double d = Math.hypot(x - 7.5, y - 7.5);
            boolean edge = x == 0 || y == 0 || x == 15 || y == 15;
            p(s, x, y, edge ? GOLD[(x + y) % 4 == 0 ? 1 : 3] : d < 1.5 ? 0xFFFFFF : d < 3.2 ? SPARK[1] : d < 4.4 ? VOID[4] : d < 5.6 ? GOLD[x + y < 14 ? 0 : 2] : ramp(STONE, 0.15 + 0.4 * noise(910, x, y, 4, 16)));
        }
        for (int[] c : new int[][] {{2, 2}, {13, 2}, {2, 13}, {13, 13}}) p(s, c[0], c[1], SPARK[0]);
        save(s, "block/trial_stone");

        // Elderthorn, 128x128
        BufferedImage i = img(128, 128), e = img(128, 128);
        box(i, 0, 0, 8, 9, 8, bark, 700, 0); box(i, 0, 20, 20, 14, 12, bark, 701, 0); box(i, 64, 0, 10, 6, 7, bark, 702, 0.15); box(i, 0, 50, 6, 28, 7, bark, 703, 0); box(i, 60, 50, 7, 14, 7, bark, 704, 0.1);
        for (int[] b : new int[][] {{0, 0, 32, 17}, {0, 32, 64, 14}, {0, 57, 26, 28}, {60, 57, 28, 14}}) for (int x = b[0]; x < b[0] + b[2]; x++) if (x % 3 == 0) for (int y = b[1]; y < b[1] + b[3]; y++) if (on(i, x, y) && (y * 7 + x * 3) % 11 > 2) p(i, x, y, bark[4]); // furrows of the bark
        box(i, 66, 20, 2, 13, 2, bark, 705, 0.1); box(i, 76, 20, 8, 6, 8, leaf, 706, 0); box(i, 0, 90, 16, 9, 16, leaf, 707, 0);
        for (int[] b : new int[][] {{76, 20, 32, 14}, {0, 90, 64, 25}}) for (int y = b[1]; y < b[1] + b[3]; y++) for (int x = b[0]; x < b[0] + b[2]; x++) if (on(i, x, y)) { int n = (x * 13 + y * 29) % 17; if (n == 0) i.setRGB(x, y, 0); else if (n < 3) p(i, x, y, leaf[4]); else if (n == 5) p(i, x, y, 0xE8A0C8); }
        rect(i, 10, 14, 5, 2, bark[4]); // its mouth is a crack
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 9, 11, 2, 2, leaf[0]); rect(t, 13, 11, 2, 2, leaf[0]);
            for (int k = 0; k < 12; k++) p(t, 21 + (k * 5) % 7, 34 + k, leaf[0]); // sap in its chest
            for (int k = 0; k < 9; k++) p(t, 8 + k % 3, 62 + k * 2, leaf[1]);
        }
        save(i, "entity/elderthorn"); save(e, "entity/elderthorn_eyes");

        // Cinderhorn, 128x64
        i = img(128, 64); e = img(128, 64);
        box(i, 0, 0, 8, 7, 8, slag, 710, 0.05); box(i, 32, 0, 4, 3, 5, slag, 711, -0.1); box(i, 50, 0, 2, 4, 1, slag, 712, 0); box(i, 0, 16, 10, 10, 18, slag, 713, 0); box(i, 56, 16, 12, 12, 8, slag, 714, -0.12); box(i, 96, 0, 3, 12, 3, slag, 715, 0.1); box(i, 56, 38, 3, 3, 12, slag, 716, 0);
        box(i, 108, 0, 5, 2, 2, bone, 717, 0.05); box(i, 108, 6, 2, 6, 2, bone, 718, -0.05);
        rect(i, 37, 5, 4, 1, GOLD[1]); // a ring in its nose
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 9, 10, 2, 1, FIRE[0]); rect(t, 13, 10, 2, 1, FIRE[0]); p(t, 9, 11, FIRE[1]); p(t, 14, 11, FIRE[1]);
            for (int y = 16; y < 44; y++) for (int x = 0; x < 56; x++) { double n = Math.abs(noise(719, x, y, 8, 64) - 0.5); if (on(i, x, y) && n < 0.035) p(t, x, y, n < 0.015 ? FIRE[1] : FIRE[2]); }
            for (int y = 16; y < 36; y++) for (int x = 56; x < 96; x++) { double n = Math.abs(noise(720, x - 40, y, 8, 64) - 0.5); if (on(i, x, y) && n < 0.05) p(t, x, y, n < 0.02 ? FIRE[0] : FIRE[2]); }
            for (int x = 96; x < 108; x++) rect(t, x, 13, 1, 2, FIRE[x % 2 == 0 ? 2 : 3]); // glowing hooves
            for (int x = 108; x < 116; x++) p(t, x, 8, FIRE[1]);
        }
        save(i, "entity/cinderhorn"); save(e, "entity/cinderhorn_eyes");

        // Starless, 128x128: a night sky in the shape of a person
        i = img(128, 128); e = img(128, 128);
        int[] night = {0x4B3B86, 0x2E2560, 0x1C1742, 0x100D2A, 0x070614};
        box(i, 0, 0, 8, 8, 8, night, 730, 0.1); box(i, 16, 16, 8, 12, 4, night, 731, 0.05); box(i, 40, 16, 4, 12, 4, night, 732, 0.1); box(i, 64, 16, 10, 13, 6, night, 733, 0.05); box(i, 80, 0, 2, 8, 2, night, 734, 0.2); box(i, 64, 0, 2, 4, 2, VIOLET, 735, -0.2);
        for (int x = 64; x < 96; x++) for (int y = 31; y < 35; y++) if ((x * 7 + y * 3) % 5 < y - 30) i.setRGB(x, y, 0); // its hem frays
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            Random r = new Random(736);
            for (int k = 0; k < 190; k++) { int x = r.nextInt(96), y = r.nextInt(36); if (on(i, x, y)) p(t, x, y, k % 4 == 0 ? 0xFFFFFF : k % 4 == 1 ? 0xB98CFF : 0x8FA0FF); }
            rect(t, 8, 8, 8, 8, 0x050410); disc(t, 11.5, 11.5, 2.6, VIOLET); rect(t, 11, 11, 2, 2, 0xFFFFFF); // one hole where the light was
            box(t, 64, 0, 2, 4, 2, VIOLET, 735, -0.2);
        }
        save(i, "entity/starless"); save(e, "entity/starless_eyes");

        // Lantern Keeper, 128x128
        i = img(128, 128); e = img(128, 128);
        box(i, 0, 0, 8, 8, 8, VOID, 740, 0.25); box(i, 16, 16, 8, 12, 4, cloth, 741, 0); box(i, 40, 16, 4, 12, 4, cloth, 742, 0.05); box(i, 64, 16, 10, 13, 6, cloth, 743, 0.05); box(i, 0, 64, 8, 5, 8, cloth, 744, 0.1); box(i, 0, 80, 14, 1, 14, cloth, 745, 0.05);
        rect(i, 0, 75, 32, 2, GOLD[2]); rect(i, 20, 20, 8, 2, GOLD[2]); rect(i, 23, 22, 2, 10, GOLD[3]); rect(i, 40, 29, 16, 1, GOLD[2]); rect(i, 40, 30, 16, 2, bone[1]); rect(i, 64, 33, 32, 1, GOLD[2]);
        for (int x = 64; x < 96; x++) if (x % 4 == 0) i.setRGB(x, 34, 0);
        for (int x = 16; x < 40; x += 6) { p(i, x + 1, 26, SPARK[1]); p(i, x + 1, 27, GOLD[3]); } // small lamps on its belt
        for (BufferedImage t : new BufferedImage[] {i, e}) { rect(t, 9, 11, 2, 2, SPARK[1]); rect(t, 13, 11, 2, 2, SPARK[1]); p(t, 9, 11, 0xFFFFFF); p(t, 14, 11, 0xFFFFFF); for (int x = 17; x < 40; x += 6) p(t, x, 26, SPARK[1]); }
        save(i, "entity/lantern_keeper"); save(e, "entity/lantern_keeper_eyes");

        // Rimeclaw, 128x128
        i = img(128, 128); e = img(128, 128);
        box(i, 0, 0, 20, 9, 15, shell, 750, 0); box(i, 80, 0, 3, 9, 3, FROST, 751, -0.1); box(i, 96, 0, 2, 4, 2, shell, 752, 0.1); box(i, 0, 30, 4, 4, 9, shell, 753, 0.1); box(i, 0, 48, 8, 7, 11, shell, 754, -0.05); box(i, 44, 48, 3, 5, 9, shell, 755, -0.05); box(i, 80, 20, 3, 13, 3, shell, 756, 0.15);
        for (int k = 0; k < 6; k++) for (int x = 0; x < 20; x++) p(i, 15 + x, (int) (1 + k * 2.6 + Math.sin(x * Math.PI / 19) * 1.5), shell[3]); // ridges over the shell
        rect(i, 15, 21, 20, 3, bone[2]); for (int x = 15; x < 35; x += 2) rect(i, x, 21, 1, 3, bone[4]);
        for (int x = 0; x < 38; x += 3) rect(i, x, 65, 1, 1, bone[0]);
        for (BufferedImage t : new BufferedImage[] {i, e}) { rect(t, 98, 2, 2, 2, SPARK[1]); p(t, 98, 2, 0xFFFFFF); for (int x = 80; x < 92; x++) p(t, x, 3, FROST[0]); }
        save(i, "entity/rimeclaw"); save(e, "entity/rimeclaw_eyes");

        // Skylash, 128x128
        i = img(128, 128); e = img(128, 128);
        box(i, 0, 0, 8, 8, 16, plume, 760, 0.05); box(i, 50, 0, 6, 6, 7, plume, 761, -0.05); box(i, 80, 0, 3, 3, 5, GOLD, 762, 0); box(i, 100, 0, 1, 5, 7, SPARK, 763, 0); box(i, 64, 30, 8, 1, 13, plume, 764, 0.1); box(i, 0, 30, 18, 2, 12, plume, 765, 0); box(i, 0, 50, 18, 1, 10, plume, 766, 0.12); box(i, 64, 50, 2, 6, 2, GOLD, 767, 0.1);
        for (int[] w : new int[][] {{12, 30, 36, 12}, {10, 50, 36, 10}, {77, 30, 16, 13}}) for (int x = w[0]; x < w[0] + w[2]; x += 3) { rect(i, x, w[1], 1, w[3], plume[3]); p(i, x + 1, w[1] + w[3] - 1, SPARK[1]); } // quills with golden ends
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            for (int side : new int[] {0, 1}) { int x = side == 0 ? 53 : 66; rect(t, x, 9, 2, 1, SPARK[0]); }
            for (int k = 0; k < 18; k++) { p(t, 12 + k, 36 + (k % 4 < 2 ? k % 4 : 4 - k % 4), SPARK[0]); p(t, 10 + k, 55 + (k % 4 < 2 ? k % 4 : 4 - k % 4), SPARK[0]); p(t, 30 + k, 36 + (k % 4 < 2 ? k % 4 : 4 - k % 4), SPARK[0]); } // lightning runs along its wings
        }
        save(i, "entity/skylash"); save(e, "entity/skylash_eyes");

        // Sporemother, 128x128
        i = img(128, 128); e = img(128, 128);
        box(i, 0, 0, 14, 14, 12, cream, 770, 0); box(i, 0, 30, 28, 8, 28, rose, 771, 0); box(i, 0, 70, 18, 5, 18, rose, 772, -0.08); box(i, 56, 0, 4, 13, 4, cream, 773, 0.05); box(i, 76, 0, 5, 6, 5, cream, 774, 0.12); box(i, 100, 0, 2, 5, 2, cream, 775, 0); box(i, 76, 14, 6, 3, 6, SPORE, 776, 0);
        for (int x = 56; x < 84; x++) for (int y = 30; y < 58; y++) p(i, x, y, cream[x % 3 == 0 ? 3 : 1]); // gills below
        for (int[] d : new int[][] {{33, 36, 3}, {48, 44, 4}, {38, 52, 3}, {50, 32, 2}, {26, 74, 3}, {30, 83, 2}, {8, 62, 2}, {40, 62, 2}, {70, 62, 2}, {98, 62, 2}}) disc(i, d[0], d[1], d[2] + 0.5, cream);
        rect(i, 15, 20, 8, 3, 0x4B2A33); for (int x = 15; x < 23; x += 2) p(i, x, 20, cream[0]); // a wide mouth
        for (BufferedImage t : new BufferedImage[] {i, e}) { rect(t, 14, 15, 3, 3, SPORE[1]); rect(t, 21, 15, 3, 3, SPORE[1]); p(t, 15, 16, 0xFFFFFF); p(t, 22, 16, 0xFFFFFF); for (int k = 0; k < 24; k++) p(t, 28 + (k * 11) % 28, 31 + (k * 7) % 26, 0xFFD3EE); }
        save(i, "entity/sporemother"); save(e, "entity/sporemother_eyes");

        // what they leave behind
        i = img(16, 16); heart(i, leaf); for (int[] q : new int[][] {{3, 2}, {12, 2}, {1, 6}, {14, 6}, {3, 11}, {12, 11}, {7, 14}}) p(i, q[0], q[1], bone[0]); line(i, 7, 5, 8, 11, bark[3]); line(i, 5, 7, 7, 8, bark[3]); line(i, 10, 7, 8, 9, bark[3]); outline(i, bark[4]); save(i, "item/thornheart");
        i = img(16, 16); disc(i, 7.5, 8, 6, slag); for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (on(i, x, y)) { double n = Math.abs(noise(780, x, y, 4, 16) - 0.5); if (n < 0.12) p(i, x, y, FIRE[n < 0.05 ? 0 : 1]); } outline(i, FIRE[4]); save(i, "item/cinder_core");
        i = img(16, 16); disc(i, 7.5, 7.5, 6.4, night); disc(i, 7.5, 7.5, 3.6, VIOLET); rect(i, 7, 5, 2, 6, VOID[4]); p(i, 5, 5, 0xFFFFFF); p(i, 11, 3, 0xFFFFFF); p(i, 3, 9, 0xFFFFFF); outline(i, 0x05040E); save(i, "item/starless_eye");
        i = img(16, 16); for (int y = 2; y < 14; y++) for (int x = 2; x < 14; x++) { double w = y < 9 ? (y - 1) * 0.55 : 4.8 - (y - 9) * 0.55, d = Math.abs(x - 7.5 - Math.sin(y * 0.8) * 0.8); if (d < w) p(i, x, y, d < w * 0.35 && y > 6 ? 0xFFFFFF : d < w * 0.65 ? SPARK[1] : SPARK[2]); } rect(i, 5, 14, 6, 1, GOLD[2]); outline(i, SPARK[4]); save(i, "item/keepers_flame");
        i = img(16, 16); for (int y = 2; y < 14; y++) for (int x = 1; x < 15; x++) { double a = Math.atan2(x - 7.5, 14 - y), d = Math.hypot(x - 7.5, 14 - y); if (d < 11.5 && Math.abs(a) < 0.85) p(i, x, y, d > 10 ? shell[0] : (int) ((a + 0.85) * 5.2) % 2 == 0 ? shell[1] : shell[2]); } outline(i, shell[4]); save(i, "item/rimeclaw_shell");
        i = img(16, 16); for (int k = 0; k < 11; k++) for (int w = -2; w <= 2; w++) if (Math.abs(w) <= Math.min(2, Math.min(k, 11 - k))) { int x = 3 + k + (w > 0 ? w : 0), y = 13 - k - (w < 0 ? w : 0) - (w > 0 ? 0 : 0); p(i, x, y, w == 0 ? SPARK[1] : plume[Math.abs(w)]); } line(i, 1, 15, 4, 12, GOLD[2]); outline(i, plume[4]); save(i, "item/storm_plume");
        i = img(16, 16); for (int y = 2; y < 9; y++) for (int x = 1; x < 15; x++) if (Math.hypot((x - 7.5) / 6.6, (y - 8.5) / 6.4) < 1) p(i, x, y, rose[(x + y) / 5]); rect(i, 4, 5, 2, 2, cream[0]); rect(i, 9, 3, 2, 2, cream[0]); rect(i, 11, 7, 2, 1, cream[0]); rect(i, 6, 9, 4, 5, cream[1]); rect(i, 9, 9, 1, 5, cream[2]); p(i, 7, 11, SPORE[2]); p(i, 9, 11, SPORE[2]); outline(i, rose[4]); p(i, 2, 12, SPORE[1]); p(i, 13, 11, SPORE[1]); p(i, 12, 14, SPORE[1]); save(i, "item/living_spore");
        for (Object[] g : new Object[][] {{"elderthorn", 0x59422B, 0x7FB23C}, {"cinderhorn", 0x362A2C, 0xF0621C}, {"starless", 0x1C1742, 0xB98CFF}, {"lantern_keeper", 0x343D58, 0xFFE066}, {"rimeclaw", 0x5FA9CF, 0xE9FBFF}, {"skylash", 0x7480D8, 0xFFE066}, {"sporemother", 0xC9559F, 0xF2E0C4}}) {
            i = img(16, 16);
            int base = (int) g[1];
            for (int y = 1; y < 15; y++) for (int x = 2; x < 14; x++) {
                double dx = (x - 7.5) / (y < 8 ? 4.6 + (y - 8) * 0.18 : 5.2), dy = (y - 8.5) / 6.4;
                if (dx * dx + dy * dy < 1) p(i, x, y, mix(noise(91, x, y, 2, 16) > 0.62 ? (int) g[2] : base, 0, Math.max(0, dx * 0.3)));
            }
            outline(i, mix(base, 0, 0.6)); save(i, "item/" + g[0] + "_spawn_egg");
        }
    }

    /** Seven people. 128x128: the body as usual, hat 0 64, second part of it 0 80, coat 64 32, scarf 64 48, luggage 64 64 and 64 88. */
    static void travelers() throws Exception {
        int[] linen = {0xF2E8D2, 0xD8C8A4, 0xB6A17A, 0x8A7656, 0x5A4B36}, straw = {0xFFF0B0, 0xE8CB74, 0xC5A04C, 0x957432, 0x5E481E}, moss = {0xB9CF86, 0x8BA95A, 0x63813E, 0x45602C, 0x2A3E1C}, leather = {0xB98A5E, 0x94683F, 0x70492A, 0x4E321D, 0x2F1D11};
        int[] slate = {0x8C93A0, 0x666D7B, 0x4A505E, 0x333845, 0x1E222C}, night = {0x5E62A8, 0x3D3F82, 0x292A60, 0x1A1A42, 0x0D0D26}, fur = {0xFFFDF6, 0xE8E0D2, 0xC6BAA8, 0x988B7A, 0x655B4F}, red = {0xF08A6E, 0xD0503C, 0xA2342A, 0x72211E, 0x451312};
        int[] sail = {0xFFE3B8, 0xF2B25E, 0xD08434, 0x9A5B20, 0x613713}, plum = {0xE7B4E8, 0xBE7CC4, 0x915098, 0x64336C, 0x3E1E45};
        Object[][] all = {
            // name, skin, hair, eyes, shirt, trousers, hat, luggage, extra, coat
            {"overworld", 0xE8B98E, 0x8A4A22, 0x4E7A2E, linen, moss, straw, straw, moss, moss}, {"nether", 0xC98F66, 0x3A2A24, 0x5A3A20, leather, slate, GOLD, slate, straw, leather},
            {"end", 0xF0D4C2, 0xD8D4F0, 0x8A5FE0, night, night, night, night, GOLD, night}, {"moonlit", 0xB07A56, 0x2A2030, 0x5F7ED0, SILVER, slate, ROBE, ROBE, SILVER, ROBE},
            {"frozen", 0xF2C8AC, 0xC8803A, 0x3F7FB0, leather, slate, fur, leather, red, fur}, {"sky", 0x9A6644, 0x1E1614, 0x4A3018, linen, leather, leather, sail, sail, leather},
            {"fungal", 0xEBC4A0, 0x6B3F6E, 0x3F8F6A, moss, leather, PINK, straw, PINK, plum}};
        int seed = 1100;
        for (Object[] a : all) {
            String name = (String) a[0];
            int skin = (int) a[1], hair = (int) a[2], eye = (int) a[3];
            int[] shirt = (int[]) a[4], legs = (int[]) a[5], hat = (int[]) a[6], pack = (int[]) a[7], extra = (int[]) a[8], coat = (int[]) a[9];
            int[] face = {mix(skin, 0xFFFFFF, 0.25), skin, skin, mix(skin, 0x301810, 0.18), mix(skin, 0x301810, 0.35)};
            BufferedImage i = img(128, 128);
            box(i, 0, 0, 8, 8, 8, face, seed, 0.1); box(i, 16, 16, 8, 12, 4, shirt, seed + 1, 0); box(i, 40, 16, 4, 12, 4, shirt, seed + 2, 0.02); box(i, 0, 16, 4, 12, 4, legs, seed + 3, 0.05);
            // hair around the face, eyes with whites, brows, nose and mouth
            for (int y = 0; y < 16; y++) for (int x = 0; x < 32; x++) {
                boolean front = y >= 8 && x >= 8 && x < 16;
                if (!on(i, x, y) || x >= 16 && x < 24 && y < 8) continue;
                if (front ? y < 10 || y < 13 && (x == 8 || x == 15) : y < 13) p(i, x, y, mix(hair, (x * 3 + y * 5) % 4 == 0 ? 0xFFFFFF : 0, (x * 3 + y * 5) % 4 == 0 ? 0.12 : 0.12 * ((x + y) % 3)));
            }
            for (int s = 0; s < 2; s++) { int ex = s == 0 ? 9 : 13; p(i, ex + (s == 0 ? 0 : 1), 12, 0xFFFFFF); p(i, ex + (s == 0 ? 1 : 0), 12, eye); p(i, ex, 11, mix(hair, 0, 0.25)); p(i, ex + 1, 11, mix(hair, 0, 0.25)); }
            rect(i, 11, 13, 2, 1, face[3]); rect(i, 10, 14, 4, 1, mix(skin, 0x8A2A2A, 0.45));
            if (name.equals("nether")) { rect(i, 8, 13, 8, 3, hair); rect(i, 10, 14, 4, 1, mix(skin, 0x8A2A2A, 0.45)); rect(i, 11, 13, 2, 1, face[3]); rect(i, 0, 13, 8, 2, hair); rect(i, 16, 13, 8, 2, hair); } // a beard
            // collar, belt with a buckle, straps of the pack, hands, boots
            rect(i, 21, 20, 6, 1, shirt[4]); rect(i, 23, 21, 2, 2, face[2]); rect(i, 16, 29, 24, 2, leather[3]); rect(i, 23, 29, 2, 2, GOLD[1]);
            if (!name.equals("end")) { rect(i, 21, 20, 1, 9, leather[2]); rect(i, 26, 20, 1, 9, leather[2]); }
            rect(i, 40, 29, 16, 3, face[1]); rect(i, 40, 28, 16, 1, shirt[4]); rect(i, 0, 28, 16, 4, leather[3]); rect(i, 0, 27, 16, 1, leather[1]);
            // coat, scarf and what hangs from it
            box(i, 64, 32, 9, 12, 5, coat, seed + 4, 0.05); for (int x = 64; x < 92; x += 4) for (int y = 37; y < 49; y++) if (on(i, x, y)) p(i, x, y, coat[4]);
            for (int y = 48; y < 64; y++) for (int x = 64; x < 128; x++) i.setRGB(x, y, 0);
            box(i, 64, 48, 9, 3, 6, name.equals("sky") ? red : extra, seed + 5, 0); box(i, 96, 48, 4, 10, 1, red, seed + 6, 0); for (int x = 96; x < 106; x += 2) rect(i, x, 57, 1, 2, red[4]);
            // hats
            switch (name) {
                case "overworld" -> { box(i, 0, 64, 8, 3, 8, hat, seed + 7, 0); rect(i, 0, 73, 32, 1, red[1]); box(i, 0, 80, 14, 1, 14, hat, seed + 8, 0.05); for (int y = 80; y < 94; y++) for (int x = 14; x < 42; x++) if ((x + y) % 3 == 0) p(i, x, y, hat[3]); }
                case "nether" -> { box(i, 0, 64, 8, 4, 8, hat, seed + 7, 0.05); rect(i, 0, 75, 32, 1, hat[3]); box(i, 0, 80, 3, 3, 2, slate, seed + 8, 0); rect(i, 2, 82, 3, 3, 0xFFF3B0); p(i, 3, 83, 0xFFFFFF); }
                case "end" -> { box(i, 0, 64, 7, 4, 7, hat, seed + 7, 0); box(i, 32, 64, 4, 4, 4, hat, seed + 8, 0); box(i, 48, 64, 2, 3, 2, hat, seed + 9, 0); box(i, 0, 80, 12, 1, 12, hat, seed + 10, 0.05); rect(i, 0, 74, 28, 1, GOLD[1]); Random r = new Random(9); for (int k = 0; k < 46; k++) { int x = r.nextInt(48), y = 64 + r.nextInt(28); if (on(i, x, y)) p(i, x, y, k % 3 == 0 ? GOLD[1] : 0xE8E4FF); } for (int k = 0; k < 16; k++) { int x = 64 + r.nextInt(28), y = 37 + r.nextInt(12); if (on(i, x, y)) p(i, x, y, 0xE8E4FF); } }
                case "moonlit", "frozen" -> {
                    box(i, 0, 64, 8, 8, 8, hat, seed + 7, 0.05);
                    for (int y = 72; y < 80; y++) for (int x = 8; x < 16; x++) if (y > 72 && x > 8 && x < 15 || y == 79) i.setRGB(x, y, 0); // the face looks out
                    for (int y = 64; y < 72; y++) for (int x = 16; x < 24; x++) if (y < 72) i.setRGB(x, y, 0);
                    if (name.equals("frozen")) { box(i, 0, 80, 11, 11, 3, fur, seed + 8, -0.05); for (int[] f : new int[][] {{3, 83, 11}, {17, 83, 11}}) for (int y = f[1] + 2; y < f[1] + 11; y++) for (int x = f[0] + 1; x < f[0] + f[2] - 1; x++) i.setRGB(x, y, 0); }
                    else { rect(i, 8, 72, 8, 1, GOLD[1]); rect(i, 8, 72, 1, 8, GOLD[2]); rect(i, 15, 72, 1, 8, GOLD[2]); }
                }
                case "sky" -> { box(i, 0, 64, 8, 6, 8, hat, seed + 7, 0); for (int x = 9; x < 15; x++) for (int y = 75; y < 78; y++) i.setRGB(x, y, 0); box(i, 0, 80, 7, 3, 2, GOLD, seed + 8, 0.1); rect(i, 3, 83, 2, 1, 0x9FE8FF); rect(i, 6, 83, 2, 1, 0x9FE8FF); rect(i, 0, 73, 32, 1, hat[4]); }
                default -> { box(i, 0, 64, 9, 3, 9, hat, seed + 7, 0); box(i, 0, 80, 14, 3, 14, hat, seed + 8, 0); for (int y = 80; y < 94; y++) for (int x = 28; x < 42; x++) p(i, x, y, linen[x % 2 == 0 ? 1 : 3]); for (int[] q : new int[][] {{17, 83, 2}, {24, 90, 2}, {13, 68, 1}, {4, 95, 1}, {19, 95, 1}, {34, 95, 1}, {48, 95, 1}}) disc(i, q[0], q[1], q[2] + 0.4, linen); }
            }
            // luggage: a pack with a flap or a basket, and what is on it
            box(i, 64, 64, 8, 9, 5, pack, seed + 11, 0);
            if (pack == straw) for (int y = 69; y < 78; y++) for (int x = 64; x < 90; x++) { if ((x + y) % 2 == 0) p(i, x, y, straw[3]); }
            else { rect(i, 77, 69, 8, 4, pack[3]); rect(i, 80, 72, 2, 2, GOLD[1]); }
            switch (name) {
                case "overworld" -> { box(i, 64, 88, 7, 2, 4, moss, seed + 12, 0); for (int k = 0; k < 9; k++) p(i, 68 + k * 5 % 14, 88 + k * 3 % 6, k % 2 == 0 ? 0xF0D8FF : 0xFFE066); }
                case "fungal" -> { box(i, 64, 88, 7, 2, 4, PINK, seed + 12, 0); for (int k = 0; k < 9; k++) p(i, 68 + k * 5 % 14, 88 + k * 3 % 6, 0x9FF0C8); }
                case "nether" -> { box(i, 64, 88, 12, 3, 4, straw, seed + 12, 0.1); for (int x = 64; x < 96; x += 2) for (int y = 88; y < 95; y++) if (on(i, x, y)) p(i, x, y, straw[3]); }
                case "sky" -> { box(i, 64, 88, 4, 14, 4, sail, seed + 12, 0); for (int y = 92; y < 106; y += 5) rect(i, 64, y, 16, 1, leather[3]); }
                default -> { box(i, 64, 88, name.equals("moonlit") ? 14 : 12, 4, 4, extra, seed + 12, 0); for (int x : new int[] {70, 78, 90, 98}) for (int y = 88; y < 96; y++) if (on(i, x, y)) p(i, x, y, leather[3]); }
            }
            save(i, "entity/traveler_" + name);
            seed += 20;
        }
        BufferedImage i = img(16, 16);
        for (int y = 1; y < 15; y++) for (int x = 2; x < 14; x++) { double dx = (x - 7.5) / (y < 8 ? 4.6 + (y - 8) * 0.18 : 5.2), dy = (y - 8.5) / 6.4; if (dx * dx + dy * dy < 1) p(i, x, y, mix(noise(93, x, y, 2, 16) > 0.62 ? 0xF2D675 : 0x8A6844, 0, Math.max(0, dx * 0.3))); }
        outline(i, 0x33241A); save(i, "item/traveler_spawn_egg");
    }

    static void hydra() throws Exception {
        BufferedImage i, e;
        for (boolean lit : new boolean[] {true, false}) { // three serpents that bite each other's tails around an eye
            i = stone(840, SCALE);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                double dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy), a = Math.atan2(dy, dx) / (2 * Math.PI) * 3 + 3;
                if (d > 7.6) p(i, x, y, SCALE[4]);
                else if (d > 4.8) p(i, x, y, d > 7 || d < 5.4 ? SCALE[4] : new int[] {0x7FE03A, 0xFF7A2A, 0x8FE4FF}[(int) a % 3] & (lit ? 0xFFFFFF : 0x7F7F7F));
                else if (d > 3.9) p(i, x, y, GOLD[lit ? 1 : 3]);
                else p(i, x, y, Math.abs(dx) < 1 && d < 3.4 ? 0x050805 : lit ? SPORE[d < 2 ? 0 : 1] : SCALE[2]);
            }
            save(i, "block/serpent_idol_top" + (lit ? "" : "_spent"));
        }
        i = bricks(SCALE);
        rect(i, 0, 0, 16, 2, GOLD[2]); rect(i, 0, 0, 16, 1, GOLD[1]); rect(i, 0, 13, 16, 3, SCALE[4]);
        for (int x = 0; x < 16; x++) { int y = 7 + (int) Math.round(2.4 * Math.sin(x * Math.PI / 4)); p(i, x, y - 1, SPORE[1]); p(i, x, y, SPORE[2]); p(i, x, y + 1, SPORE[4]); }
        save(i, "block/serpent_idol_side");
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double d = Math.hypot((x - 7.5) / (y < 8 ? 4.6 : 5.4), (y - 8.5) / 6.4);
            if (d < 1) p(i, x, y, (x + y / 3 % 2 * 2) % 4 == 0 || y % 3 == 2 ? SCALE[3] : mix(SCALE[1], x < 7 && y < 8 ? 0xFFFFFF : 0, 0.12));
        }
        rect(i, 5, 6, 2, 2, 0x7FE03A); rect(i, 9, 5, 2, 2, 0xFF7A2A); rect(i, 7, 10, 2, 2, 0x8FE4FF);
        outline(i, SCALE[4]); save(i, "item/hydra_spawn_egg");

        // the body, 256x128
        i = img(256, 128);
        hide(i, 0, 0, 26, 20, 34, SCALE, 841, 0); hide(i, 124, 0, 22, 6, 16, SCALE, 842, -0.05); hide(i, 204, 0, 8, 12, 10, SCALE, 843, 0.08);
        box(i, 204, 24, 10, 3, 4, SCALE, 844, 0.15); for (int x = 208; x < 218; x += 3) rect(i, x, 29, 1, 2, PLATE[0]);
        hide(i, 0, 56, 16, 14, 14, SCALE, 845, 0.02); hide(i, 62, 56, 12, 11, 14, SCALE, 846, 0.04); hide(i, 116, 56, 9, 8, 14, SCALE, 847, 0.06); hide(i, 164, 56, 6, 5, 14, SCALE, 848, 0.08); hide(i, 206, 56, 3, 3, 12, SCALE, 849, 0.1);
        box(i, 124, 24, 2, 6, 6, DEEP, 850, 0.2); box(i, 142, 24, 1, 8, 10, DEEP, 851, 0.1);
        for (int k = 0; k < 60; k++) { int x = (int) (h(852, k, 0, 1000) * 118), y = 34 + (int) (h(852, k, 1, 1000) * 15); p(i, x, y, SPORE[1]); p(i, x + 1, y, SPORE[2]); } // moss that glows a little
        save(i, "entity/hydra");

        // heads and necks: the same shape in the colours of what they breathe
        String[] names = {"venom", "ember", "frost"};
        int[][] skins = {{0xB6E27A, 0x74B544, 0x47802F, 0x2A5324, 0x102814}, {0xFFA66A, 0xC8502A, 0x87291B, 0x521714, 0x230A0B}, {0xD4F2FF, 0x86C4E0, 0x4A88AE, 0x295577, 0x10283E}};
        int[][] lights = {{0xF4FFB0, 0xB6FF3A, 0x5FB01E}, {0xFFF3B0, 0xFFB23E, 0xF0541E}, {0xFFFFFF, 0xA8F0FF, 0x3FB4F0}};
        for (int n = 0; n < 3; n++) {
            i = img(128, 64); e = img(128, 64);
            int[] skin = skins[n], glow = lights[n];
            hide(i, 0, 0, 12, 8, 9, skin, 853 + n, 0); hide(i, 44, 0, 10, 5, 9, skin, 856 + n, -0.04); hide(i, 0, 18, 10, 3, 15, skin, 859 + n, 0.1);
            for (int y = 0; y < 15; y++) for (int x = 0; x < 10; x++) p(i, 15 + x, 18 + y, x == 0 || x == 9 || y > 12 ? 0xF4EEDC : mix(0x9E3148, 0x5A1426, y / 15.0)); // inside of the lower jaw: teeth and tongue
            for (int x = 63; x < 73; x++) for (int y = 0; y < 9; y++) p(i, x, y, x == 63 || x == 72 || y > 7 ? 0xF4EEDC : 0x7A2036); // and of the upper one
            box(i, 84, 0, 2, 2, 10, PLATE, 862, 0); rect(i, 110, 0, 4, 5, 0xF8F2E0); rect(i, 110, 4, 4, 1, 0xCFC4A0);
            hide(i, 52, 18, 9, 9, 10, skin, 863 + n, 0.02); box(i, 92, 14, 2, 3, 5, new int[] {glow[1], glow[2], skin[1], skin[2], skin[3]}, 866, 0);
            box(i, 92, 24, 8, 8, 3, new int[] {0xFF9A8A, 0xD8404A, 0xA01E30, 0x64101E, 0x300610}, 867, 0); rect(i, 97, 29, 4, 4, 0xFFE2C8); rect(i, 98, 30, 2, 2, 0xF0B0A0); // a bone in the wound
            box(i, 22, 38, 9, 11, 1, skin, 868 + n, 0.12);
            for (int k = 0; k < 2; k++) for (int y = 0; y < 11; y++) for (int x = 0; x < 9; x++) if ((x + y) % 4 == 0) p(i, 23 + k * 10 + x, 39 + y, glow[2]); // the hood
            for (BufferedImage t : new BufferedImage[] {i, e}) {
                for (int u : new int[] {5, 22}) { rect(t, u, 11, 3, 2, glow[1]); p(t, u + 1, 11, glow[0]); } // eyes at both sides
                for (int u : new int[] {10, 18}) rect(t, u, 9, 2, 2, glow[1]); // and in front, above the snout
                rect(t, 17, 27, 6, 5, t == e ? mix(glow[2], 0, 0.45) : glow[2]); // light deep in the throat
            }
            for (int u : new int[] {6, 23}) p(i, u, 12, 0x080604);
            rect(i, 55, 11, 1, 1, skin[4]); rect(i, 60, 11, 1, 1, skin[4]); // nostrils
            save(i, "entity/hydra_" + names[n]); save(e, "entity/hydra_" + names[n] + "_eyes");
        }
        i = img(64, 64); // streaks that run along the breath
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            double v = 0.65 * noise(871, x, y / 4.0, 4, 64) + 0.35 * noise(872, x, y, 8, 64);
            i.setRGB(x, y, (int) (255 * Math.max(0.12, Math.min(1, (v - 0.3) * 2.2))) << 24 | mix(0xD8D8D8, 0xFFFFFF, v) & 0xFFFFFF);
        }
        save(i, "entity/hydra_breath");
    }

    /** The Forsaken Knight: once with gold, once with red, and all the signs of his sword. */
    static void forsaken() throws Exception {
        BufferedImage i, e;
        for (boolean lit : new boolean[] {true, false}) { // a sword in a ring of gold, seen from above
            i = bricks(IRON);
            for (int y = 1; y < 15; y++) for (int x = 1; x < 15; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                p(i, x, y, d > 7 ? IRON[4] : d > 5.8 ? lit ? GOLD[1] : GOLD[3] : d > 5 ? IRON[4] : lit ? CRIMSON[3] : IRON[3]);
            }
            rect(i, 7, 2, 2, 9, lit ? 0xFFFFFF : IRON[0]); rect(i, 8, 2, 1, 9, lit ? CRIMSON[0] : IRON[1]); rect(i, 5, 10, 6, 1, GOLD[lit ? 1 : 3]); rect(i, 7, 11, 2, 2, GOLD[lit ? 2 : 4]);
            save(i, "block/forsaken_altar_top" + (lit ? "" : "_spent"));
        }
        i = bricks(IRON);
        rect(i, 0, 0, 16, 2, GOLD[2]); rect(i, 0, 0, 16, 1, GOLD[1]); rect(i, 0, 13, 16, 3, IRON[4]); rect(i, 0, 13, 16, 1, GOLD[3]);
        for (int x = 1; x < 16; x += 5) { rect(i, x, 4, 3, 7, IRON[4]); rect(i, x + 1, 4, 1, 7, CRIMSON[1]); p(i, x + 1, 4, CRIMSON[0]); }
        save(i, "block/forsaken_altar_side");
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double d = Math.hypot((x - 7.5) / (y < 8 ? 4.6 : 5.4), (y - 8.5) / 6.4);
            if (d < 1) p(i, x, y, h(771, x / 2, y / 2, 64) > 0.7 ? GOLD[1] : h(772, x / 2, y / 2, 64) > 0.75 ? CRIMSON[1] : mix(IRON[2], x < 7 && y < 8 ? 0xFFFFFF : 0, 0.15));
        }
        outline(i, IRON[4]); save(i, "item/forsaken_knight_spawn_egg");

        for (boolean fury : new boolean[] {false, true}) {
            i = img(128, 64); e = img(128, 64);
            int[] trim = fury ? CRIMSON : GOLD, eye = fury ? CRIMSON : SPARK;
            box(i, 0, 0, 8, 8, 8, IRON, 780, 0); box(i, 16, 16, 8, 12, 4, IRON, 781, 0); box(i, 40, 16, 4, 12, 4, IRON, 782, 0.05); box(i, 0, 16, 4, 12, 4, IRON, 783, 0.1);
            box(i, 64, 0, 14, 21, 1, CRIMSON, 784, 0.42); box(i, 64, 22, 9, 3, 9, trim, 785, 0.05); box(i, 64, 34, 6, 5, 6, IRON, 786, -0.1); box(i, 0, 34, 9, 6, 5, IRON, 787, 0.1);
            box(i, 96, 0, 2, 6, 2, IRON, 788, 0.2); box(i, 104, 0, 1, 6, 1, IRON, 789, -0.1); box(i, 112, 0, 2, 6, 2, trim, 790, 0.1);
            // helmet: a cross-shaped slit with light behind it
            rect(i, 8, 11, 8, 2, IRON[4]); rect(i, 11, 12, 2, 4, IRON[4]); rect(i, 11, 8, 2, 3, trim[2]); rect(i, 8, 10, 8, 1, trim[2]); rect(i, 9, 14, 1, 1, IRON[4]); rect(i, 14, 14, 1, 1, IRON[4]);
            rect(i, 0, 14, 32, 1, trim[3]);
            // breastplate with the sun of the lost kingdom, belt
            rect(i, 20, 20, 8, 1, trim[1]); rect(i, 20, 21, 1, 7, trim[3]); rect(i, 27, 21, 1, 7, trim[3]); rect(i, 16, 28, 24, 1, trim[2]); rect(i, 23, 27, 2, 3, trim[0]);
            rect(i, 23, 22, 2, 4, trim[1]); rect(i, 22, 23, 4, 2, trim[1]); rect(i, 23, 23, 2, 2, trim[0]);
            rect(i, 40, 20, 16, 1, trim[2]); rect(i, 40, 27, 16, 1, trim[3]); rect(i, 40, 29, 16, 3, IRON[3]); rect(i, 0, 25, 16, 1, trim[3]); rect(i, 0, 30, 16, 2, IRON[4]);
            rect(i, 64, 44, 24, 1, trim[1]); rect(i, 64, 40, 24, 1, trim[3]); rect(i, 0, 44, 28, 1, trim[2]); for (int x = 2; x < 28; x += 4) rect(i, x, 39, 1, 5, IRON[4]);
            for (int x = 64; x < 100; x += 3) { i.setRGB(x, 31, 0); if (x % 2 == 0) i.setRGB(x, 32, 0); p(i, x + 1, 32, CRIMSON[1]); } // the crown is broken
            for (int x = 64; x < 94; x++) { int cut = x * 7 % 6; for (int y = 22 - cut; y < 22; y++) i.setRGB(x, y, 0); if (x % 5 == 0) for (int y = 16; y < 20; y++) i.setRGB(x, y, 0); } // so is the cape
            rect(i, 78, 4, 3, 9, trim[2]); rect(i, 76, 6, 7, 2, trim[2]); rect(i, 65, 1, 14, 1, trim[2]); rect(i, 80, 1, 14, 1, trim[2]);
            // the sword: broad sides at x 100 and 105, edges at 104 and 109
            for (int side = 0; side < 2; side++) for (int y = 18; y < 48; y++) for (int x = 0; x < 4; x++) {
                int up = y - 18, u = 100 + side * 5 + x;
                boolean edge = x == 0 || x == 3, rune = !edge && (up % 6 == 2 && x == 1 || up % 6 == 3 || up % 6 == 4 && x == 2);
                p(i, u, y, fury ? edge ? CRIMSON[0] : rune ? 0xFFE0D0 : CRIMSON[up % 5 == 0 ? 3 : 2] : edge ? 0xD8D2DE : rune ? SPARK[1] : IRON[up % 5 == 0 ? 3 : 2]);
                if (fury || rune) p(e, u, y, fury ? edge ? CRIMSON[1] : rune ? CRIMSON[0] : CRIMSON[3] : SPARK[2]);
            }
            for (int y = 18; y < 48; y++) for (int u : new int[] {104, 109}) { p(i, u, y, fury ? CRIMSON[0] : 0xF2EEF6); if (fury) p(e, u, y, CRIMSON[1]); }
            rect(i, 100, 14, 10, 4, fury ? CRIMSON[1] : IRON[0]);
            rect(i, 112, 26, 8, 6, fury ? CRIMSON[1] : 0xD8D2DE); rect(i, 113, 29, 1, 3, fury ? CRIMSON[2] : IRON[2]); rect(i, 120, 26, 4, 4, fury ? CRIMSON[0] : 0xF2EEF6); // the point
            if (fury) { rect(e, 112, 26, 8, 6, CRIMSON[2]); rect(e, 120, 26, 4, 4, CRIMSON[1]); }
            box(i, 0, 46, 2, 2, 10, trim, 791, -0.05); box(i, 112, 14, 1, 9, 1, CRIMSON, 792, 0.45); box(i, 116, 14, 2, 2, 2, trim, 793, -0.1);
            for (BufferedImage t : new BufferedImage[] {i, e}) { rect(t, 9, 11, 2, 1, eye[0]); rect(t, 13, 11, 2, 1, eye[0]); p(t, 10, 12, eye[1]); p(t, 13, 12, eye[1]); rect(t, 23, 23, 2, 2, eye[0]); }
            save(i, "entity/forsaken_knight" + (fury ? "_fury" : "")); save(e, "entity/forsaken_knight" + (fury ? "_fury" : "") + "_eyes");
        }

        // a ghost of the kingdom: his armour, but pale and see-through
        i = body(IRON, IRON, IRON, 795);
        rect(i, 8, 11, 8, 2, 0x0A1420); rect(i, 9, 11, 2, 1, 0xBFEFFF); rect(i, 13, 11, 2, 1, 0xBFEFFF); rect(i, 11, 8, 2, 8, IRON[1]); rect(i, 20, 20, 8, 1, GOLD[2]); rect(i, 23, 22, 2, 5, GOLD[3]); rect(i, 16, 28, 24, 1, GOLD[3]); rect(i, 40, 20, 16, 2, IRON[0]);
        for (int x = 0; x < 16; x++) for (int y = 27; y < 32; y++) if ((x * 7 + y * 3) % 6 < y - 26) i.setRGB(x, y, 0);
        ghost(i, "fallen_knight", 0x8FD8FF, 0.5);
        e = img(64, 64); rect(e, 9, 11, 2, 1, 0xBFEFFF); rect(e, 13, 11, 2, 1, 0xBFEFFF); save(e, "entity/fallen_knight_eyes");

        // the crescent, its round side towards +x
        i = img(64, 64);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            double out = 30 - Math.hypot(x - 20, y - 31.5), in = Math.hypot(x - 8, y - 31.5) - 31;
            if (out < 0 || in < 0) continue;
            double v = Math.min(1, out / 9), tip = 1 - Math.abs(y - 31.5) / 32;
            i.setRGB(x, y, (int) (255 * Math.min(1, 0.35 + tip) * Math.min(1, in / 3 + 0.2)) << 24 | mix(0xFFFFFF, mix(0xFFD64A, 0xE07A10, Math.max(0, v * 1.6 - 0.8)), Math.min(1, v * 2)) & 0xFFFFFF);
        }
        save(i, "entity/sword_qi");

        // the magic circle in the shape of a sword
        i = img(128, 128);
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
            double dx = x - 63.5, dy = y - 63.5, d = Math.hypot(dx, dy), a = Math.abs(dx), glow = Math.max(line(d, 61, 2.2), line(d, 55, 1.4));
            if (d > 55 && d < 61 && Math.floorMod((int) (Math.toDegrees(Math.atan2(dy, dx)) + 360), 15) < 6) glow = Math.max(glow, 0.7);
            boolean blade = dy > -50 && dy < 18 && a < Math.min(8, (dy + 50) * 0.7), guard = dy >= 18 && dy < 24 && a < 24 - Math.abs(dy - 21), grip = dy >= 24 && dy < 42 && a < 3, knob = Math.hypot(dx, dy - 45) < 5.5;
            if (blade || guard || grip || knob) glow = blade && a < 1.4 ? 1 : blade && a > Math.min(8, (dy + 50) * 0.7) - 1.6 ? 1 : 0.72;
            else if (d < 55) glow = Math.max(glow, 0.13);
            if (glow > 0.02) i.setRGB(x, y, (int) (255 * Math.min(1, glow)) << 24 | mix(0xE01810, 0xFFD0B0, Math.max(0, glow - 0.75) * 3.4) & 0xFFFFFF);
        }
        save(i, "entity/sword_circle");
        // the same sword as it falls: point at the bottom
        i = img(48, 128);
        for (int y = 0; y < 128; y++) for (int x = 0; x < 48; x++) {
            double a = Math.abs(x - 23.5), up = 127 - y;
            boolean blade = up < 92 && a < Math.min(9, up * 0.62), guard = up >= 92 && up < 99 && a < 22 - Math.abs(up - 95) * 1.5, grip = up >= 99 && up < 119 && a < 3, knob = Math.hypot(a, up - 122) < 5;
            if (!(blade || guard || grip || knob)) continue;
            double edge = blade ? Math.min(9, up * 0.62) - a : 9;
            int c = guard || knob ? GOLD[a < 4 ? 0 : 1] : grip ? CRIMSON[3] : edge < 2 ? 0xFFF0E8 : a < 1.5 ? 0xFFFFFF : a < 3.4 ? CRIMSON[1] : IRON[1 + (int) (h(797, x / 2, y / 3, 64) * 2)];
            i.setRGB(x, y, 0xF4000000 | c);
        }
        save(i, "entity/giant_sword");

        // cracks: they run outwards from the middle, split, and get thinner
        int n = 256;
        double[][] heat = new double[n][n];
        Random r = new Random(798);
        for (int k = 0; k < 15; k++) crack(heat, r, n / 2.0, n / 2.0, k * 2 * Math.PI / 15 + r.nextDouble() * 0.25, 3.2, n * 0.47, 0);
        i = img(n, n);
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            double v = heat[y][x], rim = Math.min(1, Math.max(0, (n / 2.0 - Math.hypot(x - n / 2.0, y - n / 2.0)) / 14));
            if (v > 0.04) i.setRGB(x, y, (int) (255 * Math.min(1, v * 1.2) * rim) << 24 | (v > 0.8 ? mix(0xFF7A2A, 0xFFF0B0, (v - 0.8) * 4) : mix(0x7A0A08, 0xFF3A1E, v / 0.8)) & 0xFFFFFF);
        }
        save(i, "entity/ground_cracks");

        i = img(64, 64); // flames of gold that stream upwards; black does not show
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            double v = 0.6 * noise(801, x, y / 2.0, 4, 64) + 0.4 * noise(802, x, y, 8, 64);
            p(i, x, y, mix(0, 0xFFFFFF, Math.max(0, Math.min(1, (v - 0.48) * 4))));
        }
        save(i, "entity/forsaken_aura");
        i = img(32, 32);
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            double low = y / 31.0, tongue = 0.25 + 0.55 * noise(803, x, 0, 4, 32) + 0.15 * noise(804, x, y, 2, 32), v = Math.max(0, low - tongue) / (1 - tongue);
            i.setRGB(x, y, (int) (255 * Math.min(1, v * 1.5)) << 24 | mix(0xFFFFFF, 0xE8E8E8, 1 - low) & 0xFFFFFF);
        }
        save(i, "entity/shock_wall");
    }

    private static void crack(double[][] heat, Random r, double x, double y, double way, double wide, double left, int deep) {
        while (left > 0 && wide > 0.35) {
            way += r.nextGaussian() * 0.16;
            x += Math.cos(way); y += Math.sin(way); left--;
            wide *= 0.988;
            int w = (int) Math.ceil(wide + 2);
            for (int dy = -w; dy <= w; dy++) for (int dx = -w; dx <= w; dx++) {
                int px = (int) x + dx, py = (int) y + dy;
                if (px < 0 || py < 0 || px >= heat.length || py >= heat.length) continue;
                double d = Math.hypot(px - x, py - y);
                heat[py][px] = Math.max(heat[py][px], d < wide * 0.5 ? 1 : Math.max(0, 0.75 * (1 - (d - wide * 0.5) / 2.2)));
            }
            if (deep < 3 && r.nextInt(26) == 0) crack(heat, r, x, y, way + (r.nextBoolean() ? 0.7 : -0.7), wide * 0.75, left * 0.6, deep + 1);
        }
    }

    /** The sign for a skill that kills with one hit, and the glowing disk around the black hole. */
    static void voidSigns() throws Exception {
        BufferedImage i = img(32, 32);
        for (int y = 1; y < 31; y++) {
            int half = (y - 1) / 2 + 1;
            for (int x = 16 - half; x < 16 + half; x++) p(i, x, y, y > 28 || x < 18 - half || x >= 14 + half ? 0x8C0A14 : y > 26 || x < 20 - half || x >= 12 + half ? 0xE0202C : 0xFFD42A);
        }
        rect(i, 14, 10, 4, 10, 0x1A0508);
        rect(i, 14, 22, 4, 3, 0x1A0508);
        save(i, "entity/void_warning");
        i = img(64, 64);
        for (int x = 0; x < 64; x++) for (int y = 0; y < 64; y++) {
            double dx = x - 31.5, dy = y - 31.5, r = Math.hypot(dx, dy) / 32;
            if (r < 0.42 || r > 1) continue;
            double arm = 0.5 + 0.5 * Math.sin(Math.atan2(dy, dx) * 3 + r * 14), glow = (1 - r) / 0.58;
            int alpha = (int) (255 * Math.min(1, glow * (0.45 + 0.75 * arm)));
            i.setRGB(x, y, alpha << 24 | mix(mix(0x5A1CC8, 0xC46BFF, arm), 0xFFF0FF, glow * glow * 0.8) & 0xFFFFFF);
        }
        save(i, "entity/black_hole");
    }

    static void ghost(BufferedImage i, String name, int tint, double t) throws Exception {
        BufferedImage c = img(i.getWidth(), i.getHeight());
        for (int y = 0; y < i.getHeight(); y++) for (int x = 0; x < i.getWidth(); x++) if (i.getRGB(x, y) >>> 24 != 0) c.setRGB(x, y, 0xA0000000 | mix(i.getRGB(x, y) & 0xFFFFFF, tint, t) & 0xFFFFFF);
        save(c, "entity/" + name);
    }

    static final int[] ASH = {0xF2E9E4, 0xCFC0BC, 0xA39290, 0x6E5F62, 0x3B3034}, PLUME = {0x5A4E72, 0x3A3150, 0x241D36, 0x151022, 0x08050F};

    static void skyBosses() throws Exception {
        // altars
        String[] names = {"storm_cauldron", "infernal_brazier", "dragon_beacon", "seraph_altar"};
        int[][] frames = {GALE, VOID, STONE, PLUME}, glows = {STORM, FIRE, SPARK, VIOLET};
        for (int n = 0; n < 4; n++) {
            for (boolean lit : new boolean[] {true, false}) {
                BufferedImage i = stone(610 + n, frames[n]);
                for (int k = 0; k < 16; k++) { p(i, k, 0, frames[n][1]); p(i, 0, k, frames[n][1]); p(i, k, 15, frames[n][4]); p(i, 15, k, frames[n][4]); }
                rect(i, 2, 2, 12, 12, frames[n][4]);
                int[] c = lit ? glows[n] : frames[n];
                for (int y = 2; y < 14; y++) for (int x = 2; x < 14; x++) {
                    double dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy), a = Math.atan2(dy, dx);
                    boolean in = switch (n) {
                        case 0 -> d < 6 && Math.sin(a * 2 + d * 1.1) > 0; // whirl
                        case 1 -> Math.abs(dx) < 4.6 * Math.sqrt(Math.max(0, (y - 1.5) / 12)) - (y > 11 ? 1.5 : 0); // flame
                        case 2 -> Math.abs(dx + dy * 0.45 - (y < 8 ? 1.6 : -1.6)) < 1.3 || y == 7 && Math.abs(dx) < 4; // lightning
                        default -> d > 4.6 && d < 5.8 || Math.abs(dx) < 1 && d < 4.6 || Math.abs(dy + 1.5) < 1 && Math.abs(dx) < 3; // cross in a ring
                    };
                    if (in) p(i, x, y, c[Math.min(3, (int) (d / 2.2))]);
                }
                save(i, "block/" + names[n] + "_top" + (lit ? "" : "_spent"));
            }
            BufferedImage i = bricks(frames[n]);
            rect(i, 0, 0, 16, 2, frames[n][1]); rect(i, 0, 2, 16, 1, frames[n][4]); rect(i, 0, 13, 16, 3, frames[n][1]);
            for (int x = 1; x < 15; x += 2) { int len = 3 + (x * 5 + n) % 5; for (int y = 0; y < len; y++) p(i, x, 3 + y, glows[n][Math.min(3, y / 2 + 1)]); }
            save(i, "block/" + names[n] + "_side");
        }

        // items
        BufferedImage i = img(16, 16);
        for (int k = 0; k < 9; k++) { p(i, 5 + k, 10 - k, FIRE[k % 3 == 0 ? 0 : 1]); p(i, 6 + k, 10 - k, FIRE[2]); if (k < 7) p(i, 5 + k, 9 - k, FIRE[1]); if (k % 2 == 0 && k < 7) p(i, 7 + k, 10 - k, FIRE[3]); }
        rect(i, 3, 9, 2, 2, GOLD[2]); rect(i, 5, 11, 2, 2, GOLD[2]); p(i, 4, 8, GOLD[1]); p(i, 7, 12, GOLD[3]); p(i, 4, 11, GOLD[1]);
        p(i, 3, 12, BLOOD[3]); p(i, 2, 13, BLOOD[3]); p(i, 1, 14, GOLD[1]); p(i, 3, 13, BLOOD[4]);
        outline(i, FIRE[4]); save(i, "item/inferno_dagger");
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double along = (x + 15 - y) / 2.0, across = (x - (15 - y)) * 0.7, half = along < 4 ? 0 : 2.7 * Math.sin(Math.min(1, (along - 3.5) / 11) * Math.PI) + 0.5;
            if (along > 1 && along < 15 && Math.abs(across) < Math.max(0.5, half) && !((int) along == 8 && across > 1)) p(i, x, y, Math.abs(across) < 0.6 ? VIOLET[2] : PLUME[across < 0 ? 0 : 1]);
        }
        outline(i, PLUME[4]); save(i, "item/black_feather");
        for (String[] e : new String[][] {{"tornado_witch", "4C9E86", "EEF0FF"}, {"ghastanious", "CFC0BC", "F0621C"}, {"dragoon", "3F43B4", "FFE066"}, {"dark_angel", "151022", "B98CFF"}}) {
            int base = Integer.parseInt(e[1], 16), spot = Integer.parseInt(e[2], 16);
            i = img(16, 16);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                double d = Math.hypot((x - 7.5) / (y < 8 ? 4.6 : 5.4), (y - 8.5) / 6.4);
                if (d < 1) p(i, x, y, h(630 + base % 97, x / 2, y / 2, 64) > 0.68 ? spot : mix(base, x < 7 && y < 8 ? 0xFFFFFF : 0, 0.18));
            }
            outline(i, mix(base, 0, 0.6)); save(i, "item/" + e[0] + "_spawn_egg");
        }

        // Tornado Witch, 128x64: sea green robe, a long nose under a crooked hat
        int[] robe = {0x7FC4B4, 0x4E9A8C, 0x34756E, 0x215452, 0x10302F}, face = {0xD9E8C4, 0xB6CC9C, 0x90A878, 0x667C56, 0x3F5038};
        i = img(128, 64); BufferedImage e = img(128, 64);
        box(i, 0, 0, 8, 8, 8, face, 640, 0); box(i, 32, 0, 8, 8, 8, SILVER, 641, 0.15); box(i, 16, 16, 8, 12, 4, robe, 642, 0); box(i, 40, 16, 4, 12, 4, robe, 643, 0); box(i, 64, 16, 10, 12, 6, robe, 644, 0.08);
        box(i, 64, 0, 14, 1, 14, robe, 645, 0.3); box(i, 0, 34, 8, 5, 8, robe, 646, 0.2); box(i, 32, 34, 5, 5, 5, robe, 647, 0.15); box(i, 52, 34, 2, 4, 2, robe, 648, 0.1);
        for (int y = 9; y < 16; y++) for (int x = 41; x < 47; x++) i.setRGB(x, y, 0); // face between long hair
        rect(i, 11, 12, 2, 2, face[2]); rect(i, 10, 14, 4, 1, 0x3A2430); p(i, 9, 13, 0x7A4A54); rect(i, 0, 45, 32, 2, SPARK[2]);
        rect(i, 16, 28, 24, 1, SPARK[2]); rect(i, 23, 27, 2, 3, SPARK[1]); rect(i, 40, 28, 16, 4, face[1]); rect(i, 40, 27, 16, 1, SPARK[2]);
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 9, 11, 2, 1, STORM[0]); rect(t, 13, 11, 2, 1, STORM[0]);
            for (int x = 64; x < 96; x++) { p(t, x, 30 + (int) Math.round(Math.sin(x * 0.8) * 1.4), STORM[1]); if (x % 9 == 4) { p(t, x, 24, SPARK[1]); p(t, x + 1, 25, SPARK[1]); p(t, x, 26, SPARK[1]); } }
        }
        save(i, "entity/tornado_witch"); save(e, "entity/tornado_witch_eyes");

        // Ghastanious, vanilla ghast layout 64x32: scorched, with a furnace behind the face
        i = img(64, 32); e = img(64, 32);
        box(i, 0, 0, 16, 16, 16, ASH, 650, 0);
        for (int y = 16; y < 32; y++) for (int x = 0; x < 64; x++) if (noise(651, x, y, 4, 64) > 0.66 || y > 28 && h(652, x, y, 64) > 0.5) p(i, x, y, mix(i.getRGB(x, y) & 0xFFFFFF, 0x2A1210, 0.6));
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            for (int side = 0; side < 2; side++) { int x = side == 0 ? 18 : 25; rect(t, x, 20, 5, 2, FIRE[2]); rect(t, x + 1, 20, 3, 1, FIRE[0]); p(t, side == 0 ? 18 : 29, 19, FIRE[3]); p(t, side == 0 ? 20 : 27, 22, FIRE[2]); p(t, side == 0 ? 20 : 27, 24, FIRE[3]); }
            rect(t, 19, 26, 10, 4, FIRE[3]); rect(t, 20, 27, 8, 2, FIRE[1]); for (int x = 19; x < 29; x += 2) p(t, x, 26, 0x1A0807);
            for (int k = 0; k < 16; k++) { int x = (int) (h(653, k, 0, 64) * 60), y = 17 + (int) (h(653, k, 1, 64) * 12); if (x > 14 && x < 32) continue; p(t, x, y, FIRE[2]); p(t, x + 1, y + 1, FIRE[1]); p(t, x + 2, y + 1, FIRE[3]); }
        }
        save(i, "entity/ghastanious"); save(e, "entity/ghastanious_eyes");

        // ARMAGEDDON, 128x64: black armour over embers
        int[] char_ = {0x5C3A34, 0x3E2522, 0x281614, 0x170B0A, 0x090304};
        i = img(128, 64); e = img(128, 64);
        box(i, 0, 0, 8, 8, 8, char_, 660, 0); box(i, 16, 16, 8, 12, 4, char_, 661, 0); box(i, 40, 16, 4, 12, 4, char_, 662, 0); box(i, 0, 16, 4, 12, 4, char_, 663, 0.05); box(i, 96, 0, 2, 7, 2, GOLD, 664, 0.25); box(i, 64, 0, 12, 20, 1, FIRE, 665, 0.35);
        for (int x = 64; x < 90; x++) { int cut = (x * 7) % 6; for (int y = 21 - cut; y < 21; y++) i.setRGB(x, y, 0); }
        rect(i, 20, 20, 8, 1, GOLD[2]); rect(i, 16, 27, 24, 1, GOLD[2]); rect(i, 40, 26, 16, 1, GOLD[2]);
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 9, 11, 2, 1, FIRE[0]); rect(t, 13, 11, 2, 1, FIRE[0]); p(t, 9, 12, FIRE[1]); p(t, 14, 12, FIRE[1]); rect(t, 10, 14, 4, 1, FIRE[2]);
            for (int[] q : new int[][] {{22, 22}, {23, 23}, {24, 22}, {25, 23}, {23, 24}, {24, 25}, {23, 26}, {21, 23}, {26, 24}}) p(t, q[0], q[1], FIRE[1]);
            for (int k = 0; k < 14; k++) { int x = (int) (h(666, k, 0, 64) * 15), y = 21 + (int) (h(666, k, 1, 64) * 9); p(t, x + (k % 2 == 0 ? 0 : 40), y, FIRE[2]); p(t, x + (k % 2 == 0 ? 0 : 40), y + 1, FIRE[3]); }
        }
        save(i, "entity/armageddon"); save(e, "entity/armageddon_eyes");
        ghost(i, "armageddon_echo", 0xFF7A2A, 0.45);

        dragon("dragoon", new int[] {0x6E78C8, 0x4A52A0, 0x323876, 0x20244E, 0x10122A}, new int[] {0xFFFBE0, 0xFFE066, 0x8FB4FF, 0x3F5CD0, 0x161C50}, SILVER);

        // Dark Angel, 128x64: marble skin, black robe with silver, wings and a broken halo
        i = img(128, 64); e = img(128, 64);
        box(i, 0, 0, 8, 8, 8, SKIN, 670, 0); box(i, 32, 0, 8, 8, 8, SILVER, 671, 0.05); box(i, 16, 16, 8, 12, 4, PLUME, 672, 0); box(i, 40, 16, 4, 12, 4, PLUME, 673, 0); box(i, 64, 0, 10, 12, 6, PLUME, 674, 0.05);
        for (int y = 9; y < 16; y++) for (int x = 41; x < 47; x++) i.setRGB(x, y, 0);
        rect(i, 44, 28, 12, 4, SKIN[1]); rect(i, 40, 28, 4, 4, SKIN[2]); rect(i, 40, 27, 16, 1, SILVER[1]); rect(i, 16, 28, 24, 1, SILVER[1]); rect(i, 64, 17, 32, 1, SILVER[2]);
        rect(i, 10, 14, 4, 1, 0x6E4A66);
        for (int side : new int[] {64, 90}) for (int x = 0; x < 26; x++) for (int y = 0; y < 22; y++) {
            // three rows of feathers below the bone, longer towards the tip; the tip is on the left
            double out = (25 - x) / 25.0, top = 9 - 8 * Math.sin(Math.min(1, out * 1.25) * Math.PI * 0.62), low = 11 + 10.5 * Math.sin(Math.min(1, out + 0.12) * Math.PI * 0.75) - Math.abs(Math.floorMod(x, 4) - 1.5) * 1.1;
            if (side == 90) continue;
            if (y < top || y > low) continue;
            int c = y < top + 2 ? PLUME[0] : Math.floorMod(x, 4) == 0 ? PLUME[4] : PLUME[y < top + 7 ? 1 : 2];
            if (Math.floorMod(x, 4) == 2 && y > top + 3) c = mix(c, VIOLET[3], 0.45);
            p(i, 64 + x, 24 + y, c);
        }
        for (int x = 0; x < 14; x++) for (int y = 0; y < 14; y++) {
            double d = Math.hypot(x - 6.5, y - 6.5), a = Math.atan2(y - 6.5, x - 6.5);
            if (d > 4.9 && d < 6.8 && !(a > 0.5 && a < 1.1)) { p(i, 14 + x, 36 + y, d > 6 ? VIOLET[2] : VIOLET[0]); p(e, 14 + x, 36 + y, d > 6 ? VIOLET[2] : VIOLET[0]); }
        }
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 9, 11, 2, 1, VIOLET[1]); rect(t, 13, 11, 2, 1, VIOLET[1]); p(t, 9, 12, VIOLET[2]); p(t, 14, 12, VIOLET[2]);
            rect(t, 23, 20, 2, 6, VIOLET[2]); rect(t, 21, 22, 6, 1, VIOLET[2]); rect(t, 23, 22, 2, 1, VIOLET[0]);
        }
        save(i, "entity/dark_angel"); save(e, "entity/dark_angel_eyes");
        ghost(i, "dark_angel_echo", 0x3A1A66, 0.5);

        // servants from below
        i = body(ASH, char_, ASH, 680);
        rect(i, 9, 11, 2, 2, FIRE[1]); rect(i, 13, 11, 2, 2, FIRE[1]); rect(i, 10, 14, 4, 1, FIRE[2]);
        for (int k = 0; k < 22; k++) p(i, (int) (h(681, k, 0, 64) * 56), 20 + (int) (h(681, k, 1, 64) * 12), FIRE[2 + k % 2]);
        eyes("hell_thrall", i, new int[][] {{9, 11, 2, 2}, {13, 11, 2, 2}, {10, 14, 4, 1}});

        // servants of the angel: pale skin in black feathers
        i = body(SKIN, PLUME, PLUME, 684);
        for (int k = 0; k < 14; k++) p(i, 16 + (int) (h(685, k, 0, 64) * 24), 20 + (int) (h(685, k, 1, 64) * 12), VIOLET[3]);
        eyes("fallen_one", i, new int[][] {{9, 11, 2, 2}, {13, 11, 2, 2}});

        // a circle of signs: white, coloured by whoever draws it
        i = img(128, 128);
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) {
            double dx = x - 63.5, dy = y - 63.5, d = Math.hypot(dx, dy) / 64, a = Math.atan2(dy, dx);
            double ring = Math.max(line(d, 0.97, 0.022), Math.max(line(d, 0.78, 0.014), line(d, 0.4, 0.016)));
            double star = 0;
            for (int k = 0; k < 6; k++) { // two triangles in the inner ring
                double t = k * Math.PI / 3 + Math.PI / 6, far = Math.abs(dx * Math.cos(t) + dy * Math.sin(t)) / 64;
                if (d < 0.78) star = Math.max(star, line(far, 0.39, 0.012));
            }
            double sector = Math.floorMod((int) Math.floor((a + Math.PI) * 24 / Math.PI), 48), rune = d > 0.82 && d < 0.93 && h(690, (int) sector, (int) (d * 40), 64) > 0.45 && sector % 2 == 0 ? 0.85 : 0;
            double v = Math.max(Math.max(ring, star), Math.max(rune, d < 0.97 ? 0.1 : 0));
            if (v > 0.03 && d < 1) i.setRGB(x, y, (int) (255 * Math.min(1, v)) << 24 | 0xFFFFFF);
        }
        save(i, "entity/magic_circle");
        i = img(32, 32);
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            double v = noise(695, x, (y * 2 + x / 2) % 32, 8, 32) * 0.7 + 0.3 * noise(696, x, y * 3 % 32, 4, 32), edge = Math.min(1, Math.min(y, 31 - y) / 7.0);
            int alpha = (int) (255 * Math.max(0, Math.min(1, (v - 0.3) * 1.9)) * edge);
            if (alpha > 26) i.setRGB(x, y, alpha << 24 | mix(0x8C93B8, 0xF4F6FF, v) & 0xFFFFFF);
        }
        save(i, "entity/tornado");
        // half light, half dark, pointing to the right
        i = img(32, 32);
        for (int x = 0; x < 32; x++) {
            double half = x > 21 ? (31.5 - x) * 0.42 : x > 18 ? 3.4 - (21 - x) * 0.8 : 0.9;
            for (int y = 0; y < 32; y++) if (Math.abs(y - 15.5) < half) p(i, x, y, y < 16 ? x > 18 ? 0xFFFDF0 : SPARK[0] : x > 18 ? VIOLET[2] : VIOLET[3]);
        }
        save(i, "entity/divine_spear");
    }
    private static double line(double at, double where, double width) { return Math.max(0, 1 - Math.abs(at - where) / width); }

    static void frozenBosses() throws Exception {
        // altars: a picture in a frame of rimestone, dark when the boss has been woken
        String[] names = {"banana_idol", "rime_altar", "yeti_cairn", "bloodfrost_altar"};
        for (int n = 0; n < 4; n++) for (boolean lit : new boolean[] {true, false}) {
            BufferedImage i = stone(309, RIME);
            for (int k = 0; k < 16; k++) { p(i, k, 0, RIME[0]); p(i, 0, k, RIME[0]); p(i, k, 15, RIME[4]); p(i, 15, k, RIME[4]); }
            rect(i, 2, 2, 12, 12, RIME[4]);
            int[] c = lit ? new int[][] {SPARK, FROST, SILVER, BLOOD}[n] : RIME;
            for (int y = 2; y < 14; y++) for (int x = 2; x < 14; x++) {
                double dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy);
                boolean in = switch (n) {
                    case 0 -> Math.hypot(x - 9.5, y - 5.5) < 6.4 && Math.hypot(x - 11, y - 4) > 5.2; // banana
                    case 1 -> Math.abs(dx) < 0.8 || Math.abs(dy) < 0.8 || Math.abs(Math.abs(dx) - Math.abs(dy)) < 0.8 && d < 6; // snowflake
                    case 2 -> d > 1.5 && Math.hypot(dx, dy - 1.5) < 3.4 || dy < -0.5 && dy > -5 && Math.floorMod(x, 4) < 2 && Math.abs(dx) < 6; // paw
                    default -> Math.hypot(dx, dy - 1.5) < 3.6 || Math.abs(dx) < (dy + 6) * 0.55 && dy < 0; // drop of blood
                };
                if (in) p(i, x, y, c[Math.min(3, (int) (d / 2))]);
            }
            save(i, "block/" + names[n] + "_top" + (lit ? "" : "_spent"));
        }
        BufferedImage i = bricks(RIME);
        rect(i, 0, 0, 16, 2, FROST[2]); rect(i, 0, 2, 16, 1, RIME[4]); rect(i, 0, 13, 16, 3, RIME[1]);
        for (int x = 1; x < 15; x += 2) { int len = 3 + (x * 7) % 5; for (int y = 0; y < len; y++) p(i, x, 3 + y, FROST[Math.min(3, y / 2)]); }
        save(i, "block/rime_altar_side");

        // items
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double d = Math.hypot(x - 11.5, y - 2.5), in = Math.hypot(x - 13.5, y - 0.5);
            if (d < 10.8 && in > 9.4 && x < 14 && y < 15 && x > 1) p(i, x, y, in < 10.4 ? SPARK[0] : d > 9.8 ? SPARK[3] : SPARK[1]);
        }
        rect(i, 2, 2, 2, 2, WOOD[4]); rect(i, 12, 13, 2, 2, WOOD[4]); p(i, 5, 7, FROST[1]); p(i, 7, 10, FROST[1]); p(i, 9, 12, FROST[1]);
        outline(i, SPARK[4]); save(i, "item/banana");
        i = img(16, 16);
        for (int k = 0; k < 13; k++) { p(i, 1 + k, 14 - k, PINE[1]); p(i, 2 + k, 14 - k, PINE[3]); }
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { // the blade: between two arcs
            double a = Math.hypot(x - 8, y - 9.5), b = Math.hypot(x - 8.6, y - 12);
            if (a < 9 && b > 9 && y < 9 && x < 14) p(i, x, y, a > 7.9 ? FROST[0] : a > 6.8 ? FROST[1] : FROST[2]);
        }
        rect(i, 12, 1, 2, 2, FROST[3]);
        outline(i, FROST[4]); save(i, "item/icy_scythe");

        // in flight, pointing to the right
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (Math.abs(y - 7.5) < (x > 9 ? (15.5 - x) * 0.6 : (x + 0.5) * 0.36)) p(i, x, y, y < 7 ? FROST[0] : y < 9 ? FROST[1] : FROST[2]);
        save(i, "entity/ice_crystal");
        i = img(16, 16);
        for (int x = 5; x < 16; x++) { int half = x > 12 ? 15 - x : 2; for (int y = -half; y <= half; y++) p(i, x, 8 + y, y < 0 ? 0xFFFFFF : SILVER[1]); }
        rect(i, 4, 4, 1, 9, SILVER[3]); rect(i, 0, 7, 4, 3, BLOOD[3]); rect(i, 0, 7, 4, 1, BLOOD[2]);
        save(i, "entity/snowy_knife");

        // Icy Monkey, 64x64
        int[] pelt = {0xE4F4FC, 0xA8CFE6, 0x7BA8C6, 0x527C9C, 0x2F4F6A}, face = {0xF6E6DA, 0xE2C6B6, 0xC4A090, 0x96705F, 0x5E4238};
        i = img(64, 64);
        BufferedImage e = img(64, 64);
        box(i, 0, 0, 8, 7, 7, pelt, 500, 0); box(i, 30, 0, 5, 4, 2, face, 501, 0); box(i, 46, 0, 2, 3, 2, face, 502, 0.1); box(i, 56, 0, 2, 3, 3, FROST, 503, 0);
        box(i, 0, 16, 9, 12, 7, pelt, 504, 0.05); box(i, 34, 16, 3, 16, 3, pelt, 505, 0.05); box(i, 48, 16, 3, 7, 4, pelt, 506, 0.1); box(i, 0, 40, 2, 2, 9, pelt, 507, 0.1); box(i, 24, 40, 2, 8, 2, pelt, 508, 0.05);
        rect(i, 8, 8, 6, 5, face[1]); rect(i, 9, 24, 5, 8, 0xD6ECF6); // face and belly
        rect(i, 34, 32, 12, 3, face[2]); rect(i, 48, 25, 14, 2, face[2]); // hands and feet
        rect(i, 33, 4, 3, 1, face[4]); p(i, 33, 2, face[4]); p(i, 35, 2, face[4]);
        rect(i, 8, 8, 6, 1, pelt[4]);
        for (BufferedImage t : new BufferedImage[] {i, e}) { rect(t, 8, 9, 2, 2, SPARK[1]); rect(t, 12, 9, 2, 2, SPARK[1]); p(t, 9, 10, 0x2A1A10); p(t, 12, 10, 0x2A1A10); }
        save(i, "entity/icy_monkey"); save(e, "entity/icy_monkey_eyes");

        // Frozen Sorcerer, 128x64: blue robe, face of ice, white beard
        int[] robe = {0x6FA8DA, 0x3F78B4, 0x2B5690, 0x1C3A68, 0x0E1E3C};
        i = img(128, 64); e = img(128, 64);
        box(i, 0, 0, 8, 8, 8, FROST, 510, 0.1); box(i, 32, 0, 8, 8, 8, robe, 511, 0.1); box(i, 16, 16, 8, 12, 4, robe, 512, 0); box(i, 40, 16, 4, 12, 4, robe, 513, 0); box(i, 64, 16, 10, 12, 6, robe, 514, 0.08); box(i, 64, 0, 1, 6, 1, FROST, 515, 0);
        for (int y = 9; y < 16; y++) for (int x = 41; x < 47; x++) i.setRGB(x, y, 0); // open hood
        rect(i, 9, 13, 6, 3, 0xF4FAFF); rect(i, 10, 13, 4, 1, FROST[3]);
        rect(i, 20, 20, 8, 1, SILVER[1]); rect(i, 23, 21, 2, 11, SILVER[1]); rect(i, 16, 29, 24, 1, GOLD[1]); rect(i, 40, 28, 16, 4, FROST[1]); rect(i, 40, 27, 16, 1, SILVER[0]); rect(i, 64, 31, 32, 1, SILVER[1]);
        for (int x = 64; x < 96; x += 5) snow(i, x, 24 + x % 3);
        for (BufferedImage t : new BufferedImage[] {i, e}) { rect(t, 9, 11, 2, 1, 0xFFFFFF); rect(t, 13, 11, 2, 1, 0xFFFFFF); p(t, 23, 23, FROST[0]); p(t, 24, 24, FROST[0]); }
        save(i, "entity/frozen_sorcerer"); save(e, "entity/frozen_sorcerer_eyes");

        // Yeti, 128x128: the body of the colossus in white fur
        int[] fur = {0xFFFFFF, 0xEDF3F6, 0xD0DCE4, 0xA6B8C4, 0x74889A}, hide = {0x9DB9CE, 0x7694AE, 0x587690, 0x3E5870, 0x283C50};
        i = img(128, 128); e = img(128, 128);
        box(i, 0, 0, 8, 9, 8, fur, 520, 0); box(i, 0, 20, 20, 14, 12, fur, 521, 0); box(i, 64, 0, 10, 6, 7, fur, 522, 0.1); box(i, 0, 50, 6, 28, 7, fur, 523, 0); box(i, 60, 50, 7, 14, 7, fur, 524, 0.05); box(i, 0, 90, 22, 8, 14, fur, 525, 0.02);
        box(i, 40, 0, 4, 2, 2, WOOD, 526, 0.2); box(i, 40, 4, 2, 5, 2, WOOD, 527, 0.1);
        rect(i, 9, 10, 6, 6, hide[1]); rect(i, 9, 10, 6, 1, hide[3]); rect(i, 10, 14, 4, 2, hide[4]); p(i, 10, 14, 0xFFFFFF); p(i, 13, 14, 0xFFFFFF); // face with fangs
        rect(i, 14, 38, 16, 7, hide[1]); rect(i, 21, 38, 2, 7, hide[2]); // chest
        rect(i, 0, 79, 26, 6, hide[2]); for (int x = 0; x < 26; x += 3) rect(i, x, 83, 1, 2, hide[4]); // hands and claws
        for (int x = 0; x < 72; x += 3) rect(i, x, 110, 1, 2, fur[4]); // the mane hangs in strands
        for (BufferedImage t : new BufferedImage[] {i, e}) { rect(t, 9, 11, 2, 1, FROST[1]); rect(t, 13, 11, 2, 1, FROST[1]); }
        save(i, "entity/yeti"); save(e, "entity/yeti_eyes");

        // Vech, 128x64: pale, red eyes, black coat lined with red
        int[] coat = {0x4A3440, 0x33222C, 0x24161E, 0x170D13, 0x0A0508}, pale = {0xF4F2F6, 0xDDD8E2, 0xBDB4C6, 0x90849C, 0x5C5068};
        i = img(128, 64); e = img(128, 64);
        box(i, 0, 0, 8, 8, 8, pale, 530, 0); box(i, 16, 16, 8, 12, 4, coat, 531, 0); box(i, 40, 16, 4, 12, 4, coat, 532, 0); box(i, 0, 16, 4, 12, 4, coat, 533, 0.1); box(i, 64, 0, 12, 21, 1, coat, 534, 0); box(i, 92, 0, 10, 6, 1, BLOOD, 535, 0.35);
        box(i, 0, 0, 8, 2, 8, coat, 536, 0.1); for (int y = 8; y < 13; y++) { rect(i, 0, y, 7, 1, coat[2]); rect(i, 17, y, 15, 1, coat[2]); } p(i, 11, 10, coat[1]); p(i, 12, 10, coat[1]); p(i, 12, 11, coat[1]); // hair with a widow's peak
        rect(i, 10, 14, 4, 1, BLOOD[3]); p(i, 10, 15, 0xFFFFFF); p(i, 13, 15, 0xFFFFFF);
        rect(i, 22, 20, 4, 6, 0xE8E4EC); rect(i, 23, 20, 2, 3, BLOOD[2]); rect(i, 16, 28, 24, 1, BLOOD[3]); rect(i, 40, 28, 16, 4, pale[1]); rect(i, 40, 27, 16, 1, BLOOD[2]);
        rect(i, 65, 1, 12, 21, BLOOD[3]); // the lining of the cloak
        for (int y = 24; y < 43; y++) for (int x = 64; x < 106; x++) p(i, x, y, mix(BLOOD[3], coat[3], 0.35 + 0.5 * noise(537, x % 64, y, 4, 64)));
        for (int side : new int[] {65, 86}) for (int x = 0; x < 20; x++) {
            for (int k = 0; k < 4; k++) if (x % 6 == 0) rect(i, side + x, 25, 1, 18, coat[1]);
            int cut = (int) (4 * Math.abs(Math.sin(x * Math.PI / 6))); for (int y = 43 - cut; y < 43; y++) i.setRGB(side + x, y, 0); // scalloped edge
            p(i, side + x, 25, coat[0]);
        }
        for (BufferedImage t : new BufferedImage[] {i, e}) { rect(t, 9, 12, 2, 1, BLOOD[1]); rect(t, 13, 12, 2, 1, BLOOD[1]); }
        save(i, "entity/vech"); save(e, "entity/vech_eyes");

        // Frost Ghost
        i = body(FROST, SOUL, SOUL, 540);
        rect(i, 9, 11, 2, 2, 0x0B2A33); rect(i, 13, 11, 2, 2, 0x0B2A33); p(i, 10, 11, 0xFFFFFF); p(i, 13, 11, 0xFFFFFF); rect(i, 10, 14, 4, 2, 0x0B2A33);
        for (int x = 0; x < 16; x++) for (int y = 23; y < 32; y++) if ((x * 5 + y * 3) % 8 < y - 22) i.setRGB(x, y, 0);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) if (i.getRGB(x, y) >>> 24 != 0) i.setRGB(x, y, 0x90000000 | i.getRGB(x, y) & 0xFFFFFF);
        eyes("frost_ghost", i, new int[][] {{10, 11, 1, 1}, {13, 11, 1, 1}});
    }
    static void snow(BufferedImage i, int x, int y) { p(i, x, y, 0xF4FAFF); p(i, x + 1, y + 1, 0xF4FAFF); p(i, x + 1, y - 1, 0xF4FAFF); p(i, x + 2, y, 0xF4FAFF); }

    static BufferedImage body(int[] head, int[] chest, int[] limbs, long seed) {
        BufferedImage i = img(64, 64);
        box(i, 0, 0, 8, 8, 8, head, seed, 0); box(i, 16, 16, 8, 12, 4, chest, seed + 1, 0.05); box(i, 40, 16, 4, 12, 4, limbs, seed + 2, 0); box(i, 0, 16, 4, 12, 4, limbs, seed + 3, 0.1);
        return i;
    }
    static void eyes(String name, BufferedImage skin, int[][] spots) throws Exception {
        save(skin, "entity/" + name);
        BufferedImage e = img(64, 64);
        for (int[] s : spots) for (int y = s[1]; y < s[1] + s[3]; y++) for (int x = s[0]; x < s[0] + s[2]; x++) p(e, x, y, skin.getRGB(x, y) & 0xFFFFFF);
        save(e, "entity/" + name + "_eyes");
    }
    static void snowflake(BufferedImage i, int bright, int dim) {
        for (int k = -5; k <= 5; k++) { p(i, 7 + k, 7, dim); p(i, 8 + k, 8, dim); p(i, 7, 7 + k, bright); p(i, 8, 8 + k, bright); if (Math.abs(k) < 5) { p(i, 7 + k, 7 + k, bright); p(i, 8 - k, 7 + k, bright); } }
    }

    // ------------------------------------------------------------------ items
    static void handle(BufferedImage i) { for (int k = 0; k < 10; k++) { p(i, 2 + k, 13 - k, WOOD[k % 3 == 0 ? 3 : 2]); p(i, 3 + k, 13 - k, WOOD[4]); } }

    static void items() throws Exception {
        BufferedImage i;
        gear("moonsilver", SILVER, VIOLET);
        for (Object[] g : GEMS) gear((String) g[0], (int[]) g[1], (int[]) g[2]);
        armorIcons("arcane", new String[] {"hood", "robe", "leggings", "boots"}, ROBE, GOLD);

        i = img(16, 16);
        blade(i, VIOLET, GOLD[1], GOLD[2]);
        for (int k = 0; k < 4; k++) p(i, 12 - k * 2, 4 + k * 2, 0xFFFFFF);
        outline(i, VOID[4]);
        save(i, "item/hollow_blade");

        // Astra's blade: a strip of night sky between two edges of light, with a star in the guard
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int along = x - y, across = x + y - 15, wide = along > 11 ? 0 : along > 8 ? 1 : 2;
            if (along >= -3 && along < 14 && Math.abs(across) <= wide) p(i, x, y, across == -wide ? 0xFFF3C8 : across == wide ? 0xB9A8FF : along % 4 == 1 && across == 0 ? 0xFFFFFF : 0x2F2870);
            else if ((along == -4 || along == -5) && Math.abs(across) <= 5) p(i, x, y, across < 0 ? GOLD[0] : GOLD[2]);
            else if (along < -5 && along > -11 && Math.abs(across) <= 1) p(i, x, y, along % 2 == 0 ? 0x6A5AD0 : 0x3A2F86);
            else if (along <= -11 && along > -14 && Math.abs(across) <= 1) p(i, x, y, GOLD[1]);
        }
        outline(i, 0x110D33);
        save(i, "item/astral_blade");

        i = art(SILVER, VIOLET, "................", "................", "................", "................", "................", "........0001....", "......0000112...", "....00001111230.", "...000111112233.", "...01111122333..", "...0122223333...", "....33333.......");
        outline(i, SILVER[4]); save(i, "item/moonsilver_ingot");
        i = art(SILVER, VIOLET, "................", "................", ".......00.......", "......0011......", "....00a1112.....", "...0011b11122...", "...01111122b2...", "..00112211123...", "..011bb211233...", "...12222123.3...", "....2b12233.....", ".....33.33......");
        outline(i, SILVER[4]); save(i, "item/raw_moonsilver");

        i = art(SILVER, VIOLET, "................", "................", ".......a........", "...0........1...", "......1ab.......", ".....0a1bc......", "....01ab1cd..0..", "...01a1b1c2c....", "..01a11b2cc2d...", "...12bb2c2dd....", ".....22cc2......");
        outline(i, VIOLET[4]); save(i, "item/moon_dust");

        i = art(GOLD, SILVER, "................", "..........aabb..", ".........a....c.", "........a..aa..c", "........b.a....c", "........b.ab...c", ".........b....c.", "........01bccc..", ".......01.......", "......01........", ".....01.........", "....012.........", "...01.2.........", "..012...........", "..1.2...........", "................");
        outline(i, GOLD[4]); save(i, "item/moonlit_key");

        i = art(VIOLET, GOLD, "................", "................", ".....bbbbbb.....", "...bb233332bb...", "..b2331111332c..", "..b3310000133c..", ".b33100440013 c.".replace(' ', '3'), ".b3310444401 3c.".replace(' ', '3'), ".b3310444401 3c.".replace(' ', '3'), ".b33100440013 c.".replace(' ', '3'), "..b3310000133c..", "..b2331111332c..", "...cc233332cc...", ".....cccccc.....");
        outline(i, VOID[4]); save(i, "item/crypt_sigil");

        i = art(GOLD, VIOLET, "................", "................", "......0.........", ".....011...0....", "..0..011..011...", ".011.0112.0112..", ".0112011201123..", ".01111a1111123..", "..011aba11123...", "..0111b111123...", "..122222223.....", "...3333.........");
        outline(i, GOLD[4]); save(i, "item/hollow_crown_shard");

        staff("moonweave_staff", VIOLET);
        for (Object[] g : GEMS) staff(g[0] + "_staff", (int[]) g[1]);
        magicItems();
        relics();

        page("item/tome_shadow_step", VIOLET[2], VIOLET[4]);
        page("item/tome_lunar_ward", 0x4C86D8, 0x1D3A78);

        for (String[] e : new String[][] {{"shade_spawn_egg", "2C2550", "B98CFF"}, {"gravebound_knight_spawn_egg", "606788", "F2D675"}, {"hollow_king_spawn_egg", "1B1636", "F2D675"}, {"moonfang_alpha_spawn_egg", "97A6D0", "7E4FE0"}, {"silk_matron_spawn_egg", "D8CCE8", "5E4A78"}, {"crag_colossus_spawn_egg", "606788", "C79B3B"}, {"pale_seer_spawn_egg", "DCE8FF", "4B97AA"}, {"pandea_spawn_egg", "1B1636", "8FE05A"}, {"jenivia_spawn_egg", "3A0D0C", "FFB23E"}, {"void_spawn_egg", "0D0A1E", "9FE0E6"}}) {
            i = img(16, 16);
            int base = Integer.parseInt(e[1], 16), spot = Integer.parseInt(e[2], 16);
            for (int y = 1; y < 15; y++) for (int x = 2; x < 14; x++) {
                double dx = (x - 7.5) / (y < 8 ? 4.6 + (y - 8) * 0.18 : 5.2), dy = (y - 8.5) / 6.4;
                if (dx * dx + dy * dy < 1) p(i, x, y, mix(noise(91, x, y, 2, 16) > 0.62 ? spot : base, dx < -0.3 && dy < 0 ? 0xFFFFFF : 0, dx < -0.3 && dy < 0 ? 0.25 : Math.max(0, dx * 0.3)));
            }
            outline(i, mix(base, 0, 0.6)); save(i, "item/" + e[0]);
        }
    }
    static void staff(String name, int[] gem) throws Exception {
        BufferedImage i = img(16, 16);
        for (int k = 0; k < 10; k++) { p(i, 1 + k, 14 - k, WOOD[1]); p(i, 2 + k, 14 - k, WOOD[3]); }
        for (int[] q : new int[][] {{10, 1}, {9, 2}, {9, 3}, {9, 4}, {10, 5}, {11, 6}, {12, 6}, {13, 6}, {14, 5}}) p(i, q[0], q[1], SILVER[1]);
        rect(i, 11, 2, 3, 3, gem[1]); p(i, 11, 2, gem[0]); p(i, 12, 2, 0xFFFFFF); p(i, 13, 4, gem[3]);
        outline(i, SILVER[4]); save(i, "item/" + name);
    }

    /** Paints a weapon that lies from the lower left to the upper right. */
    interface Steel { int at(int along, int across); }
    /** @param n 16 or 32 pixels; along runs from the pommel (about -n + 3) to the tip (about n - 3), across from the upper to the lower edge; -1 stays empty */
    static BufferedImage weapon(int n, int rim, Steel steel) {
        BufferedImage i = img(n, n);
        for (int y = 1; y < n - 1; y++) for (int x = 1; x < n - 1; x++) {
            int c = steel.at(x - y, x + y - (n - 1));
            if (c >= 0) p(i, x, y, c);
        }
        outline(i, rim);
        return i;
    }
    /** Five single pieces of armour, worn and as icons, and the wings. */
    static void relicArmor() throws Exception {
        // Frostleap Boots: white fur above ice
        BufferedImage w = armorOver(RIME, FROST);
        for (int x = 0; x < 16; x++) { for (int y = 24; y < 28; y++) p(w, x, y, (x * 5 + y * 3) % 7 < 2 ? 0xCFE2EC : 0xF7FCFF); if (x % 3 == 0) p(w, x, 28, 0xF7FCFF); p(w, x, 31, FROST[x % 2 == 0 ? 1 : 2]); p(w, x, 30, FROST[2]); }
        save(w, "models/armor/frostleap_boots_layer_1"); save(img(64, 32), "models/armor/frostleap_boots_layer_2");
        BufferedImage i = art(RIME, new int[] {0xFFFFFF, 0xDCEAF2, FROST[1], FROST[2], FROST[3]}, "................", "................", "................", "..aaaa....aaaa..", ".aababa..aababa.", ".abaaba..abaaba.", "..0112....0112..", "..0112....0112..", "..0d12....0d12..", "..01122...01122.", ".001112..001112.", ".011112..011112.", ".cdcdcd..cdcdcd.", "..e..e....e..e..");
        outline(i, RIME[4]); save(i, "item/frostleap_boots");

        // Bloodfrost Leggings: black cloth with red veins, frost at the knees
        int[] night = {0x5A3A46, 0x40252F, 0x2B1A24, 0x1C1018, 0x0D070B};
        w = img(64, 32);
        box(w, 16, 16, 8, 12, 4, night, 811, 0.1); for (int y = 16; y < 27; y++) for (int x = 16; x < 40; x++) w.setRGB(x, y, 0);
        rect(w, 16, 27, 24, 1, BLOOD[2]); rect(w, 23, 27, 2, 1, FROST[1]);
        box(w, 0, 16, 4, 12, 4, night, 812, 0.1);
        for (int y = 20; y < 32; y++) for (int x = 0; x < 16; x++) if (Math.abs(noise(813, x, y, 4, 16) - 0.5) < 0.05) p(w, x, y, BLOOD[2]);
        rect(w, 4, 25, 4, 2, FROST[2]); p(w, 5, 25, FROST[0]); p(w, 6, 24, FROST[1]);
        save(w, "models/armor/bloodfrost_leggings_layer_2"); save(img(64, 32), "models/armor/bloodfrost_leggings_layer_1");
        i = art(night, new int[] {BLOOD[1], BLOOD[2], FROST[0], FROST[2], BLOOD[3]}, "................", "................", "...bbbacabbbb...", "...0b1111112b...", "...00b11111b2...", "...001b2211b2...", "...00b1..1b12...", "...0b11..11b2...", "...cdd1..1cdd...", "...dd11..1dd2...", "...00b1..11b2...", "...0b12..1b12...", "...1.22..12.2...", "...1..2..1..2...");
        outline(i, night[4]); save(i, "item/bloodfrost_leggings");

        // Dragonfire Chestplate: red scales over a burning heart, horns on the shoulders
        int[] scale = {0xE0644A, 0xB4322A, 0x8A1F22, 0x5C1218, 0x2A070B};
        w = armorOver(scale, FIRE);
        for (int y = 20; y < 32; y++) for (int x = 16; x < 56; x++) if (on(w, x, y)) { int k = Math.floorMod(x + (y / 3 % 2) * 2, 4), v = y % 3; p(w, x, y, v == 2 ? scale[3] : k == 0 ? scale[3] : v == 0 ? scale[1] : scale[2]); }
        for (int[] q : new int[][] {{23, 22, 1}, {24, 22, 1}, {22, 23, 2}, {23, 23, 0}, {24, 23, 0}, {25, 23, 2}, {22, 24, 2}, {23, 24, 0}, {24, 24, 0}, {25, 24, 2}, {23, 25, 1}, {24, 25, 1}, {23, 26, 2}, {24, 26, 2}}) p(w, q[0], q[1], FIRE[q[2]]);
        for (int x = 40; x < 56; x += 2) { p(w, x, 20, 0xE9DCC0); p(w, x, 21, 0xC2AE8A); }
        save(w, "models/armor/dragonfire_chestplate_layer_1"); save(img(64, 32), "models/armor/dragonfire_chestplate_layer_2");
        i = art(scale, new int[] {FIRE[0], FIRE[1], FIRE[2], 0xE9DCC0, 0xC2AE8A}, "................", ".d............d.", ".dd.00....11.dd.", ".ed0011..1122de.", "..00121111232e..", ".0012101212123..", "..0.21bb1213.3..", "...01baab212....", "...12baab121....", "...021bb1212....", "...01212c213....", "...0121212123...", "....01212123....", ".....112223.....");
        outline(i, scale[4]); save(i, "item/dragonfire_chestplate");

        // Fallen Wings: a black breastplate with a violet star, and two wings of feathers
        w = armorOver(PLUME, VIOLET);
        for (int y = 20; y < 32; y++) for (int x = 16; x < 56; x++) if (on(w, x, y) && (y + (x % 4 < 2 ? 0 : 1)) % 4 == 3) p(w, x, y, 0x5B3F96);
        rect(w, 20, 20, 8, 1, SILVER[2]); p(w, 23, 23, 0xFFFFFF); p(w, 24, 23, 0xFFFFFF); p(w, 23, 24, VIOLET[1]); p(w, 24, 24, VIOLET[1]);
        save(w, "models/armor/fallen_wings_layer_1"); save(img(64, 32), "models/armor/fallen_wings_layer_2");
        w = img(64, 32);
        for (int side = 0; side < 2; side++) for (int y = 0; y < 20; y++) for (int x = 0; x < 10; x++) { // the inner and the outer face of one wing, the other is its mirror image
            int out = side == 0 ? x : 9 - x, feather = out / 2, end = 19 - (4 - feather) * 2 + (out % 2 == 0 ? 0 : -1); // out 0 is the far edge
            end = 11 + out + (out % 2 == 0 ? 1 : 0);
            if (y > end) continue;
            int c = y < 3 ? PLUME[0] : out % 2 == 0 ? PLUME[1] : PLUME[2];
            if (y == end || y == end - 1 && out % 2 == 0) c = VIOLET[1]; else if ((y + feather) % 5 == 0 && y > 3) c = 0x5B3F96;
            if (y < 1) c = SILVER[3];
            p(w, (side == 0 ? 24 : 36) + x, 2 + y, c);
        }
        for (int y = 2; y < 14; y++) { p(w, 22, y, PLUME[1]); p(w, 23, y, PLUME[2]); p(w, 34, y, PLUME[1]); p(w, 35, y, PLUME[2]); }
        for (int x = 24; x < 34; x++) for (int y = 0; y < 2; y++) p(w, x, y, PLUME[1]); // the underside stays empty, it would float below the feathers
        save(w, "entity/fallen_wings");
        i = img(16, 16);
        for (int y = 1; y < 15; y++) for (int x = 0; x < 8; x++) {
            int out = 7 - x, top = Math.max(1, 5 - out), end = 13 - out + (out % 2 == 0 ? 1 : 0) - (out < 2 ? 3 : 0);
            if (y < top || y > end) continue;
            int c = y <= top + 1 ? PLUME[0] : y >= end ? VIOLET[1] : out % 2 == 0 ? PLUME[1] : (y % 3 == 0 ? 0x5B3F96 : PLUME[2]);
            p(i, x, y, c); p(i, 15 - x, y, c);
        }
        p(i, 7, 6, 0xFFFFFF); p(i, 8, 6, 0xFFFFFF); p(i, 7, 7, VIOLET[1]); p(i, 8, 7, VIOLET[1]);
        outline(i, PLUME[4]); save(i, "item/fallen_wings");

        // Pandea's Mask: one half porcelain, one half shadow
        w = img(64, 32);
        for (int y = 8; y < 16; y++) for (int x = 8; x < 16; x++) p(w, x, y, x < 12 ? (y == 15 || x == 8 ? PALE[2] : (x + y) % 5 == 0 ? PALE[1] : PALE[0]) : (y == 15 || x == 15 ? PLUME[3] : (x + y) % 3 == 0 ? PLUME[1] : PLUME[2]));
        rect(w, 9, 11, 2, 1, VOID[4]); rect(w, 13, 11, 2, 1, 0xC79BFF); p(w, 10, 12, 0x9AD66A); p(w, 10, 13, 0x7FBF55); p(w, 13, 10, VIOLET[2]); p(w, 14, 10, VIOLET[2]);
        rect(w, 10, 14, 2, 1, BLOOD[2]); rect(w, 12, 14, 2, 1, VIOLET[1]); p(w, 9, 13, BLOOD[2]); p(w, 14, 13, VIOLET[1]);
        for (int x = 0; x < 32; x++) if (x < 8 || x > 15) { p(w, x, 10, GOLD[2]); p(w, x, 11, GOLD[3]); }
        for (int x = 8; x < 16; x++) for (int y = 5; y < 8; y++) if ((x + y) % 2 == 0 || y == 7) p(w, x, y, x < 12 ? GOLD[1] : VIOLET[2]);
        save(w, "models/armor/pandeas_mask_layer_1"); save(img(64, 32), "models/armor/pandeas_mask_layer_2");
        i = img(16, 16);
        for (int y = 2; y < 15; y++) for (int x = 2; x < 14; x++) {
            double half = y < 5 ? 5.4 : y < 10 ? 5.8 : 5.8 - (y - 9) * 0.95;
            if (Math.abs(x - 7.5) < half) p(i, x, y, x < 8 ? x < 4 ? 0xFFFFFF : y > 11 ? PALE[1] : PALE[0] : x > 11 ? PLUME[1] : y > 11 ? PLUME[3] : PLUME[2]);
        }
        rect(i, 4, 6, 3, 2, VOID[4]); rect(i, 9, 6, 3, 2, 0xC79BFF); p(i, 10, 6, 0xFFFFFF); p(i, 5, 8, 0x9AD66A); p(i, 5, 9, 0x7FBF55); p(i, 5, 10, 0x7FBF55);
        p(i, 5, 11, BLOOD[2]); p(i, 6, 12, BLOOD[2]); p(i, 7, 12, BLOOD[2]); p(i, 8, 12, VIOLET[1]); p(i, 9, 12, VIOLET[1]); p(i, 10, 11, VIOLET[1]);
        for (int[] q : new int[][] {{2, 1}, {2, 2}, {5, 1}, {7, 0}, {7, 1}}) { p(i, q[0], q[1], GOLD[1]); p(i, 15 - q[0], q[1], VIOLET[1]); }
        outline(i, 0x140B22); save(i, "item/pandeas_mask");

        // Pocket Rift: a black hole in a ring of light
        i = img(16, 16);
        for (int y = 1; y < 15; y++) for (int x = 1; x < 15; x++) {
            double dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy), swirl = Math.floorMod((int) Math.round((Math.atan2(dy, dx) / Math.PI * 180 + d * 34)), 120) / 120.0;
            if (d > 6.9) continue;
            p(i, x, y, d < 2.6 ? 0x05030C : d < 3.5 ? 0xFFFFFF : d < 4.4 ? VIOLET[1] : swirl < 0.3 ? 0x9FE0E6 : swirl < 0.6 ? VIOLET[2] : d > 6 ? VIOLET[4] : VIOLET[3]);
        }
        outline(i, VOID[4]); save(i, "item/pocket_rift");
    }
    /** The weapons and magic items of the bosses: every one has an outline of its own. */
    static void relics() throws Exception {
        // Moonfang Sabre: a bent blade, a guard of teeth
        save(weapon(16, 0x1D2140, (l, c) -> {
            int bend = (int) Math.round(3.2 * Math.sin(Math.max(0, l + 3) / 16.0 * Math.PI)) - 1, d = c + bend;
            if (l >= -2 && l < 14) return Math.abs(d) <= (l > 10 ? 0 : l > 7 ? 1 : 2) ? d <= -1 ? 0xFFFFFF : d == 0 ? SILVER[1] : d == 1 ? SILVER[2] : VIOLET[2] : -1;
            if (l == -3 || l == -4) return Math.abs(c) <= 4 ? Math.abs(c) == 4 ? 0xFFFFFF : 0xE6DDC8 : -1;
            if (l < -4 && l > -11) return Math.abs(c) <= 1 ? l % 3 == 0 ? VIOLET[2] : VIOLET[3] : -1;
            return l > -14 && l <= -11 && Math.abs(c) <= 1 ? 0xE6DDC8 : -1;
        }), "item/moonfang_sabre");
        // Silk Rapier: thin, with a cup of web around the hand
        BufferedImage i = weapon(16, 0x33264A, (l, c) -> {
            if (l > -4) return Math.abs(c) <= (l < 4 ? 1 : 0) && l < 14 ? c < 0 ? 0xFFFFFF : c == 0 ? 0xF1E8FF : 0xBFA9DC : -1;
            return l > -14 && Math.abs(c) <= 1 ? l <= -12 ? 0xF1E8FF : l % 3 == 0 ? 0x8A6FB0 : 0x5E4A78 : -1;
        });
        for (int[] q : new int[][] {{3, 7}, {4, 8}, {5, 8}, {6, 9}, {7, 10}, {7, 11}, {8, 12}, {2, 8}, {2, 9}, {3, 10}, {5, 12}, {6, 13}, {7, 13}}) p(i, q[0], q[1], q[0] + q[1] < 13 ? 0xFFFFFF : 0xCDBBE6);
        save(i, "item/silk_rapier");
        // Cragbreaker: a slab of rock with the light of the altar in its cracks
        save(weapon(32, 0x1E2238, (l, c) -> {
            if (l >= -5 && l < 29) {
                double chip = noise(931, l + 40, c + 40, 5, 64) * 4, wide = (l > 22 ? 9 - (l - 22) * 1.1 : 9) - chip * 0.8;
                if (Math.abs(c) > wide) return -1;
                double crack = Math.abs(noise(932, l + 40, c + 40, 7, 64) - 0.5);
                if (crack < 0.045 && Math.abs(c) < wide - 2) return crack < 0.02 ? GOLD[0] : GOLD[1];
                int tone = c < -wide + 2.5 ? 0 : c > wide - 2.5 ? 3 : noise(933, l + 40, c + 40, 3, 64) > 0.55 ? 1 : 2;
                return STONE[tone];
            }
            if (l < -5 && l >= -8) return Math.abs(c) <= 9 ? GOLD[c < -3 ? 1 : c < 4 ? 2 : 3] : -1;
            if (l < -8 && l >= -22) return Math.abs(c) <= 2 ? (l + 40) % 5 == 0 ? GOLD[2] : c < 0 ? 0x6A4A3A : 0x47302A : -1;
            return l < -22 && l > -28 && Math.abs(c) <= 3 ? STONE[c < 0 ? 0 : 2] : -1;
        }), "item/cragbreaker");
        // Avalanche: a grown crystal, snow along its back
        save(weapon(32, FROST[4], (l, c) -> {
            if (l >= -6 && l < 29) {
                int step = Math.floorMod(l + 6, 9);
                double wide = Math.min(l > 18 ? (29 - l) * 0.62 : 6.5, 9), up = wide + (l < 19 ? (8 - step) * 0.42 : 0), low = wide * 0.75 + (l < 19 ? step * 0.22 : 0);
                if (c < -up || c > low) return -1;
                if (c < -up + 2.2) return 0xFFFFFF;
                if (Math.abs(c) <= 1) return FROST[1];
                return c < 0 ? (step == 0 ? FROST[1] : FROST[2]) : c > low - 1.8 ? FROST[3] : (step == 4 ? FROST[2] : 0x44A9DD);
            }
            if (l < -6 && l >= -9) return Math.abs(c) <= 8 ? Math.abs(c) > 5 ? 0xF4FAFF : RIME[1] : -1;
            if (l < -9 && l >= -22) return Math.abs(c) <= 1 ? (l + 40) % 4 == 0 ? 0xE9E3D0 : 0x6E5B4C : -1;
            return l < -22 && l > -28 && Math.abs(c) <= 3 ? FROST[c < 0 ? 0 : 2] : -1;
        }), "item/avalanche");
        // Tempest Edge: a bolt that was caught in the air
        save(weapon(16, STORM[4], (l, c) -> {
            int zig = Math.floorMod(l + 2, 8) < 4 ? Math.floorMod(l + 2, 8) - 2 : 5 - Math.floorMod(l + 2, 8), d = c + zig;
            if (l >= -2 && l < 14) return Math.abs(d) <= (l > 11 ? 0 : 2) ? d == 0 ? 0xFFFFFF : Math.abs(d) == 1 ? SPARK[1] : d < 0 ? SPARK[2] : STORM[2] : -1;
            if (l == -3 || l == -4) return Math.abs(c) <= 5 ? STORM[c < 0 ? 1 : 2] : -1;
            if (l < -4 && l > -11) return Math.abs(c) <= 1 ? l % 2 == 0 ? STORM[3] : 0x2A2C80 : -1;
            return l > -14 && l <= -11 && Math.abs(c) <= 1 ? SPARK[1] : -1;
        }), "item/tempest_edge");
        // Nightwing Blade: a wing, feather above feather
        save(weapon(16, PLUME[4], (l, c) -> {
            if (l >= -2 && l < 14) {
                int step = Math.floorMod(l + 2, 4), low = l > 11 ? 0 : 1, up = l > 11 ? 1 : l > 8 ? 2 : 2 + step;
                if (c < -up || c > low) return -1;
                return c == low ? VIOLET[1] : c == 0 ? VIOLET[2] : c == -up ? PLUME[0] : step == 0 ? 0x5B3F96 : PLUME[1];
            }
            if (l == -3 || l == -4) return Math.abs(c) <= 3 ? SILVER[c < 0 ? 0 : 2] : -1;
            if (l < -4 && l > -11) return Math.abs(c) <= 1 ? l % 3 == 0 ? VIOLET[2] : PLUME[1] : -1;
            return l > -14 && l <= -11 && Math.abs(c) <= 1 ? VIOLET[1] : -1;
        }), "item/nightwing_blade");
        // Tidefang: a jaw with teeth on one side
        save(weapon(16, DEEP[4], (l, c) -> {
            if (l >= -2 && l < 14) {
                int tooth = Math.floorMod(l + 2, 4), low = l > 11 ? 0 : 1 + (tooth == 1 ? 3 : tooth == 0 || tooth == 2 ? 1 : 0), up = l > 11 ? 0 : 2;
                if (c < -up || c > low) return -1;
                return c > 1 ? 0xFFFFFF : c == 1 ? 0xDCE8E2 : c == 0 ? DEEP[1] : c == -1 ? DEEP[2] : DEEP[0];
            }
            if (l == -3 || l == -4) return Math.abs(c) <= 4 ? HIDE[c < 0 ? 0 : 1] : -1;
            if (l < -4 && l > -11) return Math.abs(c) <= 1 ? l % 2 == 0 ? HIDE[1] : HIDE[2] : -1;
            return l > -14 && l <= -11 && Math.abs(c) <= 1 ? DEEP[1] : -1;
        }), "item/tidefang");
        // Forsaken Greatsword: black iron, a gold edge, a red line of runes
        save(weapon(32, IRON[4], (l, c) -> {
            if (l >= -7 && l < 30) {
                double wide = l > 20 ? (30 - l) * 0.55 : l < -3 ? 6.5 : 5.5;
                if (Math.abs(c) > wide) return -1;
                if (Math.abs(c) <= 1 && l < 21 && l > -4) return Math.floorMod(l, 6) < 3 ? CRIMSON[1] : Math.floorMod(l, 6) == 3 ? CRIMSON[0] : CRIMSON[3];
                if (Math.abs(c) > wide - 1.3) return c < 0 ? GOLD[1] : GOLD[2];
                return c < 0 ? IRON[0] : IRON[1];
            }
            if (l < -7 && l >= -11) return Math.abs(c) <= 11 - Math.abs(l + 9) && !(Math.abs(c) > 8 && l < -9) ? c < -6 ? GOLD[0] : c < 2 ? GOLD[1] : GOLD[2] : -1;
            if (l < -11 && l >= -23) return Math.abs(c) <= 1 ? (l + 40) % 4 == 0 ? GOLD[2] : CRIMSON[3] : -1;
            return l < -23 && l > -29 && Math.abs(c) <= 3 ? Math.abs(c) <= 1 ? CRIMSON[1] : GOLD[c < 0 ? 1 : 2] : -1;
        }), "item/forsaken_greatsword");

        // Seer's Orb: an eye behind glass, on a silver foot
        i = img(16, 16);
        disc(i, 7.5, 6.5, 5.6, new int[] {0xDDF8FF, SOUL[1], 0x5E8FD8, 0x3A4C9E, 0x232A66});
        for (int y = 4; y < 10; y++) for (int x = 3; x < 13; x++) if (Math.hypot((x - 7.5) / 4.2, (y - 6.5) / 2.4) < 1) p(i, x, y, 0xF4F8FF);
        rect(i, 6, 5, 4, 4, VIOLET[2]); rect(i, 7, 5, 2, 4, VOID[4]); p(i, 7, 5, 0xFFFFFF); p(i, 4, 3, 0xFFFFFF); p(i, 5, 2, 0xFFFFFF);
        rect(i, 5, 12, 6, 1, SILVER[1]); rect(i, 4, 13, 8, 1, SILVER[2]);
        outline(i, 0x171A40); save(i, "item/seers_orb");
        // Moon Hourglass
        i = img(16, 16);
        rect(i, 3, 1, 10, 2, GOLD[1]); rect(i, 3, 13, 10, 2, GOLD[2]); rect(i, 3, 1, 10, 1, GOLD[0]);
        for (int y = 3; y < 13; y++) { int w = y < 8 ? Math.min(4, 8 - y) : Math.min(4, y - 7); for (int x = 8 - w; x < 8 + w; x++) p(i, x, y, y < 5 || y > 7 && y < 10 ? 0xDCEBFF : y < 8 ? VIOLET[1] : VIOLET[(x + y) % 3 == 0 ? 0 : 1]); }
        rect(i, 7, 8, 1, 3, VIOLET[0]); rect(i, 3, 3, 1, 10, GOLD[3]); rect(i, 12, 3, 1, 10, GOLD[3]);
        outline(i, GOLD[4]); save(i, "item/moon_hourglass");
        // Storm Fan: open like a hand, wind painted on its folds
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double dx = x - 7.5, dy = 14 - y, d = Math.hypot(dx, dy), turn = (Math.atan2(dy, dx) - 0.8) / (Math.PI - 1.6);
            if (turn < 0 || turn > 1 || d < 1.5) continue;
            double fold = turn * 5 % 1, end = 10.8 + Math.sin(fold * Math.PI) * 1.4;
            if (d > end || d < 5.2 && fold > 0.45) continue;
            p(i, x, y, d < 5.2 ? BARK[3] : d > end - 1.2 ? MINT[4] : Math.abs(d - 8 - Math.sin(turn * 9) * 0.8) < 0.5 ? 0xFFFFFF : fold < 0.4 ? MINT[2] : MINT[0]);
        }
        rect(i, 7, 13, 2, 2, GOLD[1]); outline(i, 0x1D4A45); save(i, "item/storm_fan");        // Wild Card: three cards in one hand
        i = img(16, 16);
        int[][] cards = {{0x7BE07A, 1, 5, -1}, {0xFFD84A, 8, 5, 1}, {0xFF5A4A, 4, 2, 0}};
        for (int[] card : cards) {
            for (int y = 0; y < 10; y++) for (int x = 0; x < 7; x++) { int slip = card[3] * (y < 3 ? 1 : y < 7 ? 0 : -1); p(i, card[1] + x + slip, card[2] + y, x == 0 || x == 6 || y == 0 || y == 9 ? CLOTH[3] : 0xFFF6E8); }
            for (int[] q : new int[][] {{3, 2}, {2, 3}, {3, 3}, {4, 3}, {1, 4}, {2, 4}, {3, 4}, {4, 4}, {5, 4}, {2, 5}, {3, 5}, {4, 5}, {3, 6}}) p(i, card[1] + q[0], card[2] + q[1] + 1 - 1, card[0]);
        }
        outline(i, CLOTH[4]); save(i, "item/wild_card");
        // Hydra Skull: from the side, jaws open, poison on its fangs
        i = art(PLATE, new int[] {0x8FE03A, 0xD8FF7A, 0x1A2410, 0xFFFFFF, 0x4E7A22}, "................", "...........00...", ".........0011...", ".......0011.....", ".....00111111...", "...001111111122.", "..0011ccc111122.", ".00111cbc1111233", ".0c111ccc112223.", ".00111111122233.", ".d.d.d.d.12223..", ".a...a....1223..", ".a..d..d.d122...", "..11111111122...", "...222222222....");
        outline(i, 0x241F10); save(i, "item/hydra_skull");        // Mana Flask
        i = img(16, 16);
        rect(i, 6, 1, 4, 2, 0xA97B50); rect(i, 6, 3, 4, 2, 0xDCEBFF); disc(i, 7.5, 10, 4.7, new int[] {0xDCEBFF, 0x8FC2FF, 0x4F86F0, 0x3A55C8, 0x27348C});
        for (int x = 3; x < 13; x++) if (on(i, x, 7)) p(i, x, 7, 0xE8F4FF);
        p(i, 5, 8, 0xFFFFFF); p(i, 5, 9, 0xFFFFFF); p(i, 9, 10, 0xD9C8FF); p(i, 7, 12, 0xD9C8FF); p(i, 10, 12, 0xB98CFF);
        outline(i, 0x1A2056); save(i, "item/mana_flask");
    }

    static void magicItems() throws Exception {
        // gems
        String[][] shapes = {
            {"................", "................", ".......0........", "......001.......", "......0112......", ".....00112......", ".0...01112...1..", ".01..01122..112.", ".011.01122.1122.", "..0110112211122.", "..01110122112...", "...011112212....", "....2222233....."},
            {"................", "................", "........0011....", ".......0011.....", "......00112.....", ".....001112.....", "....0011122222..", "....0111111123..", "....22220112 3..".replace(' ', '.'), "......001123....", ".....001123.....", ".....01123......", "....0123........", "....13.........."},
            {"................", "................", "......0011......", ".....001112.....", ".....011122.....", "..00.0b1122.011.", ".00110112220a112", ".0b11200110111 2".replace(' ', '2'), ".011122011121122", "..1122011b12.22.", "......0111122...", "......1111222...", ".......12222...."}};
        for (int g = 0; g < 3; g++) {
            int[] r = (int[]) GEMS[g][1];
            BufferedImage i = art(r, (int[]) GEMS[g][2], shapes[g]);
            outline(i, r[4]); save(i, "item/" + GEMS[g][0]);
        }
        // cloth and blank tome
        BufferedImage i = img(16, 16);
        for (int y = 3; y < 13; y++) for (int x = 2; x < 14; x++) if (!(x < 4 && y > 10) && !(x > 11 && y < 5)) p(i, x, y, (x + y) % 4 == 0 ? SILVER[1] : (x - y + 16) % 4 == 0 ? VIOLET[1] : VIOLET[2]);
        line(i, 9, 3, 13, 8, VIOLET[3]); rect(i, 2, 11, 9, 1, GOLD[1]);
        outline(i, VIOLET[4]); save(i, "item/moonweave_cloth");
        page("item/blank_tome", 0x8C6A4A, 0x4E3824);
        // the encyclopedia: a red book with a skull
        BufferedImage book = img(16, 16);
        rect(book, 3, 2, 10, 12, 0xA8323E); rect(book, 3, 2, 2, 12, 0x5E1620); rect(book, 5, 13, 8, 1, 0xE9E3D0); rect(book, 12, 3, 1, 10, 0xE9E3D0);
        rect(book, 6, 4, 5, 4, 0xF2EAD2); rect(book, 7, 8, 3, 2, 0xD8CDB0);
        p(book, 7, 6, 0x2A0A10); p(book, 9, 6, 0x2A0A10); p(book, 8, 9, 0x2A0A10);
        p(book, 5, 3, GOLD[1]); p(book, 11, 3, GOLD[1]); p(book, 5, 11, GOLD[1]); p(book, 11, 11, GOLD[1]);
        outline(book, VOID[4]);
        save(book, "item/boss_encyclopedia");
        // rings and amulets: a metal band or chain with a gem
        Object[][] jewels = {{"moonsilver", SILVER, VIOLET}, {"frostite", SILVER, GEMS[0][1]}, {"stormite", GOLD, GEMS[1][1]}, {"sporite", WOOD, GEMS[2][1]}};
        for (Object[] j : jewels) {
            int[] metal = (int[]) j[1], gem = (int[]) j[2];
            i = img(16, 16);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double d = Math.hypot(x - 7.5, y - 9.5); if (d < 4.9 && d > 3.1) p(i, x, y, metal[Math.max(0, Math.min(3, (x + y - 9) / 4))]); }
            rect(i, 6, 2, 4, 4, gem[1]); rect(i, 7, 1, 2, 6, gem[1]); p(i, 7, 2, 0xFFFFFF); p(i, 6, 3, gem[0]); p(i, 9, 4, gem[3]); p(i, 8, 6, gem[3]);
            outline(i, metal[4]); save(i, "item/" + j[0] + "_ring");
            i = img(16, 16);
            for (int y = 1; y < 10; y++) for (int x = 0; x < 16; x++) { double d = Math.hypot(x - 7.5, (y - 4) * 1.05); if (d < 6.3 && d > 5.2 && (x + y) % 3 != 0) p(i, x, y, metal[1]); }
            for (int y = 8; y < 15; y++) for (int x = 4; x < 12; x++) { double d = Math.abs(x - 7.5) + Math.abs(y - 11); if (d < 3.6) p(i, x, y, d < 1.2 ? gem[0] : d < 2.6 ? gem[1] : metal[2]); }
            outline(i, metal[4]); save(i, "item/" + j[0] + "_amulet");
        }
        // charms
        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { int off = Math.abs(x + y - 15), along = x - y - 2; if (along > -8 && off < 4.6 * Math.sqrt(Math.max(0, 1 - along * along / 95.0)) && !(along == -2 && off > 2) && !(along == 3 && off > 2)) p(i, x, y, off == 0 ? STORM[2] : x + y > 15 ? STORM[1] : 0xF4F8FF); else if (along <= -8 && off == 0 && x > 1) p(i, x, y, STORM[2]); }
        rect(i, 2, 12, 2, 2, ((int[]) GEMS[1][2])[1]);
        outline(i, ((int[]) GEMS[1][1])[4]); save(i, "item/windstep_charm");
        i = img(16, 16); heart(i, STONE); for (int[] q : new int[][] {{7, 5}, {8, 6}, {7, 7}, {8, 8}, {9, 9}, {8, 10}}) p(i, q[0], q[1], ((int[]) GEMS[0][1])[1]);
        outline(i, VOID[4]); save(i, "item/stoneheart_charm");
        i = img(16, 16); heart(i, VIOLET); rect(i, 5, 2, 1, 2, GOLD[1]); rect(i, 8, 3, 1, 3, GOLD[1]); rect(i, 11, 2, 1, 2, GOLD[1]); rect(i, 5, 7, 6, 1, GOLD[2]);
        outline(i, VOID[4]); save(i, "item/hollow_heart");
        // Astra's heart: night with a golden star in it and a rim of light
        i = img(16, 16); heart(i, new int[] {0xB9A8FF, 0x4A3F9A, 0x2F2870, 0x1D184E, 0x110D33});
        for (int k = -3; k <= 3; k++) { p(i, 8 + k, 7, Math.abs(k) == 3 ? GOLD[2] : GOLD[0]); p(i, 8, 7 + k, Math.abs(k) == 3 ? GOLD[2] : GOLD[0]); }
        rect(i, 7, 6, 3, 3, GOLD[1]); p(i, 8, 7, 0xFFFFFF); p(i, 4, 5, 0xFFFFFF); p(i, 11, 5, 0xE0D8FF); p(i, 6, 10, 0xE0D8FF);
        outline(i, GOLD[3]); save(i, "item/astral_heart");
        // what an empty accessory slot shows
        for (String s : new String[] {"ring", "amulet", "charm"}) {
            i = img(16, 16);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                double d = Math.hypot(x - 7.5, y - 8.5);
                boolean in = switch (s) {
                    case "ring" -> d < 4.9 && d > 3.4 || y > 1 && y < 5 && Math.abs(x - 7.5) < 2;
                    case "amulet" -> Math.hypot(x - 7.5, y - 4) < 6 && Math.hypot(x - 7.5, y - 4) > 5 && y < 10 && y > 0 || Math.abs(x - 7.5) + Math.abs(y - 11) < 3;
                    default -> d < 5.5 && d > 4.2 || d < 1.6;
                };
                if (in) p(i, x, y, 0x4A3F78);
            }
            save(i, "item/slot_" + s);
        }

        Object[][] tomes = {{"glacial_lance", 0}, {"frost_nova", 0}, {"chain_lightning", 1}, {"gale_leap", 1}, {"spore_burst", 2}, {"life_bloom", 2}};
        for (int k = 0; k < tomes.length; k++) { int[] r = (int[]) GEMS[(int) tomes[k][1]][1]; page("item/tome_" + tomes[k][0], r[k % 2 == 0 ? 3 : 2], r[4]); }
    }
    static void heart(BufferedImage i, int[] r) {
        for (int y = 3; y < 14; y++) for (int x = 1; x < 15; x++) {
            double w = y < 7 ? 5.6 : 5.6 - (y - 7) * 0.95;
            boolean notch = y < 5 && Math.abs(x - 7.5) < 1.2 || y == 3 && Math.abs(x - 7.5) > 4;
            if (Math.abs(x - 7.5) < w && !notch) p(i, x, y, r[Math.max(0, Math.min(4, (int) ((x + y) / 5.5)))]);
        }
    }

    /** Five tools and the icons of four pieces of armour. */
    static void gear(String name, int[] r, int[] accent) throws Exception {
        BufferedImage i = img(16, 16);
        blade(i, r, r[2], accent[2]);
        outline(i, r[4]);
        save(i, "item/" + name + "_sword");

        i = img(16, 16); handle(i);
        int[][] pick = {{4, 2}, {5, 2}, {6, 2}, {7, 2}, {8, 2}, {9, 3}, {10, 3}, {11, 4}, {12, 5}, {12, 6}, {13, 7}, {13, 8}, {13, 9}, {13, 10}, {13, 11}};
        for (int[] q : pick) p(i, q[0], q[1], r[0]);
        int[][] pick2 = {{5, 3}, {6, 3}, {7, 3}, {8, 3}, {9, 4}, {10, 4}, {10, 5}, {11, 5}, {11, 6}, {12, 7}, {12, 8}, {12, 9}, {12, 10}};
        for (int[] q : pick2) p(i, q[0], q[1], r[2]);
        outline(i, r[4]);
        save(i, "item/" + name + "_pickaxe");

        i = img(16, 16); handle(i);
        String[] axe = {"......001.......", ".....00112......", "....0011123.....", "....00111123....", ".....0011123....", "......0..123....", ".........23.....", "................"};
        stamp(i, axe, r, 1, 1);
        outline(i, r[4]);
        save(i, "item/" + name + "_axe");

        i = img(16, 16); handle(i);
        stamp(i, new String[] {"..001", ".0012", "00112", "01123", "2223."}, r, 10, 1);
        outline(i, r[4]);
        save(i, "item/" + name + "_shovel");

        i = img(16, 16); handle(i);
        stamp(i, new String[] {"00001..", "1111120", "....123", "......2"}, r, 6, 2);
        outline(i, r[4]);
        save(i, "item/" + name + "_hoe");

        armorIcons(name, new String[] {"helmet", "chestplate", "leggings", "boots"}, r, accent);
    }
    static void armorIcons(String name, String[] pieces, int[] r, int[] accent) throws Exception {
        BufferedImage i;
        i = art(r, accent, "................", "................", "................", "....00000011....", "...0001111112...", "..000111111122..", "..001111b11122..", "..00111bab1123..", "..0011233b1123..", "..001233331123..", "..00123..31123..", "..00123..31123..", "..0112....1123..");
        outline(i, r[4]); save(i, "item/" + name + "_" + pieces[0]);
        i = art(r, accent, "................", "................", "..000......112..", ".00011....11122.", ".000111..111122.", ".0001111111112..", "...01111b11112..", "...0111bab1112..", "...01111b11112..", "...01111111112..", "...00111111112..", "...00111111122..", "...01111111122..", "....111111222...");
        outline(i, r[4]); save(i, "item/" + name + "_" + pieces[1]);
        i = art(r, accent, "................", "................", "...0001111122...", "...0c1111112c...", "...0011111112...", "...0011221112...", "...0011..1112...", "...0011..1112...", "...0011..1112...", "...0011..1112...", "...0011..1112...", "...0112..1122...", "...0112..1122...", "...1122..1222...");
        outline(i, r[4]); save(i, "item/" + name + "_" + pieces[2]);
        i = art(r, accent, "................", "................", "................", "................", "................", "..0012....0012..", "..0012....0012..", "..0b12....0b12..", "..0012....0012..", "..00112...00112.", ".000112...00112.", ".0111122.011122.");
        outline(i, r[4]); save(i, "item/" + name + "_" + pieces[3]);
    }
    static void blade(BufferedImage i, int[] ramp, int guard, int grip) {
        p(i, 14, 1, ramp[0]);
        for (int k = 0; k < 9; k++) { p(i, 13 - k, 1 + k, ramp[0]); p(i, 13 - k, 2 + k, ramp[1]); p(i, 14 - k, 2 + k, ramp[2]); }
        line(i, 2, 8, 7, 13, guard); line(i, 3, 8, 7, 12, guard);
        p(i, 3, 11, grip); p(i, 4, 11, grip); p(i, 3, 12, grip); p(i, 2, 12, grip); p(i, 2, 13, grip);
        p(i, 1, 14, guard); p(i, 1, 13, guard); p(i, 2, 14, guard);
    }
    static void stamp(BufferedImage i, String[] rows, int[] ramp, int ox, int oy) {
        for (int y = 0; y < rows.length; y++) for (int x = 0; x < rows[y].length(); x++) { char c = rows[y].charAt(x); if (c != '.') p(i, ox + x, oy + y, ramp[c - '0']); }
    }
    static void page(String name, int main, int dark) throws Exception {
        BufferedImage i = img(16, 16);
        rect(i, 3, 2, 10, 12, main); rect(i, 3, 2, 2, 12, dark); rect(i, 5, 13, 8, 1, 0xE9E3D0); rect(i, 12, 3, 1, 10, 0xE9E3D0);
        for (int y = 4; y < 11; y++) for (int x = 6; x < 12; x++) { double d = Math.hypot(x - 8.5, y - 7), e = Math.hypot(x - 10, y - 6.2); if (d < 2.9 && e > 2.1) p(i, x, y, GOLD[1]); }
        outline(i, VOID[4]);
        save(i, name);
    }

    // ------------------------------------------------------------------ spell icons
    static void spells() throws Exception {
        for (int s = 0; s < 9; s++) {
            BufferedImage i = img(16, 16);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p(i, x, y, mix(0x141033, 0x2B2560, noise(100 + s, x, y, 4, 16)));
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                double d = Math.hypot(x - 7.5, y - 7.5);
                if (s == 0) { double t = Math.hypot(x - 10, y - 5); if (t < 3) p(i, x, y, t < 1.6 ? 0xFFFFFF : 0xBFD0FF); else if (Math.abs((x - 10) + (y - 5)) < 3 - (10 - x) * 0.25 && x < 10 && y > 5) p(i, x, y, 0x7F95E8); }
                if (s == 1) { if (d < 6 && d > 4.4 && (x + y) % 3 != 0) p(i, x, y, VIOLET[1]); if (Math.abs(x - 7.5) < 1.5 && y > 4 && y < 12) p(i, x, y, VIOLET[0]); }
                double a = Math.atan2(y - 7.5, x - 7.5);
                if (s == 3) { double off = Math.abs(x + y - 15), along = x - y; if (off < 2.2 - Math.max(0, along - 4) * 0.25 && along > -11 && along < 12) p(i, x, y, off < 1 ? FROST[0] : FROST[2]); }
                if (s == 4) { if (d < 6.8 && (Math.abs(Math.sin(a * 3)) < 0.25 + 0.6 / Math.max(1, d) || d > 3.6 && d < 4.6 && Math.abs(Math.sin(a * 3)) < 0.6)) p(i, x, y, d < 2 ? FROST[0] : FROST[1]); }
                if (s == 5) { double cx = y < 6 ? 10 - y * 0.6 : y < 9 ? 6 + (y - 5) * 1.0 : 10 - (y - 8) * 0.9; if (y > 0 && y < 15 && Math.abs(x - cx) < (y >= 6 && y < 9 ? 3 : 1.6)) p(i, x, y, Math.abs(x - cx) < 1 ? SPARK[0] : SPARK[1]); }
                if (s == 6) { double w = Math.abs(d - 3 - ((a + Math.PI) / (2 * Math.PI)) * 4); if (w < 0.9 && d < 7.3) p(i, x, y, 0xEEF4FF); if (Math.abs(y - 13) < 1 && x > 2 && x < 10) p(i, x, y, STORM[1]); }
                if (s == 7) { if (d < 4.4 + 2.4 * Math.max(0, Math.cos(a * 5))) p(i, x, y, d < 1.8 ? PINK[1] : d < 3.6 ? SPORE[1] : SPORE[2]); }
                if (s == 8) { double q = 2.4 + 4 * Math.abs(Math.cos(a * 2.5 + Math.PI / 4)); if (d < q) p(i, x, y, d < 2 ? GOLD[1] : d < 4.2 ? PINK[0] : PINK[1]); }
                if (s == 2) { if (y >= 2 && y < 14 && Math.abs(x - 7.5) < (y < 8 ? 5 : 5 - (y - 8) * 0.8)) p(i, x, y, Math.abs(x - 7.5) < (y < 8 ? 3.5 : 3.5 - (y - 8) * 0.8) && y > 3 ? 0x6FA2F0 : 0xDCE8FF); }
            }
            save(i, "gui/spell/" + new String[] {"moon_bolt", "shadow_step", "lunar_ward", "glacial_lance", "frost_nova", "chain_lightning", "gale_leap", "spore_burst", "life_bloom"}[s]);
        }
    }

    // ------------------------------------------------------------------ entities
    /** Fills the unwrapped faces of a w*h*d box at u,v with a vertically shaded, noisy ramp. */
    static void box(BufferedImage i, int u, int v, int w, int h, int d, int[] ramp, long seed, double dark) {
        for (int y = 0; y < d + h; y++) for (int x = 0; x < 2 * (w + d); x++) {
            if (y < d && (x < d || x >= d + 2 * w)) continue;
            double sh = y < d ? 0.75 : 0.68 - 0.35 * (y - d) / Math.max(1, h);
            double n = noise(seed, (u + x) % 64, (v + y) % 64, 2, 64) * 0.35 - 0.17;
            double side = y >= d && (x < d || x >= d + w && x < 2 * d + w) ? -0.12 : 0;
            p(i, u + x, v + y, ramp(ramp, Math.max(0, Math.min(0.99, sh + n + side - dark))));
        }
    }
    static void entities() throws Exception {
        // Shade: ragged shadow with burning eyes
        BufferedImage i = img(64, 64);
        box(i, 0, 0, 8, 8, 8, VOID, 200, 0.1); box(i, 16, 16, 8, 12, 4, VOID, 201, 0.05); box(i, 40, 16, 4, 12, 4, VOID, 202, 0.05); box(i, 0, 16, 4, 12, 4, VOID, 203, 0.15);
        rect(i, 9, 11, 2, 2, 0xE6D4FF); rect(i, 13, 11, 2, 2, 0xE6D4FF); p(i, 9, 13, VIOLET[1]); p(i, 14, 13, VIOLET[1]);
        for (int x = 0; x < 16; x++) for (int y = 28; y < 32; y++) if ((x * 7 + y * 3) % 5 < y - 27) { i.setRGB(x, y, 0); i.setRGB(40 + x, y, 0); }
        save(i, "entity/shade");
        BufferedImage e = img(64, 64);
        rect(e, 9, 11, 2, 2, 0xE6D4FF); rect(e, 13, 11, 2, 2, 0xE6D4FF); p(e, 9, 13, VIOLET[1]); p(e, 14, 13, VIOLET[1]);
        save(e, "entity/shade_eyes");

        // Gravebound knight: tarnished plate, visor slit
        i = img(64, 64);
        box(i, 0, 0, 8, 8, 8, STONE, 210, 0); box(i, 16, 16, 8, 12, 4, STONE, 211, 0.05); box(i, 40, 16, 4, 12, 4, STONE, 212, 0); box(i, 0, 16, 4, 12, 4, STONE, 213, 0.1);
        rect(i, 8, 11, 8, 2, VOID[4]); rect(i, 9, 11, 2, 1, GOLD[1]); rect(i, 13, 11, 2, 1, GOLD[1]); rect(i, 11, 9, 2, 7, SILVER[2]); rect(i, 11, 11, 2, 2, STONE[4]);
        for (int y = 14; y < 16; y++) for (int x = 8; x < 16; x += 2) p(i, x, y, VOID[3]);
        rect(i, 20, 20, 8, 1, GOLD[2]); rect(i, 23, 21, 2, 7, VIOLET[3]); rect(i, 20, 28, 8, 1, GOLD[3]); rect(i, 32, 21, 8, 10, VIOLET[4]); rect(i, 40, 20, 16, 2, SILVER[2]); rect(i, 40, 28, 16, 1, GOLD[3]);
        save(i, "entity/gravebound_knight");

        // Hollow King (128x64): robe, crown, pauldrons, cape
        i = img(128, 64);
        box(i, 0, 0, 8, 8, 8, VOID, 220, 0.15); box(i, 16, 16, 8, 12, 4, VOID, 221, 0); box(i, 40, 16, 4, 12, 4, VOID, 222, 0); box(i, 0, 16, 4, 12, 4, VOID, 223, 0.1);
        rect(i, 8, 9, 8, 6, 0xC9C6DA); rect(i, 9, 11, 2, 2, VOID[4]); rect(i, 13, 11, 2, 2, VOID[4]); p(i, 10, 11, VIOLET[0]); p(i, 13, 11, VIOLET[0]); rect(i, 11, 13, 2, 1, VOID[3]);
        for (int x = 8; x < 16; x += 2) p(i, x, 15, 0xC9C6DA); // teeth
        rect(i, 20, 20, 8, 1, GOLD[1]); rect(i, 23, 21, 2, 11, GOLD[2]); rect(i, 22, 23, 4, 3, VIOLET[1]); rect(i, 23, 24, 2, 1, VIOLET[0]); rect(i, 16, 29, 24, 1, GOLD[2]); rect(i, 40, 29, 16, 1, GOLD[1]);
        box(i, 64, 0, 14, 22, 1, VIOLET, 224, 0.42); rect(i, 65, 21, 14, 1, GOLD[2]); rect(i, 80, 21, 14, 1, GOLD[2]);
        for (int x = 65; x < 95; x++) if (x % 3 == 0) { i.setRGB(x, 22, 0); }
        box(i, 64, 24, 9, 3, 9, GOLD, 225, 0); for (int x = 64; x < 100; x += 4) { p(i, x + 1, 34, VIOLET[1]); p(i, x + 2, 34, VIOLET[2]); }
        box(i, 100, 24, 2, 4, 2, GOLD, 226, -0.1);
        box(i, 64, 40, 6, 5, 6, SILVER, 227, 0.2); rect(i, 64, 50, 24, 1, GOLD[1]);
        save(i, "entity/hollow_king");
        e = img(128, 64);
        p(e, 10, 11, VIOLET[0]); p(e, 13, 11, VIOLET[0]); rect(e, 22, 23, 4, 3, VIOLET[1]); rect(e, 23, 24, 2, 1, VIOLET[0]);
        for (int x = 64; x < 100; x += 4) { p(e, x + 1, 34, VIOLET[1]); p(e, x + 2, 34, VIOLET[2]); }
        save(e, "entity/hollow_king_eyes");

        lesserBosses();
        lords();
        effects();

        i = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double d = Math.hypot(x - 7.5, y - 7.5), k = Math.hypot(x - 10.5, y - 6); if (d < 7 && k > 4.6) p(i, x, y, d < 5 ? 0xFFFFFF : 0xBFD0FF); else if (d < 7.6 && k > 4) p(i, x, y, VIOLET[1]); }
        save(i, "entity/moon_bolt");
    }

    static final int[] FIRE = {0xFFF3B0, 0xFFB23E, 0xF0621C, 0x9E2412, 0x3A0D0C}, PLAGUE = {0xD9FFC2, 0x8FE05A, 0x4FA03A, 0x2B5A2C, 0x12261A}, SKIN = {0xF2E6EC, 0xDCC9D6, 0xBBA3B6, 0x8C7490, 0x584663};

    static void lords() throws Exception {
        // Pandea: pale face under black hair, plague green trim, long torn cloak
        BufferedImage i = img(128, 64), e = img(128, 64);
        box(i, 0, 0, 8, 8, 8, SKIN, 400, 0); box(i, 32, 0, 8, 8, 8, VOID, 401, 0.3); box(i, 16, 16, 8, 12, 4, VOID, 402, 0.1); box(i, 40, 16, 4, 12, 4, VOID, 403, 0.1); box(i, 0, 16, 4, 12, 4, VOID, 404, 0.2); box(i, 64, 0, 12, 22, 1, VOID, 405, 0);
        for (int y = 10; y < 16; y++) for (int x = 41; x < 47; x++) i.setRGB(x, y, 0); // face opening in the hair
        rect(i, 44, 26, 12, 3, SKIN[1]); rect(i, 44, 29, 12, 3, SKIN[2]); // hands
        rect(i, 20, 28, 8, 1, PLAGUE[2]);
        for (int x = 64; x < 90; x++) { int cut = (x * 7) % 5; for (int y = 23 - cut; y < 23; y++) i.setRGB(x, y, 0); }
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 9, 12, 2, 1, PLAGUE[1]); rect(t, 13, 12, 2, 1, PLAGUE[1]);
            for (int[] q : new int[][] {{23, 21}, {24, 22}, {23, 23}, {24, 24}, {22, 22}, {25, 23}, {23, 25}}) p(t, q[0], q[1], PLAGUE[1]);
            for (int y = 3; y < 20; y += 3) { p(t, 78 + (y * 5) % 10, y, PLAGUE[2]); p(t, 79 + (y * 5) % 10, y + 1, PLAGUE[1]); }
        }
        save(i, "entity/pandea"); save(e, "entity/pandea_eyes");
        BufferedImage c = img(128, 64);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 128; x++) if (i.getRGB(x, y) >>> 24 != 0) c.setRGB(x, y, 0xA0000000 | mix(i.getRGB(x, y) & 0xFFFFFF, VIOLET[4], 0.55) & 0xFFFFFF);
        save(c, "entity/shadow_clone");

        dragon("jenivia", new int[] {0x9A3F2C, 0x74291D, 0x521B14, 0x36120F, 0x1E0909}, FIRE, GOLD); // charred, with glowing cracks and burning wings
        dragon("baby_dragon", new int[] {0xF09A5E, 0xD9743F, 0xB4532D, 0x7E3420, 0x431812}, FIRE, GOLD); // not charred yet

        // Void: starry black robe, no face, heavy shoulders
        i = img(128, 64); e = img(128, 64);
        int[] deep = {0x322A5C, 0x211B42, 0x15112E, 0x0C091C, 0x05040D};
        box(i, 0, 0, 8, 8, 8, deep, 420, 0.25); box(i, 32, 0, 8, 8, 8, deep, 421, 0); box(i, 16, 16, 8, 12, 4, deep, 422, 0); box(i, 40, 16, 4, 12, 4, deep, 423, 0); box(i, 64, 0, 6, 5, 7, SILVER, 424, 0.35); box(i, 64, 16, 10, 12, 6, deep, 425, 0.05);
        for (int y = 9; y < 16; y++) for (int x = 41; x < 47; x++) i.setRGB(x, y, 0);
        rect(i, 16, 27, 24, 1, SILVER[2]);
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            for (int y = 0; y < 34; y++) for (int x = 0; x < 128; x++) if (i.getRGB(x, y) >>> 24 != 0 && !(x >= 64 && y < 12) && h(426, x, y, 1000) > 0.975) p(t, x, y, h(427, x, y, 1000) > 0.5 ? GRASS[2] : VIOLET[2]);
            for (int k = 0; k < 12; k++) { double a = k * Math.PI / 6; p(t, (int) Math.round(11.5 + Math.cos(a) * 2), (int) Math.round(11.5 + Math.sin(a) * 2), GRASS[2]); } // ring where a face should be
            rect(t, 23, 21, 2, 5, VIOLET[2]); rect(t, 22, 22, 4, 3, VIOLET[2]); rect(t, 23, 23, 2, 1, VIOLET[1]);
        }
        save(i, "entity/void"); save(e, "entity/void_eyes");
    }

    /** Skin and glow of a dragon, 128x128. */
    static void dragon(String name, int[] hide, int[] glow, int[] horn) throws Exception {
        BufferedImage i = img(128, 128), e = img(128, 128);
        box(i, 0, 0, 10, 10, 20, hide, 410, 0); box(i, 64, 0, 7, 5, 7, hide, 411, 0); box(i, 64, 12, 5, 3, 6, hide, 412, 0); box(i, 88, 12, 5, 1, 7, hide, 413, 0.1); box(i, 96, 0, 2, 2, 9, horn, 417, 0.2);
        box(i, 0, 32, 5, 5, 10, hide, 414, 0); box(i, 30, 32, 4, 4, 9, hide, 415, 0); box(i, 56, 32, 4, 10, 5, hide, 416, 0.1); box(i, 78, 32, 5, 2, 6, hide, 429, 0.2); box(i, 104, 32, 1, 3, 2, horn, 418, 0.2);
        box(i, 0, 48, 5, 5, 11, hide, 419, 0); box(i, 32, 48, 3, 3, 11, hide, 420, 0.05); box(i, 60, 48, 2, 2, 11, hide, 421, 0.1); rect(i, 88, 48, 28, 6, horn[2]);
        box(i, 0, 64, 16, 2, 2, hide, 422, 0.15); box(i, 40, 64, 16, 1, 1, hide, 423, 0.15);
        for (int x = 84; x < 89; x += 2) rect(i, x, 38, 1, 2, horn[1]); // claws
        rect(i, 72, 18, 1, 1, VOID[4]); rect(i, 74, 18, 1, 1, VOID[4]); // nostrils
        for (int v : new int[] {70, 92}) for (int u : new int[] {20, 36}) for (int y = 0; y < 20; y++) for (int x = 0; x < 16; x++) p(i, u + x, v + y, mix(glow[3], glow[4], 0.2 + 0.6 * noise(424 + u, x, y, 4, 128)));
        for (BufferedImage w : new BufferedImage[] {i, e}) {
            for (int v : new int[] {70, 92}) for (int u : new int[] {20, 36}) for (int y = 0; y < 20; y++) for (int x = 2; x < 16; x += 5) p(w, u + x, v + y, y % 6 < 4 ? glow[2] : glow[3]); // veins
            rect(w, 68, 8, 2, 1, glow[1]); rect(w, 78, 8, 2, 1, glow[1]); p(w, 69, 9, glow[2]); p(w, 78, 9, glow[2]); // eyes on both sides of the head
            rect(w, 88, 19, 24, 1, glow[2]); // glow between the jaws
            for (int k = 0; k < 26; k++) { // cracks along flanks, neck and tail
                int x = (int) (h(425, k, 0, 1000) * 58), y = 21 + (int) (h(425, k, 1, 1000) * 8);
                p(w, x, y, glow[2]); p(w, x + 1, y + 1, glow[2]); p(w, x + 1, y, glow[3]);
            }
            for (int k = 0; k < 9; k++) { p(w, (int) (h(426, k, 0, 1000) * 30), 42 + k % 5, glow[2]); p(w, 30 + (int) (h(427, k, 0, 1000) * 26), 41 + k % 4, glow[2]); p(w, (int) (h(428, k, 0, 1000) * 32), 59 + k % 5, glow[2]); }
        }
        save(i, "entity/" + name); save(e, "entity/" + name + "_eyes");
    }

    static void effects() throws Exception {
        Object[][] list = {{"pandemic", PLAGUE}, {"shadow_mark", VIOLET}, {"shadow_realm", VOID}, {"endless_blindness", FIRE}, {"hellfire_stun", new int[] {0xFFB23E, 0xF0621C, 0x9E2412, 0x5A1410, 0x3A0D0C}}, {"frostbite", FROST}, {"frozen", new int[] {0xFFFFFF, 0xB8F2FF, 0x2B84C6, 0x103A66, 0x081C36}}, {"rime_grip", RIME}, {"dizzy", SILVER}, {"spellbound", SPARK}, {"predator_mark", DEEP}};
        for (int n = 0; n < list.length; n++) {
            BufferedImage i = img(18, 18);
            int[] r = (int[]) list[n][1];
            for (int y = 0; y < 18; y++) for (int x = 0; x < 18; x++) {
                double d = Math.hypot(x - 8.5, y - 8.5), a = Math.atan2(y - 8.5, x - 8.5);
                boolean in = switch (n) {
                    case 0 -> d < 4.2 + 2.6 * Math.max(0, Math.cos(a * 6)); // spiked spore
                    case 1 -> d < 7.5 && (d > 5.6 || Math.abs(x - 8.5) < 1 || Math.abs(y - 8.5) < 1); // crosshair
                    case 2 -> Math.abs(x - 8.5) + Math.abs(y - 8.5) < 8; // crystal
                    case 3 -> Math.abs(y - 8.5) < 5 * Math.cos((x - 8.5) / 8.5 * Math.PI / 2); // eye
                    case 5 -> d < 8 && (Math.abs(x - 8.5) < 1 || Math.abs(y - 8.5) < 1 || Math.abs(Math.abs(x - 8.5) - Math.abs(y - 8.5)) < 1 && d < 6); // snowflake
                    case 6 -> Math.max(Math.abs(x - 8.5), Math.abs(y - 8.5)) < 7; // block of ice
                    case 7 -> y > 2 && Math.abs(Math.floorMod(x, 6) - 2.5) < (y - 2) * 0.17; // spikes
                    case 8 -> d < 8 && Math.floorMod((int) Math.floor(a / Math.PI * 4 + d * 0.8), 4) < 2; // spiral
                    case 9 -> d < 2.6 + 5 * Math.pow(Math.abs(Math.cos(a * 2)), 4); // star
                    case 10 -> y > 1 && y < 16 && x > 2 && x < 15 && (x - 2) > Math.pow((16 - y) / 14.0, 1.6) * 7 && x < 14 - Math.pow((16 - y) / 14.0, 3) * 2.5 + (y > 12 ? 1 : 0); // a fin
                    default -> Math.abs(x - 8.5) < 6 * Math.sqrt(Math.max(0, (y - 1) / 15.0)) && y > 1 && y < 16; // flame
                };
                if (in) p(i, x, y, r[Math.min(3, (int) (d / 2.3))]);
            }
            outline(i, r[4]);
            save(i, "mob_effect/" + list[n][0]);
        }
    }

    static void lesserBosses() throws Exception {
        int[] fur = {0xE8F0FF, 0xB4C2E4, 0x8291BE, 0x525E8C, 0x2B3154}, silk = {0xFFFFFF, 0xE4D9F0, 0xBCA9D4, 0x7F6A9C, 0x453757}, robe = {0xFFFFFF, 0xDCE8FF, 0xB4C8EE, 0x7F97C8, 0x46588C};
        // Moonfang Alpha, 128x64
        BufferedImage i = img(128, 64), e = img(128, 64);
        box(i, 0, 0, 8, 7, 8, fur, 300, 0.05); box(i, 32, 0, 4, 3, 5, fur, 301, 0.15); box(i, 50, 0, 2, 4, 1, fur, 302, 0.25); box(i, 0, 16, 10, 10, 18, fur, 303, 0.1);
        box(i, 56, 16, 12, 12, 8, SILVER, 304, 0.05); box(i, 96, 0, 3, 12, 3, fur, 305, 0.15); box(i, 56, 38, 3, 3, 12, fur, 306, 0.1);
        for (int x = 57; x < 95; x += 3) rect(i, x, 34, 1, 2, fur[3]); // ragged mane
        rect(i, 37, 5, 4, 1, VOID[4]); // nose
        for (int x = 37; x < 41; x += 2) p(i, x, 7, 0xFFFFFF);
        for (BufferedImage t : new BufferedImage[] {i, e}) { rect(t, 9, 10, 2, 1, VIOLET[0]); rect(t, 13, 10, 2, 1, VIOLET[0]); p(t, 9, 11, VIOLET[1]); p(t, 14, 11, VIOLET[1]); rect(t, 11, 8, 2, 1, VIOLET[1]); }
        save(i, "entity/moonfang_alpha"); save(e, "entity/moonfang_alpha_eyes");

        // Silk Matron, vanilla spider layout 64x32
        i = img(64, 32); e = img(64, 32);
        box(i, 32, 4, 8, 8, 8, silk, 310, 0.2); box(i, 0, 0, 6, 6, 6, silk, 311, 0.2); box(i, 0, 12, 10, 8, 12, silk, 312, 0.05); box(i, 18, 0, 16, 2, 2, silk, 313, 0.35);
        for (int k = 0; k < 5; k++) { rect(i, 16 - k, 14 + k * 2, 2 + k * 2 > 8 ? 8 : 2 + k * 2, 1, VIOLET[3]); } // hourglass on the back
        for (BufferedImage t : new BufferedImage[] {i, e}) for (int[] q : new int[][] {{41, 14}, {46, 14}, {43, 13}, {44, 13}, {42, 16}, {45, 16}}) { p(t, q[0], q[1], 0xFF9BE0); }
        rect(i, 42, 18, 1, 2, VOID[4]); rect(i, 45, 18, 1, 2, VOID[4]);
        save(i, "entity/silk_matron"); save(e, "entity/silk_matron_eyes");

        // Crag Colossus, 128x128
        i = img(128, 128); e = img(128, 128);
        box(i, 0, 0, 8, 9, 8, STONE, 320, 0); box(i, 0, 20, 20, 14, 12, STONE, 321, 0); box(i, 64, 0, 10, 6, 7, STONE, 322, 0.15); box(i, 0, 50, 6, 28, 7, STONE, 323, 0); box(i, 60, 50, 7, 14, 7, STONE, 324, 0.1);
        rect(i, 0, 20, 64, 2, GRASS[2]); rect(i, 12, 22, 20, 8, GRASS[1]); // moss on the shoulders
        for (BufferedImage t : new BufferedImage[] {i, e}) {
            rect(t, 9, 11, 2, 2, GOLD[1]); rect(t, 13, 11, 2, 2, GOLD[1]);
            int[][] vein = {{20, 35}, {21, 36}, {21, 37}, {22, 38}, {23, 38}, {24, 39}, {23, 40}, {22, 41}, {25, 38}, {26, 37}, {27, 36}, {28, 36}, {24, 41}, {25, 42}, {26, 43}};
            for (int[] q : vein) p(t, q[0], q[1], GOLD[1]);
            for (int k = 0; k < 9; k++) p(t, 8 + k % 3, 62 + k * 2, GOLD[2]);
        }
        save(i, "entity/crag_colossus"); save(e, "entity/crag_colossus_eyes");

        // Pale Seer, 128x64
        i = img(128, 64); e = img(128, 64);
        box(i, 0, 0, 8, 8, 8, VOID, 330, 0.2); box(i, 32, 0, 8, 8, 8, robe, 331, 0.05); box(i, 16, 16, 8, 12, 4, robe, 332, 0.05); box(i, 40, 16, 4, 12, 4, robe, 333, 0.05); box(i, 64, 0, 10, 10, 6, robe, 334, 0.12);
        for (int y = 9; y < 16; y++) for (int x = 41; x < 47; x++) i.setRGB(x, y, 0); // open hood
        rect(i, 20, 20, 8, 1, GOLD[1]); rect(i, 23, 21, 2, 11, GRASS[2]); rect(i, 40, 30, 16, 2, GOLD[1]); rect(i, 64, 14, 32, 1, GOLD[1]); rect(i, 40, 28, 16, 1, GRASS[3]);
        for (int x = 64; x < 96; x++) if (x % 4 == 0) i.setRGB(x, 15, 0);
        for (BufferedImage t : new BufferedImage[] {i, e}) { rect(t, 10, 11, 4, 2, GRASS[0]); rect(t, 11, 10, 2, 4, GRASS[0]); rect(t, 11, 11, 2, 2, 0xFFFFFF); } // one great eye
        save(i, "entity/pale_seer"); save(e, "entity/pale_seer_eyes");
    }

    static void armor() throws Exception {
        armorLayers("moonsilver", SILVER, VIOLET);
        for (Object[] g : GEMS) armorLayers((String) g[0], (int[]) g[1], (int[]) g[2]);
        armorLayers("arcane", ROBE, GOLD);
        relicArmor();
    }
    /** Helmet, chest with sleeves, and boots. */
    static BufferedImage armorOver(int[] r, int[] accent) {
        BufferedImage i = img(64, 32);
        box(i, 0, 0, 8, 8, 8, r, 230, 0.12); // helmet
        for (int y = 12; y < 16; y++) for (int x = 9; x < 15; x++) i.setRGB(x, y, 0);
        rect(i, 8, 9, 8, 1, accent[2]); rect(i, 11, 8, 2, 3, accent[1]);
        box(i, 16, 16, 8, 12, 4, r, 231, 0.12); box(i, 40, 16, 4, 12, 4, r, 232, 0.12);
        rect(i, 22, 21, 4, 1, accent[2]); rect(i, 23, 22, 2, 4, accent[1]); rect(i, 40, 25, 16, 1, r[3]);
        for (int y = 26; y < 32; y++) for (int x = 40; x < 56; x++) i.setRGB(x, y, 0);
        for (int y = 16; y < 20; y++) for (int x = 48; x < 52; x++) i.setRGB(x, y, 0); // or the end of the sleeve floats at the wrist
        box(i, 0, 16, 4, 12, 4, r, 233, 0.12); // boots: lower half of the leg box
        for (int y = 20; y < 26; y++) for (int x = 0; x < 16; x++) i.setRGB(x, y, 0);
        for (int y = 16; y < 20; y++) for (int x = 4; x < 8; x++) i.setRGB(x, y, 0);
        rect(i, 0, 26, 16, 1, accent[2]);
        return i;
    }
    static void armorLayers(String name, int[] r, int[] accent) throws Exception {
        save(armorOver(r, accent), "models/armor/" + name + "_layer_1");
        BufferedImage i = img(64, 32);
        box(i, 16, 16, 8, 12, 4, r, 234, 0.2);
        for (int y = 16; y < 27; y++) for (int x = 16; x < 40; x++) i.setRGB(x, y, 0);
        rect(i, 16, 27, 24, 1, accent[2]);
        box(i, 0, 16, 4, 12, 4, r, 235, 0.2); rect(i, 0, 25, 16, 1, r[0]);
        save(i, "models/armor/" + name + "_layer_2");
    }

    // ------------------------------------------------------------------ contact sheet
    static void contact(File out) throws Exception {
        int cols = 14, cell = 100;
        BufferedImage s = img(cols * cell, (sheet.size() + cols - 1) / cols * cell);
        Graphics2D g = s.createGraphics();
        g.setColor(new Color(0x8B8B8B)); g.fillRect(0, 0, s.getWidth(), s.getHeight());
        for (int k = 0; k < sheet.size(); k++) {
            BufferedImage t = sheet.get(k);
            if (t.getHeight() > 128) t = t.getSubimage(0, 0, 16, 16);
            double z = Math.min(104.0 / t.getWidth(), 104.0 / t.getHeight());
            g.drawImage(t, k % cols * cell + 4, k / cols * cell + 4, (int) (t.getWidth() * z), (int) (t.getHeight() * z), null);
        }
        ImageIO.write(s, "png", out);
    }
}
