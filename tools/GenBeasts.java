import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;

/**
 * The bodies of all animals and dragons: from one description of each come its shape, where every box lies on the texture,
 * the painted texture, what glows in the dark, and for dragons the armor.
 * Run: java tools/GenBeasts.java src/generated/resources [contact-sheet.png]
 *
 * <pre>
 * p  name parent x y z [rx ry rz]     a part, turned in degrees
 * pp name parent x y z [rx ry rz]     the same twice, name_l and its mirror image name_r
 * b  style:ramp x y z w h d [grow]    a box of the last part. Styles may have extras: +belly=ramp +tip=ramp +crack=ramp +star +spot=ramp, and ! at the end glows
 * e  side x y w h rrggbb[!]           paint on the last box. Sides: n front, s back, l, r, x both sides (counted from the front), u top, d bottom
 * a                                   the last box carries armor
 * </pre>
 */
public class GenBeasts {
    static Path out;
    static final Map<String, int[]> R = new HashMap<>();
    static final Map<String, String> SHAPES = new LinkedHashMap<>();
    static final Map<String, int[]> EGGS = new LinkedHashMap<>();
    static final List<BufferedImage> sheet = new ArrayList<>();

    static void ramp(String name, int... c) { R.put(name, c); }

    static {
        ramp("moss", 0xB4CE74, 0x86A84C, 0x5F8038, 0x425E2B, 0x2A3E1F);
        ramp("leaf", 0xC2E072, 0x8CBC45, 0x5F9032, 0x3F6828, 0x26441C);
        ramp("shell", 0xD0B07A, 0xAA8954, 0x83663C, 0x5E482B, 0x3B2D1C);
        ramp("hide", 0xBEB98E, 0x9A946D, 0x777152, 0x57523C, 0x393628);
        ramp("ink", 0x5F6A8C, 0x3C4463, 0x272D46, 0x191D30, 0x0D0F1A);
        ramp("snow", 0xFFFFFF, 0xEEF3F8, 0xD5DEE8, 0xB2BECC, 0x8592A4);
        ramp("elk", 0xBE9064, 0x9A7048, 0x775336, 0x563B26, 0x392619);
        ramp("dark", 0x6E5240, 0x523B2D, 0x3C2A21, 0x291C16, 0x18100D);
        ramp("cream", 0xFFF6E2, 0xF2E2C2, 0xDBC49E, 0xB2977A, 0x7C6654);
        ramp("bone", 0xFBF3DD, 0xE6D7B2, 0xC2AE84, 0x8F7B58, 0x574934);
        ramp("fox", 0xFFC673, 0xF08F3A, 0xCB5E22, 0x8D3718, 0x4C1C11);
        ramp("ash", 0x6A6066, 0x4C434A, 0x363036, 0x242025, 0x141115);
        ramp("fire", 0xFFF6BC, 0xFFC04A, 0xF5701E, 0xB03414, 0x55130C);
        ramp("slag", 0x776462, 0x574747, 0x3D3032, 0x281F22, 0x151012);
        ramp("snail", 0xE8A878, 0xC27C54, 0x96563C, 0x693828, 0x41211A);
        ramp("night", 0x5B4A9C, 0x3A2F75, 0x251E54, 0x161236, 0x0A081C);
        ramp("violet", 0xF1E2FF, 0xC79AFF, 0x8F5BEA, 0x5834AE, 0x2B175E);
        ramp("endhide", 0xEDEBC0, 0xD2CF9A, 0xACA877, 0x7E7A57, 0x504D39);
        ramp("pearl", 0xFAFCFF, 0xD9E3F8, 0xABB9DE, 0x7A88B8, 0x4E588C);
        ramp("moon", 0xFFFFFF, 0xDDE8FF, 0xA6BEFF, 0x6E88E0, 0x3E4FA0);
        ramp("hare", 0xD3D8EE, 0xAAB2D4, 0x8089B2, 0x5B638C, 0x3B4164);
        ramp("owl", 0xC9CBE0, 0x9A9CBC, 0x6F7198, 0x4B4D73, 0x2E2F4E);
        ramp("mammoth", 0xB07C54, 0x8A5C3C, 0x68432D, 0x492C1F, 0x2F1B14);
        ramp("ice", 0xFFFFFF, 0xCDF3FF, 0x8AD8F5, 0x4BA3D6, 0x24689C);
        ramp("cloud", 0xFFFFFF, 0xF6F3FA, 0xE4E1F0, 0xC6C3DC, 0x9A98BC);
        ramp("peach", 0xFFE9D6, 0xF7CDB2, 0xDEA68E, 0xAE786A, 0x744D4A);
        ramp("whale", 0xA9CDEE, 0x779FD4, 0x5479B4, 0x3A588C, 0x253B64);
        ramp("pale", 0xFFFDF2, 0xEDEBE0, 0xD0D0CC, 0xA5A8AE, 0x737886);
        ramp("toad", 0xBFD064, 0x92A945, 0x6A8134, 0x4A5E29, 0x2E3C1D);
        ramp("rose", 0xFFC9DA, 0xF5839F, 0xCF4F74, 0x8E2F50, 0x4E1830);
        ramp("glow", 0xE8FFF8, 0x9CF7E4, 0x3FCFBC, 0x1F877F, 0x104D4F);
        ramp("wood", 0xA88660, 0x826242, 0x61472F, 0x443020, 0x2A1D14);
        ramp("leather", 0xB4774A, 0x8E5834, 0x6B3F25, 0x4A2A19, 0x2D190F);
        ramp("gold", 0xFFF6C9, 0xF2D675, 0xC79B3B, 0x80591F, 0x40290F);
        ramp("cloth", 0x8E6FD8, 0x6B4DB8, 0x4F3594, 0x38246C, 0x1D1140);
        ramp("verdant", 0xA2C45C, 0x779E44, 0x567A35, 0x3B5828, 0x243A1B);
        ramp("ember", 0x9C4232, 0x762D27, 0x551F1E, 0x391517, 0x210C0F);
        ramp("rime", 0xF1FBFF, 0xBFE6F6, 0x88BFDF, 0x5A90BC, 0x376494);
        ramp("storm", 0x7F8AD0, 0x5762A2, 0x3D467C, 0x2A3058, 0x191D3A);
        ramp("spore", 0x92BBAE, 0x6A958A, 0x4D736B, 0x365350, 0x213635);
        ramp("steel", 0xF4F4F4, 0xD0D0D0, 0xA6A6A6, 0x727272, 0x3E3E3E);
    }

    // ================================================================== animals
    static {
        EGGS.put("mossback", new int[] {0x83663C, 0x8CBC45});
        SHAPES.put("mossback", """
                p body root 0 15 0
                b shell:shell+tip=dark -9 -7 -10 18 8 20
                b moss:moss -7 -10 -8 14 3 16
                b skin:hide -8 1 -9 16 2 18
                pp rock body 5 -9 5 0 20 0
                b rock:slag -2 -2 -2 4 3 4
                p neck body 0 -1 -9
                b skin:hide -2.5 -2.5 -5 5 5 6
                p head neck 0 -1 -5
                b skin:hide+belly=cream -3 -3 -6 6 6 7
                e x 2 1 2 2 1A1410
                e x 2 1 1 1 FFFFFF
                e n 1 4 4 1 38301F
                pp leg0 root 7.5 17 -7
                b scale:hide -2.5 -1 -2.5 5 8 5
                e n 0 7 1 1 E8DDB8
                e n 2 7 1 1 E8DDB8
                e n 4 7 1 1 E8DDB8
                pp leg1 root 7.5 17 7
                b scale:hide -2.5 -1 -2.5 5 8 5
                p tail body 0 1 9.5 -25
                b skin:hide -1 -1 0 2 2 5
                p garden body -1 -10 0
                b wood:wood -1 -5 -1 2 5 2
                b leaf:leaf -4 -11 -4 8 6 8
                b leaf:leaf -2 -13 -2 5 2 5
                p garden_flower body 5 -9 -4 0 45 0
                b flower:rose -3 -6 0 6 6 0
                b flower:rose 0 -6 -3 0 6 6
                p garden_flower2 body -5 -9 -6 0 20 0
                b flower:gold -3 -6 0 6 6 0
                b flower:gold 0 -6 -3 0 6 6
                p garden_flower3 body -5 -9 5 0 60 0
                b flower:snow -3 -6 0 6 6 0
                b flower:snow 0 -6 -3 0 6 6
                """);

        EGGS.put("magpie", new int[] {0x272D46, 0xEEF3F8});
        SHAPES.put("magpie", """
                p body root 0 19 0 -20
                b feather:ink+belly=snow -2.5 -2.5 -4 5 5 8
                p head body 0 -2 -3.5 20
                b feather:ink -2 -3.5 -3 4 4 4
                e x 1 1 1 1 FFFFFF
                b horn:ash -0.5 -1.5 -6 1 1 3
                p tail body 0 -1.5 3.5 -5
                b plume:ink -1.5 0 0 3 0 9
                b feather:ink -1 -0.5 0 2 1 4
                pp wing body 2.5 -2 -2
                b plume:ink 0 0 0 7 0 6
                b plume:snow 1 -0.1 0 5 0 3
                pp leg root 1.2 21 1
                b horn:ash -0.5 0 -0.5 1 3 1
                b horn:ash -0.5 2.5 -1.5 1 0 2
                p prize head 0 -1 -6.5
                b crystal:gold! -1 -0.5 -1 2 2 2
                """);

        EGGS.put("highland_elk", new int[] {0x775336, 0xE6D7B2});
        SHAPES.put("highland_elk", """
                p body root 0 8.5 0
                b fur:elk+belly=cream -5 -5 -11 10 10 22
                b fur:dark -5.5 -5.5 -12 11 9 7
                p neck body 0 -2 -10 28
                b fur:dark -3 -11 -3.5 6 13 7
                b fringe:dark -3 1 -3.6 6 5 0
                p head neck 0 -10 0 -28
                b fur:elk -3 -5 -6 6 6 7
                e x 2 2 1 2 17100C
                b fur:elk+belly=cream -2 -2.5 -11 4 4 5
                e n 0 0 4 2 201613
                pp ear head 3 -4 0 0 -20 20
                b fur:elk 0 -1 -0.5 4 2 1
                pp antler head 2 -4.5 -1 -10 0 28
                b horn:bone -1 -8 -1 2 8 2
                pp antler2 antler 0 -7 0 -25 0 42
                b horn:bone -1 -9 -1 2 9 2
                pp tine antler 0 -4 -0.5 55 0 0
                b horn:bone -0.5 -5 -0.5 1 5 1
                pp tine2 antler2 0 -4 0 50 0 -30
                b horn:bone -0.5 -6 -0.5 1 6 1
                pp tine3 antler2 0 -8 0 30 0 -60
                b horn:bone -0.5 -5 -0.5 1 5 1
                pp leg0 root 3 12 -8
                b fur:elk -2 -2 -2 4 7 4
                pp shin0 leg0 0 5 0
                b fur:dark -1.5 0 -1.5 3 7 3
                pp leg1 root 3 12 8
                b fur:elk -2 -3 -2.5 4 8 5
                pp shin1 leg1 0 5 0.5
                b fur:dark -1.5 0 -1.5 3 7 3
                p tail body 0 -4 11 20
                b fur:cream -1.5 0 0 3 5 2
                p saddle body 0 -5 0
                b leather:leather -5.5 -0.5 -4 11 7 8 0.2
                b leather:leather -3 -2 -4 6 2 1
                b leather:leather -3 -2.5 3 6 3 1
                """);

        EGGS.put("ember_fox", new int[] {0xCB5E22, 0xFFC04A});
        SHAPES.put("ember_fox", """
                p body root 0 16 0
                b fur:fox+belly=ash -3 -3 -6 6 6 12
                p head body 0 -1.5 -6
                b fur:fox -4 -3 -5 8 6 6
                e n 1 2 2 1 FFF6BC!
                e n 5 2 2 1 FFF6BC!
                b fur:fox+belly=ash -1.5 0 -8 3 3 3
                e n 1 0 1 1 140C0A
                pp ear head 2.5 -3 -1 0 0 12
                b fur:ash -1.5 -5 -0.5 3 5 1
                e n 1 2 1 3 F5701E!
                pp leg0 root 1.8 18 -4
                b fur:ash -1 0 -1 2 6 2
                e n 0 5 2 1 F5701E!
                pp leg1 root 1.8 18 4
                b fur:ash -1 0 -1 2 6 2
                e n 0 5 2 1 F5701E!
                p tail body 0 -2 5.5 -20
                b fur:fox -2 -2 0 4 4 7
                p tail2 tail 0 0 6.5 -15
                b fur:fire! -2.5 -2.5 0 5 5 6
                b flame:fire! 0 -7 0 0 9 9
                p mane body 0 -3 -3
                b flame:fire! 0 -4 -3 0 4 11
                """);

        EGGS.put("magma_snail", new int[] {0x3D3032, 0xF5701E});
        SHAPES.put("magma_snail", """
                p body root 0 24 0
                b skin:snail+belly=cream -3.5 -3 -9 7 3 19
                p neck body 0 -2.5 -8 -50
                b skin:snail+belly=cream -2.5 -2.5 -5 5 5 6
                p head neck 0 0 -4 50
                b skin:snail -3 -3 -4 6 5 5
                e n 1 3 4 1 41211A
                pp stalk head 1.8 -3 -2 0 0 12
                b skin:snail -0.5 -5 -0.5 1 5 1
                b crystal:fire! -1 -7 -1 2 2 2
                p shell body 0 -3 2.5 -8
                b rock:slag+crack=fire -5 -11 -6 10 11 12
                b rock:slag+crack=fire -6 -8.5 -3.5 12 7 7
                b rock:slag+crack=fire -3.5 -13 -4 7 2 8
                p smoke shell 0 -13 0
                b rock:slag -2 -2 -2 4 2 4
                e u 1 1 2 2 FFC04A!
                """);

        EGGS.put("void_ray", new int[] {0x251E54, 0xC79AFF});
        SHAPES.put("void_ray", """
                p body root 0 19 0
                b skin:night+belly=violet+star -7 -2.5 -11 14 5 22
                b skin:night+star -4 -4 -7 8 2 14
                p head body 0 0 -10
                b skin:night+belly=violet+star -5 -2 -4 10 4 5
                e x 1 1 2 1 F1E2FF!
                pp lobe head 3.5 0 -3.5 0 -8 0
                b skin:violet -1 -1 -6 2 2 6
                pp wing body 6.5 0 0
                b skin:night+star 0 -1.5 -9 11 3 17
                pp tip wing 11 0 0
                b skin:night+star 0 -1 -7 9 2 12
                pp tip2 tip 9 0 0
                b crystal:violet! 0 -0.5 -4 6 1 7
                p tail body 0 -0.5 10.5
                b skin:night -1.5 -1 0 3 2 12
                p tail2 tail 0 0 11.5
                b skin:night -1 -0.5 0 2 1 13
                p tail3 tail2 0 0 12.5
                b crystal:violet! -1.5 -1.5 0 3 3 5
                """);

        EGGS.put("blink_gecko", new int[] {0xD2CF9A, 0x8F5BEA});
        SHAPES.put("blink_gecko", """
                p body root 0 21 0
                b scale:endhide+belly=cream+spot=violet -2.5 -2 -5 5 4 10
                p head body 0 -0.5 -4.5
                b scale:endhide+belly=cream -3 -2 -6 6 4 6
                e n 1 2 4 1 504D39
                pp eye head 2.2 -2 -3.5
                b crystal:violet! -1.5 -1.5 -1.5 3 3 3
                e x 1 0 1 3 0A081C
                pp leg0 body 2.5 1 -3.5 0 25 0
                b scale:endhide 0 -0.5 -1 4 1 2
                pp foot0 leg0 4 0 0
                b scale:endhide -1 0 -1.5 2 2 3
                pp leg1 body 2.5 1 3.5 0 -25 0
                b scale:endhide 0 -0.5 -1 4 1 2
                pp foot1 leg1 4 0 0
                b scale:endhide -1 0 -1.5 2 2 3
                p tail body 0 -0.5 4.5 8
                b scale:endhide+spot=violet -1.5 -1.5 0 3 3 6
                p tail2 tail 0 0 5.5 25
                b scale:endhide+spot=violet -1 -1 0 2 2 5
                p tail3 tail2 0 0 4.5 55
                b crystal:violet! -1 -1 0 2 2 4
                """);

        EGGS.put("moon_hare", new int[] {0x8089B2, 0xDDE8FF});
        SHAPES.put("moon_hare", """
                p body root 0 18 1 -18
                b fur:hare+belly=snow -3 -3 -5 6 6 10
                p head body 0 -2.5 -4.5 18
                b fur:hare+belly=snow -2.5 -4 -4 5 5 5
                e x 1 1 1 2 1A1C38
                e x 1 1 1 1 A6BEFF!
                e n 2 2 1 1 F5839F
                pp ear head 1.2 -4 0 -12 0 8
                b fur:hare -1 -7 -0.5 2 7 1
                e n 0 1 1 5 F7CDB2
                pp horn head 1.6 -3.8 -2.5 -15 0 30
                b crystal:moon! -0.5 -4 -0.5 1 4 1
                pp horn2 horn 0 -3.5 0 0 0 -55
                b crystal:moon! -0.5 -3 -0.5 1 3 1
                pp leg0 root 1.6 19.5 -3
                b fur:hare -1 0 -1 2 5 2
                pp leg1 root 2.4 18 4 -10
                b fur:hare -1.5 -2 -2.5 3 5 5
                pp foot leg1 0 3 1 10
                b fur:hare -1 1 -5 2 2 6
                p tail body 0 -1 5
                b wool:snow -1.5 -1.5 0 3 3 3
                """);

        EGGS.put("lunar_owl", new int[] {0x6F7198, 0xF2D675});
        SHAPES.put("lunar_owl", """
                p body root 0 17.5 0
                b feather:owl+belly=pearl -3.5 -5 -3 7 10 6
                e n 1 3 5 6 D9E3F8
                e n 2 4 1 1 7A88B8
                e n 4 5 1 1 7A88B8
                e n 2 7 1 1 7A88B8
                p head body 0 -5 0
                b feather:owl -4 -6 -3.5 8 6 7
                e n 0 1 8 5 D9E3F8
                e n 1 2 2 2 F2D675!
                e n 5 2 2 2 F2D675!
                e n 2 2 1 1 15121F
                e n 5 2 1 1 15121F
                b horn:gold -0.5 -3 -4.5 1 2 1
                pp tuft head 3 -6 -1 0 0 25
                b feather:owl -1 -3 -0.5 2 3 1
                p mark head 0 -6 -3.6
                b crystal:moon! -1 0 0 2 1 0
                pp wing body 3.5 -4 0
                b plume:owl 0 0 -1 9 0 7
                b feather:owl 0 -0.5 -1.5 9 1 2
                p tail body 0 4 2.5 -35
                b plume:owl -2.5 0 0 5 0 6
                pp leg root 1.6 22 0
                b horn:gold -0.5 0 -0.5 1 2 1
                b horn:gold -1 1.9 -1.5 2 0 3
                """);

        EGGS.put("frost_mammoth", new int[] {0x68432D, 0xCDF3FF});
        SHAPES.put("frost_mammoth", """
                p body root 0 0 0
                b fur:mammoth -11 -11 -15 22 20 30
                b fur:mammoth -8 -14 -13 16 4 14
                b fringe:mammoth -11.2 9 -15 0 6 30
                b fringe:mammoth 11.2 9 -15 0 6 30
                b fringe:mammoth -11 9 -15.1 22 6 0
                b fringe:mammoth -11 9 15.1 22 6 0
                p head body 0 -6 -14
                b fur:mammoth -7 -8 -11 14 15 12
                e x 3 7 1 2 140C0A
                e x 3 7 1 1 CDF3FF
                b fur:mammoth -5 -12 -9 10 5 9
                pp ear head 7 -4 -4 0 -25 10
                b fur:mammoth 0 -3 -0.5 7 9 1
                p trunk head 0 3 -10 -8
                b skin:mammoth -2.5 -2.5 -3 5 9 5
                p trunk2 trunk 0 6 -0.5 -12
                b skin:mammoth -2 0 -2 4 8 4
                p trunk3 trunk2 0 7.5 0 -30
                b skin:mammoth -1.5 0 -1.5 3 7 3
                pp tusk head 4.5 5 -9.5 -25 -14 0
                b horn:bone -1.5 -1 -8 3 3 9
                pp tusk2 tusk 0 0.5 -7.5 -40 14 0
                b horn:bone -1 -1 -9 2 2 9
                pp leg0 root 7 8 -10
                b fur:mammoth+tip=dark -3.5 -2 -3.5 7 18 7
                e n 1 17 1 1 E6D7B2
                e n 3 17 1 1 E6D7B2
                e n 5 17 1 1 E6D7B2
                pp leg1 root 7 8 10
                b fur:mammoth+tip=dark -3.5 -2 -3.5 7 18 7
                p tail body 0 -6 15 15
                b fur:mammoth -1 0 0 2 10 2
                pp frost body 7 -11.5 -6 0 20 0
                b wool:snow -3 -0.5 -4 6 1 8
                p saddle body 0 -14 -5
                b leather:cloth -11.5 2.5 -7 23 9 18 0.1
                b leather:leather -6 -2 -7 12 3 18
                b leather:leather -6 -5 10 12 4 2
                pp chest body 11.5 -6 8
                b wood:wood 0 0 -5 5 8 10
                e l 4 2 2 2 F2D675
                e r 4 2 2 2 F2D675
                """);

        EGGS.put("penguin", new int[] {0x3C4463, 0xFFFFFF});
        SHAPES.put("penguin", """
                p body root 0 16.5 0
                b fur:ink -4 -6 -3.5 8 12 7
                e n 1 2 6 9 F6F9FC
                e n 2 1 4 1 F2D675
                p head body 0 -6 0
                b fur:ink -3 -5 -3 6 5 6
                e n 1 2 4 3 F6F9FC
                e x 2 2 1 1 FFFFFF
                e x 3 2 2 2 F2D675
                b horn:fox -1 -2.5 -5 2 1 2
                pp wing body 4 -5 0 0 0 -8
                b fur:ink 0 0 -2 1 9 4
                pp leg root 2 22 0
                b horn:fox -1.5 1 -3.5 3 1 5
                p tail body 0 4 3 -30
                b fur:ink -1.5 0 0 3 1 3
                p scarf body 0 -5.5 0
                b leather:rose -3.5 -0.5 -3.5 7 2 7 0.6
                b leather:rose 1.5 1 3 2 6 1
                """);

        EGGS.put("cloud_sheep", new int[] {0xF6F3FA, 0xF7CDB2});
        SHAPES.put("cloud_sheep", """
                p body root 0 13 0
                b skin:peach -4 -4 -7 8 8 14
                p wool body 0 0 0
                b wool:cloud -6 -7 -8 12 11 15
                pp puff wool 5 -1 -3
                b wool:cloud -1 -4 -4 5 8 9
                pp puff2 wool 4 -3 5
                b wool:cloud -3 -3 -3 6 7 6
                p puff3 wool 0 -6 -2
                b wool:cloud -4 -4 -4 8 5 9
                p head body 0 -2 -7
                b skin:peach -3 -4 -6 6 6 7
                e n 0 2 1 2 2A1C24
                e n 5 2 1 2 2A1C24
                e n 2 4 2 1 AE786A
                p cap head 0 -4 -2
                b wool:cloud -3.5 -2 -3.5 7 3 6
                pp ear head 3 -2 -1 0 0 25
                b skin:peach 0 -0.5 -1 4 1 2
                pp curl head 3 -3 -3
                b horn:gold 0 -1 -1.5 2 4 4
                pp leg0 root 2.5 17 -4
                b skin:peach -1 0 -1 2 6 2
                pp leg1 root 2.5 17 4
                b skin:peach -1 0 -1 2 6 2
                p tail body 0 -2 7
                b wool:cloud -2 -2 0 4 4 4
                """);

        EGGS.put("sky_whale", new int[] {0x5479B4, 0xEDEBE0});
        SHAPES.put("sky_whale", """
                p body root 0 10 0
                b skin:whale+belly=pale+star -13 -10 -22 26 20 40
                b skin:whale+star -10 -12 -16 20 3 28
                p head body 0 -1 -21
                b skin:whale+star -11 -8 -13 22 12 14
                e x 3 7 2 2 141B30
                e x 3 7 1 1 FFFFFF
                p jaw head 0 4 0
                b skin:pale -10.5 0 -12.5 21 6 13
                e n 1 1 1 5 A5A8AE
                e n 4 1 1 5 A5A8AE
                e n 7 1 1 5 A5A8AE
                e n 10 1 1 5 A5A8AE
                e n 13 1 1 5 A5A8AE
                e n 16 1 1 5 A5A8AE
                e n 19 1 1 5 A5A8AE
                pp wing body 12 5 -11 0 -15 12
                b skin:whale+belly=pale 0 -1.5 -4 14 3 9
                pp tip wing 14 0 0 0 -15 0
                b skin:whale+belly=pale 0 -1 -3 12 2 7
                p tail body 0 -2 17
                b skin:whale+belly=pale+star -8 -6 0 16 13 15
                p tail2 tail 0 -1 14
                b skin:whale+belly=pale -4.5 -3.5 0 9 8 13
                pp fluke tail2 2 0 11 0 -25 0
                b skin:whale 0 -1 0 16 2 8
                p fin body 0 -11 13 -20
                b skin:whale -1.5 -6 -3 3 7 8
                pp moss body 8 -11 -8
                b wool:cloud -3 -2 -4 6 3 8
                p spout head 0 -8 -4
                b skin:whale -2 -1 -2 4 1 4
                e u 1 1 2 2 0F1830
                p saddle body 0 -12 -4
                b wood:wood -9 -1 -10 18 2 24
                b wood:wood -9 -5 -10 1 4 24
                b wood:wood 8 -5 -10 1 4 24
                b wood:wood -9 -5 13 18 4 1
                b leather:cloth -7 -2 -6 14 1 4
                b leather:cloth -7 -2 2 14 1 4
                b crystal:gold! -9.5 -8 -10.5 2 3 2
                b crystal:gold! 7.5 -8 -10.5 2 3 2
                """);

        EGGS.put("bounce_toad", new int[] {0x6A8134, 0xCF4F74});
        SHAPES.put("bounce_toad", """
                p body root 0 15 0 -8
                b skin:toad+belly=cream+spot=moss -9 -5 -9 18 11 18
                p head body 0 -2 -8 8
                b skin:toad+belly=cream+spot=moss -8 -4 -8 16 9 9
                e n 1 4 14 1 2E3C1D
                pp eye head 5 -4 -3
                b skin:toad -2.5 -4 -2.5 5 4 5
                e x 0 1 4 2 F2D675!
                e x 1 1 2 2 15120F
                e n 1 1 3 2 F2D675!
                e n 2 1 1 2 15120F
                p sac head 0 4 -4
                b skin:cream -5 -1 -3 10 4 6
                pp leg0 root 7.5 17 -7 0 -20 0
                b skin:toad -2 -1 -2 4 7 4
                pp hand leg0 0 6 0
                b skin:toad -2.5 0 -5 5 1 6
                pp leg1 root 8.5 16 6 0 -15 0
                b skin:toad+spot=moss -2 -4 -6 6 8 10
                pp shin leg1 2 4 3
                b skin:toad -2 -1 -9 4 3 10
                pp foot shin 0 2 -7
                b skin:toad -3 1 -6 6 1 8
                p cap0 body -5 -5 3 0 0 -12
                b skin:cream -1 -4 -1 2 4 2
                b cap:rose -4 -7 -4 8 3 8
                p cap1 body 5 -5 5 0 0 14
                b skin:cream -1 -3 -1 2 3 2
                b cap:rose -3 -5 -3 6 2 6
                p cap2 body -1 -5 7 -10
                b skin:cream -0.5 -3 -0.5 1 3 1
                b cap:glow! -2 -4 -2 4 2 4
                p saddle body 0 -5 -2
                b leather:leather -7 -1 -4 14 2 8
                b leather:leather -9.5 0 -2 19 9 3
                b leather:leather -4 -3 2 8 2 2
                """);

        EGGS.put("glimmerfly", new int[] {0x1F877F, 0xE8FFF8});
        SHAPES.put("glimmerfly", """
                p body root 0 20 0
                b skin:ash -1 -1 -2 2 2 3
                p glow body 0 0 1 -15
                b crystal:glow! -1.5 -1.5 0 3 3 5
                p head body 0 0 -2
                b skin:ash -1 -1 -2 2 2 2
                e x 0 0 1 1 9CF7E4!
                pp horn head 0.6 -1 -1.5 25 0 20
                b skin:ash -0.5 -3 0 1 3 0
                pp wing body 0.8 -1 -1
                b film:glow 0 0 -3 7 0 4
                pp tip body 0.8 -0.8 0.5
                b film:glow 0 0 -1 5 0 4
                """);
    }

    // ================================================================== dragons
    /** Measures of a dragon: body, neck, head, snout, legs, wings, tail. */
    record Dragon(int bw, int bh, int bl, int nw, int nl, int hw, int hh, int hl, int sw, int sh, int sl, int lw, int thigh, int shin, int arm, int hand, int chord, int tw, int tl) {}

    static String dragon(Dragon d, String skin, String belly, String wing, String bone, String claw, String eye, String extra) {
        double hip = 24 - d.thigh - d.shin, mid = hip - d.bh / 2.0 + 3, front = d.bl / 2.0 - 3.5;
        StringBuilder s = new StringBuilder();
        s.append(String.format(Locale.ROOT, "p body root 0 %s 0\nb %s+belly=%s %s %s %s %d %d %d\na\n", mid, skin, belly, -d.bw / 2.0, -d.bh / 2.0, -d.bl / 2.0, d.bw, d.bh, d.bl));
        s.append(String.format(Locale.ROOT, "b %s+belly=%s %s %s %s %d %d %d 0.3\na\n", skin, belly, -d.bw / 2.0 - 1, -d.bh / 2.0 - 1, -d.bl / 2.0, d.bw + 2, d.bh + 1, d.bl / 2 - 1)); // shoulders
        s.append(String.format(Locale.ROOT, "p neck body 0 %s %s\nb %s+belly=%s %s %s %d %d %d %d\na\n", -d.bh / 2.0 + 2.5, -d.bl / 2.0 + 1, skin, belly, -d.nw / 2.0 - 0.5, -d.nw / 2.0 - 0.5, -d.nl, d.nw + 1, d.nw + 1, d.nl + 1));
        s.append(String.format(Locale.ROOT, "p neck2 neck 0 0 %d\nb %s+belly=%s %s %s %d %d %d %d\na\n", -d.nl + 1, skin, belly, -d.nw / 2.0, -d.nw / 2.0, -d.nl, d.nw, d.nw, d.nl + 1));
        s.append(String.format(Locale.ROOT, "p head neck2 0 0 %d\nb %s+belly=%s %s %d %d %d %d %d\ne x 1 %d 3 2 %s!\ne x 1 %d 1 2 0C0A10\na\n", -d.nl + 1, skin, belly, -d.hw / 2.0, -d.hh + 2, -d.hl + 1, d.hw, d.hh, d.hl, d.hh / 2 - 1, eye, d.hh / 2 - 1));
        s.append(String.format(Locale.ROOT, "b %s %s %s %d %d %d %d\ne n 0 0 1 1 100C12\ne n %d 0 1 1 100C12\n", skin, -d.sw / 2.0, -d.sh + 2.0, -d.hl - d.sl + 1, d.sw, d.sh, d.sl + 1, d.sw - 1));
        for (int i = 0; i < 2; i++) s.append(String.format(Locale.ROOT, "b horn:bone %s 1.5 %s 1 2 1\n", i == 0 ? -d.sw / 2.0 + 0.1 : d.sw / 2.0 - 1.1, -d.hl - d.sl + 1.5)); // fangs
        s.append(String.format(Locale.ROOT, "p jaw head 0 2 %s\nb %s %s 0 %d %d 2 %d\n", -d.hl + 2.0, "skin:" + belly, -d.sw / 2.0, -d.sl - 1, d.sw, d.sl + 2));
        s.append(String.format(Locale.ROOT, "p tail body 0 %s %s\nb %s+belly=%s %s %s 0 %d %d %d\n", -d.bh / 2.0 + 3, d.bl / 2.0 - 1, skin, belly, -d.tw / 2.0, -d.tw / 2.0, d.tw, d.tw, d.tl));
        s.append(String.format(Locale.ROOT, "p tail2 tail 0 0 %s\nb %s+belly=%s %s %s 0 %d %d %d\n", d.tl - 0.5, skin, belly, -d.tw / 2.0 + 1, -d.tw / 2.0 + 1, d.tw - 2, d.tw - 2, d.tl));
        s.append(String.format(Locale.ROOT, "p tail3 tail2 0 0 %s\nb %s %s %s 0 %d %d %d\n", d.tl - 0.5, skin, -d.tw / 2.0 + 1.5, -d.tw / 2.0 + 1.5, Math.max(1, d.tw - 3), Math.max(1, d.tw - 3), d.tl));
        for (int i = 0; i < 2; i++) {
            int thick = d.lw + i;
            s.append(String.format(Locale.ROOT, "pp leg%d root %s %s %s\nb %s %s -3 %s %d %d %d\n", i, d.bw / 2.0, hip, i == 0 ? -front : front, skin, -thick / 2.0, -thick / 2.0 - 0.5, thick, d.thigh + 3, thick + 1));
            s.append(String.format(Locale.ROOT, "pp shin%d leg%d 0 %d 0\nb %s %s 0 %s %d %d %d\nb %s %s %d %s %d 2 %d\n", i, i, d.thigh - 1, skin, -d.lw / 2.0 + 0.5, -d.lw / 2.0 + 0.5, d.lw - 1, d.shin, d.lw - 1, skin, -d.lw / 2.0, d.shin - 1, -d.lw / 2.0 - 2, d.lw, d.lw + 2));
            s.append(String.format(Locale.ROOT, "b horn:%s %s %d %s 1 1 2\nb horn:%s %s %d %s 1 1 2\n", claw, -d.lw / 2.0, d.shin, -d.lw / 2.0 - 3.5, claw, d.lw / 2.0 - 1, d.shin, -d.lw / 2.0 - 3.5));
        }
        s.append(String.format(Locale.ROOT, "pp wing body %s %s %s\nb %s 0 -1.5 -1.5 %d 3 3\nb %s 0 0 1 %d 0 %d\n", d.bw / 2.0 - 0.5, -d.bh / 2.0 + 1, -d.bl / 4.0 - 1, skin, d.arm, wing, d.arm, d.chord));
        s.append(String.format(Locale.ROOT, "pp tip wing %d 0 0\nb %s 0 -1 -1 %d 2 2\nb %s 0 0 0.5 %d 0 %d\nb horn:%s -1 -1 -4 1 1 3\n", d.arm, skin, d.hand, wing, d.hand, d.chord, claw));
        s.append(String.format(Locale.ROOT, "p saddle body 0 %s 0.5\nb leather:leather %s -0.5 -4 %d %d 8 0.35\nb leather:leather -3 -2.5 -5 6 2 2\nb leather:leather -3 -4 3 6 4 2\nb leather:cloth -2.5 -1.8 -3 5 1 6\nb crystal:gold! -0.5 -4 -4.6 1 2 1\n", -d.bh / 2.0 - 1, -d.bw / 2.0 - 0.5, d.bw + 1, d.bh - 3));
        return s + extra;
    }

    static {
        // ---- Overworld: broad and mossy, antlers with leaves, a crest of leaves
        EGGS.put("verdant_dragon", new int[] {0x567A35, 0xC2E072});
        SHAPES.put("verdant_dragon", dragon(new Dragon(13, 12, 22, 6, 8, 8, 7, 8, 6, 4, 6, 5, 6, 6, 15, 14, 18, 7, 11), "scale:verdant", "cream", "leafy:leaf", "wood", "wood", "FFE9A0", """
                pp antler head 2.5 -4.5 -2 -25 0 25
                b wood:wood -1 -8 -1 2 8 2
                b leaf:leaf -2.5 -11 -2.5 5 4 5
                pp antler2 antler 0 -4 0 0 0 55
                b wood:wood -0.5 -7 -0.5 1 7 1
                b leaf:leaf -1.5 -9 -1.5 3 3 3
                p crest0 body 0 -7 -8
                b leafy:leaf 0 -7 -3 0 7 7
                p crest1 body 0 -6 7
                b leafy:leaf 0 -6 -3 0 6 7
                p crest2 neck 0 -3.5 -4
                b leafy:leaf 0 -5 -3 0 5 6
                p crest3 neck2 0 -3 -4
                b leafy:leaf 0 -4 -3 0 4 6
                p crest4 tail 0 -3.5 5
                b leafy:leaf 0 -5 -3 0 5 7
                pp moss body 5 -7.2 -5
                b moss:moss -3 -1 -4 6 2 7
                p bloom body 5 -8.5 -6 0 45 0
                b flower:rose -2 -4 0 5 5 0
                b flower:rose 0 -4 -2 0 5 5
                p end tail3 0 0 9
                b leafy:leaf -5 0 0 10 0 11
                b leafy:leaf 0 -5 0 0 10 11
                """));

        // ---- Nether: heavy, bull horns, spikes, cracks full of fire, a mace for a tail
        EGGS.put("ember_dragon", new int[] {0x551F1E, 0xF5701E});
        SHAPES.put("ember_dragon", dragon(new Dragon(14, 12, 20, 7, 7, 9, 7, 8, 7, 5, 6, 6, 6, 6, 17, 17, 21, 7, 10), "scale:ember+crack=fire", "fire", "membrane:fire", "bone", "bone", "FFF6BC", """
                pp horn head 4 -3 -2 0 15 -12
                b horn:slag -1 -1.5 -1.5 6 3 3
                pp horn2 horn 5 0 0 -20 0 0
                b horn:bone -1.5 -7 -1 2 7 2
                p spike0 body 0 -7 -8 -25
                b horn:slag -1 -6 -1 2 6 3
                p spike1 body 0 -7 -3 -25
                b horn:slag -1 -5 -1 2 5 3
                p spike2 body 0 -6 5 -25
                b horn:slag -1 -5 -1 2 5 3
                p spike3 neck 0 -4 -3 -25
                b horn:slag -1 -4 -1 2 4 2
                p spike4 neck2 0 -3.5 -3 -25
                b horn:slag -1 -3 -1 2 3 2
                p spike5 tail 0 -3.5 4 -25
                b horn:slag -1 -4 -1 2 4 2
                p end tail3 0 0 8
                b rock:slag+crack=fire -3.5 -3.5 0 7 7 7
                b horn:bone -1 -7 2 2 14 2
                b horn:bone -7 -1 2 14 2 2
                """));

        // ---- End: slender, four wings of night, shards that circle around it
        EGGS.put("astral_dragon", new int[] {0x251E54, 0xF1E2FF});
        SHAPES.put("astral_dragon", dragon(new Dragon(10, 9, 24, 4, 11, 6, 6, 8, 4, 3, 7, 4, 7, 7, 16, 15, 14, 5, 14), "skin:night+star", "violet", "film:violet", "violet", "violet", "F1E2FF", """
                pp horn head 2 -3.5 0 -60 0 12
                b crystal:violet! -1 -9 -1 2 9 2
                pp wing2 body 4.5 -3 6
                b skin:night 0 -1 -1 12 2 2
                b film:violet 0 0 1 12 0 11
                pp tip2 wing2 12 0 0
                b skin:night 0 -0.5 -0.5 9 1 1
                b film:violet 0 0 0.5 9 0 10
                p shard0 body 0 -5 -7 -20 0 8
                b crystal:violet! -1.5 -6 -1.5 3 7 3
                p shard1 body 0 -4.5 2 -25 0 -8
                b crystal:violet! -1.5 -5 -1.5 3 6 3
                p shard2 body 0 -4.5 9 -30 0 6
                b crystal:violet! -1 -4 -1 2 5 2
                p orbit body 0 -2 -11
                b crystal:violet! -13 -1 -1 2 3 2
                b crystal:violet! 11 -1 -1 2 3 2
                b crystal:violet! -1 -14 -1 2 3 2
                b crystal:violet! -1 11 -1 2 3 2
                p end tail3 0 0 13
                b crystal:violet! -2.5 -2.5 0 5 5 9
                b crystal:violet! -4 -1 2 8 2 4
                """));

        // ---- Moonlit Realm: silver, feathered wings, a mane, horns like a crescent moon
        EGGS.put("lunar_dragon", new int[] {0xABB9DE, 0xFFFFFF});
        SHAPES.put("lunar_dragon", dragon(new Dragon(10, 10, 20, 5, 10, 6, 6, 7, 4, 3, 6, 4, 7, 7, 15, 18, 17, 5, 11), "fur:pearl", "snow", "plume:pearl", "moon", "moon", "A6BEFF", """
                pp horn head 1.5 -4 -2 -10 0 50
                b crystal:moon! -1 -6 -1 2 6 2
                pp horn2 horn 0 -5.5 0 0 0 -75
                b crystal:moon! -1 -7 -1 2 7 2
                pp ear head 3 -2.5 0 -40 0 60
                b plume:pearl -2 -9 0 4 9 0
                p mane0 neck 0 -3 0
                b fringeup:snow 0 -7 -10 0 8 11
                p mane1 neck2 0 -2.5 0
                b fringeup:snow 0 -6 -10 0 7 11
                p mane2 body 0 -6 -3
                b fringeup:snow 0 -5 -7 0 6 14
                pp plume0 leg1 2 4 1 0 -30 0
                b plume:pearl 0 -1 0 0 5 7
                p end tail3 0 0 6
                b plume:pearl -6 0 0 12 0 17
                b plume:pearl 0 -6 0 0 12 17
                p sigil head 0 -4.2 -5
                b crystal:moon! -1 0 -1 2 1 2
                """));

        // ---- Frozen Underworld: short and stout, a collar of fur, a crown of ice, tusks
        EGGS.put("rime_dragon", new int[] {0x88BFDF, 0xFFFFFF});
        SHAPES.put("rime_dragon", dragon(new Dragon(15, 13, 19, 7, 6, 9, 8, 8, 7, 5, 5, 6, 5, 6, 14, 13, 17, 8, 9), "scale:rime", "snow", "membrane:ice", "ice", "ink", "8AD8F5", """
                p collar neck 0 0 0
                b wool:snow -6 -5.5 -4 12 12 7
                p beard head 0 2 -3
                b fringe:snow -3 1.5 -2 6 5 0
                b fringe:snow -3 1.5 0 6 6 0
                p crown0 head 0 -5.5 -3 -10
                b crystal:ice! -1.5 -7 -1.5 3 8 3
                pp crown1 head 3 -5 -2.5 -15 0 22
                b crystal:ice! -1 -6 -1 2 7 2
                pp crown2 head 4.5 -3 -1 -20 0 50
                b crystal:ice! -1 -5 -1 2 6 2
                pp tusk head 3.5 1 -9 -30 -10 0
                b horn:bone -0.5 -0.5 -6 2 2 7
                p ice0 body 0 -7 -5 -20 0 10
                b crystal:ice! -2 -7 -2 4 8 4
                pp ice1 body 4 -6.5 0 -15 0 30
                b crystal:ice! -1.5 -6 -1.5 3 7 3
                p ice2 body 0 -6 6 -30 0 -8
                b crystal:ice! -1.5 -6 -1.5 3 7 3
                pp fur0 leg0 0 2 0
                b fringe:snow -3.2 0 -3.6 7 5 0
                p end tail3 0 0 6
                b crystal:ice! -4 -4 0 8 8 7
                b crystal:ice! -1.5 -7 2 3 14 3
                """));

        // ---- Sky Islands: long and narrow, whiskers, a horn on the nose, lightning for a tail
        EGGS.put("storm_dragon", new int[] {0x3D467C, 0xF2D675});
        SHAPES.put("storm_dragon", dragon(new Dragon(9, 9, 26, 5, 10, 6, 6, 9, 5, 4, 7, 4, 5, 6, 19, 22, 13, 6, 14), "scale:storm", "gold", "membrane:storm", "gold", "gold", "FFF6C9", """
                p nose head 0 -2 -12 -35
                b crystal:gold! -1 -7 -1 2 7 2
                pp horn head 2 -3.5 0 -70 0 10
                b horn:gold -1 -10 -1 2 10 2
                pp fin head 3 -1 0 0 -35 0
                b membrane:storm 0 -4 0 0 8 8
                pp whisker head 2.5 0 -14 0 -40 0
                b horn:gold 0 -0.5 0 1 1 9
                pp whisker2 whisker 0.5 0 8.5 -10 25 0
                b crystal:gold! -0.5 -0.5 0 1 1 9
                p sail0 body 0 -5.5 -11
                b bolt:gold! 0 -6 0 0 7 11
                p sail1 body 0 -4.5 1
                b bolt:gold! 0 -6 0 0 7 11
                p sail2 tail 0 -3 1
                b bolt:gold! 0 -5 0 0 6 11
                p sail3 neck 0 -3 -9
                b bolt:gold! 0 -4 0 0 5 9
                p end tail3 0 0 12
                b bolt:gold! 0 -6 0 0 12 14
                b bolt:gold! -6 0 0 12 0 14
                """));

        // ---- Fungal Forest: a wide head like a toad, mushrooms growing on it, wings like petals
        EGGS.put("spore_dragon", new int[] {0x4D736B, 0xF5839F});
        SHAPES.put("spore_dragon", dragon(new Dragon(13, 11, 19, 6, 6, 11, 7, 8, 9, 4, 5, 5, 5, 5, 13, 12, 17, 6, 10), "skin:spore+spot=glow", "cream", "petal:rose", "cream", "cream", "E8FFF8", """
                p cap head 0 -5 -3 -8
                b cap:rose -7 -4 -7 14 4 13
                b cap:rose -5 -6 -5 10 2 9
                pp frill head 5 -1 0 0 -40 0
                b petal:rose 0 -4 0 0 8 8
                p shroom0 body -3 -6 -5 0 0 -14
                b skin:cream -1.5 -6 -1.5 3 7 3
                b cap:rose -4.5 -9 -4.5 9 4 9
                p shroom1 body 4 -6 1 -10 0 18
                b skin:cream -1 -4 -1 2 5 2
                b cap:glow! -3 -6 -3 6 3 6
                p shroom2 body -2 -5.5 6 -18 0 -6
                b skin:cream -1 -3 -1 2 4 2
                b cap:rose -3 -5 -3 6 3 6
                p shroom3 tail 1 -3 5 -10 0 12
                b skin:cream -0.5 -3 -0.5 1 3 1
                b cap:glow! -2 -5 -2 4 2 4
                pp vine jaw 3 1.5 -3
                b fringe:moss -1.5 0 0 3 6 0
                p end tail3 0 0 8 0 0 0
                b skin:cream -1 -1 0 2 2 3
                b cap:rose -5 -5 2 10 10 5
                """));

        // the egg, painted for each dragon
        for (String[] e : new String[][] {{"verdant", "scale:verdant", "moss:moss"}, {"ember", "rock:slag+crack=fire", "scale:ember"}, {"astral", "skin:night+star", "crystal:violet!"}, {"lunar", "skin:pearl", "crystal:moon!"},
                {"rime", "scale:rime", "crystal:ice!"}, {"storm", "scale:storm", "bolt:gold!"}, {"spore", "skin:spore+spot=glow", "cap:rose"}}) {
            boolean plane = e[2].startsWith("bolt");
            SHAPES.put(e[0] + "_egg", "p body root 0 24 0\nb " + e[1] + " -4 -10 -4 8 9 8\nb " + e[1] + " -3 -12 -3 6 2 6\nb " + e[1] + " -3 -1 -3 6 1 6\nb " + e[1] + " -5 -8 -3 10 5 6\nb " + e[1] + " -3 -8 -5 6 5 10\n"
                    + (plane ? "p deco body 0 -12 0\nb bolt:gold! 0 -3 -4 0 5 8\nb bolt:gold! -4 -3 0 8 5 0\n" : "p deco body 1 -11 1 0 25 12\nb " + e[2] + " -2.5 -2 -2.5 5 3 5\n"));
        }
    }

    // ================================================================== reading and packing
    static class Box {
        String style, part;
        double x, y, z, grow;
        int w, h, d, u, v;
        boolean armor;
        final List<String[]> paint = new ArrayList<>();

        int wide() { return 2 * (w + d); }
        int high() { return d + h; }
    }

    record Part(String name, String parent, double[] at) {}

    static void beast(String name, String shape) throws Exception {
        List<Part> parts = new ArrayList<>();
        List<Box> boxes = new ArrayList<>();
        Set<String> pairs = new HashSet<>();
        String[] lines = shape.strip().split("\n");
        for (int i = 0; i < lines.length; ) {
            String[] t = lines[i].trim().split("\\s+");
            boolean pair = t[0].equals("pp");
            if (!pair && !t[0].equals("p")) throw new IllegalStateException(name + ": " + lines[i]);
            if (pair) pairs.add(t[1]);
            int to = i + 1;
            while (to < lines.length && !lines[to].trim().startsWith("p")) to++;
            for (int side = 0; side < (pair ? 2 : 1); side++) {
                boolean mirror = side == 1;
                String own = pair ? t[1] + (mirror ? "_r" : "_l") : t[1], parent = pairs.contains(t[2]) ? t[2] + (mirror ? "_r" : "_l") : t[2];
                double[] at = new double[6];
                for (int k = 3; k < t.length; k++) at[k - 3] = Double.parseDouble(t[k]);
                if (mirror) for (int k : new int[] {0, 4, 5}) at[k] = -at[k];
                parts.add(new Part(own, parent, at));
                Box last = null;
                for (int k = i + 1; k < to; k++) {
                    String[] b = lines[k].trim().split("\\s+");
                    switch (b[0]) {
                        case "b" -> {
                            last = new Box();
                            last.part = own;
                            last.style = b[1];
                            last.w = Integer.parseInt(b[5]);
                            last.h = Integer.parseInt(b[6]);
                            last.d = Integer.parseInt(b[7]);
                            last.x = mirror ? -Double.parseDouble(b[2]) - last.w : Double.parseDouble(b[2]);
                            last.y = Double.parseDouble(b[3]);
                            last.z = Double.parseDouble(b[4]);
                            last.grow = b.length > 8 ? Double.parseDouble(b[8]) : 0;
                            boxes.add(last);
                        }
                        case "e" -> {
                            String[] c = b.clone();
                            if (mirror) c[1] = c[1].equals("l") ? "r" : c[1].equals("r") ? "l" : c[1];
                            last.paint.add(c);
                        }
                        case "a" -> last.armor = true;
                        default -> throw new IllegalStateException(name + ": " + lines[k]);
                    }
                }
            }
            i = to;
        }
        for (Part p : parts) if (!p.parent.equals("root") && parts.stream().noneMatch(q -> q.name.equals(p.parent))) throw new IllegalStateException(name + ": no part " + p.parent);
        int[] size = pack(boxes);
        StringBuilder s = new StringBuilder("size " + size[0] + " " + size[1] + "\n");
        for (Part p : parts) {
            s.append("part ").append(p.name).append(' ').append(p.parent);
            for (double a : p.at) s.append(' ').append(short_(a));
            s.append('\n');
            for (Box b : boxes) if (b.part.equals(p.name)) s.append("box ").append(b.u).append(' ').append(b.v).append(' ').append(short_(b.x)).append(' ').append(short_(b.y)).append(' ').append(short_(b.z)).append(' ').append(b.w).append(' ').append(b.h).append(' ').append(b.d).append(' ').append(short_(b.grow)).append('\n');
        }
        Path file = out.resolve("assets/veilrealms/beasts/" + name + ".txt");
        Files.createDirectories(file.getParent());
        Files.writeString(file, s);

        BufferedImage skin = img(size[0], size[1]), glow = img(size[0], size[1]), armor = img(size[0], size[1]);
        long seed = name.hashCode();
        boolean plated = false;
        for (Box b : boxes) {
            paint(b, skin, glow, seed++);
            if (b.armor) {
                plate(b, armor, seed);
                plated = true;
            }
        }
        save(skin, "entity/beast/" + name);
        save(glow, "entity/beast/" + name + "_glow");
        if (plated) save(armor, "entity/beast/" + name + "_armor");
    }

    static String short_(double a) { return a == Math.rint(a) ? String.valueOf((long) a) : String.valueOf(Math.round(a * 1000) / 1000.0); }

    /** Rows of boxes, the highest first, on the smallest sheet that holds them. */
    static int[] pack(List<Box> boxes) {
        List<Box> order = new ArrayList<>(boxes);
        order.sort(Comparator.comparingInt((Box b) -> -b.high()).thenComparingInt(b -> -b.wide()));
        for (int[] s : new int[][] {{32, 32}, {64, 32}, {64, 64}, {128, 64}, {128, 128}, {256, 128}, {256, 256}, {512, 256}}) if (fits(order, s[0], s[1])) return s;
        throw new IllegalStateException("too many boxes");
    }

    static boolean fits(List<Box> order, int w, int h) {
        List<int[]> rows = new ArrayList<>(); // y, height, used
        int next = 0;
        for (Box b : order) {
            if (b.wide() > w) return false;
            int[] row = null;
            for (int[] r : rows) if (r[1] >= b.high() && r[2] + b.wide() <= w) { row = r; break; }
            if (row == null) {
                if (next + b.high() > h) return false;
                rows.add(row = new int[] {next, b.high(), 0});
                next += b.high();
            }
            b.u = row[2];
            b.v = row[0];
            row[2] += b.wide();
        }
        return true;
    }

    // ================================================================== painting
    static final int TOP = 0, BOTTOM = 1, RIGHT = 2, FRONT = 3, LEFT = 4, BACK = 5;

    static int[] face(Box b, int face) {
        return switch (face) {
            case TOP -> new int[] {b.u + b.d, b.v, b.w, b.d};
            case BOTTOM -> new int[] {b.u + b.d + b.w, b.v, b.w, b.d};
            case RIGHT -> new int[] {b.u, b.v + b.d, b.d, b.h};
            case FRONT -> new int[] {b.u + b.d, b.v + b.d, b.w, b.h};
            case LEFT -> new int[] {b.u + b.d + b.w, b.v + b.d, b.d, b.h};
            default -> new int[] {b.u + 2 * b.d + b.w, b.v + b.d, b.w, b.h};
        };
    }

    static void paint(Box b, BufferedImage skin, BufferedImage glow, long seed) {
        String style = b.style;
        boolean shines = style.endsWith("!");
        if (shines) style = style.substring(0, style.length() - 1);
        String[] extras = style.split("\\+");
        String[] base = extras[0].split(":");
        int[] ramp = R.get(base[1]);
        if (ramp == null) throw new IllegalStateException("no ramp " + base[1]);
        Map<String, int[]> more = new HashMap<>();
        for (int i = 1; i < extras.length; i++) {
            String[] e = extras[i].split("=");
            more.put(e[0], e.length > 1 ? java.util.Objects.requireNonNull(R.get(e[1]), extras[i]) : ramp);
        }
        for (int f = 0; f < 6; f++) {
            int[] a = face(b, f);
            for (int y = 0; y < a[3]; y++) for (int x = 0; x < a[2]; x++) {
                int out = f == RIGHT ? a[2] - 1 - x : x; // counted from the front on both sides
                boolean mirrored = b.x + b.w <= 0.01 && (f == TOP || f == BOTTOM) || f == RIGHT;
                int c = color(base[0], ramp, f, mirrored ? a[2] - 1 - x : x, y, a[2], a[3], seed, b);
                if (c == -1) continue;
                double low = f == BOTTOM ? 1 : f == TOP ? 0 : (y + 0.5) / a[3];
                int[] belly = more.get("belly"), tip = more.get("tip"), spot = more.get("spot"), crack = more.get("crack");
                if (belly != null && low > 0.72 + 0.1 * noise(seed + 3, x, y, 2) && b.d > 0) c = shade(belly, f, y, a[3], noise(seed, x, y, 2) * 0.3 - 0.1);
                if (tip != null && low > 0.72) c = shade(tip, f, y, a[3], noise(seed, x, y, 2) * 0.3 - 0.1);
                if (spot != null && low < 0.75 && noise(seed + 5, out, y + f * 9, 3) > 0.72) c = shade(spot, f, y, a[3], 0.1);
                put(skin, a[0] + x, a[1] + y, c);
                if (shines) put(glow, a[0] + x, a[1] + y, mix(c, 0, 0.12));
                if (crack != null && low < 0.8) {
                    double n = Math.abs(noise(seed + 7, out + f * 17, y, 5) - 0.5);
                    if (n < 0.045) {
                        int hot = n < 0.018 ? crack[1] : crack[2];
                        put(skin, a[0] + x, a[1] + y, hot);
                        put(glow, a[0] + x, a[1] + y, hot);
                    }
                }
                if (more.containsKey("star") && f != BOTTOM) {
                    double k = h2(seed + 9, x + f * 61, y);
                    if (k > 0.955) {
                        int star = k > 0.98 ? 0xF4F0FF : 0xA9B8FF;
                        put(skin, a[0] + x, a[1] + y, star);
                        put(glow, a[0] + x, a[1] + y, star);
                    }
                }
            }
        }
        for (String[] e : b.paint) {
            boolean hot = e[6].endsWith("!");
            int c = Integer.parseInt(e[6].replace("!", ""), 16), x0 = Integer.parseInt(e[2]), y0 = Integer.parseInt(e[3]), w = Integer.parseInt(e[4]), h = Integer.parseInt(e[5]);
            for (int f : switch (e[1]) { case "n" -> new int[] {FRONT}; case "s" -> new int[] {BACK}; case "l" -> new int[] {LEFT}; case "r" -> new int[] {RIGHT}; case "u" -> new int[] {TOP}; case "d" -> new int[] {BOTTOM}; default -> new int[] {LEFT, RIGHT}; }) {
                int[] a = face(b, f);
                for (int y = y0; y < Math.min(a[3], y0 + h); y++) for (int x = x0; x < Math.min(a[2], x0 + w); x++) {
                    int px = a[0] + (f == RIGHT ? a[2] - 1 - x : x);
                    put(skin, px, a[1] + y, c);
                    if (hot) put(glow, px, a[1] + y, c);
                    else glow.setRGB(px, a[1] + y, 0);
                }
            }
        }
    }

    static int shade(int[] ramp, int face, int y, int h, double more) {
        double v = face == TOP ? 0.80 : face == BOTTOM ? 0.34 : 0.72 - 0.32 * y / Math.max(1, h) - (face == LEFT || face == RIGHT ? 0.05 : face == BACK ? 0.08 : 0);
        return pick(ramp, v + more);
    }

    static int pick(int[] ramp, double v) { return ramp[Math.max(0, Math.min(4, (int) ((1 - Math.max(0, Math.min(0.999, v))) * 5)))]; }

    /** One pixel, or -1 for none. For flat things row 0 is the end that trails behind. */
    static int color(String style, int[] r, int f, int x, int y, int w, int h, long seed, Box b) {
        double fine = noise(seed, x + f * 23, y, 2) - 0.5, coarse = noise(seed + 1, x + f * 23, y, 4) - 0.5;
        boolean flat = b.h == 0, upright = b.w == 0 || b.d == 0;
        double across = (x + 0.5) / w, down = (y + 0.5) / h; // of the face
        switch (style) {
            case "fur": {
                double streak = noise(seed + 2, x * 3 + f * 31, y, 3) - 0.5;
                boolean ragged = f >= RIGHT && y == h - 1 && (x * 5 + f) % 3 == 0;
                return shade(r, f, y, h, streak * 0.38 + fine * 0.12 - (ragged ? 0.2 : 0));
            }
            case "scale": {
                int row = y / 2, in = (x + row % 2 * 2) % 4;
                return shade(r, f, y, h, coarse * 0.22 + (y % 2 == 1 && in != 0 ? 0 : in == 0 ? -0.2 : 0.09));
            }
            case "feather": {
                int in = (x + y / 3 % 2) % 3;
                return shade(r, f, y, h, coarse * 0.2 + (y % 3 == 2 ? -0.17 : in == 1 ? 0.1 : 0));
            }
            case "wool": {
                double n = noise(seed + 2, x + f * 13, y, 3) - 0.5;
                return shade(r, f, y, h, n * 0.42 + 0.06);
            }
            case "skin", "leather": {
                boolean seam = style.equals("leather") && f != TOP && f != BOTTOM && (y == 1 && x % 2 == 0);
                boolean edge = style.equals("leather") && (x == 0 || x == w - 1 || y == h - 1);
                return shade(r, f, y, h, coarse * 0.22 + fine * 0.1 - (edge ? 0.2 : 0) + (seam ? 0.3 : 0));
            }
            case "rock":
                return shade(r, f, y, h, coarse * 0.5 + fine * 0.25);
            case "moss": {
                boolean speck = Math.floorMod(x * 7 + y * 11 + f, 13) == 0;
                return shade(r, f, y, h, coarse * 0.35 + fine * 0.3 + (speck ? 0.25 : 0));
            }
            case "leaf": {
                int k = Math.floorMod(x * 13 + y * 29 + f * 7, 17);
                if (k == 0) return -1;
                return shade(r, f, y, h, fine * 0.5 + (k < 3 ? -0.3 : k == 5 ? 0.3 : 0));
            }
            case "shell": {
                int px = f == TOP || f == BOTTOM || f == FRONT || f == BACK ? x % 6 : x % 5, py = y % 5;
                boolean rim = px == 0 || py == 0;
                return shade(r, f, y, h, (rim ? -0.25 : px == 2 && py == 2 ? 0.18 : 0.02) + fine * 0.12);
            }
            case "wood": {
                double grain = noise(seed + 2, x * 3 + f * 9, y / 3.0, 3) - 0.5;
                boolean plank = b.w > 6 && (f == TOP ? x % 4 == 0 : y % 4 == 3);
                return shade(r, f, y, h, grain * 0.35 - (plank ? 0.22 : 0));
            }
            case "horn": {
                int along = b.h >= b.w && b.h >= b.d ? (f >= RIGHT ? h - 1 - y : 0) : b.d >= b.w ? (f == TOP || f == BOTTOM ? y : x) : x;
                return shade(r, f, y, h, (along % 3 == 2 ? -0.16 : 0.03) + fine * 0.1 + (b.h >= b.w && b.h >= b.d && f >= RIGHT ? 0.25 * (1 - down) - 0.05 : 0));
            }
            case "crystal": {
                int band = Math.floorMod(x + y + f * 2, 5);
                return pick(r, (band == 0 ? 0.95 : band == 1 ? 0.78 : band == 3 ? 0.42 : 0.6) + (f == TOP ? 0.1 : -0.1 * down));
            }
            case "cap": {
                boolean spot = noise(seed + 4, x + f * 11, y, 3) > 0.66 && f != BOTTOM;
                if (f == BOTTOM) return x % 2 == 0 ? 0xE9D6C6 : 0xC4A99C;
                return spot ? 0xFFF4E8 : shade(r, f, y, h, coarse * 0.2 + 0.05);
            }
            // ------------------------------------------------ flat things
            case "membrane": {
                double q = b.w == 0 ? 1 - across : down; // 0 where it trails
                double along = b.w == 0 ? down : across;
                double finger = Math.abs(((along * 3) % 1) - 0.0);
                finger = Math.min(finger, 1 - finger);
                double cut = 0.02 + 0.17 * Math.sin(Math.PI * ((along * 3) % 1));
                if (q < cut) return -1;
                if (finger < 0.5 / Math.max(1, (b.w == 0 ? h : w) / 3.0) * 1.2) return pick(r, 0.28);
                double vein = noise(seed + 6, x, y, 4) - 0.5;
                return pick(r, 0.22 + 0.42 * q + vein * 0.22 - (Math.abs(vein) < 0.03 ? 0.12 : 0));
            }
            case "plume": {
                // feathers side by side, each with its own length and a light shaft
                boolean standing = b.d == 0 || b.w == 0;
                int lane = b.w == 0 ? y : x, at = b.w == 0 ? w - 1 - x : y, size = b.w == 0 ? w : h;
                int feather = lane / 3, in = lane % 3;
                double far = 0.04 + 0.22 * h1(seed, feather) + (in == 1 ? -0.04 : 0.05);
                double q = (at + 0.5) / size;
                if (q < far) return -1;
                return pick(r, 0.42 + 0.34 * q + (in == 1 ? 0.16 : in == 2 ? -0.14 : 0) + (q < far + 0.12 ? -0.2 : 0) + (standing ? 0.05 : 0));
            }
            case "leafy": {
                // big leaves with veins that overlap
                double q = b.w == 0 ? 1 - across : down, along = b.w == 0 ? down : across;
                int leaves = Math.max(1, (int) Math.round((b.w == 0 ? h : w) / 6.0));
                double in = (along * leaves) % 1, edge = Math.abs(in - 0.5) * 2;
                if (q < 0.30 * edge * edge + 0.02 + 0.05 * h1(seed, (int) (along * leaves))) return -1;
                boolean vein = edge < 0.18 || Math.floorMod((int) (q * (b.w == 0 ? w : h)) + (int) (edge * 4), 4) == 0;
                return pick(r, 0.4 + 0.25 * q + fine * 0.25 + (vein ? 0.2 : 0) - (edge > 0.86 ? 0.25 : 0));
            }
            case "petal": {
                double q = b.w == 0 ? 1 - across : down, along = b.w == 0 ? down : across;
                double in = (along * 2) % 1, edge = Math.abs(in - 0.5) * 2;
                if (q < 0.16 * edge * edge + 0.03) return -1;
                boolean spot = noise(seed + 4, x, y, 3) > 0.74 && q < 0.6;
                return spot ? 0xFFF4E8 : pick(r, 0.82 - 0.42 * q - (edge > 0.88 ? 0.3 : 0) + fine * 0.12);
            }
            case "film": {
                double q = down, along = across;
                if (q < 0.10 + 0.10 * Math.sin(along * 9 + 1) + 0.06 * along) return -1;
                int k = Math.floorMod(x * 17 + y * 31, 37);
                if (k == 0) return 0xFFFFFF;
                double cloud = noise(seed + 6, x, y, 5);
                return pick(r, 0.12 + 0.5 * cloud * cloud + 0.25 * (1 - q) + (k == 9 ? 0.4 : 0));
            }
            case "fringe", "fringeup": {
                boolean up = style.equals("fringeup");
                double q = up ? 1 - down : down; // 1 at the loose end
                double end = 0.52 + 0.48 * h1(seed, x / 2) - (x % 2) * 0.1;
                if (q > end) return -1;
                return pick(r, 0.72 - 0.35 * q + (x % 3 == 0 ? -0.15 : x % 3 == 1 ? 0.08 : 0));
            }
            case "flame": {
                double q = 1 - down, along = across;
                double tall = (0.35 + 0.65 * Math.abs(Math.sin(along * 7.5 + 0.6))) * (0.55 + 0.45 * Math.sin(Math.PI * Math.min(1, along + 0.25)));
                if (q > tall) return -1;
                return pick(r, 0.98 - 0.75 * q / tall);
            }
            case "bolt": {
                // a jagged edge, like lightning
                double q = b.h == 0 ? Math.abs(across - 0.5) * 2 : 1 - down;
                double along = b.h == 0 ? 1 - down : across;
                if (b.h == 0 || b.part.equals("end")) {
                    q = b.h == 0 ? Math.abs(across - 0.5) * 2 : Math.abs(down - 0.5) * 2;
                    double zig = 0.75 * Math.abs(((along * 2.5) % 1) - 0.5) * 2 + 0.2 - 0.35 * along;
                    if (q > zig) return -1;
                    return pick(r, 0.95 - 0.5 * q);
                }
                double zig = 1 - ((along * 3) % 1);
                if (q > zig * 0.95) return -1;
                return pick(r, 0.92 - 0.45 * q);
            }
            case "flower": {
                double cx = Math.abs(x + 0.5 - w / 2.0), q = down * h;
                if (cx < 0.8 && q > h * 0.45) return (y & 1) == 0 ? 0x5F9032 : 0x3F6828;
                double dist = Math.hypot(cx, q - h * 0.32);
                if (dist < 0.8) return 0xFFF0A0;
                if (dist < h * 0.36) return pick(r, 0.85 - 0.2 * dist);
                if (q > h * 0.68 && cx < 2.2 && (x + y) % 2 == 0) return 0x5F9032;
                return -1;
            }
            default:
                throw new IllegalStateException("no style " + style + (flat || upright ? " (flat)" : ""));
        }
    }

    /** Plates with rivets over the upper part of a box. Grey, the game gives it the color of the metal. */
    static void plate(Box b, BufferedImage armor, long seed) {
        int[] r = R.get("steel");
        for (int f = 0; f < 6; f++) {
            if (f == BOTTOM) continue;
            int[] a = face(b, f);
            int deep = f == TOP ? a[3] : Math.max(1, (int) Math.round(a[3] * 0.62));
            for (int y = 0; y < deep; y++) for (int x = 0; x < a[2]; x++) {
                int k = f == TOP ? y % 6 : f == FRONT || f == BACK ? y % 6 : x % 6;
                boolean edge = y == deep - 1 && f != TOP, seam = k == 5;
                if (edge && f != FRONT && f != BACK && (x % 6 == 5 || x % 6 == 0)) continue;
                boolean rivet = k == 2 && (f == TOP ? x == 1 || x == a[2] - 2 : y == 1);
                put(armor, a[0] + x, a[1] + y, rivet ? 0xFFFFFF : seam ? r[4] : edge ? r[1] : shade(r, f, y, deep, 0.06 + (k == 0 ? 0.14 : 0) + (noise(seed, x, y, 2) - 0.5) * 0.12));
            }
        }
    }

    // ================================================================== helpers
    static BufferedImage img(int w, int h) { return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); }

    static void put(BufferedImage i, int x, int y, int rgb) {
        if (x >= 0 && y >= 0 && x < i.getWidth() && y < i.getHeight()) i.setRGB(x, y, 0xFF000000 | rgb);
    }

    static int mix(int a, int b, double t) {
        int c = 0;
        for (int s = 0; s < 24; s += 8) c |= (int) ((a >> s & 255) * (1 - t) + (b >> s & 255) * t) << s;
        return c;
    }

    static double h1(long seed, int x) { return new Random(seed * 31 + x * 7919L).nextInt(1000) / 999.0; }
    static double h2(long seed, int x, int y) { return new Random(seed * 31 + x * 7919L + y * 104729L).nextInt(1000) / 999.0; }

    static double noise(long seed, double x, double y, int cell) {
        double fx = x / cell, fy = y / cell;
        int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy);
        double tx = fx - ix, ty = fy - iy;
        tx = tx * tx * (3 - 2 * tx);
        ty = ty * ty * (3 - 2 * ty);
        return (h2(seed, ix, iy) * (1 - tx) + h2(seed, ix + 1, iy) * tx) * (1 - ty) + (h2(seed, ix, iy + 1) * (1 - tx) + h2(seed, ix + 1, iy + 1) * tx) * ty;
    }

    static void save(BufferedImage i, String name) throws Exception {
        File f = out.resolve("assets/veilrealms/textures/" + name + ".png").toFile();
        f.getParentFile().mkdirs();
        ImageIO.write(i, "png", f);
        sheet.add(i);
    }

    // ================================================================== icons
    static void outline(BufferedImage i, int rgb) {
        BufferedImage c = img(16, 16);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (i.getRGB(x, y) >>> 24 != 0) continue;
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (x + d[0] >= 0 && y + d[1] >= 0 && x + d[0] < 16 && y + d[1] < 16 && i.getRGB(x + d[0], y + d[1]) >>> 24 != 0) put(c, x, y, rgb);
        }
        i.getGraphics().drawImage(c, 0, 0, null);
    }

    static void icons() throws Exception {
        for (var e : EGGS.entrySet()) { // spawn eggs
            BufferedImage i = img(16, 16);
            int base = e.getValue()[0], spots = e.getValue()[1];
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                double q = Math.hypot((x - 7.5) / 5.2, (y - 8.5) / (y < 8 ? 6.6 : 5.6));
                if (q < 1) put(i, x, y, noise(e.getKey().hashCode(), x, y, 3) > 0.62 ? spots : mix(base, x + y < 13 ? 0xFFFFFF : 0, x + y < 13 ? 0.18 : (x + y - 13) * 0.03));
            }
            outline(i, mix(base, 0, 0.6));
            save(i, "item/" + e.getKey() + "_spawn_egg");
        }
        Object[][] eggs = {{"verdant", "verdant", "leaf"}, {"ember", "slag", "fire"}, {"astral", "night", "violet"}, {"lunar", "pearl", "moon"}, {"rime", "rime", "ice"}, {"storm", "storm", "gold"}, {"spore", "spore", "rose"}};
        for (int n = 0; n < eggs.length; n++) { // dragon eggs: big, scaled, each with its own pattern
            int[] r = R.get((String) eggs[n][1]), a = R.get((String) eggs[n][2]);
            BufferedImage i = img(16, 16);
            for (int y = 1; y < 15; y++) for (int x = 1; x < 15; x++) {
                double q = Math.hypot((x - 7.5) / 5.6, (y - 8.6) / (y < 9 ? 7.4 : 5.8));
                if (q >= 1) continue;
                boolean mark = switch (n) {
                    case 0 -> Math.floorMod(x + y, 5) == 0 && y < 9;
                    case 1 -> Math.abs(noise(77, x, y, 4) - 0.5) < 0.09;
                    case 2 -> Math.floorMod(x * 7 + y * 5, 11) == 0;
                    case 3 -> Math.hypot(x - 7.5, y - 8.5) < 3.4 && Math.hypot(x - 9.2, y - 7.6) > 2.7;
                    case 4 -> Math.abs(x - 7.5) < 0.6 + (y > 5 ? 0 : 1) && y < 11 || Math.abs(Math.abs(x - 7.5) - (y - 5)) < 0.8 && y > 4 && y < 9;
                    case 5 -> Math.abs(x - (y < 7 ? 9 - (y - 2) * 0.6 : 10 - (y - 7) * 0.7)) < 1.1;
                    default -> noise(55, x, y, 3) > 0.68;
                };
                put(i, x, y, mark ? a[(x + y) % 3 == 0 ? 0 : 1] : pick(r, 0.92 - (x + y) / 30.0 + ((x + y * 3) % 4 == 0 ? -0.18 : 0)));
            }
            outline(i, mix(r[4], 0, 0.4));
            save(i, "item/" + eggs[n][0] + "_egg");
        }
        String[] saddle = {
                "................", "..44............", ".4114......44...", ".41114....4114..", "..411144441114..", "..41111111114...", "...4122222214...", "...4121111214...",
                "...4122222214...", "....41222214....", ".....444444.....", "......4..4......", "......3..3......", ".....3a.3a......", ".....aa.aa......", "................"};
        art(saddle, R.get("leather"), R.get("gold"), "item/dragon_saddle");
        String[] armor = {
                "................", "...44...........", "..4014....4444..", ".401114..401114.", ".4111114411a114.", "..41111111aa114.", "..411a11111114..", "..41a1a1111144..",
                "..4111111112114.", "..42111a1112214.", "...4221111224...", "...4144444124...", "...414...4124...", "...424...4224...", "...444...4444...", "................"};
        for (Object[] m : new Object[][] {{"iron", new int[] {0xFFFFFF, 0xD8D8D8, 0xA8A8A8, 0x787878, 0x3A3A3A}, "leather"}, {"diamond", new int[] {0xE8FFFB, 0x8CF4E2, 0x33C4B2, 0x1D8A80, 0x0B3F3C}, "gold"}, {"moonsilver", new int[] {0xF4F8FF, 0xC9D6F2, 0x97A6D0, 0x5F6C9C, 0x2C3258}, "violet"}})
            art(armor, (int[]) m[1], R.get((String) m[2]), "item/" + m[0] + "_dragon_armor");
        String[] whistle = {
                "................", "............aa..", "...........a..a.", "..........a...a.", ".........a...a..", "........4aaaa...", ".......4014.....", "......401124....",
                ".....4011224....", "....401b1224....", "...401112244....", "..40b112244.....", "..411122444.....", "..4b22244.......", "...44444........", "................"};
        art(whistle, R.get("bone"), new int[] {0xC79AFF, 0x1D1140, 0x5834AE, 0x2B175E, 0x120A2C}, "item/beast_whistle");
        art(whistle, R.get("moon"), new int[] {0xF2D675, 0x5834AE, 0x5834AE, 0x2B175E, 0x120A2C}, "item/beast_whistle_full");
        String[] journal = {
                "................", "..44444444444...", "..41111111112a..", "..41111b111123..", "..4111b1b11123..", "..41b11b11b123..", "..411b111b1123..", "..4111bbb11123..",
                "..411bbbbb1123..", "..411bbbbb1123..", "..4111bbb11123..", "..41111111112a..", "..42222222222a..", "..43aaaaaaaaaa..", "...4444444444...", "................"};
        art(journal, R.get("leather"), new int[] {0xF2EAD0, 0xF2D675, 0xC79B3B, 0x80591F, 0x40290F}, "item/beast_journal");
        String[] map = {
                "................", ".444........444.", ".40444444444404.", ".40011111111104.", ".4011bbb111c104.", ".401bbbbb1cc104.", ".4011bb11ccc104.", ".40111111cc1104.",
                ".4011a111111104.", ".401aea11d1d104.", ".4011a1111d1104.", ".40111111d1d104.", ".40222222222204.", ".43444444444434.", ".444........444.", "................"};
        art(map, new int[] {0xF7E9C4, 0xE6CF98, 0xC9A766, 0x9A7440, 0x4A3218}, new int[] {0x5834AE, 0x57A84B, 0x4A8FD8, 0xD8403A, 0xF2D675}, "item/veil_map");
        mapIcons();
        String[] bottle = {
                "................", "......4444......", "......4aa4......", "......4444......", ".....40..14.....", "....40....14....", "...40..b...14...", "...4..bcb..14...",
                "...4...b....4...", "...4b.....b.4...", "...4....b...4...", "...41..bcb.14...", "....41..b.14....", ".....444444.....", "................", "................"};
        art(bottle, new int[] {0xFFFFFF, 0xC6E6EE, 0x8FB8C4, 0x5F8794, 0x7FA3B0}, new int[] {0xA88660, 0x9CF7E4, 0xFFFFFF, 0x1F877F, 0x104D4F}, "item/glimmer_bottle");
        String[] scale = {
                "................", "................", "......4444......", ".....401124.....", "....40111124....", "...4011a11124...", "...401a1a1124...", "..401a111a1124..",
                "..41a11111a124..", "..4111111111 24..".replace(" ", ""), "..41112221112 4.".replace(" ", ""), "...4122222214...", "....42222224....", ".....422224.....", "......4444......", "................"};
        art(scale, R.get("ember"), R.get("gold"), "item/dragon_scale");
    }

    // ================================================================== what the dragons eat: seven fruits and seven bushes, none like the other
    interface Form { double at(double x, double y); }

    /** Everything where the form is below 1, light from the upper left. */
    static void blob(BufferedImage i, Form f, int[] r, double cx, double cy, double size) {
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (f.at(x, y) < 1) put(i, x, y, pick(r, 0.62 - ((x - cx) + (y - cy)) / (size * 3.2)));
    }
    static void round(BufferedImage i, double cx, double cy, double rx, double ry, int[] r) {
        blob(i, (x, y) -> Math.hypot((x - cx) / rx, (y - cy) / ry), r, cx, cy, Math.max(rx, ry));
    }
    static void stroke(BufferedImage i, double x0, double y0, double x1, double y1, int rgb) {
        int n = (int) Math.ceil(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int k = 0; k <= n; k++) put(i, (int) Math.round(x0 + (x1 - x0) * k / Math.max(1, n)), (int) Math.round(y0 + (y1 - y0) * k / Math.max(1, n)), rgb);
    }
    static void dots(BufferedImage i, int rgb, int... xy) { for (int k = 0; k < xy.length; k += 2) put(i, xy[k], xy[k + 1], rgb); }

    static void fruits() throws Exception {
        int[] leaf = R.get("leaf"), wood = R.get("wood"), gold = R.get("gold"), rose = R.get("rose"), fire = R.get("fire"), slag = R.get("slag"), violet = R.get("violet"), night = R.get("night"), moon = R.get("moon"), pearl = R.get("pearl"), ice = R.get("ice"), rime = R.get("rime"), storm = R.get("storm"), glow = R.get("glow"), spore = R.get("spore"), bone = R.get("bone");
        int[] pear = {0xF4F0A0, 0xD6DE6A, 0xA9C24A, 0x7C9A38, 0x4E6A28}, plum = {0x9A5A70, 0x6C3450, 0x4C2038, 0x341426, 0x1E0A16}, lemon = {0xFFFBC8, 0xFFE95C, 0xF4C52C, 0xC78F1C, 0x7E5412}, berry = {0xE8FBFF, 0x7FC4FF, 0x3F86E8, 0x2A58B4, 0x1A3474};
        BufferedImage i = img(16, 16); // a pear with a cap of moss
        blob(i, (x, y) -> Math.hypot((x - 7.5) / (y < 8 ? 2.6 + (y - 3) * 0.28 : 4.6), (y - 9) / 5.8), pear, 7.5, 9, 5.5);
        dots(i, leaf[1], 6, 3, 7, 3, 8, 3, 5, 4, 7, 4, 9, 4, 6, 5, 9, 5); dots(i, leaf[2], 6, 4, 8, 4, 8, 5, 5, 5, 10, 5, 9, 6, 6, 6);
        dots(i, 0xB5653C, 8, 11, 6, 12, 9, 9, 10, 12);
        outline(i, 0x33481C); stroke(i, 8, 2, 9, 0, wood[2]); dots(i, leaf[1], 10, 1, 11, 1, 12, 2); dots(i, leaf[3], 11, 2); save(i, "item/moss_pear");

        i = img(16, 16); // a plum that glows from within
        round(i, 7.5, 8.8, 5.6, 5.4, plum);
        dots(i, fire[2], 5, 6, 6, 7, 6, 8, 5, 9, 4, 10, 7, 9, 8, 10, 8, 11, 9, 12, 9, 9, 10, 8, 11, 8); dots(i, fire[1], 6, 9, 7, 10, 10, 9); dots(i, fire[0], 7, 8);
        outline(i, 0x14060E); stroke(i, 7, 3, 7, 1, slag[1]); dots(i, fire[1], 8, 1); dots(i, fire[2], 9, 0, 9, 1); save(i, "item/cinder_plum");

        i = img(16, 16); // a star
        blob(i, (x, y) -> { double dx = x - 7.5, dy = y - 8.2, a = Math.atan2(dx, -dy), k = Math.PI * 2 / 5, m = Math.abs(a - k * Math.round(a / k)) / (k / 2); return Math.hypot(dx, dy) / (7.4 - 4.2 * Math.pow(m, 0.75)); }, violet, 7.5, 8, 6);
        dots(i, 0xFFFFFF, 7, 4, 7, 5, 4, 7, 5, 8); dots(i, violet[3], 7, 9, 8, 9, 7, 8); dots(i, gold[1], 7, 7, 8, 8, 6, 9, 9, 9, 8, 10);
        outline(i, 0x1D1140); save(i, "item/starfruit");

        i = img(16, 16); // grapes like little moons
        for (int[] p : new int[][] {{8, 13}, {6, 10}, {10, 10}, {4, 6}, {12, 6}, {8, 6}}) {
            round(i, p[0], p[1], 2.7, 2.7, new int[] {0x4A5CB4, 0x4A5CB4, 0x4A5CB4, 0x3E4FA0, 0x3E4FA0});
            round(i, p[0], p[1], 1.9, 1.9, moon); dots(i, 0xFFFFFF, p[0] - 1, p[1] - 1);
        }
        outline(i, 0x2E3A7C); stroke(i, 8, 2, 8, 0, wood[2]); dots(i, R.get("glow")[2], 9, 1, 10, 1, 10, 2, 11, 2); save(i, "item/moon_grapes");

        i = img(16, 16); // three berries in a cup of ice
        for (int[] p : new int[][] {{4, 8}, {11, 8}, {8, 11}}) { round(i, p[0], p[1], 3.7, 3.7, new int[] {0x1A3474, 0x1A3474, 0x1A3474, 0x14265C, 0x14265C}); round(i, p[0], p[1], 2.9, 2.9, berry); dots(i, 0xFFFFFF, p[0] - 1, p[1] - 1); }
        outline(i, 0x14265C);
        dots(i, ice[1], 8, 1, 7, 2, 8, 2, 6, 3, 9, 3, 11, 2, 11, 3, 4, 3, 5, 4); dots(i, ice[2], 8, 3, 7, 3, 10, 3, 5, 3); dots(i, ice[3], 8, 4, 10, 4); save(i, "item/frost_berries");

        i = img(16, 16); // a lemon with lightning in its skin
        blob(i, (x, y) -> { double u = ((x - 7.5) + (7.8 - y)) * 0.7071, v = ((x - 7.5) - (7.8 - y)) * 0.7071; return Math.min(Math.hypot(u / 5.4, v / 4.2), Math.hypot(u / 7.6, v / 1.3)); }, lemon, 7.5, 7.8, 6);
        dots(i, storm[3], 9, 4, 8, 5, 7, 6, 8, 7, 9, 7, 8, 8, 7, 9, 6, 10); dots(i, 0xFFFFFF, 5, 6, 6, 5, 5, 7);
        outline(i, 0x5C3A0C); dots(i, leaf[1], 13, 1, 14, 2); dots(i, leaf[3], 14, 1); save(i, "item/thunder_lemon");

        i = img(16, 16); // half fig, half toadstool
        blob(i, (x, y) -> y < 7 ? 2 : Math.hypot((x - 7.5) / (4.6 - Math.max(0, y - 10) * 0.35), (y - 8.5) / 5.8), glow, 7.5, 10, 6);
        blob(i, (x, y) -> y > 7 ? 2 : Math.hypot((x - 7.5) / 6.4, (y - 7.6) / 5.2), rose, 7.5, 5, 6);
        dots(i, 0xFFF6E2, 5, 4, 6, 4, 9, 5, 10, 5, 7, 6, 3, 6, 12, 6, 8, 3); dots(i, glow[3], 6, 9, 9, 10, 7, 12);
        outline(i, 0x3A1428); save(i, "item/spore_fig");

        for (int age = 0; age < 3; age++) {
            boolean ripe = age == 2;
            i = img(16, 16); // a round shrub
            double r = new double[] {3.2, 5.6, 6.8}[age], cy = 13.4 - r;
            stroke(i, 7, 15, 7, 12, wood[2]); stroke(i, 8, 15, 8, 12, wood[3]);
            for (int y = 0; y < 15; y++) for (int x = 0; x < 16; x++) if (Math.hypot(x - 7.5, y - cy) < r + (h2(5, x, y) - 0.5) * 1.6) put(i, x, y, pick(leaf, 0.72 - ((x - 7.5) + (y - cy)) / (r * 3.6) - (h2(9, x / 2, y / 2) - 0.5) * 0.5));
            if (age == 1) dots(i, 0xFFF6F0, 4, 6, 9, 5, 11, 9, 6, 10);
            if (ripe) for (int[] p : new int[][] {{3, 5}, {8, 3}, {12, 7}, {6, 9}, {10, 11}}) { dots(i, 0xFFE27A, p[0], p[1], p[0] - 1, p[1] + 1); dots(i, 0xF2B544, p[0], p[1] + 1, p[0] - 1, p[1] + 2); dots(i, 0xC07A2C, p[0], p[1] + 2); dots(i, leaf[4], p[0] + 1, p[1] + 1, p[0] + 1, p[1] + 2, p[0], p[1] + 3); }
            save(i, "block/moss_pear_bush_" + age);

            i = img(16, 16); // burnt thorns without a leaf
            int[][] twigs = age == 0 ? new int[][] {{8, 15, 7, 10}, {8, 13, 10, 11}} : age == 1 ? new int[][] {{8, 15, 7, 6}, {7, 11, 3, 8}, {8, 12, 12, 8}, {7, 8, 9, 5}} : new int[][] {{8, 15, 7, 4}, {7, 11, 2, 7}, {8, 12, 13, 7}, {7, 7, 10, 2}, {4, 9, 3, 12}, {11, 9, 13, 11}, {7, 5, 5, 2}};
            for (int[] t : twigs) { stroke(i, t[0], t[1], t[2], t[3], slag[1]); stroke(i, t[0] + 1, t[1], t[2] + 1, t[3], slag[3]); }
            dots(i, fire[2], 8, 12, 7, 13); if (age > 0) dots(i, slag[0], 5, 11, 10, 8, 6, 5);
            if (age == 1) dots(i, fire[1], 3, 7, 12, 7, 9, 4);
            if (ripe) for (int[] p : new int[][] {{2, 7}, {13, 7}, {10, 2}, {4, 2}, {3, 13}, {13, 12}}) { round(i, p[0], p[1], 1.6, 1.6, plum); dots(i, fire[1], p[0], p[1]); dots(i, fire[2], p[0] + 1, p[1], p[0], p[1] + 1); }
            save(i, "block/cinder_plum_bush_" + age);

            i = img(16, 16); // one tall stem that bends below its star
            int top = new int[] {10, 5, 3}[age];
            for (int y = 15; y >= top; y--) { int x = 7 + (int) Math.round(Math.sin(y * 0.45) * 1.2); dots(i, y % 4 == 0 ? violet[1] : night[1], x, y); dots(i, y % 4 == 0 ? violet[3] : night[3], x + 1, y); }
            for (int y = 13; y > top + 1; y -= 3) { int d = y % 2 == 0 ? 1 : -1; stroke(i, 7 + d, y, 7 + d * 4, y - 2, night[0]); dots(i, violet[2], 7 + d * 4, y - 3); }
            if (age == 1) dots(i, violet[1], 7, 4, 8, 4, 7, 3);
            if (ripe) for (int[] p : new int[][] {{7, 3, 2}, {12, 6, 1}, {3, 9, 1}, {12, 12, 1}}) { for (int k = -p[2]; k <= p[2]; k++) { dots(i, violet[1], p[0] + k, p[1], p[0], p[1] + k); } if (p[2] > 1) dots(i, violet[2], p[0] - 1, p[1] + 1, p[0] + 1, p[1] + 1, p[0] - 1, p[1] - 1, p[0] + 1, p[1] - 1); dots(i, 0xFFF6C9, p[0], p[1]); }
            save(i, "block/starfruit_bush_" + age);

            i = img(16, 16); // a vine that grows into an arch
            int high = new int[] {4, 9, 12}[age];
            for (int k = 0; k <= 30; k++) { double t = k / 30.0 * Math.PI; int x = (int) Math.round(7.5 - Math.cos(t) * 5.5), y = (int) Math.round(15 - Math.sin(t) * high); dots(i, pearl[2], x, y); if (x + 1 < 14) dots(i, pearl[4], x + 1, y); }
            stroke(i, 2, 15, 2, 13, pearl[3]); stroke(i, 13, 15, 13, 13, pearl[3]);
            for (int k = 2; k < 30; k += age == 0 ? 7 : 4) { double t = k / 30.0 * Math.PI; int x = (int) Math.round(7.5 - Math.cos(t) * 5.5), y = (int) Math.round(15 - Math.sin(t) * high); dots(i, glow[2], x - 1, y - 1, x, y - 1); dots(i, glow[3], x + 1, y - 1, x - 1, y); }
            if (age == 1) dots(i, moon[1], 5, 8, 8, 8, 11, 9);
            if (ripe) for (int[] p : new int[][] {{4, 7}, {8, 5}, {11, 7}}) { dots(i, moon[1], p[0], p[1], p[0] + 1, p[1], p[0], p[1] + 2); dots(i, moon[2], p[0], p[1] + 1, p[0] + 1, p[1] + 1, p[0], p[1] + 3); dots(i, 0xFFFFFF, p[0], p[1]); }
            save(i, "block/moon_grapes_bush_" + age);

            i = img(16, 16); // blades of ice
            int[][] blades = age == 0 ? new int[][] {{7, 9}, {4, 12}, {11, 12}} : age == 1 ? new int[][] {{7, 5}, {3, 8}, {12, 8}, {1, 12}, {14, 12}} : new int[][] {{7, 3}, {3, 5}, {12, 5}, {0, 9}, {15, 9}};
            for (int[] b : blades) { stroke(i, 8, 15, b[0], b[1], rime[2]); stroke(i, 7, 15, b[0] < 8 ? b[0] + 1 : b[0] - 1, b[1] + 2, ice[1]); stroke(i, 8, 14, b[0] < 8 ? b[0] + 2 : b[0] - 2, b[1] + 4, rime[1]); dots(i, 0xFFFFFF, b[0], b[1]); }
            if (age == 1) dots(i, berry[1], 5, 10, 10, 10, 8, 8);
            if (ripe) for (int[] p : new int[][] {{5, 8}, {10, 8}, {7, 11}, {2, 11}, {13, 11}}) { dots(i, berry[1], p[0], p[1]); dots(i, berry[2], p[0] + 1, p[1], p[0], p[1] + 1); dots(i, berry[3], p[0] + 1, p[1] + 1); }
            save(i, "block/frost_berries_bush_" + age);

            i = img(16, 16); // a small tree with a flat crown, dark as a thunderhead
            int crown = new int[] {10, 6, 5}[age];
            stroke(i, 7, 15, 7, crown, gold[3]); stroke(i, 8, 15, 8, crown, gold[4]);
            int wide = new int[] {3, 6, 7}[age];
            for (int y = crown - (age == 0 ? 2 : 4); y <= crown; y++) for (int x = 8 - wide; x < 8 + wide; x++) if (Math.hypot((x - 7.5) / wide, (y - crown) / (age == 0 ? 2.6 : 4.6)) < 1 + (h2(21, x, y) - 0.6) * 0.3) put(i, x, y, pick(storm, 0.8 - (y - crown + 4) * 0.16 - (h2(31, x, y) - 0.5) * 0.35));
            if (age == 1) dots(i, lemon[0], 3, 5, 8, 3, 12, 5);
            if (ripe) for (int[] p : new int[][] {{2, 6}, {5, 7}, {10, 7}, {13, 6}}) { dots(i, lemon[1], p[0], p[1], p[0], p[1] + 1, p[0] + 1, p[1] + 1); dots(i, lemon[0], p[0], p[1] + 1); dots(i, lemon[3], p[0], p[1] + 2, p[0] + 1, p[1] + 2); }
            save(i, "block/thunder_lemon_bush_" + age);

            i = img(16, 16); // toadstools with something below their hats
            int[][] hats = age == 0 ? new int[][] {{7, 11, 2}} : age == 1 ? new int[][] {{5, 7, 3}, {11, 10, 2}} : new int[][] {{6, 4, 4}, {12, 8, 3}, {2, 10, 2}};
            for (int[] h : hats) {
                stroke(i, h[0], 15, h[0], h[1], bone[1]); if (h[2] > 2) stroke(i, h[0] + 1, 15, h[0] + 1, h[1], bone[3]);
                for (int y = h[1] - h[2] + 1; y <= h[1]; y++) for (int x = h[0] - h[2]; x <= h[0] + h[2]; x++) if (Math.hypot((x - h[0]) / (h[2] + 0.4), (y - h[1]) / (double) h[2]) < 1) put(i, x, y, h2(41, x, y) > 0.86 ? 0xFFF6E2 : pick(rose, 0.7 - ((x - h[0]) + (y - h[1])) / (h[2] * 4.0)));
            }
            if (age == 1) dots(i, glow[1], 3, 8, 8, 8);
            if (ripe) for (int[] p : new int[][] {{3, 6}, {9, 6}, {10, 10}, {14, 10}}) { dots(i, spore[3], p[0], p[1] - 1); dots(i, glow[1], p[0], p[1]); dots(i, glow[2], p[0], p[1] + 1, p[0] + 1, p[1] + 1, p[0] + 1, p[1]); dots(i, glow[3], p[0], p[1] + 2); }
            save(i, "block/spore_fig_bush_" + age);
        }
    }

    /** The signs on the Veil Map, nine pixels each: the order is the one in MapHud. */
    static void mapIcons() throws Exception {
        String[][] signs = {
                {"....#....", "...#w#...", "...#w#...", "..#www#..", "..#www#..", ".#wwwww#.", ".#ww#ww#.", ".#w#.#w#.", "..#...#.."},
                {"..#####..", ".#rrrrr#.", "#rrrrrrr#", "#r##r##r#", "#r##r##r#", "#rrr#rrr#", ".#rrrrr#.", ".#r#r#r#.", "..#####.."},
                {".g..g..g.", ".ggggggg.", ".#######.", "#rrrrrrr#", "#r##r##r#", "#r##r##r#", "#rrr#rrr#", ".#r#r#r#.", "..#####.."},
                {".......##", "......#k#", ".....#kk#", "##..#kk#.", "#k##kk#..", "#kk#k#...", ".#kkk#...", "..#k#....", "...#....."},
                {"##.....##", "#o#...#o#", "#oo###oo#", ".#ooooo#.", ".#o#o#o#.", ".#ooooo#.", "..#ooo#..", "..#o#o#..", "...#.#..."},
                {"....#....", "...#t#...", "...#t#...", "..#ttt#..", "..#t#t#..", ".#tt#tt#.", ".#t###t#.", "#tt###tt#", "#########"},
                {".##.#.##.", ".#s###s#.", ".#sssss#.", "..#sss#..", "..#s#s#..", "..#sss#..", ".#ss#ss#.", ".#ss#ss#.", ".#######."},
                {".........", ".##...##.", "#pp#.#pp#", "#ppp#ppp#", "#ppppppp#", ".#ppppp#.", "..#ppp#..", "...#p#...", "....#...."}};
        Map<Character, Integer> colors = Map.of('#', 0x1B1626, 'w', 0xFFFFFF, 'r', 0xFF8A78, 'g', 0xF2D675, 'k', 0x7CE36B, 'o', 0xFFB04A, 't', 0xF7E9C4, 's', 0xB9C2DA, 'p', 0xFF7FB0);
        BufferedImage i = img(9 * signs.length, 9);
        for (int n = 0; n < signs.length; n++) for (int y = 0; y < 9; y++) for (int x = 0; x < 9; x++) if (signs[n][y].charAt(x) != '.') put(i, n * 9 + x, y, colors.get(signs[n][y].charAt(x)));
        save(i, "gui/map_icons");
    }
    static void art(String[] rows, int[] ra, int[] rb, String name) throws Exception {
        BufferedImage i = img(16, 16);
        for (int y = 0; y < rows.length; y++) for (int x = 0; x < Math.min(16, rows[y].length()); x++) {
            char c = rows[y].charAt(x);
            if (c >= '0' && c <= '4') put(i, x, y, ra[c - '0']);
            else if (c >= 'a' && c <= 'e') put(i, x, y, rb[c - 'a']);
        }
        save(i, name);
    }

    public static void main(String[] a) throws Exception {
        out = Path.of(a[0]);
        for (var e : SHAPES.entrySet()) beast(e.getKey(), e.getValue());
        icons();
        fruits();
        if (a.length > 1) {
            int x = 0, y = 0, high = 0;
            BufferedImage all = img(1400, 1900);
            Graphics2D g = all.createGraphics();
            g.setColor(new java.awt.Color(0x606870));
            g.fillRect(0, 0, 1400, 1900);
            for (BufferedImage i : sheet) {
                int w = i.getWidth() * 2, h = i.getHeight() * 2;
                if (x + w > 1400) { x = 0; y += high + 4; high = 0; }
                g.drawImage(i, x, y, w, h, null);
                x += w + 4;
                high = Math.max(high, h);
            }
            ImageIO.write(all, "png", new File(a[1]));
        }
        System.out.println(SHAPES.size() + " bodies, " + sheet.size() + " textures");
    }
}
