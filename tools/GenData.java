import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Writes the repetitive JSON: models, blockstates, block loot, recipes, tags, advancements, lang.
 * World generation and chest loot: hand-written under src/main/resources for the Moonlit Realm, tools/GenRealms.java for the others.
 * Run: java tools/GenData.java src/generated/resources
 */
public class GenData {
    static Path out;
    static final Map<String, String> lang = new LinkedHashMap<>();
    static final String[] ALTARS = {"howling_stone", "silken_altar", "colossus_heartstone", "seeing_stone", "hollow_throne"};
    static final String[] GEMS = {"frostite", "stormite", "sporite"};
    static final String[] TOOLS = {"sword", "pickaxe", "axe", "shovel", "hoe"}, ARMOR = {"helmet", "chestplate", "leggings", "boots"}, ROBES = {"arcane_hood", "arcane_robe", "arcane_leggings", "arcane_boots"};
    static final String[] NEW_TOMES = {"glacial_lance", "frost_nova", "chain_lightning", "gale_leap", "spore_burst", "life_bloom"};
    static final String[] METALS = {"moonsilver", "frostite", "stormite", "sporite"}, CHARMS = {"windstep_charm", "stoneheart_charm", "hollow_heart", "astral_heart"};
    static final String[] LORDS = {"pandea", "jenivia", "void"};
    static final String[] LESSER_BOSSES = {"moonfang_alpha", "silk_matron", "crag_colossus", "pale_seer"};

    public static void main(String[] a) throws Exception {
        out = Path.of(a[0]);
        blocks();
        items();
        materials();
        recipes();
        frozen();
        sky();
        fungal();
        trials();
        celestial();
        relics();
        beasts();
        tags();
        advancements();
        guide();
        lang();
        System.out.println("data written");
    }

    /** Single quotes stand for double quotes, so the JSON stays readable here. */
    static void json(String path, String body) throws Exception {
        Path p = out.resolve(path + ".json");
        Files.createDirectories(p.getParent());
        Files.writeString(p, body.replace('\'', '"') + "\n");
    }
    static void model(String name, String body) throws Exception { json("assets/veilrealms/models/" + name, body); }
    static void state(String name, String body) throws Exception { json("assets/veilrealms/blockstates/" + name, body); }
    static void blockItem(String name, String parent) throws Exception { model("item/" + name, "{'parent':'veilrealms:block/" + parent + "'}"); }

    static void cube(String name) throws Exception {
        model("block/" + name, "{'parent':'minecraft:block/cube_all','textures':{'all':'veilrealms:block/" + name + "'}}");
        state(name, "{'variants':{'':{'model':'veilrealms:block/" + name + "'}}}");
        blockItem(name, name);
    }
    static void cross(String name) throws Exception {
        model("block/" + name, "{'parent':'minecraft:block/cross','render_type':'minecraft:cutout','textures':{'cross':'veilrealms:block/" + name + "'}}");
        state(name, "{'variants':{'':{'model':'veilrealms:block/" + name + "'}}}");
        model("item/" + name, "{'parent':'minecraft:item/generated','textures':{'layer0':'veilrealms:block/" + name + "'}}");
    }

    static final String SILK = "{'condition':'minecraft:match_tool','predicate':{'predicates':{'minecraft:enchantments':[{'enchantments':'minecraft:silk_touch','levels':{'min':1}}]}}}";
    static final String SHEARS = "{'condition':'minecraft:match_tool','predicate':{'items':'minecraft:shears'}}";

    static void loot(String name, String entry, String conditions) throws Exception {
        json("data/veilrealms/loot_table/blocks/" + name, "{'type':'minecraft:block','pools':[{'rolls':1,'entries':[" + entry + "]" + (conditions.isEmpty() ? "" : ",'conditions':[" + conditions + "]") + "}],'random_sequence':'veilrealms:blocks/" + name + "'}");
    }
    static String item(String id, String extra) { return "{'type':'minecraft:item','name':'" + id + "'" + extra + "}"; }
    static void dropSelf(String... names) throws Exception {
        for (String n : names) loot(n, item("veilrealms:" + n, ""), "{'condition':'minecraft:survives_explosion'}");
    }
    static String either(String silk, String first, String second) {
        return "{'type':'minecraft:alternatives','children':[" + item(first, ",'conditions':[" + silk + "]") + "," + second + "]}";
    }

    // ------------------------------------------------------------------
    static void blocks() throws Exception {
        for (String s : new String[] {"", "_broken"}) model("block/ward_stone" + s, "{'parent':'minecraft:block/cube_all','textures':{'all':'veilrealms:block/ward_stone" + s + "'}}");
        state("ward_stone", "{'variants':{'broken=false':{'model':'veilrealms:block/ward_stone'},'broken=true':{'model':'veilrealms:block/ward_stone_broken'}}}");
        blockItem("ward_stone", "ward_stone");
        lang.put("block.veilrealms.ward_stone", "Ward Stone");
        lang.put("entity.veilrealms.ward_keeper", "Ward Keeper");
        for (String s : new String[] {"moonstone", "moonstone_bricks", "cracked_moonstone_bricks", "chiseled_moonstone", "moon_lamp", "silverwood_planks",
                "lunar_dirt", "moonsilver_ore", "moonsilver_block", "moon_seal"}) cube(s);
        for (String s : new String[] {"silverwood_sapling", "nightbloom", "moon_grass"}) cross(s);

        model("block/silverwood_leaves", "{'parent':'minecraft:block/leaves','render_type':'minecraft:cutout_mipped','textures':{'all':'veilrealms:block/silverwood_leaves'}}");
        state("silverwood_leaves", "{'variants':{'':{'model':'veilrealms:block/silverwood_leaves'}}}");
        blockItem("silverwood_leaves", "silverwood_leaves");

        String log = "'textures':{'end':'veilrealms:block/silverwood_log_top','side':'veilrealms:block/silverwood_log'}}";
        model("block/silverwood_log", "{'parent':'minecraft:block/cube_column'," + log);
        model("block/silverwood_log_horizontal", "{'parent':'minecraft:block/cube_column_horizontal'," + log);
        state("silverwood_log", "{'variants':{'axis=x':{'model':'veilrealms:block/silverwood_log_horizontal','x':90,'y':90},'axis=y':{'model':'veilrealms:block/silverwood_log'},'axis=z':{'model':'veilrealms:block/silverwood_log_horizontal','x':90}}}");
        blockItem("silverwood_log", "silverwood_log");

        model("block/lunar_grass", "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/lunar_grass_top','bottom':'veilrealms:block/lunar_dirt','side':'veilrealms:block/lunar_grass_side'}}");
        state("lunar_grass", "{'variants':{'':[{'model':'veilrealms:block/lunar_grass'},{'model':'veilrealms:block/lunar_grass','y':90},{'model':'veilrealms:block/lunar_grass','y':180},{'model':'veilrealms:block/lunar_grass','y':270}]}}");
        blockItem("lunar_grass", "lunar_grass");

        for (String altar : ALTARS) {
            for (String s : new String[] {"", "_spent"}) {
                model("block/" + altar + s, "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/" + altar + "_top" + s + "','bottom':'veilrealms:block/moonstone_bricks','side':'veilrealms:block/hollow_throne_side'}}");
            }
            state(altar, "{'variants':{'spent=false':{'model':'veilrealms:block/" + altar + "'},'spent=true':{'model':'veilrealms:block/" + altar + "_spent'}}}");
            blockItem(altar, altar);
            lang.put("block.veilrealms." + altar, title(altar));
        }

        String face = "{'texture':'#portal'}";
        model("block/moonlit_portal", "{'render_type':'minecraft:translucent','textures':{'particle':'veilrealms:block/veil_portal','portal':'veilrealms:block/veil_portal'},'elements':[{'from':[0,0,0],'to':[16,13,16],'faces':{'up':" + face + ",'down':" + face + "}}]}");
        state("moonlit_portal", "{'variants':{'':{'model':'veilrealms:block/moonlit_portal'}}}");

        stairsSlabWall("moonstone_brick", "veilrealms:block/moonstone_bricks");

        dropSelf("moonstone", "moonstone_bricks", "cracked_moonstone_bricks", "chiseled_moonstone", "moon_lamp", "silverwood_planks", "silverwood_log",
                "silverwood_sapling", "nightbloom", "lunar_dirt", "moonsilver_block", "moonstone_brick_stairs", "moonstone_brick_wall");
        loot("moonstone_brick_slab", item("veilrealms:moonstone_brick_slab", ",'functions':[{'function':'minecraft:set_count','count':2,'add':false,'conditions':[{'condition':'minecraft:block_state_property','block':'veilrealms:moonstone_brick_slab','properties':{'type':'double'}}]},{'function':'minecraft:explosion_decay'}]"), "");
        loot("lunar_grass", either(SILK, "veilrealms:lunar_grass", item("veilrealms:lunar_dirt", "")), "{'condition':'minecraft:survives_explosion'}");
        loot("moonsilver_ore", either(SILK, "veilrealms:moonsilver_ore", item("veilrealms:raw_moonsilver", ",'functions':[{'function':'minecraft:apply_bonus','enchantment':'minecraft:fortune','formula':'minecraft:ore_drops'},{'function':'minecraft:explosion_decay'}]")), "");
        loot("moon_grass", item("veilrealms:moon_grass", ""), SHEARS);
        loot("silverwood_leaves", either("{'condition':'minecraft:any_of','terms':[" + SHEARS + "," + SILK + "]}", "veilrealms:silverwood_leaves",
                item("veilrealms:silverwood_sapling", ",'conditions':[{'condition':'minecraft:survives_explosion'},{'condition':'minecraft:table_bonus','enchantment':'minecraft:fortune','chances':[0.05,0.0625,0.083,0.1]}]")), "");
    }

    static void stairsSlabWall(String b, String tex) throws Exception {
        String sides = "'textures':{'bottom':'" + tex + "','top':'" + tex + "','side':'" + tex + "'}}";
        model("block/" + b + "_stairs", "{'parent':'minecraft:block/stairs'," + sides);
        model("block/" + b + "_stairs_inner", "{'parent':'minecraft:block/inner_stairs'," + sides);
        model("block/" + b + "_stairs_outer", "{'parent':'minecraft:block/outer_stairs'," + sides);
        model("block/" + b + "_slab", "{'parent':'minecraft:block/slab'," + sides);
        model("block/" + b + "_slab_top", "{'parent':'minecraft:block/slab_top'," + sides);
        state(b + "_slab", "{'variants':{'type=bottom':{'model':'veilrealms:block/" + b + "_slab'},'type=double':{'model':'" + tex + "'},'type=top':{'model':'veilrealms:block/" + b + "_slab_top'}}}");
        blockItem(b + "_slab", b + "_slab");
        blockItem(b + "_stairs", b + "_stairs");

        // same rotation table as the vanilla stair blockstates
        StringBuilder v = new StringBuilder();
        String[] facings = {"east", "south", "west", "north"};
        for (int f = 0; f < 4; f++) for (String half : new String[] {"bottom", "top"}) for (String shape : new String[] {"straight", "inner_left", "inner_right", "outer_left", "outer_right"}) {
            boolean top = half.equals("top");
            int y = f * 90;
            if (!top && shape.endsWith("left")) y += 270;
            if (top && shape.endsWith("right")) y += 90;
            y %= 360;
            String m = shape.startsWith("inner") ? "_inner" : shape.startsWith("outer") ? "_outer" : "";
            v.append(v.isEmpty() ? "" : ",").append("'facing=").append(facings[f]).append(",half=").append(half).append(",shape=").append(shape)
                    .append("':{'model':'veilrealms:block/").append(b).append("_stairs").append(m).append("'").append(top ? ",'x':180" : "").append(y != 0 ? ",'y':" + y : "")
                    .append(top || y != 0 ? ",'uvlock':true" : "").append("}");
        }
        state(b + "_stairs", "{'variants':{" + v + "}}");

        String wall = "'textures':{'wall':'" + tex + "'}}";
        model("block/" + b + "_wall_post", "{'parent':'minecraft:block/template_wall_post'," + wall);
        model("block/" + b + "_wall_side", "{'parent':'minecraft:block/template_wall_side'," + wall);
        model("block/" + b + "_wall_side_tall", "{'parent':'minecraft:block/template_wall_side_tall'," + wall);
        model("item/" + b + "_wall", "{'parent':'minecraft:block/wall_inventory'," + wall);
        StringBuilder w = new StringBuilder("{'when':{'up':'true'},'apply':{'model':'veilrealms:block/" + b + "_wall_post'}}");
        String[] dirs = {"north", "east", "south", "west"};
        for (int d = 0; d < 4; d++) for (String h : new String[] {"low", "tall"}) {
            w.append(",{'when':{'").append(dirs[d]).append("':'").append(h).append("'},'apply':{'model':'veilrealms:block/").append(b).append("_wall_side").append(h.equals("tall") ? "_tall" : "")
                    .append("'").append(d > 0 ? ",'y':" + d * 90 : "").append(",'uvlock':true}}");
        }
        state(b + "_wall", "{'multipart':[" + w + "]}");
    }

    static void items() throws Exception {
        for (String s : new String[] {"raw_moonsilver", "moonsilver_ingot", "moon_dust", "crypt_sigil", "hollow_crown_shard", "moonlit_key", "tome_shadow_step", "tome_lunar_ward",
                "moonsilver_helmet", "moonsilver_chestplate", "moonsilver_leggings", "moonsilver_boots", "shade_spawn_egg", "gravebound_knight_spawn_egg", "hollow_king_spawn_egg"}) flat(s, "generated");
        for (String s : LORDS) {
            flat(s + "_spawn_egg", "generated");
            lang.put("item.veilrealms." + s + "_spawn_egg", title(s) + " Spawn Egg");
            lang.put("entity.veilrealms." + s, title(s));
        }
        for (String s : LESSER_BOSSES) {
            flat(s + "_spawn_egg", "generated");
            lang.put("item.veilrealms." + s + "_spawn_egg", title(s) + " Spawn Egg");
            lang.put("entity.veilrealms." + s, title(s));
        }
        for (String s : new String[] {"moonsilver_sword", "moonsilver_pickaxe", "moonsilver_axe", "moonsilver_shovel", "moonsilver_hoe", "hollow_blade", "astral_blade", "moonweave_staff"}) flat(s, "handheld");
    }
    /** Everything around the three elemental gems, the robes, staffs, tomes and accessories. */
    static void materials() throws Exception {
        String M = "veilrealms:moonsilver_ingot", D = "veilrealms:moon_dust", C = "veilrealms:moonweave_cloth", S = "#c:rods/wooden", T = "#c:strings";
        for (String g : GEMS) {
            String gem = "veilrealms:" + g;
            flat(g, "generated");
            for (String o : new String[] {g + "_ore", "deepslate_" + g + "_ore"}) {
                cube(o);
                lang.put("block.veilrealms." + o, title(o));
                loot(o, either(SILK, "veilrealms:" + o, item(gem, ",'functions':[{'function':'minecraft:apply_bonus','enchantment':'minecraft:fortune','formula':'minecraft:ore_drops'},{'function':'minecraft:explosion_decay'}]")), "");
                smelt(o.replace("_ore", "") + "_smelting", "smelting", 200, "veilrealms:" + o, g, 1.0);
                smelt(o.replace("_ore", "") + "_blasting", "blasting", 100, "veilrealms:" + o, g, 1.0);
            }
            cube(g + "_block");
            dropSelf(g + "_block");
            lang.put("item.veilrealms." + g, title(g));
            lang.put("block.veilrealms." + g + "_block", "Block of " + title(g));
            shaped(g + "_block", 1, "building", "III/III/III", "I", gem);
            shapeless(g + "_from_block", g, 9, "misc", "veilrealms:" + g + "_block");
            String[] toolPatterns = {"I/I/S", "III/ S / S ", "II/IS/ S", "I/S/S", "II/ S/ S"}, armorPatterns = {"III/I I", "I I/III/III", "III/I I/I I", "I I/I I"};
            for (int i = 0; i < 5; i++) {
                flat(g + "_" + TOOLS[i], "handheld");
                shaped(g + "_" + TOOLS[i], 1, "equipment", toolPatterns[i], "I", gem, "S", S);
                lang.put("item.veilrealms." + g + "_" + TOOLS[i], title(g + "_" + TOOLS[i]));
            }
            for (int i = 0; i < 4; i++) {
                flat(g + "_" + ARMOR[i], "generated");
                shaped(g + "_" + ARMOR[i], 1, "equipment", armorPatterns[i], "I", gem);
                lang.put("item.veilrealms." + g + "_" + ARMOR[i], title(g + "_" + ARMOR[i]));
            }
            flat(g + "_staff", "handheld");
            shaped(g + "_staff", 1, "equipment", " GG/MWG/ M ", "G", gem, "M", M, "W", "veilrealms:moonweave_staff");
            lang.put("item.veilrealms." + g + "_staff", title(g + "_staff"));
        }

        flat("moonweave_cloth", "generated");
        shaped("moonweave_cloth", 2, "misc", "TDT/DWD/TDT", "T", T, "D", D, "W", "#minecraft:wool");
        lang.put("item.veilrealms.moonweave_cloth", "Moonweave Cloth");
        String[] robePatterns = {"CDC/C C", "C C/CDC/CCC", "CDC/C C/C C", "D D/C C"};
        for (int i = 0; i < 4; i++) {
            flat(ROBES[i], "generated");
            shaped(ROBES[i], 1, "equipment", robePatterns[i], "C", C, "D", D);
            lang.put("item.veilrealms." + ROBES[i], title(ROBES[i]));
        }

        flat("blank_tome", "generated");
        shaped("blank_tome", 1, "misc", " D /DBD/ D ", "D", D, "B", "minecraft:book");
        lang.put("item.veilrealms.blank_tome", "Blank Tome");
        String[][] tomes = {{"shadow_step", M, "minecraft:ender_pearl"}, {"lunar_ward", M, "minecraft:obsidian"}, {"glacial_lance", "veilrealms:frostite", "minecraft:amethyst_shard"}, {"frost_nova", "veilrealms:frostite", "minecraft:packed_ice"},
                {"chain_lightning", "veilrealms:stormite", "minecraft:lightning_rod"}, {"gale_leap", "veilrealms:stormite", "minecraft:feather"}, {"spore_burst", "veilrealms:sporite", "minecraft:fermented_spider_eye"}, {"life_bloom", "veilrealms:sporite", "minecraft:glistering_melon_slice"}};
        for (String[] t : tomes) shaped("tome_" + t[0], 1, "misc", " X /GTG/ X ", "X", t[2], "G", t[1], "T", "veilrealms:blank_tome");
        for (String t : NEW_TOMES) { flat("tome_" + t, "generated"); lang.put("item.veilrealms.tome_" + t, "Tome of " + title(t)); }

        for (String m : METALS) {
            String gem = m.equals("moonsilver") ? D : "veilrealms:" + m;
            for (String kind : new String[] {"_ring", "_amulet"}) { flat(m + kind, "generated"); lang.put("item.veilrealms." + m + kind, title(m + kind)); }
            shaped(m + "_ring", 1, "equipment", " G /M M/ M ", "G", gem, "M", M);
            shaped(m + "_amulet", 1, "equipment", " T /T T/MGM", "G", gem, "M", M, "T", T);
        }
        for (String c : CHARMS) { flat(c, "generated"); lang.put("item.veilrealms." + c, title(c)); }
        lang.put("item.veilrealms.hollow_heart", "Heart of the Hollow King");
        shaped("windstep_charm", 1, "equipment", " F /FGF/ M ", "F", "minecraft:feather", "G", "veilrealms:stormite", "M", M);
        shaped("stoneheart_charm", 1, "equipment", " F /FGF/ M ", "F", "minecraft:obsidian", "G", "veilrealms:frostite", "M", M);
        shaped("hollow_heart", 1, "equipment", " F /FGF/ M ", "F", D, "G", "veilrealms:hollow_crown_shard", "M", "veilrealms:moonsilver_block");

        // where the ores are: heights and how many veins per chunk
        ore("frostite", 6, "trapezoid", -64, 32);
        ore("stormite", 9, "uniform", 48, 220);
        ore("sporite", 6, "trapezoid", -64, 48);
    }
    static void ore(String gem, int count, String shape, int min, int max) throws Exception {
        String w = "data/veilrealms/worldgen/";
        json(w + "configured_feature/ore_" + gem, "{'type':'minecraft:ore','config':{'discard_chance_on_air_exposure':0.0,'size':5,'targets':["
                + "{'state':{'Name':'veilrealms:" + gem + "_ore'},'target':{'predicate_type':'minecraft:tag_match','tag':'minecraft:stone_ore_replaceables'}},"
                + "{'state':{'Name':'veilrealms:deepslate_" + gem + "_ore'},'target':{'predicate_type':'minecraft:tag_match','tag':'minecraft:deepslate_ore_replaceables'}}]}}");
        json(w + "placed_feature/ore_" + gem, "{'feature':'veilrealms:ore_" + gem + "','placement':[{'type':'minecraft:count','count':" + count + "},{'type':'minecraft:in_square'},{'type':'minecraft:height_range','height':{'type':'minecraft:" + shape
                + "','min_inclusive':{'absolute':" + min + "},'max_inclusive':{'absolute':" + max + "}}},{'type':'minecraft:biome'}]}");
        json("data/veilrealms/neoforge/biome_modifier/ore_" + gem, "{'type':'neoforge:add_features','biomes':'#veilrealms:has_ore/" + gem + "','features':'veilrealms:ore_" + gem + "','step':'underground_ores'}");
    }

    static void flat(String name, String parent) throws Exception {
        model("item/" + name, "{'parent':'minecraft:item/" + parent + "','textures':{'layer0':'veilrealms:item/" + name + "'}}");
    }

    // ------------------------------------------------------------------
    static void shaped(String name, int count, String category, String pattern, String... keys) throws Exception {
        String rows = Stream.of(pattern.split("/")).map(r -> "'" + r + "'").collect(Collectors.joining(","));
        StringBuilder k = new StringBuilder();
        for (int i = 0; i < keys.length; i += 2) k.append(i > 0 ? "," : "").append("'").append(keys[i]).append("':").append(ingredient(keys[i + 1]));
        json("data/veilrealms/recipe/" + name, "{'type':'minecraft:crafting_shaped','category':'" + category + "','key':{" + k + "},'pattern':[" + rows + "],'result':{'id':'veilrealms:" + name + "','count':" + count + "}}");
    }
    static String ingredient(String id) { return id.startsWith("#") ? "{'tag':'" + id.substring(1) + "'}" : "{'item':'" + id + "'}"; }
    static void shapeless(String file, String result, int count, String category, String in) throws Exception {
        json("data/veilrealms/recipe/" + file, "{'type':'minecraft:crafting_shapeless','category':'" + category + "','ingredients':[" + ingredient(in) + "],'result':{'id':'veilrealms:" + result + "','count':" + count + "}}");
    }
    static void smelt(String file, String type, int time, String in, String result, double xp) throws Exception {
        json("data/veilrealms/recipe/" + file, "{'type':'minecraft:" + type + "','category':'" + (type.equals("smelting") && result.contains("bricks") ? "blocks" : "misc") + "','cookingtime':" + time + ",'experience':" + xp + ",'ingredient':" + ingredient(in) + ",'result':{'id':'veilrealms:" + result + "'}}");
    }
    static void cut(String result, int count) throws Exception { cut("moonstone_bricks", result, count); }
    static void cut(String from, String result, int count) throws Exception {
        json("data/veilrealms/recipe/" + result + "_stonecutting", "{'type':'minecraft:stonecutting','ingredient':{'item':'veilrealms:" + from + "'},'result':{'id':'veilrealms:" + result + "','count':" + count + "}}");
    }

    // ------------------------------------------------------------------ animals and dragons
    /** Name, what it is, then what it can do. */
    static final String[][] BEASTS = {
        {"mossback", "A slow tortoise with a whole garden on its back. Nothing makes it hurry.", "Shears harvest its garden: moss, berries, flowers. It grows back, at once with bone meal", "Crops around a tame one grow faster"},
        {"magpie", "It loves everything that shines and forgets nothing it has seen.", "Brings you things that lie on the ground", "Give it a gold nugget and it flies off to find you a surprise"},
        {"highland_elk", "The best first mount. It has never seen a wall it could not jump.", "Ride it with a saddle: fast, and hold jump to leap very high", "At full speed it rams monsters out of the way", "It takes no damage from falling"},
        {"verdant_dragon", "The oldest dragon of the Overworld. Flowers open where it sleeps. Its nest is a bowl of logs below a branch.", "Breath: a storm of leaves. It hurts and slows enemies, heals your friends and lets crops grow", "Its rider heals over time"},
        {"ember_fox", "Its tail never stops burning, but it will not burn you.", "Fights at your side and sets its prey on fire", "Near a tame one, fire and lava cannot hurt you"},
        {"magma_snail", "Its shell is a furnace that has not gone out for a hundred years.", "Give a tame one anything that can be smelted. It eats it and gives it back smelted, five times faster than a furnace, and needs no coal"},
        {"ember_dragon", "Born in lava, short of temper. Its nest is a small volcano.", "Breath: fire that keeps burning", "Its rider cannot burn"},
        {"void_ray", "It sails on the wind between the end islands and is afraid of nothing below.", "Carries three through the air. It needs no saddle", "If you fall into the void, a tame one that is not sitting catches you"},
        {"blink_gecko", "You see it, you blink, and it is somewhere else.", "When you are almost dead it takes you out of the fight, once a minute", "Pet it: now and then it leaves an ender pearl"},
        {"astral_dragon", "Four wings, and stars under its skin. Its nest stands between needles of obsidian.", "Breath: enemies lose their weight and float", "Its rider falls slowly", "Second fastest of all"},
        {"moon_hare", "It has antlers and believes that nobody noticed.", "A tame one digs. Every few minutes it finds moon dust, moonsilver or something better"},
        {"lunar_owl", "It turns its head all the way around so that it misses nothing.", "Shows you every monster nearby, even through walls"},
        {"lunar_dragon", "Its wings are feathers of moonlight. It sleeps in front of a stone moon.", "Breath: moonlight that weakens enemies and lets you see them through walls", "Its rider sees in the dark"},
        {"frost_mammoth", "A wall of wool with a very good memory.", "Ride it with a saddle: three seats", "Give it a chest: sneak and click with an empty hand to open 27 slots", "Shears give brown wool"},
        {"penguin", "Clumsy on land, quick on the ice. A tame one gets a scarf.", "Swim next to it and you are as fast as a dolphin", "Near water or ice it brings you fish"},
        {"rime_dragon", "The strongest and the slowest dragon. It sleeps between the ribs of something larger.", "Breath: frost that holds enemies in place and freezes water", "Its rider takes less damage"},
        {"cloud_sheep", "Lighter than air. Shepherds of the sky tie a stone to them.", "Shears give clouds and white wool", "Hold it on a lead: you sink slowly instead of falling"},
        {"sky_whale", "The islands move out of its way. It takes a while until it trusts you.", "Carries five through the air. It needs no saddle", "Everybody on its back heals over time"},
        {"storm_dragon", "Nothing in the sky is faster. Its nest lies high on a needle of rock, with copper to call the lightning.", "Breath: lightning that jumps to two more enemies", "Its rider digs and strikes faster", "The fastest of all"},
        {"bounce_toad", "It jumps over mushrooms that are taller than houses.", "Ride it with a saddle: hold jump for the highest leaps of all", "Its tongue pulls monsters off their feet"},
        {"glimmerfly", "A small lamp that is alive.", "Catch it in a glass bottle. Let it go again and you see in the dark for three minutes"},
        {"spore_dragon", "The hat is real. It sleeps below the largest mushroom it can find.", "Breath: a cloud of poison", "Its rider is safe from poison and gets extra hearts"},
    };
    static final String[] BREEDS = {"verdant", "ember", "astral", "lunar", "rime", "storm", "spore"};
    /** What each breed eats, in the same order. */
    static final String[] FRUITS = {"moss_pear", "cinder_plum", "starfruit", "moon_grapes", "frost_berries", "thunder_lemon", "spore_fig"};
    /** Small groups of bushes, in the biomes where that breed builds its nests. */
    static void orchard(int breed, int rarity, boolean roof) throws Exception {
        String name = "fruit_" + BREEDS[breed];
        json("data/veilrealms/worldgen/configured_feature/" + name, "{'type':'minecraft:random_patch','config':{'tries':16,'xz_spread':4,'y_spread':2,'feature':{'feature':{'type':'minecraft:simple_block','config':{'to_place':{'type':'minecraft:weighted_state_provider','entries':["
                + Stream.of(1, 2).map(a -> "{'weight':" + a + ",'data':{'Name':'veilrealms:" + FRUITS[breed] + "_bush','Properties':{'age':'" + a + "'}}}").collect(Collectors.joining(","))
                + "]}}},'placement':[{'type':'minecraft:block_predicate_filter','predicate':{'type':'minecraft:matching_blocks','blocks':'minecraft:air'}}]}}}");
        json("data/veilrealms/worldgen/placed_feature/" + name, "{'feature':'veilrealms:" + name + "','placement':[{'type':'minecraft:rarity_filter','chance':" + rarity + "},"
                + (roof ? "{'type':'minecraft:count_on_every_layer','count':1}" : "{'type':'minecraft:in_square'},{'type':'minecraft:heightmap','heightmap':'WORLD_SURFACE_WG'}") + ",{'type':'minecraft:biome'}]}");
        json("data/veilrealms/neoforge/biome_modifier/" + name, "{'type':'neoforge:add_features','biomes':'#veilrealms:has_nest/" + BREEDS[breed] + "','features':'veilrealms:" + name + "','step':'vegetal_decoration'}");
    }

    static String entry(String id, int weight, int min, int max) {
        return "{'type':'minecraft:item','name':'" + (id.contains(":") ? id : "minecraft:" + id) + "','weight':" + weight + (max > 1 ? ",'functions':[{'function':'minecraft:set_count','count':{'type':'minecraft:uniform','min':" + min + ",'max':" + max + "}}]" : "") + "}";
    }
    static void table(String path, String type, String... pools) throws Exception {
        json("data/veilrealms/loot_table/" + path, "{'type':'minecraft:" + type + "','pools':[" + Stream.of(pools).map(p -> "{'rolls':1,'entries':[" + p + "]}").collect(Collectors.joining(",")) + "]}");
    }
    /** An animal lives where its tag says. */
    static void lives(String name, int weight, int min, int max, String... biomes) throws Exception {
        tag("veilrealms/tags/worldgen/biome/has_beast/" + name, biomes);
        json("data/veilrealms/neoforge/biome_modifier/beast_" + name, "{'type':'neoforge:add_spawns','biomes':'#veilrealms:has_beast/" + name + "','spawners':{'type':'veilrealms:" + name + "','weight':" + weight + ",'minCount':" + min + ",'maxCount':" + max + "}}");
    }
    /** One try in so many chunks. Below a roof the height maps are of no use. */
    static void nest(String breed, int rarity, boolean roof, String... biomes) throws Exception {
        String name = "nest_" + breed;
        tag("veilrealms/tags/worldgen/biome/has_nest/" + breed, biomes);
        json("data/veilrealms/worldgen/configured_feature/" + name, "{'type':'veilrealms:dragon_nest','config':{'breed':'" + breed + "'}}");
        json("data/veilrealms/worldgen/placed_feature/" + name, "{'feature':'veilrealms:" + name + "','placement':[{'type':'minecraft:rarity_filter','chance':" + rarity + "},"
                + (roof ? "{'type':'minecraft:count_on_every_layer','count':1}" : "{'type':'minecraft:in_square'},{'type':'minecraft:heightmap','heightmap':'WORLD_SURFACE_WG'}") + ",{'type':'minecraft:biome'}]}");
        json("data/veilrealms/neoforge/biome_modifier/" + name, "{'type':'neoforge:add_features','biomes':'#veilrealms:has_nest/" + breed + "','features':'veilrealms:" + name + "','step':'local_modifications'}");
    }
    static void comfort(String breed, String needs, String... blocks) throws Exception {
        tag("veilrealms/tags/block/comforts/" + breed, blocks);
        lang.put("egg.veilrealms." + breed + ".needs", needs);
    }

    static void beasts() throws Exception {
        for (String[] b : BEASTS) {
            lang.put("entity.veilrealms." + b[0], title(b[0]));
            lang.put("item.veilrealms." + b[0] + "_spawn_egg", title(b[0]) + " Spawn Egg");
            flat(b[0] + "_spawn_egg", "generated");
            lang.put("beast.veilrealms." + b[0] + ".about", b[1]);
            for (int i = 2; i < b.length; i++) lang.put("beast.veilrealms." + b[0] + ".can" + (i - 1), b[i]);
        }
        for (String b : BREEDS) {
            flat(b + "_egg", "generated");
            lang.put("item.veilrealms." + b + "_egg", title(b) + " Dragon Egg");
            table("entities/" + b + "_dragon", "entity", entry("veilrealms:dragon_scale", 1, 2, 5));
        }
        for (int i = 0; i < BREEDS.length; i++) {
            String fruit = FRUITS[i], bush = fruit + "_bush";
            flat(fruit, "generated");
            lang.put("item.veilrealms." + fruit, title(fruit));
            lang.put("block.veilrealms." + bush, title(bush));
            for (int age = 0; age < 3; age++) model("block/" + bush + "_" + age, "{'parent':'minecraft:block/cross','render_type':'minecraft:cutout','textures':{'cross':'veilrealms:block/" + bush + "_" + age + "'}}");
            state(bush, "{'variants':{" + Stream.of(0, 1, 2).map(a -> "'age=" + a + "':{'model':'veilrealms:block/" + bush + "_" + a + "'}").collect(Collectors.joining(",")) + "}}");
            loot(bush, "{'type':'minecraft:alternatives','children':[" + item("veilrealms:" + fruit, ",'conditions':[{'condition':'minecraft:block_state_property','block':'veilrealms:" + bush + "','properties':{'age':'2'}}],'functions':[{'function':'minecraft:set_count','count':{'type':'minecraft:uniform','min':2,'max':3}}]") + "," + item("veilrealms:" + fruit, "") + "]}", "");
        }
        tag("veilrealms/tags/item/dragon_fruits", FRUITS);
        tag("veilrealms/tags/block/fruit_ground", "#minecraft:dirt", "#minecraft:nylium", "#minecraft:sand", "minecraft:farmland", "minecraft:moss_block", "minecraft:netherrack", "minecraft:soul_sand", "minecraft:soul_soil", "minecraft:basalt", "minecraft:blackstone", "minecraft:magma_block", "minecraft:end_stone", "minecraft:snow_block",
                "lunar_grass", "lunar_dirt", "moonstone", "frostmoss", "permafrost", "rimestone", "sky_grass", "sky_soil", "spore_grass", "#veilrealms:mushroom_ground", "#veilrealms:sky_ground");
        for (String i : new String[] {"dragon_saddle", "dragon_scale", "iron_dragon_armor", "moonsilver_dragon_armor", "diamond_dragon_armor", "beast_journal", "glimmer_bottle", "veil_map"}) {
            flat(i, "generated");
            lang.put("item.veilrealms." + i, title(i));
        }
        lang.put("item.veilrealms.glimmer_bottle", "Glimmerfly in a Bottle");
        model("item/beast_whistle", "{'parent':'minecraft:item/generated','textures':{'layer0':'veilrealms:item/beast_whistle'},'overrides':[{'predicate':{'veilrealms:full':1},'model':'veilrealms:item/beast_whistle_full'}]}");
        flat("beast_whistle_full", "generated");

        shaped("dragon_saddle", 1, "equipment", "LLL/LIL/I I", "L", "minecraft:leather", "I", "minecraft:iron_ingot");
        for (String[] m : new String[][] {{"iron", "minecraft:iron_ingot"}, {"moonsilver", "veilrealms:moonsilver_ingot"}, {"diamond", "minecraft:diamond"}}) shaped(m[0] + "_dragon_armor", 1, "equipment", " M /MSM/MSM", "M", m[1], "S", "veilrealms:dragon_scale");
        shaped("beast_whistle", 1, "equipment", "GS/BG", "G", "minecraft:gold_ingot", "S", "minecraft:string", "B", "minecraft:bone");
        shaped("beast_journal", 1, "misc", "F/B", "F", "minecraft:feather", "B", "minecraft:book");
        shaped("veil_map", 1, "misc", "PAP/PCP/PPP", "P", "minecraft:paper", "A", "minecraft:amethyst_shard", "C", "minecraft:compass");

        table("gameplay/mossback_garden", "gift", entry("moss_block", 1, 1, 2), String.join(",", entry("sweet_berries", 6, 2, 4), entry("glow_berries", 5, 2, 3), entry("red_mushroom", 4, 1, 2), entry("brown_mushroom", 4, 1, 2), entry("azalea", 3, 1, 1), entry("flowering_azalea", 2, 1, 1), entry("spore_blossom", 1, 1, 1)),
                String.join(",", entry("poppy", 3, 1, 2), entry("cornflower", 3, 1, 2), entry("oxeye_daisy", 3, 1, 2), entry("allium", 2, 1, 2), entry("lily_of_the_valley", 2, 1, 1), entry("wheat_seeds", 3, 1, 3)));
        table("gameplay/magpie_find", "gift", String.join(",", entry("iron_nugget", 10, 2, 6), entry("copper_ingot", 8, 1, 3), entry("amethyst_shard", 7, 1, 3), entry("lapis_lazuli", 6, 1, 4), entry("string", 5, 1, 3), entry("glowstone_dust", 5, 1, 3), entry("veilrealms:moon_dust", 4, 1, 2), entry("emerald", 4, 1, 2),
                entry("iron_ingot", 4, 1, 2), entry("name_tag", 2, 1, 1), entry("diamond", 1, 1, 1), entry("veilrealms:moonsilver_ring", 1, 1, 1)));
        table("gameplay/moon_hare_dig", "gift", String.join(",", entry("veilrealms:moon_dust", 12, 1, 3), entry("veilrealms:raw_moonsilver", 7, 1, 2), entry("bone", 4, 1, 2), entry("amethyst_shard", 4, 1, 2), entry("flint", 3, 1, 2), entry("golden_carrot", 2, 1, 1), entry("diamond", 1, 1, 1)));
        table("entities/highland_elk", "entity", entry("leather", 1, 1, 3));
        table("entities/frost_mammoth", "entity", entry("leather", 1, 2, 4), entry("brown_wool", 1, 1, 3));
        table("entities/bounce_toad", "entity", entry("slime_ball", 1, 1, 3));
        table("entities/magma_snail", "entity", entry("magma_cream", 1, 1, 2));
        table("entities/cloud_sheep", "entity", entry("white_wool", 1, 1, 1));
        table("entities/moon_hare", "entity", entry("veilrealms:moon_dust", 1, 1, 1));
        table("entities/mossback", "entity", entry("moss_block", 1, 1, 2));

        lives("mossback", 8, 1, 2, "#minecraft:is_forest", "#minecraft:is_jungle", "minecraft:swamp", "minecraft:mangrove_swamp");
        lives("magpie", 6, 2, 3, "#minecraft:is_forest", "#minecraft:is_savanna", "minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", "minecraft:cherry_grove");
        lives("highland_elk", 9, 2, 4, "#minecraft:is_taiga", "#minecraft:is_mountain", "#minecraft:is_hill", "minecraft:plains", "minecraft:sunflower_plains", "minecraft:snowy_plains");
        lives("ember_fox", 40, 1, 2, "#minecraft:is_nether");
        lives("magma_snail", 35, 1, 2, "minecraft:nether_wastes", "minecraft:basalt_deltas", "minecraft:crimson_forest");
        lives("void_ray", 10, 1, 1, "minecraft:end_highlands", "minecraft:end_midlands", "minecraft:end_barrens", "minecraft:small_end_islands");
        lives("blink_gecko", 14, 2, 3, "minecraft:end_highlands", "minecraft:end_midlands");
        lives("moon_hare", 12, 2, 4, "silver_forest", "hollow_barrens");
        lives("lunar_owl", 9, 1, 2, "silver_forest", "moonlit_crags");
        lives("frost_mammoth", 8, 2, 3, "glacier_fields", "frostpine_hollow", "soul_barrens");
        lives("penguin", 12, 3, 5, "glacier_fields", "crystal_gardens", "frostpine_hollow");
        lives("cloud_sheep", 12, 2, 4, "sunlit_meadows", "golden_groves", "cloudfields");
        lives("sky_whale", 4, 1, 1, "sunlit_meadows", "golden_groves", "cloudfields", "stormreach");
        lives("bounce_toad", 10, 1, 3, "spore_marsh", "glowcap_forest", "rosecap_groves");
        lives("glimmerfly", 12, 3, 5, "spore_marsh", "glowcap_forest", "rosecap_groves", "blighted_barrens");

        nest("verdant", 80, false, "#minecraft:is_forest", "#minecraft:is_jungle", "#minecraft:is_taiga", "#minecraft:is_savanna", "minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", "minecraft:cherry_grove");
        nest("ember", 200, true, "#minecraft:is_nether");
        nest("astral", 110, false, "minecraft:end_highlands", "minecraft:end_midlands");
        nest("lunar", 450, false, "silver_forest", "hollow_barrens", "moonlit_crags");
        nest("rime", 230, true, "glacier_fields", "frostpine_hollow", "crystal_gardens", "soul_barrens");
        nest("storm", 120, false, "sunlit_meadows", "golden_groves", "cloudfields", "stormreach");
        nest("spore", 220, false, "spore_marsh", "glowcap_forest", "rosecap_groves", "blighted_barrens");

        for (int i = 0; i < BREEDS.length; i++) orchard(i, 14, i == 1 || i == 4);

        comfort("verdant", "moss, leaves or hay", "minecraft:moss_block", "minecraft:moss_carpet", "#minecraft:leaves", "minecraft:hay_block");
        comfort("ember", "magma, lava or a campfire", "minecraft:magma_block", "minecraft:lava", "minecraft:campfire", "minecraft:fire");
        comfort("astral", "amethyst, purpur or an end rod", "minecraft:amethyst_block", "minecraft:purpur_block", "minecraft:purpur_pillar", "minecraft:end_rod");
        comfort("lunar", "a moon lamp, nightbloom or moonstone", "moon_lamp", "nightbloom", "moonstone", "moonstone_bricks", "lunar_grass");
        comfort("rime", "ice or snow", "#minecraft:ice", "minecraft:snow_block", "minecraft:powder_snow", "minecraft:snow");
        comfort("storm", "a lightning rod, copper or a storm cloud", "minecraft:lightning_rod", "minecraft:copper_block", "minecraft:cut_copper", "storm_cloud", "stormglass");
        comfort("spore", "mushroom blocks, mycelium or glowshrooms", "minecraft:mushroom_stem", "minecraft:red_mushroom_block", "minecraft:brown_mushroom_block", "minecraft:mycelium", "glowshroom", "glowcap", "rosecap", "spore_lamp");
        String[] dragons = Stream.of(BREEDS).map(b -> b + "_dragon").toArray(String[]::new);
        tag("veilrealms/tags/entity_type/dragons", dragons);
        tag("veilrealms/tags/entity_type/beasts", Stream.of(BEASTS).map(b -> b[0]).toArray(String[]::new));
        tag("veilrealms/tags/item/dragon_eggs", Stream.of(BREEDS).map(b -> b + "_egg").toArray(String[]::new));

        adv("beast_journal", "root", "beast_journal", "task", "Wild at Heart", "Craft a Beast Journal. It tells you what every animal likes (Y by default)", has("veilrealms:beast_journal"));
        adv("veil_map", "root", "veil_map", "task", "Know Your Way", "Craft a Veil Map from paper, an amethyst shard and a compass, then use it", has("veilrealms:veil_map"));
        adv("friend", "beast_journal", "beast_whistle", "task", "Best Friends", "Tame one of the new animals with its favorite food", tamed("#veilrealms:beasts"));
        adv("dragon_egg", "beast_journal", "verdant_egg", "goal", "Finders Keepers", "Take an egg out of a dragon nest. The mother will notice", has("#veilrealms:dragon_eggs"));
        adv("dragon_friend", "friend", "dragon_scale", "goal", "How to Train Them", "Win a dragon: hatch an egg, or tire out a wild one and feed it", tamed("#veilrealms:dragons"));
        adv("dragon_rider", "dragon_friend", "dragon_saddle", "goal", "Dragon Rider", "Saddle your grown dragon and climb on its back",
                "{'trigger':'minecraft:started_riding','conditions':{'player':[{'condition':'minecraft:entity_properties','entity':'this','predicate':{'vehicle':{'type':'#veilrealms:dragons'}}}]}}");
        adv("all_dragons", "dragon_rider", "astral_egg", "challenge", "Seven of a Kind", "Win a dragon from every world", tamed("#veilrealms:dragons"));
        json("data/veilrealms/advancement/all_dragons", "{'parent':'veilrealms:dragon_rider','criteria':{" + Stream.of(dragons).map(d -> "'" + d + "':" + tamed("veilrealms:" + d)).collect(Collectors.joining(",")) + "},'display':{'icon':{'id':'veilrealms:astral_egg'},'frame':'challenge','title':{'translate':'advancements.veilrealms.all_dragons.title'},'description':{'translate':'advancements.veilrealms.all_dragons.description'}}}");

        String[][] rest = {
            {"entity.veilrealms.dragon_egg", "Dragon Egg"}, {"item.veilrealms.dragon_egg.tip", "Put it down and it hatches in 20 minutes"}, {"item.veilrealms.dragon_egg.likes", "In 5 minutes next to %s"},
            {"item.veilrealms.beast_whistle", "Beast Whistle"}, {"item.veilrealms.beast_whistle.tip", "Use on your animal to take it along, even into another world"}, {"item.veilrealms.beast_whistle.full", "Use to let it out"},
            {"item.veilrealms.beast_journal", "Beast Journal"}, {"item.veilrealms.beast_journal.tip", "Use to read about every animal and dragon"}, {"item.veilrealms.glimmer_bottle.tip", "Let it go to see in the dark for 3 minutes"},
            {"item.veilrealms.veil_map.tip1", "Use to show or hide the map in the corner of your screen"}, {"item.veilrealms.veil_map.tip2", "Sneak and use to change the zoom"}, {"item.veilrealms.veil_map.open", "Open"}, {"item.veilrealms.veil_map.tip3", "Press %s for the large map"}, {"key.veilrealms.map", "Open large map"}, {"message.veilrealms.no_map", "You need a Veil Map for that"}, {"screen.veilrealms.map.me", "To me"}, {"screen.veilrealms.map.far", "%s blocks away"}, {"screen.veilrealms.map.beaten", "Beaten"}, {"screen.veilrealms.map.help", "Drag to move, scroll to zoom"}, {"hud.veilrealms.map.place", "%s, %sm"},
            {"key.veilrealms.journal", "Open beast journal"}, {"key.veilrealms.breath", "Dragon: breathe"}, {"key.veilrealms.descend", "Flying mount: down"},
            {"message.veilrealms.beast.tamed", "%s is now your friend"}, {"message.veilrealms.beast.stays", "%s stays here"}, {"message.veilrealms.beast.follows", "%s follows you"}, {"message.veilrealms.beast.afraid", "%s is afraid of %s and lets you down"},
            {"message.veilrealms.dragon.tired", "%s is exhausted. Quick, feed it: %s"}, {"message.veilrealms.dragon.proud", "%s is too proud. Tire it out in a fight first"}, {"message.veilrealms.dragon.no_scales", "%s has no loose scales yet"},
            {"message.veilrealms.egg.well", "%s%% warm. It feels well here"}, {"message.veilrealms.egg.cold", "%s%% warm. It would be faster next to %s"}, {"message.veilrealms.egg.mother", "%s saw that"},
            {"message.veilrealms.magpie.searches", "%s is looking for something for you"}, {"message.veilrealms.snail.full", "%s is still busy with something else"}, {"message.veilrealms.ray.caught", "%s caught you"}, {"message.veilrealms.gecko.rescue", "%s took you out of there"},
            {"message.veilrealms.whistle.stranger", "It only listens to its own owner"}, {"message.veilrealms.whistle.no_room", "There is not enough room here"},
            {"beast.veilrealms.win", "How to win it"}, {"beast.veilrealms.win.animal", "Feed it %s until it trusts you. Sneak and click: it stays or follows. Empty hand: pet it"},
            {"beast.veilrealms.win.dragon", "Hatch its egg, or fight a wild one until it is exhausted, then feed it %s. That fruit grows on bushes in its own world, often a few beside its nest. A wild one gives up before it dies"},
            {"beast.veilrealms.can", "What it can do"}, {"beast.veilrealms.loves", "Loves"}, {"beast.veilrealms.seats", "Seats %s"}, {"beast.veilrealms.friend", "Friend"}, {"beast.veilrealms.stranger", "Not a friend yet"}, {"beast.veilrealms.friends", "%s of %s friends"},
            {"beast.veilrealms.egg", "Its egg"}, {"beast.veilrealms.egg.text", "Hatches four times faster next to %s. Feed the young one and it grows faster. A brush gives you scales for armor"},
            {"beast.veilrealms.fly", "Flying"}, {"beast.veilrealms.fly.text", "Put a Dragon Saddle on a grown one. Up: %s, down: %s, faster: %s, breathe: %s. It has room for two"},
            {"beast.veilrealms.world.overworld", "Overworld"}, {"beast.veilrealms.world.nether", "Nether"}, {"beast.veilrealms.world.end", "End"}, {"beast.veilrealms.world.moonlit", "Moonlit"}, {"beast.veilrealms.world.frozen", "Frozen"}, {"beast.veilrealms.world.sky", "Sky"}, {"beast.veilrealms.world.fungal", "Fungal"},
        };
        for (String[] r : rest) lang.put(r[0], r[1]);
    }
    static String tamed(String type) { return "{'trigger':'minecraft:tame_animal','conditions':{'entity':[{'condition':'minecraft:entity_properties','entity':'this','predicate':{'type':'" + type + "'}}]}}"; }

    /** Astra and the Four Witches. */
    static final String[] RELIC_SWORDS = {"moonfang_sabre", "silk_rapier", "cragbreaker", "avalanche", "tempest_edge", "nightwing_blade", "tidefang", "forsaken_greatsword"};
    /** The weapons and magic items of the bosses, see Relics.java. */
    static void relics() throws Exception {
        // twice the pixels and nearly twice the size of an ordinary sword
        model("item/great_weapon", "{'parent':'minecraft:item/handheld','display':{"
                + "'thirdperson_righthand':{'rotation':[0,-90,55],'translation':[0,8.5,1.5],'scale':[1.5,1.5,1.1]},'thirdperson_lefthand':{'rotation':[0,90,-55],'translation':[0,8.5,1.5],'scale':[1.5,1.5,1.1]},"
                + "'firstperson_righthand':{'rotation':[0,-90,25],'translation':[1.6,4.0,0.4],'scale':[0.84,0.84,0.7]},'firstperson_lefthand':{'rotation':[0,90,-25],'translation':[1.6,4.0,0.4],'scale':[0.84,0.84,0.7]}}}");
        for (String s : RELIC_SWORDS) {
            boolean great = s.equals("cragbreaker") || s.equals("avalanche") || s.equals("forsaken_greatsword");
            model("item/" + s, "{'parent':'" + (great ? "veilrealms:item/great_weapon" : "minecraft:item/handheld") + "','textures':{'layer0':'veilrealms:item/" + s + "'}}");
            lang.put("item.veilrealms." + s, title(s));
        }
        for (String s : new String[] {"seers_orb", "moon_hourglass", "wild_card", "hydra_skull", "mana_flask"}) { flat(s, "generated"); lang.put("item.veilrealms." + s, title(s)); }
        flat("storm_fan", "handheld"); lang.put("item.veilrealms.storm_fan", "Storm Fan");
        lang.put("item.veilrealms.seers_orb", "Seer\u2019s Orb");
        String[][] texts = {
                {"moonfang_sabre", "Every third hit bites a second time", "Howl: you and your friends run and strike faster", "From the Moonfang Alpha"},
                {"silk_rapier", "Every hit makes slow", "Throw a net over everything in front of you", "From the Silk Matron"},
                {"cragbreaker", null, "Strike the ground and throw everything around you into the air", "From the Crag Colossus"},
                {"avalanche", "Three hits freeze a monster", "A huge snowball rolls ahead", "From the Yeti"},
                {"tempest_edge", "Every fourth hit sends lightning through up to four monsters", "Lightning strikes where you look", "From the Dragoon"},
                {"nightwing_blade", null, "Shoot seven feathers side by side", "Made with the feathers of the Dark Angel"},
                {"tidefang", "Hits monsters below half health harder and heals you", "Pull everything around you close. Bosses stay where they are", "From the Shadow Shark"},
                {"forsaken_greatsword", null, "A golden wave cuts through everything", "From the Forsaken Knight"},
                {"seers_orb", null, "See every monster through the walls for 10 seconds", "From the Pale Seer"},
                {"moon_hourglass", null, "All your spells are ready again at once", "Made with a shard of the Hollow King\u2019s crown"},
                {"storm_fan", null, "A whirlwind runs ahead and throws monsters into the air", "From the Tornado Witch"},
                {"wild_card", null, "Red wounds, yellow stuns, green heals you. You never know which", "From the Magician"},
                {"hydra_skull", null, "Spit poison three times. It stays on the ground", "From the Hydra"}};
        for (String[] t : texts) {
            if (t[1] != null) lang.put("item.veilrealms." + t[0] + ".edge", t[1]);
            lang.put("item.veilrealms." + t[0] + ".power", "Use: " + t[2]);
            lang.put("item.veilrealms." + t[0] + ".hint1", t[3]);
        }
        flat("pocket_rift", "generated"); lang.put("item.veilrealms.pocket_rift", "Pocket Rift");
        lang.put("item.veilrealms.pocket_rift.power", "Use: a small black hole pulls monsters together"); lang.put("item.veilrealms.pocket_rift.hint1", "From Void");
        String[][] armor = {
                {"frostleap_boots", "Frostleap Boots", "The monkey never looked before it leapt", "From the Icy Monkey", "Light Feet", "Higher jumps and softer falls", "You run faster"},
                {"bloodfrost_leggings", "Bloodfrost Leggings", "One life was not enough for Vech", "From Vech", "Blood Thirst", "Blows on monsters heal you: 12% of", "the damage, at most one heart"},
                {"dragonfire_chestplate", "Dragonfire Chestplate", "The heart of an exile still burns in it", "From Jenivia", "Dragon Heart", "Half the damage from fire", "Whoever strikes you burns"},
                {"fallen_wings", "Fallen Wings", "The angel fell. The wings did not", "From the Dark Angel", "Night Flight", "Jump again in the air to glide"},
                {"pandeas_mask", "Pandea\u2019s Mask", "Nobody knows which half is real", "From Pandea", "Shadow Double", "Every 15 seconds your shadow", "takes one blow for you"}};
        for (String[] t : armor) {
            flat(t[0], "generated"); lang.put("item.veilrealms." + t[0], t[1]);
            lang.put("item.veilrealms." + t[0] + ".lore", t[2]); lang.put("item.veilrealms." + t[0] + ".hint1", t[3]); lang.put("item.veilrealms." + t[0] + ".gift", t[4]);
            for (int i = 5; i < t.length; i++) lang.put("item.veilrealms." + t[0] + ".tip" + (i - 4), t[i]);
        }
        // sets: name, a line about it, then what the full set does. ArmorTooltip and StatsScreen show them
        String[][] sets = {{"moonsilver", "Moonsilver Set", "It remembers the light of every moon", "+3 mana per second", "Falls hurt 60% less", "At night and in the Moonlit Realm:", "speed and night vision"},
                {"frostite", "Frostite Set", "Cold that no fire can melt", "40% less fire damage", "Attackers are slowed", "You never freeze"},
                {"stormite", "Stormite Set", "It hums before the thunder comes", "You run faster and jump higher", "Falls do not hurt"},
                {"sporite", "Sporite Set", "It is still growing", "40% less shadow damage", "Poison does not work on you", "Heals half a heart every 4 seconds"},
                {"arcane", "Arcane Set", "Every stitch is a quiet spell", "Spells cost 25% less mana", "+3 mana per second"}};
        for (String[] t : sets) {
            lang.put("set.veilrealms." + t[0], t[1]); lang.put("set.veilrealms." + t[0] + ".lore", t[2]);
            for (int i = 3; i < t.length; i++) lang.put("set.veilrealms." + t[0] + "." + (i - 2), t[i]);
        }
        String[][] stats = {{"health", "Health", "How much damage you survive"}, {"armor", "Armor", "Holds back blows and arrows"}, {"toughness", "Toughness", "Keeps armor strong against heavy blows"},
                {"knockback", "Knockback Resist", "How much of a push you ignore"}, {"protection", "Magic Protection", "How much less magic hurts you. 80% at most"},
                {"mana", "Mana", "What spells and magic items cost"}, {"regen", "Mana per Second", "How fast your mana comes back"}, {"power", "Spell Power", "How strong your spells and magic items are"},
                {"cost", "Spell Cost", "How much of their mana your spells need"}, {"jump", "Jump Strength", "100% is a normal jump"}, {"fall", "Safe Fall", "So many blocks you fall without damage"},
                {"speed", "Speed", "100% is normal walking"}, {"damage", "Damage", "One full blow with what you hold, without its enchantments"}, {"attack_speed", "Attack Speed", "Full blows in a second"},
                {"dps", "Damage per Sec", "Damage times attack speed"}, {"reach", "Reach", "How many blocks away you can strike"}};
        for (String[] t : stats) { lang.put("stat.veilrealms." + t[0], t[1]); lang.put("stat.veilrealms." + t[0] + ".about", t[2]); }
        lang.put("screen.veilrealms.stats", "Stats"); lang.put("key.veilrealms.stats", "Open stats");
        lang.put("screen.veilrealms.stats.defense", "Defense"); lang.put("screen.veilrealms.stats.attack", "Attack"); lang.put("screen.veilrealms.stats.magic", "Magic"); lang.put("screen.veilrealms.stats.movement", "Movement");
        lang.put("screen.veilrealms.stats.base", "Everybody has %s"); lang.put("screen.veilrealms.stats.gear", "Base %s, gear and effects %s"); lang.put("screen.veilrealms.stats.blocks", "A blow of 10 loses %s%% of its damage");
        lang.put("screen.veilrealms.stats.none", "Armor sets and boss armor show their powers here");
        StringBuilder signs = new StringBuilder();
        for (int row = 0; row < 2; row++) { signs.append(row == 0 ? "\"" : ", \""); for (int i = 0; i < 16; i++) signs.append("\\u" + Integer.toHexString(0xE000 + row * 16 + i)); signs.append('"'); }
        json("assets/veilrealms/font/icons", "{'providers':[{'type':'bitmap','file':'veilrealms:font/icons.png','height':8,'ascent':7,'chars':[" + signs + "]}]}");
        lang.put("item.veilrealms.hollow_blade.hint1", "From the Hollow King"); lang.put("item.veilrealms.icy_scythe.hint1", "From the Frozen Sorcerer"); lang.put("item.veilrealms.inferno_dagger.hint1", "From Ghastanious");
        lang.put("message.veilrealms.shadow_took_it", "Your shadow took the blow");
        lang.put("item.veilrealms.black_feather.hint1", "Nightwing Blade: four around a Stormite Sword");
        lang.put("item.veilrealms.mana_flask.tip", "Drink to get %s mana back");
        lang.put("item.veilrealms.relic.cost", "%s mana, ready again after %s s");
        lang.put("item.veilrealms.relic.rest", "Costs no mana, ready again after %s s");
        lang.put("message.veilrealms.seer", "Monsters nearby: %s");
        lang.put("message.veilrealms.all_ready", "All your spells are ready already");
        lang.put("message.veilrealms.card.0", "Red: damage"); lang.put("message.veilrealms.card.1", "Yellow: stun"); lang.put("message.veilrealms.card.2", "Green: healing");
        shaped("nightwing_blade", 1, "equipment", " F /FSF/ F ", "F", "veilrealms:black_feather", "S", "veilrealms:stormite_sword");
        shaped("moon_hourglass", 1, "equipment", "MDM/GCG/MDM", "M", "veilrealms:moonsilver_ingot", "D", "veilrealms:moon_dust", "G", "minecraft:glass", "C", "veilrealms:hollow_crown_shard");
        shaped("mana_flask", 1, "misc", "DFD/ B ", "D", "veilrealms:moon_dust", "F", "veilrealms:nightbloom", "B", "minecraft:glass_bottle");
    }

    static void celestial() throws Exception {
        String[][] names = {{"astra", "Astra"}, {"velgria", "Velgria, the Iron Witch"}, {"ravenna", "Ravenna, the Crimson Witch"}, {"elysara", "Elysara, the Arcane Witch"}, {"seraphine", "Seraphine, the Sacred Witch"}};
        for (String[] n : names) {
            flat(n[0] + "_spawn_egg", "generated");
            lang.put("entity.veilrealms." + n[0], n[1]);
            lang.put("item.veilrealms." + n[0] + "_spawn_egg", title(n[0]) + " Spawn Egg");
        }
        flat("astral_sigil", "generated");
        shaped("astral_sigil", 1, "misc", " C /ESR/ P ", "C", "veilrealms:hollow_crown_shard", "E", "veilrealms:ember_heart", "S", "minecraft:nether_star", "R", "veilrealms:rift_core", "P", "veilrealms:plague_heart");
        String[][] texts = {
            {"entity.veilrealms.astral_object", "Star"}, {"entity.veilrealms.astral_echo", "Astra"}, {"gui.veilrealms.astral_gauge", "Astral Gauge"},
            {"item.veilrealms.astral_sigil", "Astral Sigil"}, {"item.veilrealms.astral_sigil.tip1", "Use on the ground: calls the Four Witches. Astra comes when all four have fallen"}, {"item.veilrealms.astral_sigil.tip2", "Sneak and use: all five at once"},
            {"skill.veilrealms.astral_annihilation", "Astral Annihilation"}, {"skill.veilrealms.gravity_collapse", "Gravity Collapse"}, {"skill.veilrealms.starfall", "Starfall"}, {"skill.veilrealms.cosmic_chains", "Cosmic Chains"}, {"skill.veilrealms.dimensional_rift", "Dimensional Rift"},
            {"skill.veilrealms.nova_burst", "Nova Burst"}, {"skill.veilrealms.celestial_echo", "Celestial Echo"}, {"skill.veilrealms.reality_shift", "Reality Shift"}, {"skill.veilrealms.temporal_reversal", "Temporal Reversal"}, {"skill.veilrealms.absolute_authority", "Absolute Authority"},
            {"skill.veilrealms.false_reality", "False Reality"}, {"skill.veilrealms.celestial_judgment", "Celestial Judgment"}, {"skill.veilrealms.eternal_eclipse", "Eternal Eclipse"}, {"skill.veilrealms.genesis", "Genesis"}, {"skill.veilrealms.astral_overflow", "Astral Overflow"},
            {"skill.veilrealms.star_alignment", "Star Alignment"}, {"skill.veilrealms.fractured_dimension", "Fractured Dimension"}, {"skill.veilrealms.final_equation", "The Final Equation"}, {"skill.veilrealms.stillness", "Beyond the Absolute"},
            {"skill.veilrealms.omniversal_collapse", "OMNIVERSAL COLLAPSE"}, {"skill.veilrealms.omniversal_collapse.sub", "The End of Existence"}, {"skill.veilrealms.absolute_zero", "ABSOLUTE ZERO"}, {"skill.veilrealms.absolute_zero.sub", "The Final Law"},
            {"message.veilrealms.astra.phase2", "Celestial Dominion: the stars around you give and take"}, {"message.veilrealms.astra.phase3", "The Distortion: do not believe your eyes"}, {"message.veilrealms.astra.phase4", "Astral Trial"}, {"message.veilrealms.astra.phase5", "Supernova: stay away from the burning edge"},
            {"message.veilrealms.astra.phase6", "Absolute Authority: her true form"}, {"message.veilrealms.astra.phase7", "Beyond the Absolute"},
            {"message.veilrealms.astra.weak", "%s of %s constellations restored. Her defence is broken for a while"}, {"message.veilrealms.astra.cancelled", "You found the way out. Her next ultimate is gone"}, {"message.veilrealms.astra.wrath", "You failed. Astra grows stronger"},
            {"message.veilrealms.astra.adapts", "Astra gets used to this attack. Use another one"}, {"message.veilrealms.astra.fragment0", "Star Fragment: strength"}, {"message.veilrealms.astra.fragment1", "Star Fragment: speed"}, {"message.veilrealms.astra.fragment2", "Star Fragment: life"},
            {"message.veilrealms.astra.fragment3", "Star Fragment: protection"}, {"message.veilrealms.astra.fragment4", "Star Fragment: her gauge and her resistance fall"}, {"message.veilrealms.astra.reversal", "She remembers this moment. Soon everything will be as it is now"},
            {"message.veilrealms.astra.law0", "Her law: everything is heavy"}, {"message.veilrealms.astra.law1", "Her law: nothing has weight"}, {"message.veilrealms.astra.law2", "Her law: the world tilts"},
            {"message.veilrealms.astra.false", "Only one is real. Her halo is golden"}, {"message.veilrealms.astra.found", "You found her. Double damage for 3.5 s"}, {"message.veilrealms.astra.judgment", "Get out of the middle"}, {"message.veilrealms.astra.eclipse", "Night falls. Stand in one of the lights"},
            {"message.veilrealms.astra.genesis", "Do not look at the light"}, {"message.veilrealms.astra.overflow", "The Astral Gauge is full. Stay between the beams"}, {"message.veilrealms.astra.collapse", "The sky breaks"}, {"message.veilrealms.astra.flee", "Run to the edge"},
            {"message.veilrealms.astra.zero", "Everything stops"}, {"message.veilrealms.astra.chance", "Her last wall is gone. End it"}, {"message.veilrealms.astra.mode", "She still stands behind her walls. They fall one by one"},
            {"message.veilrealms.star_alignment.title", "Star Alignment"}, {"message.veilrealms.star_alignment.begin", "Restore the constellation"}, {"message.veilrealms.star_alignment.watch", "Round %s of %s: remember the order"}, {"message.veilrealms.star_alignment.now", "Touch the stars in the same order"},
            {"message.veilrealms.star_alignment.right", "The stars align"}, {"message.veilrealms.star_alignment.wrong", "The constellation breaks"},
            {"message.veilrealms.final_equation.title", "The Final Equation"}, {"message.veilrealms.final_equation.begin", "Break her three walls"}, {"message.veilrealms.final_equation.watch", "Round %s of %s: remember the order"}, {"message.veilrealms.final_equation.now", "Touch the runes in the same order"},
            {"message.veilrealms.final_equation.right", "One of her walls breaks"}, {"message.veilrealms.final_equation.wrong", "The wall stands"},
            {"message.veilrealms.fractured_dimension.title", "Fractured Dimension"}, {"message.veilrealms.fractured_dimension.begin", "Reach the golden gate before time runs out"}, {"message.veilrealms.fractured_dimension.law0", "Gravity is normal"}, {"message.veilrealms.fractured_dimension.law1", "Gravity is weak"},
            {"message.veilrealms.fractured_dimension.law2", "Gravity pulls to one side"}, {"message.veilrealms.fractured_dimension.law3", "Gravity pulls to the other side"},
            {"message.veilrealms.coven.fallen", "%s has fallen. %s left"}, {"message.veilrealms.coven.astra", "The four pillars are broken. Astra descends"}, {"message.veilrealms.coven.already", "They are already here"}, {"message.veilrealms.coven.called", "The Four Witches answer"}, {"message.veilrealms.coven.all", "The Absolute and her guardians answer"},
            {"message.veilrealms.coven.fortress", "Fortress of Eternity: they take little damage for 10 s"}, {"message.veilrealms.coven.aegis", "Absolute Aegis: nothing can hurt %s for 4 s"}, {"message.veilrealms.coven.moon", "Wrath of the Crimson Moon"}, {"message.veilrealms.coven.overdrive", "Carnage Overdrive"},
            {"message.veilrealms.coven.distort", "Spatial Distortion"}, {"message.veilrealms.coven.apocalypse", "Arcane Apocalypse"}, {"message.veilrealms.coven.genesis", "Forbidden Genesis"}, {"message.veilrealms.coven.benediction", "Heaven\u2019s Benediction"},
            {"message.veilrealms.coven.resurrection", "Seraphine calls the dead. Strike her"}, {"message.veilrealms.coven.broken", "The ritual is broken"}, {"message.veilrealms.coven.returned", "%s has returned"},
        };
        for (String[] t : texts) lang.put(t[0], t[1]);
        String[][] hints = {
            {"item.veilrealms.astral_blade", "Blade of the Last Star"}, {"item.veilrealms.astral_blade.tip", "Use to let stars fall on up to 4 enemies in front of you"},
            {"message.veilrealms.ending.title", "The Veil Is Whole"},
            {"message.veilrealms.ending.line1", "Her light goes out, and the sky above you is only a sky."}, {"message.veilrealms.ending.line2", "Four crowns lie in the dust. Nobody picks them up."},
            {"message.veilrealms.ending.line3", "The gates stay open, and the stars belong to all."}, {"message.veilrealms.ending.line4", "Thank you for playing Veilrealms."},
            {"message.veilrealms.ending.all", "Astra, the last star, was defeated by %s"},
            {"message.veilrealms.next.hollow_king", "The next realm is Frozen. Craft a Frozen Key: Frostite, an ender pearl and a Hollow Crown Shard. Frostite grows deep below cold lands of the Overworld"},
            {"message.veilrealms.next.jenivia", "The Sky Islands are next. Craft a Sky Key: Stormite, an ender pearl and an Ember Heart. Stormite grows in mountains of the Overworld"},
            {"message.veilrealms.next.void", "The next realm is the Fungal Forest. Craft a Fungal Key: Sporite, an ender pearl and a Rift Core. Sporite grows below jungles, swamps and dark forests of the Overworld"},
            {"message.veilrealms.next.pandea", "All four lords are gone, and the stars have noticed. A nether star between a Hollow Crown Shard, an Ember Heart, a Rift Core and a Plague Heart makes the Astral Sigil"},
            {"item.veilrealms.frostite.hint1", "Found deep below cold lands of the Overworld"}, {"item.veilrealms.frostite.hint2", "Part of the Frozen Key"},
            {"item.veilrealms.stormite.hint1", "Found in mountains and hills of the Overworld"}, {"item.veilrealms.stormite.hint2", "Part of the Sky Key"},
            {"item.veilrealms.sporite.hint1", "Found below jungles, swamps, dark forests and in lush caves"}, {"item.veilrealms.sporite.hint2", "Part of the Fungal Key"},
            {"item.veilrealms.hollow_crown_shard.hint1", "Frozen Key: with Frostite and an ender pearl"}, {"item.veilrealms.hollow_crown_shard.hint2", "Keep one for the Astral Sigil"},
            {"item.veilrealms.ember_heart.hint1", "Sky Key: with Stormite and an ender pearl"}, {"item.veilrealms.ember_heart.hint2", "Keep one for the Astral Sigil"},
            {"item.veilrealms.rift_core.hint1", "Fungal Key: with Sporite and an ender pearl"}, {"item.veilrealms.rift_core.hint2", "Keep one for the Astral Sigil"},
            {"item.veilrealms.plague_heart.hint1", "Part of the Astral Sigil, which calls the last fight"},
        };
        for (String[] t : hints) lang.put(t[0], t[1]);
    }

    static void recipes() throws Exception {
        String ingot = "veilrealms:moonsilver_ingot", stick = "#c:rods/wooden", bricks = "veilrealms:moonstone_bricks";
        shaped("moonlit_key", 1, "misc", " A / P / G ", "A", "minecraft:amethyst_shard", "P", "minecraft:ender_pearl", "G", "#c:ingots/gold");
        flat("boss_encyclopedia", "generated");
        shaped("boss_encyclopedia", 1, "misc", "A/B", "A", "minecraft:amethyst_shard", "B", "minecraft:book");
        shaped("moonweave_staff", 1, "equipment", " DI/ SD/S  ", "D", "veilrealms:moon_dust", "I", ingot, "S", stick);
        shaped("moonsilver_sword", 1, "equipment", "I/I/S", "I", ingot, "S", stick);
        shaped("moonsilver_pickaxe", 1, "equipment", "III/ S / S ", "I", ingot, "S", stick);
        shaped("moonsilver_axe", 1, "equipment", "II/IS/ S", "I", ingot, "S", stick);
        shaped("moonsilver_shovel", 1, "equipment", "I/S/S", "I", ingot, "S", stick);
        shaped("moonsilver_hoe", 1, "equipment", "II/ S/ S", "I", ingot, "S", stick);
        shaped("moonsilver_helmet", 1, "equipment", "III/I I", "I", ingot);
        shaped("moonsilver_chestplate", 1, "equipment", "I I/III/III", "I", ingot);
        shaped("moonsilver_leggings", 1, "equipment", "III/I I/I I", "I", ingot);
        shaped("moonsilver_boots", 1, "equipment", "I I/I I", "I", ingot);
        shaped("moonsilver_block", 1, "building", "III/III/III", "I", ingot);
        shapeless("moonsilver_ingot_from_block", "moonsilver_ingot", 9, "misc", "veilrealms:moonsilver_block");
        smelt("moonsilver_ingot_smelting", "smelting", 200, "veilrealms:raw_moonsilver", "moonsilver_ingot", 0.9);
        smelt("moonsilver_ingot_blasting", "blasting", 100, "veilrealms:raw_moonsilver", "moonsilver_ingot", 0.9);
        smelt("cracked_moonstone_bricks", "smelting", 200, bricks, "cracked_moonstone_bricks", 0.1);
        shaped("moonstone_bricks", 4, "building", "MM/MM", "M", "veilrealms:moonstone");
        shaped("chiseled_moonstone", 1, "building", "S/S", "S", "veilrealms:moonstone_brick_slab");
        shaped("moonstone_brick_stairs", 4, "building", "#  /## /###", "#", bricks);
        shaped("moonstone_brick_slab", 6, "building", "###", "#", bricks);
        shaped("moonstone_brick_wall", 6, "misc", "###/###", "#", bricks);
        cut("moonstone_brick_stairs", 1); cut("moonstone_brick_slab", 2); cut("moonstone_brick_wall", 1); cut("chiseled_moonstone", 1);
        shaped("moon_lamp", 2, "building", "MDM/DGD/MDM", "M", "veilrealms:moonstone", "D", "veilrealms:moon_dust", "G", "minecraft:glowstone");
        shapeless("silverwood_planks", "silverwood_planks", 4, "building", "veilrealms:silverwood_log");
    }

    // ------------------------------------------------------------------ the Frozen Underworld
    static final String[] RIME = {"rimestone", "rimestone_bricks", "cracked_rimestone_bricks", "chiseled_rimestone", "rimestone_brick_stairs", "rimestone_brick_slab", "rimestone_brick_wall", "rimestone_frostite_ore", "frost_lamp", "frostglow"};
    static final String[] FROZEN_MOBS = {"rimebound", "frost_wraith", "frost_giant"};
    static final String[] FROZEN_BOSSES = {"icy_monkey", "frozen_sorcerer", "yeti", "vech"}, FROZEN_ALTARS = {"banana_idol", "rime_altar", "yeti_cairn", "bloodfrost_altar"}, FROZEN_LAIRS = {"frozen_canopy", "rime_sanctum", "yeti_hollow", "bloodfrost_graves"};

    static void frozen() throws Exception {
        String[] cubes = {"rimestone", "rimestone_bricks", "cracked_rimestone_bricks", "chiseled_rimestone", "frost_lamp", "frostglow", "permafrost", "frostpine_planks", "rimestone_frostite_ore"};
        for (String s : cubes) cube(s);
        for (String s : new String[] {"frostpine_sapling", "soulbloom", "rime_fern"}) cross(s);
        stairsSlabWall("rimestone_brick", "veilrealms:block/rimestone_bricks");
        model("block/frostpine_leaves", "{'parent':'minecraft:block/leaves','render_type':'minecraft:cutout_mipped','textures':{'all':'veilrealms:block/frostpine_leaves'}}");
        state("frostpine_leaves", "{'variants':{'':{'model':'veilrealms:block/frostpine_leaves'}}}");
        blockItem("frostpine_leaves", "frostpine_leaves");
        String log = "'textures':{'end':'veilrealms:block/frostpine_log_top','side':'veilrealms:block/frostpine_log'}}";
        model("block/frostpine_log", "{'parent':'minecraft:block/cube_column'," + log);
        model("block/frostpine_log_horizontal", "{'parent':'minecraft:block/cube_column_horizontal'," + log);
        state("frostpine_log", "{'variants':{'axis=x':{'model':'veilrealms:block/frostpine_log_horizontal','x':90,'y':90},'axis=y':{'model':'veilrealms:block/frostpine_log'},'axis=z':{'model':'veilrealms:block/frostpine_log_horizontal','x':90}}}");
        blockItem("frostpine_log", "frostpine_log");
        model("block/frostmoss", "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/frostmoss_top','bottom':'veilrealms:block/permafrost','side':'veilrealms:block/frostmoss_side'}}");
        state("frostmoss", "{'variants':{'':[{'model':'veilrealms:block/frostmoss'},{'model':'veilrealms:block/frostmoss','y':90},{'model':'veilrealms:block/frostmoss','y':180},{'model':'veilrealms:block/frostmoss','y':270}]}}");
        blockItem("frostmoss", "frostmoss");
        for (String s : new String[] {"", "_spent"}) model("block/ember_altar" + s, "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/ember_altar_top" + s + "','bottom':'minecraft:block/polished_blackstone_bricks','side':'veilrealms:block/ember_altar_side'}}");
        state("ember_altar", "{'variants':{'spent=false':{'model':'veilrealms:block/ember_altar'},'spent=true':{'model':'veilrealms:block/ember_altar_spent'}}}");
        blockItem("ember_altar", "ember_altar");
        for (String altar : FROZEN_ALTARS) {
            for (String s : new String[] {"", "_spent"}) model("block/" + altar + s, "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/" + altar + "_top" + s + "','bottom':'veilrealms:block/rimestone_bricks','side':'veilrealms:block/rime_altar_side'}}");
            state(altar, "{'variants':{'spent=false':{'model':'veilrealms:block/" + altar + "'},'spent=true':{'model':'veilrealms:block/" + altar + "_spent'}}}");
            blockItem(altar, altar);
            lang.put("block.veilrealms." + altar, title(altar));
        }
        flat("banana", "generated");
        flat("icy_scythe", "handheld");
        lang.put("item.veilrealms.banana", "Frozen Banana");
        lang.put("item.veilrealms.icy_scythe", "Icy Scythe");
        String face = "{'texture':'#portal'}";
        model("block/frozen_portal", "{'render_type':'minecraft:translucent','textures':{'particle':'veilrealms:block/frozen_portal','portal':'veilrealms:block/frozen_portal'},'elements':[{'from':[0,0,0],'to':[16,13,16],'faces':{'up':" + face + ",'down':" + face + "}}]}");
        state("frozen_portal", "{'variants':{'':{'model':'veilrealms:block/frozen_portal'}}}");

        dropSelf("rimestone", "rimestone_bricks", "cracked_rimestone_bricks", "chiseled_rimestone", "rimestone_brick_stairs", "rimestone_brick_wall", "frost_lamp", "frostglow", "permafrost", "frostpine_planks", "frostpine_log", "frostpine_sapling", "soulbloom");
        loot("rimestone_brick_slab", item("veilrealms:rimestone_brick_slab", ",'functions':[{'function':'minecraft:set_count','count':2,'add':false,'conditions':[{'condition':'minecraft:block_state_property','block':'veilrealms:rimestone_brick_slab','properties':{'type':'double'}}]},{'function':'minecraft:explosion_decay'}]"), "");
        loot("frostmoss", either(SILK, "veilrealms:frostmoss", item("veilrealms:permafrost", "")), "{'condition':'minecraft:survives_explosion'}");
        loot("rimestone_frostite_ore", either(SILK, "veilrealms:rimestone_frostite_ore", item("veilrealms:frostite", ",'functions':[{'function':'minecraft:apply_bonus','enchantment':'minecraft:fortune','formula':'minecraft:ore_drops'},{'function':'minecraft:explosion_decay'}]")), "");
        loot("rime_fern", item("veilrealms:rime_fern", ""), SHEARS);
        loot("frostpine_leaves", either("{'condition':'minecraft:any_of','terms':[" + SHEARS + "," + SILK + "]}", "veilrealms:frostpine_leaves",
                item("veilrealms:frostpine_sapling", ",'conditions':[{'condition':'minecraft:survives_explosion'},{'condition':'minecraft:table_bonus','enchantment':'minecraft:fortune','chances':[0.05,0.0625,0.083,0.1]}]")), "");

        for (String s : new String[] {"frozen_key", "ember_heart"}) { flat(s, "generated"); lang.put("item.veilrealms." + s, title(s)); }
        for (String s : all(FROZEN_MOBS, FROZEN_BOSSES)) {
            flat(s + "_spawn_egg", "generated");
            lang.put("item.veilrealms." + s + "_spawn_egg", title(s) + " Spawn Egg");
            lang.put("entity.veilrealms." + s, title(s));
        }
        String bricks = "veilrealms:rimestone_bricks";
        shaped("frozen_key", 1, "misc", " F / P / C ", "F", "veilrealms:frostite", "P", "minecraft:ender_pearl", "C", "veilrealms:hollow_crown_shard");
        shaped("rimestone_bricks", 4, "building", "MM/MM", "M", "veilrealms:rimestone");
        shaped("chiseled_rimestone", 1, "building", "S/S", "S", "veilrealms:rimestone_brick_slab");
        shaped("rimestone_brick_stairs", 4, "building", "#  /## /###", "#", bricks);
        shaped("rimestone_brick_slab", 6, "building", "###", "#", bricks);
        shaped("rimestone_brick_wall", 6, "misc", "###/###", "#", bricks);
        for (String s : new String[] {"rimestone_brick_stairs", "rimestone_brick_wall", "chiseled_rimestone"}) cut("rimestone_bricks", s, 1);
        cut("rimestone_bricks", "rimestone_brick_slab", 2);
        smelt("cracked_rimestone_bricks", "smelting", 200, bricks, "cracked_rimestone_bricks", 0.1);
        shaped("frost_lamp", 4, "building", "MGM/GMG/MGM", "M", "veilrealms:rimestone", "G", "veilrealms:frostglow");
        shapeless("frostpine_planks", "frostpine_planks", 4, "building", "veilrealms:frostpine_log");
        smelt("rimestone_frostite_smelting", "smelting", 200, "veilrealms:rimestone_frostite_ore", "frostite", 1.0);
        smelt("rimestone_frostite_blasting", "blasting", 100, "veilrealms:rimestone_frostite_ore", "frostite", 1.0);

        for (String s : new String[] {"rimestone", "rimestone_bricks", "cracked_rimestone_bricks", "chiseled_rimestone", "rimestone_brick_stairs", "rimestone_brick_slab", "rimestone_brick_wall", "rimestone_frostite_ore", "frost_lamp", "frostglow", "permafrost",
                "frostmoss", "frostpine_log", "frostpine_planks", "frostpine_leaves", "frostpine_sapling", "soulbloom", "rime_fern", "ember_altar", "frozen_portal"}) lang.put("block.veilrealms." + s, title(s));
        for (String s : new String[] {"frostpine_hollow", "glacier_fields", "soul_barrens", "crystal_gardens", "ember_depths"}) lang.put("biome.veilrealms." + s, title(s));
        for (String s : all(new String[] {"ember_keep", "rime_tower", "giant_camp"}, FROZEN_LAIRS)) lang.put("structure.veilrealms." + s, title(s));
    }

    // ------------------------------------------------------------------ the Sky Islands
    static final String[] GALE = {"galestone", "galestone_bricks", "cracked_galestone_bricks", "chiseled_galestone", "galestone_brick_stairs", "galestone_brick_slab", "galestone_brick_wall", "galestone_stormite_ore", "gale_lamp", "stormglass", "gale_vent"};
    static final String[] FUNGAL_BOSSES = {"magician", "shadow_shark", "hydra", "forsaken_knight"}, FUNGAL_ALTARS = {"magic_hat", "sunken_idol", "serpent_idol", "forsaken_altar"}, FUNGAL_LAIRS = {"phantom_theatre", "abyssal_mire", "serpent_sanctum", "forsaken_citadel"};
    static final String[] SKY_BOSSES = {"tornado_witch", "ghastanious", "dragoon", "dark_angel"}, SKY_ALTARS = {"storm_cauldron", "infernal_brazier", "dragon_beacon", "seraph_altar"}, SKY_LAIRS = {"tempest_coven", "inferno_crater", "storm_roost", "fallen_cathedral"};
    static final String[] SKY_MOBS = {"zephyr", "stormhawk", "temple_sentinel"}, SKY_BIOMES = {"sunlit_meadows", "golden_groves", "cloudfields", "stormreach"};

    static void sky() throws Exception {
        for (String s : new String[] {"galestone", "galestone_bricks", "cracked_galestone_bricks", "chiseled_galestone", "gale_lamp", "stormglass", "cloud", "storm_cloud", "sky_soil", "galewood_planks", "galestone_stormite_ore"}) cube(s);
        for (String s : new String[] {"galewood_sapling", "sunpetal", "wind_reed"}) cross(s);
        stairsSlabWall("galestone_brick", "veilrealms:block/galestone_bricks");
        model("block/galewood_leaves", "{'parent':'minecraft:block/leaves','render_type':'minecraft:cutout_mipped','textures':{'all':'veilrealms:block/galewood_leaves'}}");
        state("galewood_leaves", "{'variants':{'':{'model':'veilrealms:block/galewood_leaves'}}}");
        blockItem("galewood_leaves", "galewood_leaves");
        String log = "'textures':{'end':'veilrealms:block/galewood_log_top','side':'veilrealms:block/galewood_log'}}";
        model("block/galewood_log", "{'parent':'minecraft:block/cube_column'," + log);
        model("block/galewood_log_horizontal", "{'parent':'minecraft:block/cube_column_horizontal'," + log);
        state("galewood_log", "{'variants':{'axis=x':{'model':'veilrealms:block/galewood_log_horizontal','x':90,'y':90},'axis=y':{'model':'veilrealms:block/galewood_log'},'axis=z':{'model':'veilrealms:block/galewood_log_horizontal','x':90}}}");
        blockItem("galewood_log", "galewood_log");
        model("block/sky_grass", "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/sky_grass_top','bottom':'veilrealms:block/sky_soil','side':'veilrealms:block/sky_grass_side'}}");
        state("sky_grass", "{'variants':{'':[{'model':'veilrealms:block/sky_grass'},{'model':'veilrealms:block/sky_grass','y':90},{'model':'veilrealms:block/sky_grass','y':180},{'model':'veilrealms:block/sky_grass','y':270}]}}");
        blockItem("sky_grass", "sky_grass");
        model("block/gale_vent", "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/gale_vent_top','bottom':'veilrealms:block/galestone_bricks','side':'veilrealms:block/gale_vent_side'}}");
        state("gale_vent", "{'variants':{'':{'model':'veilrealms:block/gale_vent'}}}");
        blockItem("gale_vent", "gale_vent");
        for (String s : new String[] {"", "_spent"}) model("block/rift_altar" + s, "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/rift_altar_top" + s + "','bottom':'minecraft:block/polished_blackstone_bricks','side':'veilrealms:block/rift_altar_side'}}");
        state("rift_altar", "{'variants':{'spent=false':{'model':'veilrealms:block/rift_altar'},'spent=true':{'model':'veilrealms:block/rift_altar_spent'}}}");
        blockItem("rift_altar", "rift_altar");
        String face = "{'texture':'#portal'}";
        model("block/sky_portal", "{'render_type':'minecraft:translucent','textures':{'particle':'veilrealms:block/sky_portal','portal':'veilrealms:block/sky_portal'},'elements':[{'from':[0,0,0],'to':[16,13,16],'faces':{'up':" + face + ",'down':" + face + "}}]}");
        state("sky_portal", "{'variants':{'':{'model':'veilrealms:block/sky_portal'}}}");

        dropSelf("galestone", "galestone_bricks", "cracked_galestone_bricks", "chiseled_galestone", "galestone_brick_stairs", "galestone_brick_wall", "gale_lamp", "stormglass", "gale_vent", "cloud", "storm_cloud", "sky_soil", "galewood_planks", "galewood_log", "galewood_sapling", "sunpetal");
        loot("galestone_brick_slab", item("veilrealms:galestone_brick_slab", ",'functions':[{'function':'minecraft:set_count','count':2,'add':false,'conditions':[{'condition':'minecraft:block_state_property','block':'veilrealms:galestone_brick_slab','properties':{'type':'double'}}]},{'function':'minecraft:explosion_decay'}]"), "");
        loot("sky_grass", either(SILK, "veilrealms:sky_grass", item("veilrealms:sky_soil", "")), "{'condition':'minecraft:survives_explosion'}");
        loot("galestone_stormite_ore", either(SILK, "veilrealms:galestone_stormite_ore", item("veilrealms:stormite", ",'functions':[{'function':'minecraft:apply_bonus','enchantment':'minecraft:fortune','formula':'minecraft:ore_drops'},{'function':'minecraft:explosion_decay'}]")), "");
        loot("wind_reed", item("veilrealms:wind_reed", ""), SHEARS);
        loot("galewood_leaves", either("{'condition':'minecraft:any_of','terms':[" + SHEARS + "," + SILK + "]}", "veilrealms:galewood_leaves",
                item("veilrealms:galewood_sapling", ",'conditions':[{'condition':'minecraft:survives_explosion'},{'condition':'minecraft:table_bonus','enchantment':'minecraft:fortune','chances':[0.05,0.0625,0.083,0.1]}]")), "");

        for (String altar : SKY_ALTARS) {
            String bottom = altar.equals("storm_cauldron") ? "veilrealms:block/galestone_bricks" : altar.equals("dragon_beacon") ? "minecraft:block/deepslate_bricks" : "minecraft:block/polished_blackstone_bricks";
            for (String s : new String[] {"", "_spent"}) model("block/" + altar + s, "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/" + altar + "_top" + s + "','bottom':'" + bottom + "','side':'veilrealms:block/" + altar + "_side'}}");
            state(altar, "{'variants':{'spent=false':{'model':'veilrealms:block/" + altar + "'},'spent=true':{'model':'veilrealms:block/" + altar + "_spent'}}}");
            blockItem(altar, altar);
            lang.put("block.veilrealms." + altar, title(altar));
        }
        for (String s : SKY_LAIRS) lang.put("structure.veilrealms." + s, title(s));
        for (String s : SKY_BOSSES) {
            flat(s + "_spawn_egg", "generated");
            lang.put("item.veilrealms." + s + "_spawn_egg", title(s) + " Spawn Egg");
            lang.put("entity.veilrealms." + s, title(s));
        }
        flat("inferno_dagger", "handheld");
        flat("black_feather", "generated");
        for (String s : new String[] {"inferno_dagger", "black_feather"}) lang.put("item.veilrealms." + s, title(s));
        flat("skysail", "handheld");
        for (String s : new String[] {"sky_key", "rift_core"}) flat(s, "generated");
        for (String s : new String[] {"sky_key", "rift_core", "skysail"}) lang.put("item.veilrealms." + s, title(s));
        for (String s : SKY_MOBS) {
            flat(s + "_spawn_egg", "generated");
            lang.put("item.veilrealms." + s + "_spawn_egg", title(s) + " Spawn Egg");
            lang.put("entity.veilrealms." + s, title(s));
        }
        String bricks = "veilrealms:galestone_bricks";
        shaped("sky_key", 1, "misc", " S / P / H ", "S", "veilrealms:stormite", "P", "minecraft:ender_pearl", "H", "veilrealms:ember_heart");
        shaped("skysail", 1, "equipment", "CCC/S S/ G ", "C", "veilrealms:moonweave_cloth", "S", "#c:rods/wooden", "G", "veilrealms:stormite");
        shaped("galestone_bricks", 4, "building", "MM/MM", "M", "veilrealms:galestone");
        shaped("chiseled_galestone", 1, "building", "S/S", "S", "veilrealms:galestone_brick_slab");
        shaped("galestone_brick_stairs", 4, "building", "#  /## /###", "#", bricks);
        shaped("galestone_brick_slab", 6, "building", "###", "#", bricks);
        shaped("galestone_brick_wall", 6, "misc", "###/###", "#", bricks);
        for (String s : new String[] {"galestone_brick_stairs", "galestone_brick_wall", "chiseled_galestone"}) cut("galestone_bricks", s, 1);
        cut("galestone_bricks", "galestone_brick_slab", 2);
        smelt("cracked_galestone_bricks", "smelting", 200, bricks, "cracked_galestone_bricks", 0.1);
        shaped("gale_lamp", 4, "building", "MGM/GMG/MGM", "M", "veilrealms:galestone", "G", "veilrealms:stormglass");
        shaped("gale_vent", 2, "building", "BFB/BSB/BBB", "B", bricks, "F", "minecraft:feather", "S", "veilrealms:stormite");
        shapeless("galewood_planks", "galewood_planks", 4, "building", "veilrealms:galewood_log");
        smelt("galestone_stormite_smelting", "smelting", 200, "veilrealms:galestone_stormite_ore", "stormite", 1.0);
        smelt("galestone_stormite_blasting", "blasting", 100, "veilrealms:galestone_stormite_ore", "stormite", 1.0);

        for (String s : all(GALE, new String[] {"cloud", "storm_cloud", "sky_soil", "sky_grass", "galewood_log", "galewood_planks", "galewood_leaves", "galewood_sapling", "sunpetal", "wind_reed", "rift_altar", "sky_portal"})) lang.put("block.veilrealms." + s, title(s));
        for (String s : SKY_BIOMES) lang.put("biome.veilrealms." + s, title(s));
        for (String s : new String[] {"rift_temple", "wind_shrine", "storm_ship"}) lang.put("structure.veilrealms." + s, title(s));
    }

    // ------------------------------------------------------------------ the Fungal Forest
    static final String[] SPORESTONE = {"sporestone", "sporestone_bricks", "cracked_sporestone_bricks", "chiseled_sporestone", "sporestone_brick_stairs", "sporestone_brick_slab", "sporestone_brick_wall", "sporestone_sporite_ore"};
    static final String[] CAPS = {"glowcap", "rosecap", "mirecap", "blightcap", "cap_gills", "spore_lamp"};
    static final String[] SEMI_BOSSES = {"elderthorn", "cinderhorn", "starless", "lantern_keeper", "rimeclaw", "skylash", "sporemother"}, ESSENCES = {"thornheart", "cinder_core", "starless_eye", "keepers_flame", "rimeclaw_shell", "storm_plume", "living_spore"};

    /** Proving grounds, their semi-bosses, quests and the mastery of spells. */
    static void trials() throws Exception {
        cube("trial_stone");
        lang.put("block.veilrealms.trial_stone", "Trial Stone");
        for (String s : ESSENCES) { flat(s, "generated"); lang.put("item.veilrealms." + s, title(s)); }
        lang.put("item.veilrealms.keepers_flame", "Keeper\u2019s Flame");
        for (String s : SEMI_BOSSES) {
            flat(s + "_spawn_egg", "generated");
            lang.put("item.veilrealms." + s + "_spawn_egg", title(s) + " Spawn Egg");
            lang.put("entity.veilrealms." + s, title(s));
        }
        String home = "veilrealms/tags/worldgen/biome/has_structure/";
        tag(home + "elder_grove", "minecraft:plains", "minecraft:sunflower_plains", "minecraft:meadow", "minecraft:savanna", "minecraft:forest", "minecraft:flower_forest", "minecraft:birch_forest", "minecraft:old_growth_birch_forest", "minecraft:dark_forest", "minecraft:taiga", "minecraft:old_growth_pine_taiga", "minecraft:old_growth_spruce_taiga", "minecraft:snowy_plains", "minecraft:snowy_taiga", "minecraft:cherry_grove", "minecraft:jungle", "minecraft:sparse_jungle");
        tag(home + "cinder_pit", "minecraft:nether_wastes", "minecraft:soul_sand_valley", "minecraft:crimson_forest", "minecraft:warped_forest", "minecraft:basalt_deltas");
        tag(home + "starless_ring", "minecraft:end_highlands", "minecraft:end_midlands");
        tag(home + "lantern_court", "silver_forest", "hollow_barrens", "moonlit_crags");
        tag(home + "rimeclaw_basin", "frostpine_hollow", "crystal_gardens", "glacier_fields", "soul_barrens");
        tag(home + "skylash_nest", SKY_BIOMES);
        tag(home + "sporemother_hollow", FUNGAL_BIOMES);
        String[] bosses = {"thornheart", "cinder_core", "starless_eye", "keepers_flame", "rimeclaw_shell", "storm_plume", "living_spore"};
        String[] names = {"The Forest Fights Back", "Red Rag", "Lights Out", "Last Orders", "Shell Shock", "Grounded", "Family Dinner"};
        for (int i = 0; i < SEMI_BOSSES.length; i++) adv(SEMI_BOSSES[i], "root", bosses[i], "goal", names[i], "Defeat the " + title(SEMI_BOSSES[i]) + " on its proving ground", kill(SEMI_BOSSES[i]));
        String[][] texts = {
            {"structure.veilrealms.elder_grove", "Elder Grove"}, {"structure.veilrealms.cinder_pit", "Cinder Pit"}, {"structure.veilrealms.starless_ring", "Starless Ring"}, {"structure.veilrealms.lantern_court", "Lantern Court"}, {"structure.veilrealms.rimeclaw_basin", "Rimeclaw Basin"}, {"structure.veilrealms.skylash_nest", "Skylash Nest"}, {"structure.veilrealms.sporemother_hollow", "Sporemother Hollow"},
            {"quest.veilrealms.world.overworld", "Overworld"}, {"quest.veilrealms.world.nether", "Nether"}, {"quest.veilrealms.world.end", "The End"}, {"quest.veilrealms.world.moonlit", "Moonlit Realm"}, {"quest.veilrealms.world.frozen", "Frozen"}, {"quest.veilrealms.world.sky", "Sky Islands"}, {"quest.veilrealms.world.fungal", "Fungal Forest"},
            {"quest.veilrealms.hunt", "Defeat %s enemies with spells in: %s"}, {"quest.veilrealms.find", "Find the %s"}, {"quest.veilrealms.win", "Lay %s x %s on its Trial Stone and defeat %s"},
            {"message.veilrealms.quest.hunt", "Quest in %s: %s of %s"}, {"message.veilrealms.quest.done", "Quest done: %s"}, {"message.veilrealms.quest.xp", "All your spells gain %s experience"}, {"message.veilrealms.quest.elsewhere", "You have to be there first: %s"},
            {"message.veilrealms.trial.kept", "Trial of %s: %s of %s casts are kept. Beat %4$s again for the rest"}, {"message.veilrealms.trial.passed", "Trial passed: %s, for the rank %s"}, {"message.veilrealms.trial.count", "Trial of %s: %s of %s"}, {"message.veilrealms.trial.ready", "Trial of %s: %s of %s. Now defeat %4$s"},
            {"message.veilrealms.trial.offering", "The stone wants %s x %s. Then %s comes"}, {"message.veilrealms.trial.awake", "It is already awake"}, {"message.veilrealms.trial.nowhere", "The stone is silent in this world"}, {"message.veilrealms.trial.hunt", "The stone does not know you. Defeat %s more enemies with spells here (%s)"},
            {"mastery.veilrealms.novice", "Novice"}, {"mastery.veilrealms.apprentice", "Apprentice"}, {"mastery.veilrealms.expert", "Expert"}, {"mastery.veilrealms.master", "Master"}, {"mastery.veilrealms.grandmaster", "Grandmaster"}, {"mastery.veilrealms.supreme", "Sorcerer Supreme"},
            {"message.veilrealms.mastery", "%s has reached %s"}, {"message.veilrealms.mastery.form", "New power: %s"}, {"message.veilrealms.mastery.supreme", "%s is now %s of %s"},
            {"screen.veilrealms.mastery", "Mastery"}, {"screen.veilrealms.quests", "Quests"}, {"screen.veilrealms.quest_title", "Quests of the Worlds"}, {"key.veilrealms.quests", "Open quests"},
            {"screen.veilrealms.rise", "Rise to %s"}, {"screen.veilrealms.next", "Next: %s"}, {"screen.veilrealms.bonus", "+%s%% power, -%s%% mana and cooldown"}, {"screen.veilrealms.supreme", "The highest rank. Nobody knows this spell better."}, {"screen.veilrealms.gains", "New: %s"},
            {"screen.veilrealms.need.xp", "Practice: %s of %s"}, {"screen.veilrealms.need.bosses", "Defeat:"}, {"screen.veilrealms.need.trials", "Beat, with %s good casts each:"}, {"screen.veilrealms.trial_casts", "%s %s/%s"},
            {"screen.veilrealms.way", "Show the way"}, {"screen.veilrealms.offering", "Offering"}, {"screen.veilrealms.prize", "Prize"}, {"screen.veilrealms.wins", "Beaten: %s"}, {"screen.veilrealms.health", "Health %s"},
            {"spell.veilrealms.moon_bolt.master", "Two smaller bolts fly beside it"}, {"spell.veilrealms.moon_bolt.supreme", "Every bolt bursts and hits all around"},
            {"spell.veilrealms.shadow_step.master", "Shadows tear at enemies where you leave and where you arrive"}, {"spell.veilrealms.shadow_step.supreme", "Nothing can hurt you for half a second"},
            {"spell.veilrealms.lunar_ward.master", "Shields every player close by as well"}, {"spell.veilrealms.lunar_ward.supreme", "The ward holds back twice as much damage"},
            {"spell.veilrealms.glacial_lance.master", "Ice splinters fly from everybody it hits"}, {"spell.veilrealms.glacial_lance.supreme", "Three lances at once"},
            {"spell.veilrealms.frost_nova.master", "Reaches 10 blocks far"}, {"spell.veilrealms.frost_nova.supreme", "Enemies that are slowed already take double damage"},
            {"spell.veilrealms.chain_lightning.master", "Jumps to eight more"}, {"spell.veilrealms.chain_lightning.supreme", "Does not get weaker from jump to jump"},
            {"spell.veilrealms.gale_leap.master", "Your take-off throws everybody around away"}, {"spell.veilrealms.gale_leap.supreme", "Farther, and you run faster for 5 seconds"},
            {"spell.veilrealms.spore_burst.master", "A much wider cloud"}, {"spell.veilrealms.spore_burst.supreme", "A stronger rot, and every victim heals you"},
            {"spell.veilrealms.life_bloom.master", "Also removes poison, wither, slowness and weakness"}, {"spell.veilrealms.life_bloom.supreme", "Reaches twice as far and leaves a shield"},
            {"guide.veilrealms.elderthorn.about", "A tree that got up and walked. Green rings: roots come out of the ground."}, {"guide.veilrealms.elderthorn.tip", "When it stands still and glows it grows back. Burn it or hit it hard: it is dazed and takes double damage."},
            {"guide.veilrealms.cinderhorn.about", "A bull of slag and fire. The red line shows where it will run."}, {"guide.veilrealms.cinderhorn.tip", "Stand in front of a wall and step aside. With its head in the wall it takes double damage."},
            {"guide.veilrealms.starless.about", "What is left where a star went out. It pulls everything in and then bursts."}, {"guide.veilrealms.starless.tip", "Run out of the purple circle. After the burst it is empty and takes double damage."},
            {"guide.veilrealms.lantern_keeper.about", "It keeps the last lights of the court. In the dark it goes round you and strikes."}, {"guide.veilrealms.lantern_keeper.tip", "Follow the sparks. Step out of the yellow fan, then strike: double damage."},
            {"guide.veilrealms.rimeclaw.about", "A crab under a shell of ice. From in front only a third of the damage gets through."}, {"guide.veilrealms.rimeclaw.tip", "Run behind it while its claw is stuck. After its spin it lies open: double damage."},
            {"guide.veilrealms.skylash.about", "A bird of thunder. Out of reach for swords, and lightning falls wherever you stand."}, {"guide.veilrealms.skylash.tip", "Leave the golden circle when it dives. On the ground it takes double damage for 5 seconds."},
            {"guide.veilrealms.sporemother.about", "The mother of all sporelings. Her children heal her for as long as they live."}, {"guide.veilrealms.sporemother.tip", "Kill the children first. After her leap she takes double damage for 3 seconds."},
        };
        for (String[] t : texts) lang.put(t[0], t[1]);
        quests();
    }

    /** Title and a line for every quest that is not the same in all worlds, and what the travelers say. */
    static void quests() throws Exception {
        flat("traveler_spawn_egg", "generated");
        lang.put("item.veilrealms.traveler_spawn_egg", "Traveler Spawn Egg");
        lang.put("entity.veilrealms.traveler", "Traveler");
        String[] keys = {"gather", "more", "craft", "slay"}, others = {"rescue", "bring", "favour", "legend"}, lines = {"help", "thanks", "bring", "gift"};
        // world, name, camp, its name; titles and lines of the four; titles of the other four; what the traveler says
        String[][][] worlds = {
            {{"overworld", "Wren the Herbalist", "herbalist_hut", "Herbalist\u2019s Hut"},
                {"Berry Season", "The foxes will have to share.", "Sticky Business", "Half of all potions are glue, says Wren.", "A Key of Moonlight", "It opens the way to the Moonlit Realm.", "Too Many Legs", "They are nesting in the herb garden."},
                {"Weeds with Axes", "Bread for Wren", "Good Neighbour", "Legend of the Green"},
                {"They come every night and trample my garden. Listen... they are here! Stay close to me!", "Not one flower broken. I will never forget this.", "I have not dared to go to the village for days. Could you bring me something to eat?", "Still warm! Take this, I have read it often enough."}},
            {{"nether", "Korrin the Miner", "miner_dugout", "Miner\u2019s Dugout"},
                {"Bottled Light", "To see how deep the pit goes.", "Hot Cream", "Do not eat it. Somebody did.", "Playing with Fire", "Blaze powder, coal and gunpowder make three at once.", "Black Bones", "They walk the halls of the old fortresses."},
                {"Cave-in", "A Miner\u2019s Tool", "Trust Below Ground", "Legend of Embers"},
                {"The tunnel came down, and the noise has called them. Bones, everywhere! Help me hold the wall!", "Ha! That was close. My beard is still smoking.", "My pickaxe is somewhere under that hill. With a new one of iron I could dig myself out.", "Good iron. Here, I found this before the roof fell."}},
            {{"end", "Lyra the Stargazer", "stargazer_dome", "Stargazer\u2019s Dome"},
                {"Jumping Fruit", "Eat one, and you will see why it is called that.", "Empty Houses", "Whoever lived in them left in a hurry.", "Small Stars", "Popped chorus fruit on a blaze rod.", "Do Not Look", "Or look once, and be ready."},
                {"The Broken Dome", "A New Eye", "Friend of the Stars", "Legend of the Stars"},
                {"The dome broke, and since then they see me. Do not look up at them. Here they come!", "Quiet again. I can hear the stars humming.", "The lens of my telescope is gone. A spyglass would do, any spyglass.", "Oh, there you all are! These shells are yours, I only used them for paper."}},
            {{"moonlit", "Elow the Pilgrim", "pilgrim_rest", "Pilgrim\u2019s Rest"},
                {"Veins of Silver", "It shines even before the furnace.", "Dust of the Moon", "Shades leave it behind, and so does the ore.", "Woven Moonlight", "Every robe of a mage begins with it.", "Rest, Knights", "Their oath ended long ago. Nobody told them."},
                {"Shades at Prayer", "Light the Way", "Fellow Pilgrim", "Legend of the Moon"},
                {"I only wanted to rest here. But the shadows moved when I closed my eyes. Please, do not go!", "The moon was watching over us both.", "The lamps along the way have gone out. Moon Lamps would show others where it is safe.", "Look how far one can see now. Keep my book, its pages are still empty."}},
            {{"frozen", "Tobin the Explorer", "explorer_igloo", "Explorer\u2019s Igloo"},
                {"Firewood", "Blue wood, but it burns.", "Cold Gems", "They grow where no warmth has ever been.", "Light in the Ice", "Frostglow between four pieces of rimestone.", "Big Game", "Three giants. One at a time, if you can."},
                {"Out in the Cold", "Warm Hands", "Rope Team", "Legend of Frost"},
                {"My sled broke, and something is walking around the igloo. It is breathing. Get ready!", "You stood there like a wall! My toes are frozen, but I am alive.", "The fire is out and everything here is wet. Bring me campfires, please, before I cannot feel my hands.", "Ahh... warm. My notes about this place, take them."}},
            {{"sky", "Marlo the Pilot", "wrecked_airship", "Wrecked Airship"},
                {"Petals of the Sun", "They always turn towards the light.", "Caught Lightning", "Every piece was a storm once.", "Learn to Fly", "It carries you from island to island.", "Clear Skies", "No ship is safe while they hunt."},
                {"Mayday", "A Patched Hull", "Member of the Crew", "Legend of Storms"},
                {"The hawks tore my balloon, and now they are back for the rest of it. All hands on deck!", "Did you see them run? Welcome aboard!", "There is a hole in the hull I could walk through. Planks of galewood, a good stack of them, and she will fly again.", "She will hold! Take the logbook, I start a new one."}},
            {{"fungal", "Fennel the Forager", "forager_tents", "Forager\u2019s Tents"},
                {"Glowing Harvest", "Pick them at the stem, and never lick your fingers.", "Living Crystal", "It grows a little every night.", "Lamp of Spores", "Gills and sporestone. It breathes when it is dark.", "Beetle Season", "Hit them while they lie on their backs."},
                {"Not for Eating", "Seeds of a Forest", "Friend of the Forest", "Legend of Spores"},
                {"I may have cooked one of their children. Now the whole family is coming. Stand by me!", "I will only eat bread from now on. I promise.", "I want to make it up to the forest. Glowcap spores, planted in a circle, that should do it.", "They will be taller than my tent! This apple is not from here, keep it."}},
        };
        for (String[][] w : worlds) {
            String id = w[0][0];
            lang.put("entity.veilrealms.traveler." + id, w[0][1]);
            lang.put("structure.veilrealms." + w[0][2], w[0][3]);
            for (int i = 0; i < 4; i++) {
                lang.put("quest.veilrealms.title." + id + "." + keys[i], w[1][i * 2]);
                lang.put("quest.veilrealms.story." + id + "." + keys[i], w[1][i * 2 + 1]);
                lang.put("quest.veilrealms.title." + id + "." + others[i], w[2][i]);
                lang.put("traveler.veilrealms." + id + "." + lines[i], w[3][i]);
            }
        }
        String[][] texts = {
            {"quest.veilrealms.title.hunt", "The Hunt"}, {"quest.veilrealms.title.find", "Lost Ground"}, {"quest.veilrealms.title.win", "%s"},
            {"quest.veilrealms.story.hunt", "Swords do not count here, only magic does."}, {"quest.veilrealms.story.find", "There waits the semi-boss of this world. Whoever finds the place gets an offering for its stone."},
            {"quest.veilrealms.gather", "Gather %s x %s and hand them in"}, {"quest.veilrealms.craft", "Craft %s x %s"}, {"quest.veilrealms.slay", "Defeat %s x %s in: %s"},
            {"quest.veilrealms.rescue", "Find %s in the %s, talk to them and protect them from three waves"}, {"quest.veilrealms.bring", "Bring %s x %s to %s"},
            {"quest.veilrealms.chain", "Finish these three quests:"}, {"quest.veilrealms.legend", "Finish all other quests in: %s"},
            {"message.veilrealms.quest.count", "%s: %s of %s"}, {"message.veilrealms.traveler.say", "<%s> %s"}, {"message.veilrealms.traveler.down", "%s was beaten down. Talk to them to try again"},
            {"traveler.veilrealms.busy", "Not now! Behind you!"}, {"traveler.veilrealms.wants", "I need %s x %s"}, {"traveler.veilrealms.done", "Thank you for everything, friend."},
            {"bar.veilrealms.siege", "Protect %s: wave %s of %s"},
            {"screen.veilrealms.hand_in", "Hand in"}, {"screen.veilrealms.all_quests", "All quests: %s of %s"}, {"screen.veilrealms.first", "First: %s"}, {"screen.veilrealms.quest_xp", "+%s XP"}, {"screen.veilrealms.need.quests", "Quests: %s of %s"},
        };
        for (String[] t : texts) lang.put(t[0], t[1]);
    }

    static final String[] FUNGAL_MOBS = {"sporeling", "dusk_beetle", "myconid"}, FUNGAL_BIOMES = {"glowcap_forest", "rosecap_groves", "spore_marsh", "blighted_barrens"};

    static void fungal() throws Exception {
        for (String s : new String[] {"sporestone", "sporestone_bricks", "cracked_sporestone_bricks", "chiseled_sporestone", "sporestone_sporite_ore", "fungal_soil", "fungal_planks"}) cube(s);
        for (String s : CAPS) {
            cube(s);
            if (s.equals("cap_gills") || s.equals("spore_lamp")) continue;
            model("block/" + s + "_spot", "{'parent':'minecraft:block/cube_all','textures':{'all':'veilrealms:block/" + s + "_spot'}}");
            state(s, "{'variants':{'':[{'model':'veilrealms:block/" + s + "','weight':6},{'model':'veilrealms:block/" + s + "_spot','weight':1}]}}");
            blockItem(s, s + "_spot");
        }
        for (String s : new String[] {"glowcap_spore", "glowshroom", "bellbloom", "spore_fern"}) cross(s);
        stairsSlabWall("sporestone_brick", "veilrealms:block/sporestone_bricks");
        String log = "'textures':{'end':'veilrealms:block/fungal_stem_top','side':'veilrealms:block/fungal_stem'}}";
        model("block/fungal_stem", "{'parent':'minecraft:block/cube_column'," + log);
        model("block/fungal_stem_horizontal", "{'parent':'minecraft:block/cube_column_horizontal'," + log);
        state("fungal_stem", "{'variants':{'axis=x':{'model':'veilrealms:block/fungal_stem_horizontal','x':90,'y':90},'axis=y':{'model':'veilrealms:block/fungal_stem'},'axis=z':{'model':'veilrealms:block/fungal_stem_horizontal','x':90}}}");
        blockItem("fungal_stem", "fungal_stem");
        model("block/spore_grass", "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/spore_grass_top','bottom':'veilrealms:block/fungal_soil','side':'veilrealms:block/spore_grass_side'}}");
        state("spore_grass", "{'variants':{'':[{'model':'veilrealms:block/spore_grass'},{'model':'veilrealms:block/spore_grass','y':90},{'model':'veilrealms:block/spore_grass','y':180},{'model':'veilrealms:block/spore_grass','y':270}]}}");
        blockItem("spore_grass", "spore_grass");
        for (String altar : FUNGAL_ALTARS) {
            for (String s : new String[] {"", "_spent"}) model("block/" + altar + s, "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/" + altar + "_top" + s + "','bottom':'veilrealms:block/sporestone_bricks','side':'veilrealms:block/" + altar + "_side'}}");
            state(altar, "{'variants':{'spent=false':{'model':'veilrealms:block/" + altar + "'},'spent=true':{'model':'veilrealms:block/" + altar + "_spent'}}}");
            blockItem(altar, altar);
            lang.put("block.veilrealms." + altar, title(altar));
        }
        for (String s : FUNGAL_LAIRS) lang.put("structure.veilrealms." + s, title(s));
        for (String s : FUNGAL_BOSSES) {
            flat(s + "_spawn_egg", "generated");
            lang.put("item.veilrealms." + s + "_spawn_egg", title(s) + " Spawn Egg");
            lang.put("entity.veilrealms." + s, title(s));
        }
        for (String s : new String[] {"phantom_ghost", "phantom_matrix", "magic_box", "stage_curtain", "wild_card", "shark_fin", "fallen_knight"}) lang.put("entity.veilrealms." + s, title(s));
        for (String s : new String[] {"", "_spent"}) model("block/plague_altar" + s, "{'parent':'minecraft:block/cube_bottom_top','textures':{'top':'veilrealms:block/plague_altar_top" + s + "','bottom':'veilrealms:block/sporestone_bricks','side':'veilrealms:block/plague_altar_side'}}");
        state("plague_altar", "{'variants':{'spent=false':{'model':'veilrealms:block/plague_altar'},'spent=true':{'model':'veilrealms:block/plague_altar_spent'}}}");
        blockItem("plague_altar", "plague_altar");
        String face = "{'texture':'#portal'}";
        model("block/fungal_portal", "{'render_type':'minecraft:translucent','textures':{'particle':'veilrealms:block/fungal_portal','portal':'veilrealms:block/fungal_portal'},'elements':[{'from':[0,0,0],'to':[16,13,16],'faces':{'up':" + face + ",'down':" + face + "}}]}");
        state("fungal_portal", "{'variants':{'':{'model':'veilrealms:block/fungal_portal'}}}");

        dropSelf("sporestone", "sporestone_bricks", "cracked_sporestone_bricks", "chiseled_sporestone", "sporestone_brick_stairs", "sporestone_brick_wall", "fungal_soil", "fungal_planks", "fungal_stem", "glowcap_spore", "glowshroom", "bellbloom");
        dropSelf(CAPS);
        loot("sporestone_brick_slab", item("veilrealms:sporestone_brick_slab", ",'functions':[{'function':'minecraft:set_count','count':2,'add':false,'conditions':[{'condition':'minecraft:block_state_property','block':'veilrealms:sporestone_brick_slab','properties':{'type':'double'}}]},{'function':'minecraft:explosion_decay'}]"), "");
        loot("spore_grass", either(SILK, "veilrealms:spore_grass", item("veilrealms:fungal_soil", "")), "{'condition':'minecraft:survives_explosion'}");
        loot("sporestone_sporite_ore", either(SILK, "veilrealms:sporestone_sporite_ore", item("veilrealms:sporite", ",'functions':[{'function':'minecraft:apply_bonus','enchantment':'minecraft:fortune','formula':'minecraft:ore_drops'},{'function':'minecraft:explosion_decay'}]")), "");
        loot("spore_fern", item("veilrealms:spore_fern", ""), SHEARS);

        for (String s : new String[] {"fungal_key", "plague_heart"}) { flat(s, "generated"); lang.put("item.veilrealms." + s, title(s)); }
        for (String s : FUNGAL_MOBS) {
            flat(s + "_spawn_egg", "generated");
            lang.put("item.veilrealms." + s + "_spawn_egg", title(s) + " Spawn Egg");
            lang.put("entity.veilrealms." + s, title(s));
        }
        String bricks = "veilrealms:sporestone_bricks";
        shaped("fungal_key", 1, "misc", " S / P / H ", "S", "veilrealms:sporite", "P", "minecraft:ender_pearl", "H", "veilrealms:rift_core");
        shaped("glowcap_spore", 1, "misc", "G/B", "G", "veilrealms:glowshroom", "B", "minecraft:bone_meal");
        shaped("sporestone_bricks", 4, "building", "MM/MM", "M", "veilrealms:sporestone");
        shaped("chiseled_sporestone", 1, "building", "S/S", "S", "veilrealms:sporestone_brick_slab");
        shaped("sporestone_brick_stairs", 4, "building", "#  /## /###", "#", bricks);
        shaped("sporestone_brick_slab", 6, "building", "###", "#", bricks);
        shaped("sporestone_brick_wall", 6, "misc", "###/###", "#", bricks);
        for (String s : new String[] {"sporestone_brick_stairs", "sporestone_brick_wall", "chiseled_sporestone"}) cut("sporestone_bricks", s, 1);
        cut("sporestone_bricks", "sporestone_brick_slab", 2);
        smelt("cracked_sporestone_bricks", "smelting", 200, bricks, "cracked_sporestone_bricks", 0.1);
        shaped("spore_lamp", 4, "building", "MGM/GMG/MGM", "M", "veilrealms:sporestone", "G", "veilrealms:cap_gills");
        shapeless("fungal_planks", "fungal_planks", 4, "building", "veilrealms:fungal_stem");
        smelt("sporestone_sporite_smelting", "smelting", 200, "veilrealms:sporestone_sporite_ore", "sporite", 1.0);
        smelt("sporestone_sporite_blasting", "blasting", 100, "veilrealms:sporestone_sporite_ore", "sporite", 1.0);

        for (String s : all(all(SPORESTONE, CAPS), new String[] {"fungal_soil", "spore_grass", "fungal_stem", "fungal_planks", "glowcap_spore", "glowshroom", "bellbloom", "spore_fern", "plague_altar", "fungal_portal"})) lang.put("block.veilrealms." + s, title(s));
        for (String s : FUNGAL_BIOMES) { lang.put("biome.veilrealms." + s, title(s)); }
        for (String s : new String[] {"blighted_crown", "overgrown_maze", "toadstool_house"}) lang.put("structure.veilrealms." + s, title(s));
        String home = "veilrealms/tags/worldgen/biome/has_structure/";
        tag(home + "blighted_crown", "glowcap_forest", "rosecap_groves", "blighted_barrens");
        tag(home + "phantom_theatre", "glowcap_forest", "rosecap_groves", "blighted_barrens");
        tag(home + "abyssal_mire", FUNGAL_BIOMES);
        tag(home + "serpent_sanctum", FUNGAL_BIOMES);
        tag(home + "forsaken_citadel", "glowcap_forest", "rosecap_groves", "blighted_barrens");
        tag(home + "overgrown_maze", FUNGAL_BIOMES);
        tag(home + "toadstool_house", FUNGAL_BIOMES);
        tag("veilrealms/tags/block/mushroom_ground", "spore_grass", "fungal_soil", "minecraft:mycelium", "minecraft:mud");
        tag("veilrealms/tags/block/mushroom_avoids", "sporestone_bricks", "cracked_sporestone_bricks", "chiseled_sporestone", "sporestone_brick_stairs", "sporestone_brick_slab", "sporestone_brick_wall", "fungal_planks", "spore_lamp", "minecraft:chest");
        tag("minecraft/tags/block/mooshrooms_spawnable_on", "spore_grass");
        tag("minecraft/tags/block/frogs_spawnable_on", "spore_grass", "minecraft:mud");
    }

    static void tag(String path, String... values) throws Exception {
        json("data/" + path, "{'values':[" + Stream.of(values).map(v -> "'" + (v.contains(":") ? v : "veilrealms:" + v) + "'").collect(Collectors.joining(",")) + "]}");
    }
    static String[] with(String suffix) { return Stream.of(GEMS).map(g -> g + suffix).toArray(String[]::new); }
    static String[] all(String[] a, String[] b) { return Stream.concat(Stream.of(a), Stream.of(b)).toArray(String[]::new); }
    static void tags() throws Exception {
        String b = "minecraft/tags/block/", i = "minecraft/tags/item/";
        String[] ores = Stream.of(GEMS).flatMap(g -> Stream.of(g + "_ore", "deepslate_" + g + "_ore")).toArray(String[]::new), blocks = with("_block");
        String home2 = "veilrealms/tags/worldgen/biome/has_ore/";
        tag(home2 + "frostite", "#c:is_cold/overworld");
        tag(home2 + "stormite", "#minecraft:is_mountain", "#minecraft:is_hill");
        tag(home2 + "sporite", "minecraft:lush_caves", "minecraft:swamp", "minecraft:mangrove_swamp", "minecraft:mushroom_fields", "minecraft:dark_forest", "#minecraft:is_jungle");
        tag("veilrealms/tags/damage_type/is_magic", "minecraft:magic", "minecraft:indirect_magic", "minecraft:dragon_breath", "minecraft:sonic_boom", "minecraft:lightning_bolt", "minecraft:wither", "shadow", "hellfire");
        for (String g : GEMS) {
            tag("c/tags/item/gems/" + g, g);
            tag("c/tags/item/ores/" + g, g + "_ore", "deepslate_" + g + "_ore");
            tag("c/tags/block/ores/" + g, g + "_ore", "deepslate_" + g + "_ore");
            tag("c/tags/block/storage_blocks/" + g, g + "_block");
            tag("c/tags/item/storage_blocks/" + g, g + "_block");
        }
        tag("c/tags/item/gems", Stream.of(GEMS).map(g -> "#c:gems/" + g).toArray(String[]::new));
        tag(b + "mineable/pickaxe", all(new String[] {"moonstone", "moonsilver_ore", "moonstone_bricks", "cracked_moonstone_bricks", "chiseled_moonstone", "moonstone_brick_stairs", "moonstone_brick_slab", "moonstone_brick_wall", "moonsilver_block", "moon_lamp"}, all(all(all(RIME, GALE), SPORESTONE), all(ores, blocks))));
        tag(b + "mineable/axe", "silverwood_log", "silverwood_planks", "frostpine_log", "frostpine_planks", "galewood_log", "galewood_planks", "fungal_stem", "fungal_planks");
        tag(b + "mineable/shovel", "lunar_dirt", "lunar_grass", "permafrost", "frostmoss", "sky_soil", "sky_grass", "cloud", "storm_cloud", "fungal_soil", "spore_grass");
        tag(b + "mineable/hoe", all(new String[] {"silverwood_leaves", "frostpine_leaves", "galewood_leaves"}, CAPS));
        tag(b + "needs_iron_tool", all(new String[] {"moonsilver_ore", "moonsilver_block", "rimestone_frostite_ore", "galestone_stormite_ore", "sporestone_sporite_ore"}, all(ores, blocks)));
        tag(b + "stone_ore_replaceables", "moonstone", "rimestone", "galestone", "sporestone");
        tag("veilrealms/tags/block/sky_ground", "galestone", "sky_grass", "sky_soil", "cloud", "storm_cloud");
        tag(b + "overworld_carver_replaceables", "moonstone", "lunar_dirt", "lunar_grass", "rimestone", "permafrost", "frostmoss", "sporestone", "fungal_soil", "spore_grass");
        tag("veilrealms/tags/block/spire_base", "galestone", "rimestone", "permafrost", "frostmoss", "minecraft:packed_ice", "minecraft:blue_ice", "minecraft:snow_block", "minecraft:calcite", "minecraft:soul_sand", "minecraft:soul_soil");
        tag(b + "dirt", "lunar_dirt", "lunar_grass", "permafrost", "frostmoss", "sky_soil", "sky_grass", "fungal_soil", "spore_grass");
        tag(b + "animals_spawnable_on", "lunar_grass", "sky_grass");
        tag(b + "rabbits_spawnable_on", "lunar_grass", "sky_grass", "cloud", "spore_grass");
        tag(b + "wolves_spawnable_on", "lunar_grass", "sky_grass");
        tag(b + "foxes_spawnable_on", "lunar_grass", "sky_grass");
        tag(b + "leaves", "silverwood_leaves", "frostpine_leaves", "galewood_leaves");
        tag(b + "logs_that_burn", "silverwood_log", "frostpine_log", "galewood_log");
        tag(b + "planks", "silverwood_planks", "frostpine_planks", "galewood_planks", "fungal_planks");
        tag(b + "saplings", "silverwood_sapling", "frostpine_sapling", "galewood_sapling", "glowcap_spore");
        tag(b + "small_flowers", "nightbloom", "soulbloom", "sunpetal", "glowshroom", "bellbloom");
        tag(b + "walls", "moonstone_brick_wall", "rimestone_brick_wall", "galestone_brick_wall", "sporestone_brick_wall");
        tag(b + "stairs", "moonstone_brick_stairs", "rimestone_brick_stairs", "galestone_brick_stairs", "sporestone_brick_stairs");
        tag(b + "slabs", "moonstone_brick_slab", "rimestone_brick_slab", "galestone_brick_slab", "sporestone_brick_slab");
        tag(b + "beacon_base_blocks", all(new String[] {"moonsilver_block"}, blocks));
        tag(b + "dragon_immune", all(new String[] {"plague_altar", "fungal_portal", "moon_seal", "ward_stone", "trial_stone", "moonlit_portal", "ember_altar", "frozen_portal", "rift_altar", "sky_portal"}, all(FUNGAL_ALTARS, all(SKY_ALTARS, all(ALTARS, FROZEN_ALTARS)))));
        tag(b + "wither_immune", all(new String[] {"plague_altar", "fungal_portal", "moon_seal", "ward_stone", "trial_stone", "moonlit_portal", "ember_altar", "frozen_portal", "rift_altar", "sky_portal"}, all(FUNGAL_ALTARS, all(SKY_ALTARS, all(ALTARS, FROZEN_ALTARS)))));
        tag(b + "features_cannot_replace", all(new String[] {"plague_altar", "fungal_portal", "moon_seal", "ward_stone", "trial_stone", "moonlit_portal", "ember_altar", "frozen_portal", "rift_altar", "sky_portal"}, all(FUNGAL_ALTARS, all(SKY_ALTARS, all(ALTARS, FROZEN_ALTARS)))));
        tag(i + "logs_that_burn", "silverwood_log", "frostpine_log", "galewood_log");
        tag(i + "planks", "silverwood_planks", "frostpine_planks", "galewood_planks", "fungal_planks");
        tag(i + "leaves", "silverwood_leaves", "frostpine_leaves", "galewood_leaves");
        tag(i + "saplings", "silverwood_sapling", "frostpine_sapling", "galewood_sapling", "glowcap_spore");
        tag(i + "small_flowers", "nightbloom", "soulbloom", "sunpetal", "glowshroom", "bellbloom");
        tag(i + "stone_tool_materials", "moonstone", "rimestone", "galestone", "sporestone");
        tag(i + "stone_crafting_materials", "moonstone", "rimestone", "galestone", "sporestone");
        tag(i + "beacon_payment_items", all(new String[] {"moonsilver_ingot"}, GEMS));
        tag(i + "swords", all(RELIC_SWORDS, all(new String[] {"moonsilver_sword", "hollow_blade", "astral_blade", "inferno_dagger"}, with("_sword"))));
        tag(i + "pickaxes", all(new String[] {"moonsilver_pickaxe"}, with("_pickaxe")));
        tag(i + "axes", all(new String[] {"moonsilver_axe"}, with("_axe")));
        tag(i + "shovels", all(new String[] {"moonsilver_shovel"}, with("_shovel")));
        tag(i + "hoes", all(new String[] {"moonsilver_hoe"}, with("_hoe")));
        tag(i + "head_armor", all(new String[] {"pandeas_mask", "moonsilver_helmet", ROBES[0]}, with("_helmet")));
        tag(i + "chest_armor", all(new String[] {"dragonfire_chestplate", "fallen_wings", "moonsilver_chestplate", ROBES[1]}, with("_chestplate")));
        tag(i + "leg_armor", all(new String[] {"bloodfrost_leggings", "moonsilver_leggings", ROBES[2]}, with("_leggings")));
        tag(i + "foot_armor", all(new String[] {"frostleap_boots", "moonsilver_boots", ROBES[3]}, with("_boots")));
        tag("c/tags/item/ingots", "#c:ingots/moonsilver");
        tag("c/tags/item/ingots/moonsilver", "moonsilver_ingot");
        tag("c/tags/item/raw_materials", "raw_moonsilver");
        tag("c/tags/block/ores", all(new String[] {"moonsilver_ore", "rimestone_frostite_ore", "galestone_stormite_ore", "sporestone_sporite_ore"}, ores));
        tag("c/tags/item/ores", all(new String[] {"moonsilver_ore", "rimestone_frostite_ore", "galestone_stormite_ore", "sporestone_sporite_ore"}, ores));
        tag("c/tags/entity_type/bosses", "astra", "velgria", "ravenna", "elysara", "seraphine", "hollow_king", "moonfang_alpha", "silk_matron", "crag_colossus", "pale_seer", "icy_monkey", "frozen_sorcerer", "yeti", "vech", "tornado_witch", "ghastanious", "dragoon", "dark_angel", "magician", "shadow_shark", "hydra", "forsaken_knight", "pandea", "jenivia", "void", "elderthorn", "cinderhorn", "starless", "lantern_keeper", "rimeclaw", "skylash", "sporemother");
        tag("minecraft/tags/entity_type/freeze_immune_entity_types", all(all(FROZEN_MOBS, FROZEN_BOSSES), new String[] {"frost_ghost"}));
        String[] frozenBiomes = {"frostpine_hollow", "glacier_fields", "soul_barrens", "crystal_gardens"};
        for (String s : new String[] {"ember_keep", "rime_tower", "giant_camp"}) tag("veilrealms/tags/worldgen/biome/has_structure/" + s, frozenBiomes);
        tag("veilrealms/tags/worldgen/biome/has_structure/frozen_canopy", "frostpine_hollow");
        tag("veilrealms/tags/worldgen/biome/has_structure/rime_sanctum", "crystal_gardens", "glacier_fields");
        tag("veilrealms/tags/worldgen/biome/has_structure/yeti_hollow", "glacier_fields", "frostpine_hollow");
        tag("veilrealms/tags/worldgen/biome/has_structure/bloodfrost_graves", "soul_barrens", "crystal_gardens");
        for (String s : new String[] {"rift_temple", "wind_shrine", "storm_ship"}) tag("veilrealms/tags/worldgen/biome/has_structure/" + s, SKY_BIOMES);
        for (String s : SKY_LAIRS) tag("veilrealms/tags/worldgen/biome/has_structure/" + s, SKY_BIOMES);
        tag("minecraft/tags/entity_type/fall_damage_immune", "zephyr", "stormhawk");
        String d = "minecraft/tags/damage_type/";
        for (String t : new String[] {"bypasses_armor", "bypasses_cooldown", "no_knockback"}) tag(d + t, "shadow", "hellfire", "true_damage");
        for (String t : new String[] {"bypasses_enchantments", "bypasses_resistance", "bypasses_effects", "bypasses_shield"}) tag(d + t, "true_damage");
        for (String t : new String[] {"shadow", "hellfire", "true_damage"}) json("data/veilrealms/damage_type/" + t, "{'message_id':'veilrealms." + t + "','scaling':'never','exhaustion':0.0}");
        String[] biomes = {"silver_forest", "hollow_barrens", "moonlit_crags"};
        tag("veilrealms/tags/worldgen/biome/has_structure/hollow_crypt", biomes);
        String home = "veilrealms/tags/worldgen/biome/has_structure/";
        tag(home + "howling_den", "silver_forest");
        tag(home + "silk_hollow", "hollow_barrens");
        tag(home + "crag_altar", "moonlit_crags");
        tag(home + "observatory", "silver_forest", "hollow_barrens");
    }

    // ------------------------------------------------------------------
    static void adv(String name, String parent, String icon, String frame, String title, String desc, String... criteria) throws Exception {
        lang.put("advancements.veilrealms." + name + ".title", title);
        lang.put("advancements.veilrealms." + name + ".description", desc);
        // one thing is called "done", several are called done1, done2 and so on, and all of them are needed
        String all = "", needed = "";
        for (int k = 0; k < criteria.length; k++) {
            String id = "'done" + (criteria.length > 1 ? k + 1 : "") + "'";
            all += (k > 0 ? "," : "") + id + ":" + criteria[k];
            needed += (k > 0 ? "," : "") + "[" + id + "]";
        }
        json("data/veilrealms/advancement/" + name, "{" + (parent.isEmpty() ? "" : "'parent':'veilrealms:" + parent + "',") + "'criteria':{" + all + "},'display':{'icon':{'id':'veilrealms:" + icon + "'},'frame':'" + frame
                + "','title':{'translate':'advancements.veilrealms." + name + ".title'},'description':{'translate':'advancements.veilrealms." + name + ".description'}" + (parent.isEmpty() ? ",'background':'veilrealms:textures/block/moonstone_bricks.png','show_toast':true,'announce_to_chat':false" : "") + "},'requirements':[" + needed + "]}");
    }
    static String has(String id) { return "{'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':'" + id + "'}]}}"; }

    static String kill(String id) { return "{'trigger':'minecraft:player_killed_entity','conditions':{'entity':[{'condition':'minecraft:entity_properties','entity':'this','predicate':{'type':'veilrealms:" + id + "'}}]}}"; }

    static void advancements() throws Exception {
        adv("root", "", "moonlit_key", "task", "Veilrealms", "Find an ender pearl. With amethyst and gold it becomes a Moonlit Key", has("minecraft:ender_pearl"));
        adv("moonlit_key", "root", "moonlit_key", "task", "A Key Without a Door", "Craft a Moonlit Key, then use it on a 2x2 pool of water set into the ground", has("veilrealms:moonlit_key"));
        adv("enter_moonlit", "moonlit_key", "lunar_grass", "task", "Beyond the Veil", "Step into the Moonlit Realm. Use the key there to find a crypt", "{'trigger':'minecraft:changed_dimension','conditions':{'to':'veilrealms:moonlit'}}");
        adv("moonsilver", "enter_moonlit", "moonsilver_ingot", "task", "Quicksilver Moon", "Smelt a Moonsilver Ingot", has("veilrealms:moonsilver_ingot"));
        adv("staff", "moonsilver", "moonweave_staff", "task", "Moonweaver", "Craft a Moonweave Staff, then choose your spells in the spellbook (K by default)", has("veilrealms:moonweave_staff"));
        adv("blank_tome", "staff", "blank_tome", "task", "Empty Pages", "Craft a Blank Tome. What you surround it with decides the spell", has("veilrealms:blank_tome"));
        adv("jewelry", "moonsilver", "moonsilver_ring", "task", "More Than Pretty", "Craft a Moonsilver Ring and wear it (accessories key, J by default)", has("veilrealms:moonsilver_ring"));
        adv("sigil", "enter_moonlit", "crypt_sigil", "goal", "The Farthest Room", "Find a Crypt Sigil, which opens the sealed gate", has("veilrealms:crypt_sigil"));
        adv("moonfang_alpha", "enter_moonlit", "howling_stone", "goal", "Leader of the Pack", "Defeat the Moonfang Alpha in its Howling Den", kill("moonfang_alpha"));
        adv("silk_matron", "enter_moonlit", "silken_altar", "goal", "Cut the Thread", "Defeat the Silk Matron in the Silk Hollow", kill("silk_matron"));
        adv("crag_colossus", "enter_moonlit", "colossus_heartstone", "goal", "Bigger They Are", "Defeat the Crag Colossus at its altar in the crags", kill("crag_colossus"));
        adv("pale_seer", "enter_moonlit", "seeing_stone", "goal", "Did Not See That Coming", "Defeat the Pale Seer in the Observatory", kill("pale_seer"));
        adv("frozen_key", "hollow_king", "frozen_key", "task", "Colder Still", "Craft a Frozen Key from a shard of the hollow crown, an ender pearl and Frostite, which grows deep below cold lands. Then use it on a new pool of water in the Overworld", has("veilrealms:frozen_key"));
        adv("enter_frozen", "frozen_key", "frostmoss", "task", "Under the Ice", "Step into the Frozen Underworld. Use the key there to find the next boss: they wake one after the other", "{'trigger':'minecraft:changed_dimension','conditions':{'to':'veilrealms:frozen'}}");
        adv("frost_giant", "enter_frozen", "frostite", "goal", "Cut Down to Size", "Defeat a Frost Giant", kill("frost_giant"));
        adv("icy_monkey", "enter_frozen", "banana", "goal", "Return to Sender", "Defeat the Icy Monkey in the Frozen Canopy. Its bananas can be thrown back", kill("icy_monkey"));
        adv("frozen_sorcerer", "icy_monkey", "icy_scythe", "goal", "Cold Shoulder", "Defeat the Frozen Sorcerer in the Rime Sanctum", kill("frozen_sorcerer"));
        adv("yeti", "frozen_sorcerer", "yeti_cairn", "goal", "Not So Abominable", "Defeat the Yeti in its hollow", kill("yeti"));
        adv("vech", "yeti", "bloodfrost_altar", "goal", "Twice Dead", "Defeat Vech in the Bloodfrost Graves, two times", kill("vech"));
        adv("jenivia", "vech", "ember_heart", "challenge", "Fire and Ice", "Defeat Jenivia, the dragon imprisoned below the Ember Keep, who wakes only for those who beat the other four", kill("jenivia"));
        adv("sky_key", "jenivia", "sky_key", "task", "Nowhere to Go but Up", "Craft a Sky Key from the heart of a dragon, an ender pearl and Stormite, which grows in mountains. Then use it on a new pool of water in the Overworld", has("veilrealms:sky_key"));
        adv("enter_sky", "sky_key", "cloud", "task", "Head in the Clouds", "Step onto the Sky Islands. If you fall, the wind brings you back, for a price", "{'trigger':'minecraft:changed_dimension','conditions':{'to':'veilrealms:sky'}}");
        adv("skysail", "enter_sky", "skysail", "task", "Leap of Faith", "Craft a Skysail, hold it in either hand and jump off an island", has("veilrealms:skysail"));
        adv("temple_sentinel", "enter_sky", "chiseled_galestone", "goal", "Never Stand Still", "Defeat a Temple Sentinel", kill("temple_sentinel"));
        adv("tornado_witch", "enter_sky", "storm_cauldron", "goal", "Any Way the Wind Blows", "Defeat the Tornado Witch in her circle of stones", kill("tornado_witch"));
        adv("ghastanious", "tornado_witch", "inferno_dagger", "goal", "Armageddon", "Defeat Ghastanious in his crater, and what is left of him afterwards", kill("ghastanious"));
        adv("dragoon", "ghastanious", "dragon_beacon", "goal", "Eye of the Storm", "Break the crystals on the eight pillars and defeat the Dragoon", kill("dragoon"));
        adv("dark_angel", "dragoon", "black_feather", "goal", "Fallen", "Defeat the Dark Angel in his ruined arena, and save its three sanctuaries", kill("dark_angel"));
        adv("void", "dark_angel", "rift_core", "challenge", "Into the Void", "Defeat Void in the arena below the hole in the sky, who answers only to those who beat the other four", kill("void"));
        adv("fungal_key", "void", "fungal_key", "task", "Something Is Growing", "Craft a Fungal Key from the core of the rift, an ender pearl and Sporite, which grows below jungles, swamps and dark forests. Then use it on a new pool of water in the Overworld", has("veilrealms:fungal_key"));
        adv("enter_fungal", "fungal_key", "glowshroom", "task", "Small Again", "Step into the Fungal Forest, where the mushrooms are taller than towers", "{'trigger':'minecraft:changed_dimension','conditions':{'to':'veilrealms:fungal'}}");
        adv("dusk_beetle", "enter_fungal", "sporite", "goal", "Belly Up", "Defeat a Dusk Beetle. Let it charge into a wall first", kill("dusk_beetle"));
        adv("magician", "enter_fungal", "magic_hat", "goal", "The Show Must Not Go On", "Defeat the Magician in the Phantom Theatre", kill("magician"));
        adv("shadow_shark", "magician", "sunken_idol", "goal", "Bigger Boat", "Defeat the Shadow Shark in the Abyssal Mire", kill("shadow_shark"));
        adv("hydra", "shadow_shark", "serpent_idol", "goal", "Two More Shall Take Its Place", "Defeat the Hydra in the Serpent Sanctum", kill("hydra"));
        adv("forsaken_knight", "hydra", "forsaken_altar", "goal", "The Last Kingdom", "Defeat the Forsaken Knight in the Forsaken Citadel", kill("forsaken_knight"));
        adv("pandea", "forsaken_knight", "plague_heart", "challenge", "The Last Lord", "Find Pandea in the court of the Blighted Crown and defeat her, two times", kill("pandea"));
        adv("astral_sigil", "pandea", "astral_sigil", "task", "Written in the Stars", "Craft an Astral Sigil from what the four lords left behind and a nether star, then use it on open ground", has("veilrealms:astral_sigil"));
        adv("four_witches", "astral_sigil", "plague_heart", "challenge", "Four Pillars", "Defeat Velgria, Ravenna, Elysara and Seraphine", kill("velgria"), kill("ravenna"), kill("elysara"), kill("seraphine"));
        adv("astra", "four_witches", "astral_heart", "challenge", "The Last Star", "Defeat Astra. Everybody who stands there at the end receives her heart and her blade", has("veilrealms:astral_heart"));
        adv("hollow_king", "sigil", "hollow_crown_shard", "challenge", "The King Is Dead", "Defeat the Hollow King, who wakes only for those who beat the other four", kill("hollow_king"));
    }

    /** The pages of the encyclopedia: boss, what it is, the best advice, then every skill with what to do about it. */
    static final String[][] GUIDE = {
        {"moonfang_alpha", "A giant wolf that rules the largest cave of the Moonlit Realm.", "Keep free ground behind you. With your back to a wall you cannot get out of its way.",
            "Pounce", "Leaps at you across half the cave and lands with a shockwave. Step aside as soon as it jumps.",
            "Howl", "A ring of white sparks, then Shades appear and it runs faster. Kill the Shades first."},
        {"silk_matron", "The spider queen of the Silk Hollow. Her own webs never hold her.", "Bring milk against the poison and a sword to cut webs.",
            "Web Shot", "Slows you and leaves a cobweb at your feet. Get out at once, before she is there.",
            "Poison Bite", "Every bite poisons. Do not stand still in front of her.",
            "Brood", "Cave spiders hatch around her, more in every phase. Clear them before you go on."},
        {"crag_colossus", "A giant of stone at the end of the halls below the crags. Slow, but nothing pushes it back.", "Hit, step back, wait for the slam, and hit again. It never catches somebody who keeps moving.",
            "Ground Slam", "A ring of smoke shows how far it reaches. Leave the ring before the blow falls.",
            "Heavy Shards", "Thrown from afar, one more in every phase. They fly slowly: walk sideways."},
        {"pale_seer", "A mage at the top of the castle who never fights hand to hand.", "Bring a bow, or run up to the Seer right after a blink.",
            "Aimed Volley", "Bolts straight at you, one more in every phase. Keep moving sideways.",
            "Ring of Bolts", "Bolts in every direction at once. Stand far away, where the gaps are wide.",
            "Blink", "Come close and the Seer is gone, to the other side of the room.",
            "Shades", "Every new phase calls Shades to help."},
        {"hollow_king", "The final boss of the Moonlit Realm. He sits on his throne in the crypt until the other four are beaten.", "Never stop moving. Moonfall punishes everybody who stands still, and he is always there after a blink.",
            "Bolt Volley", "Bolts of moonlight at everybody who keeps away from him.",
            "Slam", "He raises his blade first. Step back before it comes down.",
            "Shadow Blink", "Keep your distance for too long and he stands behind you. Turn around.",
            "Moonfall", "Circles below and around everybody, more in every phase. Run out before they burst.",
            "Servants", "Every phase calls his dead servants and makes him faster."},

        {"icy_monkey", "It jumps from tree to tree and laughs at everybody on the ground.", "Pick up the bananas that missed and throw them back. They hurt it badly.",
            "Banana Throw", "Two hits in a row heal it. Never let it hit you twice.",
            "Tree Jump", "Out of reach for a sword up there. Use a bow, a spell or its own bananas.",
            "Ground Fight", "After some throws it comes down for seven seconds. That is your time to strike."},
        {"frozen_sorcerer", "Master of the Icy Scythe, who fights from a distance in the Rime Sanctum.", "Break the walls with quick hits. As long as one stands, nothing hurts him.",
            "Ice Crystals", "Three hits in a short time freeze you solid. Hide behind a pillar for a moment after the second one.",
            "Ice Spikes", "Rows of spikes out of the ground when you are close. They slow you: go around them.",
            "Ice Tornado", "Throws everybody near him away. Shoot, or wait until it is over.",
            "Ice Barrier", "Five walls for ten seconds that swallow all damage. Every hit wears them down.",
            "Frozen Nightmare", "Once, below half health: ghosts rise around him. Fight them one by one."},
        {"yeti", "The strongest arms in the underworld. The rocks it throws are copies, so your buildings are safe.", "Watch the ground: a white ring is where it will land.",
            "Snowball", "Rolls a huge snowball in front of its feet, then lets go. Wait for the throw, then step aside.",
            "Ground Throw", "Lifts pieces of the ground and throws them one after the other. Run sideways, not back.",
            "Shouting", "A roar that turns left into right. Keep away from it until your head is clear.",
            "Leap", "Later in the fight it jumps high into the air and lands on you, and rocks fly from everywhere."},
        {"vech", "A vampire with two lives in the Bloodfrost Graves.", "Save your strongest attacks for the second life, when he has to rest on the ground.",
            "Digger", "Digs three times in a row. The trail of dust shows where he comes out: do not stand there.",
            "Vampirism", "Claws at you and drinks your blood to heal. Run a few steps and it ends.",
            "Snowy Knife", "Thirty knives in every direction. Whoever is hit finds him right behind. Keep far away or hide.",
            "Change", "Killed once, he comes back with full health and wings.",
            "Snowy Bomb", "In the second life he drops snow from the sky. Keep running, then strike while he rests for ten seconds."},
        {"jenivia", "The final boss of the Frozen Underworld: a dragon lord of hellfire, imprisoned deep below the Ember Keep.", "Drink a potion of Fire Resistance. It stops the burning, but not the blasts.",
            "Hellfire Brass", "A wide breath of fire that turns slowly. Circle around her, or hide behind a wall.",
            "Giga-Brass", "A beam that armor cannot stop and that takes seven hearts. Step aside once she has aimed.",
            "Baby Dragons", "Her children fight for her, and come in the mini-game as well. Kill them early.",
            "Hellfire Smash", "Every 15 seconds she flies up and lands on a ring that is drawn before. Whoever is still inside is stunned and burns.",
            "Wrath of the Hell", "Fire spreads over the ground around her. Leave the ring, or jump.",
            "Cozy Warmth", "She heals if nobody has hurt her enough for ten seconds. Never stop attacking.",
            "Endless Blindness", "Takes the sight of everybody she can see. Hide behind a pillar when she starts.",
            "Mini-game: Chains of Exile", "Right-click a chain. Green: walk away from her to pull. Red: hold sneak. Lock all chains and she takes double damage."},

        {"tornado_witch", "She hovers around her victims in a circle of old stones.", "Strike when she has just called down the great light: she is out of breath and sinks to the ground.",
            "Tornado Storm", "A whirlwind follows you and throws you back. Keep away from the edge of the island.",
            "Thunder Smash", "Lightning strikes the marked circles one after the other. Keep walking.",
            "Divine Judgement", "A circle seven blocks wide around you fills with light. Run out of it at once."},
        {"ghastanious", "A ghast that rains fire on his crater. Close to death he turns into ARMAGEDDON, a burning man with a dagger.", "Keep some health and healing for the second half. ARMAGEDDON is twice as strong.",
            "Fireball Gun", "Twenty fireballs in two seconds. Run in a circle around him.",
            "Meteor Rain", "Fire falls everywhere for a while. Watch the circles on the ground.",
            "Hellfire Judgement", "Circles open around every player and servants climb out of them.",
            "Inferno Calamity", "At 30%% health he changes his shape, heals and doubles his strength.",
            "Inferno Dagger", "Three charges in a row, and the later ones come faster. Step aside, not back.",
            "Mini-game: Power Devices", "Start all three devices in time and his shield is gone for a while.",
            "Mini-game: Bombardment", "Red circles cover the crater. Stand where there are none.",
            "Mini-game: Breaking Floor", "The ground below you glows, then breaks. Never stand still."},
        {"dragoon", "A dragon of storm in his nest between eight pillars.", "Shoot the crystals on the pillars first. All eight together heal more than most weapons do.",
            "Healing Crystals", "One on every pillar heals him all the time. A bow or a spell breaks them.",
            "Thunder Breath", "A beam that turns after you and leaves lightning on the ground. Run in one direction.",
            "Flash Dive", "Dives at the place where you were. Do not stay there.",
            "Tempest Wing", "A storm that throws back even those who fly or jump. Stay away from the edge.",
            "Voltage Claw", "Left, right, and then a ring of lightning. Step back before the third blow.",
            "Storm Tail", "Turns around once and hits everybody close to him.",
            "End of Tempest", "Lightning and whirlwinds everywhere, and at last one stroke along the marked lane. Get out of the lane."},
        {"dark_angel", "An angel who fell, in the ruins of his own arena. A shield takes 80%% of all damage.", "One player protects the sanctuary while the others keep the attackers away.",
            "Three Sanctuaries", "One in every phase. Protect it and the shield sinks to 50%%, 30%% and 0%%. Lose it and he is fully healed.",
            "Dark Orb", "Several orbs in a row, and every second one follows you. They burst after some distance.",
            "Fallen Wings", "Spreads his wings and throws back everybody near him.",
            "Shadow Step", "Gone in black smoke, and right behind you. What stays behind is only an image. Turn around.",
            "Divine Spear", "Fast spears straight at you, later forty in every direction. Hide behind a pillar.",
            "Feather Apocalypse", "Feathers gather around you, stop, and burst together. Get out of the swarm while they hang still.",
            "Final Seraph", "Six gates of six elements shoot in turn. Then leave the red circle in the middle as fast as you can."},
        {"void", "The final boss of the Sky Islands: lord of the space between the worlds.", "Bring a bow and many arrows. At the end only projectiles can hurt him.",
            "Eternal Force", "One hit kills for ten seconds. A warning on the screen comes first: run until it is over. A raised shield takes one blow and shatters.",
            "Endless Attraction", "A black hole pulls everybody in, harder the closer you are. Sprint away early.",
            "Multi-Portals", "Many holes open and he comes out of one. White sparks show the real one.",
            "Void Bolts", "Dark bolts against everybody who stays far away.",
            "Mirror Shields", "Below half health five shields throw attacks back. Hit them until they break.",
            "Unbreakable Shields", "At a tenth of his health three shields never break. Shoot through the gaps between them.",
            "Mini-game: Feed the Black Hole", "Hit the stars into the flying black hole while its circle is green. Then he takes double damage."},

        {"magician", "Master of the Phantom Theatre. Nothing on his stage is what it seems.", "Ghosts look like him but fall after a few hits. After the great trick he is out of breath: strike then.",
            "Wild Card", "Three cards at once. One hurts everybody near it, one stuns you for two seconds, and the green one heals him.",
            "Phantom Matrix", "Three walls let ghosts out until you break them. Break the walls first.",
            "Card Shower", "Dozens of cards fall on one area and burst. Leave the marked ground.",
            "Phantom Exchange", "He changes places with one of his ghosts.",
            "Curtain Call", "Three boxes: Death, Illusion and Rebirth. Break them in time: what is still whole at the end will happen.",
            "Reality Collapse", "The stage falls apart and left becomes right. At the end get out of the great circle in the middle."},
        {"shadow_shark", "It swims through the ground of the Abyssal Mire as if it were water.", "Strike when it lies on the ground after Apex Predator. It takes a moment until it can dive again.",
            "Shadow Dive", "Gone below the ground. A dark circle shows where it comes up: leave it.",
            "Shark Rush", "Aims, then swims straight through everybody. Step aside at the last moment.",
            "Abyssal Bite", "Bites whoever it reaches while it circles.",
            "Toxic Splash", "Its tail throws poison over the ground. Do not stand in the puddles.",
            "Mark of the Predator", "The weakest player becomes the prey and takes more damage. The others should attack.",
            "Dark Current", "Pulls everybody near towards its teeth. Run against it.",
            "Death Below", "Fins circle around you. Where they stop, it comes out.",
            "Swamp Devourer", "A whirlpool with a mouth in its middle. Run against the current.",
            "Apex Predator", "The mire rises, the light goes out and it rushes again and again. Leave the last great circle."},
        {"hydra", "A serpent with many heads in the Serpent Sanctum. Cut one off, and two grow out of the stump.", "Go to a bowl of fire until your weapon burns, then hit the stump. A burned stump stays closed and all heads hang down: double damage for 3.5 seconds.",
            "Growing Heads", "It begins with three heads and can have seven. A stump has 8 seconds until two heads come out of it. Every living head protects the body a little.",
            "Serpent Bite", "A head comes down on the marked circle. After that it is stuck for a moment and easy to hit.",
            "Three Breaths", "Green heads breathe poison, red ones fire, blue ones frost. Leave the cone on the ground.",
            "Venom Spit", "Heads spit at you from afar. Poison stays on the ground, ice makes you slow.",
            "Tail Sweep", "Who stands close gets its back, and then the tail. Run out of the red fan.",
            "Deep Dive", "It sinks into the ground, follows you and comes up below you. Leave the red circle.",
            "Wrath of the Hydra", "In the last phase all heads breathe at once and turn like the spokes of a wheel, first one way, then the other. Stay close to the body and walk with a gap, or cut a head off to make one. Afterwards it is tired: double damage."},
        {"forsaken_knight", "The last knight of a kingdom that is gone. He guards the Forsaken Citadel with a sword as long as he is.", "Red ground shows where the next blow falls. Jump over every ring of light, and do not waste magic while the golden sphere is around him.",
            "Executioner\u2019s Slash", "A stroke over 160 degrees that almost kills. Step out of the red fan, or run past him: his back is safe.",
            "Royal Dash", "He runs along the red line faster than anybody can flee. One step to the side is enough.",
            "Sword Qi", "Golden crescents that fly through everybody. One in the first phase, three in the last.",
            "Royal Shield", "For 8 seconds no magic and no projectile hurts him. Swords still do.",
            "Ground Smash", "A straight shockwave runs through the ground. Later there are three of them: stand between two.",
            "Kingdom\u2019s End", "He raises the sword and slams it down. Get away from him, then jump over the ring that runs outwards.",
            "Unrelenting Pursuit", "He picks one player and dashes at them three times. Where the last dash ends, a wide explosion follows.",
            "Legion of the Fallen", "Ghosts of the knights of his kingdom rise around you and follow you.",
            "Final Stand", "Below 30%% health his armor glows golden and he takes 60%% less damage. Giant swords fall on the red signs, then the middle of the arena bursts. After that his sword is red, he hits harder, and every attack sends out one more ring."},
        {"pandea", "The final boss of the Fungal Forest: lord of plague and shadow, in the court of the Blighted Crown.", "Carry milk, and never forget that she comes back once with twice the health.",
            "Shadow Walker", "She steps behind you and takes a share of your health. Turn around in time and it is only an ordinary hit.",
            "Pandemic Horror", "A plague that no potion heals. Step out of the ring before it closes.",
            "Shadow Clone", "Up to twenty shadows of her. They die with one or two hits.",
            "Realm Expansion", "You are slow and she is strong inside her realm. Break the four crystals.",
            "Shadow Assassination", "A mark that bursts after ten seconds. Milk sets it off early for half the damage.",
            "Resurrection", "Killed once, she rises again with twice the health.",
            "Mini-game: Shadow Masquerade", "The light shows which one she is. Follow her with your eyes while they dance, then strike her.",
            "Mini-game: The Last Light", "Carry the flame to every candle. Do not run, and look at the shadows behind you."},
    };

    static void guide() {
        for (String[] page : GUIDE) {
            String key = "guide.veilrealms." + page[0] + ".";
            lang.put(key + "about", page[1]);
            lang.put(key + "tip", page[2]);
            for (int i = 3; i < page.length; i += 2) {
                lang.put(key + "skill" + (i - 1) / 2, page[i]);
                lang.put(key + "skill" + (i - 1) / 2 + ".desc", page[i + 1]);
            }
        }
        String[][] rest = {
            {"item.veilrealms.boss_encyclopedia", "Boss Encyclopedia"}, {"item.veilrealms.boss_encyclopedia.tip", "Use to read about every boss"},
            {"screen.veilrealms.bosses", "Bosses"}, {"key.veilrealms.encyclopedia", "Open boss encyclopedia"},
            {"guide.veilrealms.realm.moonlit", "Moonlit"}, {"guide.veilrealms.realm.frozen", "Frozen"}, {"guide.veilrealms.realm.sky", "Sky"}, {"guide.veilrealms.realm.fungal", "Fungal"},
            {"guide.veilrealms.skills", "Skills"}, {"guide.veilrealms.tip", "Best advice"}, {"guide.veilrealms.drops", "Can drop"}, {"guide.veilrealms.health", "Health %s"},
            {"guide.veilrealms.beaten", "Beaten"}, {"guide.veilrealms.not_beaten", "Not beaten"}, {"guide.veilrealms.final", "%s, final boss"}, {"guide.veilrealms.total", "%s of %s beaten"},
            {"guide.veilrealms.asleep", "Still asleep. Beat first: %s"}, {"guide.veilrealms.players", "Players: %s"},
            {"guide.veilrealms.players.tip", "Click: bosses have more health against more players"}, {"guide.veilrealms.model.tip", "Drag to turn, scroll to zoom"},
        };
        for (String[] r : rest) lang.put(r[0], r[1]);
    }

    static void lang() throws Exception {
        for (String s : new String[] {"moonstone", "moonstone_bricks", "cracked_moonstone_bricks", "chiseled_moonstone", "moonstone_brick_stairs", "moonstone_brick_slab", "moonstone_brick_wall",
                "moon_lamp", "silverwood_log", "silverwood_planks", "silverwood_leaves", "silverwood_sapling", "lunar_dirt", "lunar_grass", "moon_grass", "nightbloom", "moonsilver_ore", "moon_seal", "moonlit_portal"}) lang.put("block.veilrealms." + s, title(s));
        lang.put("block.veilrealms.moonsilver_block", "Block of Moonsilver");
        for (String s : new String[] {"raw_moonsilver", "moonsilver_ingot", "moon_dust", "crypt_sigil", "hollow_crown_shard", "moonlit_key", "moonsilver_helmet", "moonsilver_chestplate", "moonsilver_leggings",
                "moonsilver_boots", "moonsilver_sword", "moonsilver_pickaxe", "moonsilver_axe", "moonsilver_shovel", "moonsilver_hoe", "moonweave_staff", "shade_spawn_egg", "gravebound_knight_spawn_egg", "hollow_king_spawn_egg"}) lang.put("item.veilrealms." + s, title(s));
        String[][] rest = {
            {"item.veilrealms.hollow_blade", "Blade of the Hollow King"}, {"item.veilrealms.tome_shadow_step", "Tome of Shadow Step"}, {"item.veilrealms.tome_lunar_ward", "Tome of the Lunar Ward"},
            {"itemGroup.veilrealms", "Veilrealms"},
            {"entity.veilrealms.shade", "Shade"}, {"entity.veilrealms.gravebound_knight", "Gravebound Knight"}, {"entity.veilrealms.hollow_king", "The Hollow King"}, {"entity.veilrealms.moon_bolt", "Moon Bolt"},
            {"biome.veilrealms.silver_forest", "Silver Forest"}, {"biome.veilrealms.hollow_barrens", "Hollow Barrens"}, {"biome.veilrealms.moonlit_crags", "Moonlit Crags"},
            {"spell.veilrealms.moon_bolt", "Moon Bolt"}, {"spell.veilrealms.moon_bolt.desc", "Fires a bolt of moonlight"},
            {"spell.veilrealms.shadow_step", "Shadow Step"}, {"spell.veilrealms.shadow_step.desc", "Teleports you 14 blocks ahead, 2 more with every rank"},
            {"spell.veilrealms.lunar_ward", "Lunar Ward"}, {"spell.veilrealms.lunar_ward.desc", "Shields you and throws nearby monsters back"},
            {"item.veilrealms.realm_key.tip1", "Use on a 2x2 pool of water to open a portal"}, {"item.veilrealms.realm_key.tip2", "Inside its realm, points to the nearest unbeaten boss"},
            {"item.veilrealms.moonweave_staff.tip1", "Use to cast"}, {"item.veilrealms.moonweave_staff.tip2", "Sneak and use to select the next spell"},
            {"item.veilrealms.tome.cost", "%s mana"}, {"item.veilrealms.moon_dust.tip", "Use to restore %s mana"}, {"item.veilrealms.hollow_blade.tip", "Use to dash through your enemies"},
            {"spell.veilrealms.glacial_lance", "Glacial Lance"}, {"spell.veilrealms.glacial_lance.desc", "Pierces and slows everything in a line"},
            {"spell.veilrealms.frost_nova", "Frost Nova"}, {"spell.veilrealms.frost_nova.desc", "Freezes every monster around you in place"},
            {"spell.veilrealms.chain_lightning", "Chain Lightning"}, {"spell.veilrealms.chain_lightning.desc", "Strikes a target and jumps to four more"},
            {"spell.veilrealms.gale_leap", "Gale Leap"}, {"spell.veilrealms.gale_leap.desc", "Throws you where you look, with a soft landing"},
            {"spell.veilrealms.spore_burst", "Spore Burst"}, {"spell.veilrealms.spore_burst.desc", "Rots and weakens a group of monsters"},
            {"spell.veilrealms.life_bloom", "Life Bloom"}, {"spell.veilrealms.life_bloom.desc", "Heals you and players close by"},
            {"attribute.veilrealms.max_mana", "Maximum Mana"}, {"attribute.veilrealms.mana_regen", "Mana per Second"}, {"attribute.veilrealms.spell_power", "Spell Power"}, {"attribute.veilrealms.magic_protection", "Magic Protection"},
            {"set.veilrealms.full", "Full Set"},
            {"accessory.veilrealms.ring", "Ring. Use to wear"}, {"accessory.veilrealms.amulet", "Amulet. Use to wear"}, {"accessory.veilrealms.charm", "Charm. Use to wear"},
            {"item.veilrealms.element_sword.tip", "Every hit: %s"}, {"item.veilrealms.moonweave_staff.tip3", "Choose your four spells in the spellbook"},
            {"container.veilrealms.accessories", "Accessories"}, {"screen.veilrealms.spellbook", "Spellbook"}, {"screen.veilrealms.loadout", "Loadout %s"},
            {"screen.veilrealms.hint", "Click a spell, then a slot. Right-click a slot to empty it"}, {"screen.veilrealms.hint_place", "Click the slot for %s"},
            {"screen.veilrealms.cost", "%s mana, %s s cooldown"}, {"screen.veilrealms.unknown", "Not learned yet: craft or find its tome"},
            {"screen.veilrealms.stat.mana", "Mana"}, {"screen.veilrealms.stat.regen", "Regen"}, {"screen.veilrealms.stat.power", "Power"}, {"screen.veilrealms.stat.protection", "Protect"},
            {"key.categories.veilrealms", "Veilrealms"}, {"key.veilrealms.spellbook", "Open spellbook"}, {"key.veilrealms.accessories", "Open accessories"}, {"key.veilrealms.next_loadout", "Next loadout"},
            {"key.veilrealms.cast_1", "Cast spell 1"}, {"key.veilrealms.cast_2", "Cast spell 2"}, {"key.veilrealms.cast_3", "Cast spell 3"}, {"key.veilrealms.cast_4", "Cast spell 4"},
            {"message.veilrealms.empty_slot", "This slot is empty. Open the spellbook to fill it"}, {"message.veilrealms.need_staff", "Hold a staff to cast"}, {"message.veilrealms.loadout", "Loadout %s"},
            {"message.veilrealms.no_target", "No target in sight"}, {"message.veilrealms.accessory_full", "No free slot for this, or you already wear one"},
            {"message.veilrealms.sealed", "The gate is sealed. A Crypt Sigil might open it"}, {"message.veilrealms.altar_spent", "The altar is silent. A block of moonsilver would wake it"},
            {"entity.veilrealms.shadow_clone", "Shadow Clone"}, {"entity.veilrealms.realm_crystal", "Realm Crystal"},
            {"effect.veilrealms.pandemic", "Pandemic Horror"}, {"effect.veilrealms.shadow_mark", "Shadow Assassination"}, {"effect.veilrealms.shadow_realm", "Realm Expansion"},
            {"effect.veilrealms.endless_blindness", "Endless Blindness"}, {"effect.veilrealms.hellfire_stun", "Hellfire Smash"},
            {"death.attack.veilrealms.shadow", "%1$s was consumed by shadow"}, {"death.attack.veilrealms.hellfire", "%1$s burned in hellfire"}, {"death.attack.veilrealms.true_damage", "%1$s was erased by Giga-Brass"},
            {"message.veilrealms.miss", "Missed"}, {"message.veilrealms.realm_expansion", "Realm Expansion: break the four crystals"}, {"message.veilrealms.shadow_mark", "Marked: ten seconds. Milk sets it off early for half the damage"},
            {"message.veilrealms.force_coming", "ONE-HIT KILL COMING"}, {"message.veilrealms.force_active", "ONE-HIT KILL"}, {"message.veilrealms.force_run", "Run! %s"}, {"message.veilrealms.void_shields", "Only projectiles between the shields can hurt it"},
            {"message.veilrealms.altar_locked", "Nothing answers you yet. Defeat first: %s"},
            {"entity.veilrealms.frost_ghost", "Frost Ghost"}, {"entity.veilrealms.ice_missile", "Ice"}, {"entity.veilrealms.ice_spike", "Ice Spike"},
            {"effect.veilrealms.frostbite", "Frostbite"}, {"effect.veilrealms.frozen", "Frozen Solid"}, {"effect.veilrealms.rime_grip", "Rime Grip"}, {"effect.veilrealms.dizzy", "Dizzy"},
            {"item.veilrealms.icy_scythe.tip1", "Left-click: ice crystal. Three hits freeze a monster"}, {"item.veilrealms.icy_scythe.tip2", "Right-click: a row of ice spikes that slow, %s mana"},
            {"item.veilrealms.banana.tip", "Use to throw. The Icy Monkey hates that"},
            {"effect.veilrealms.spellbound", "Spellbound"}, {"effect.veilrealms.predator_mark", "Mark of the Predator"},
            {"message.veilrealms.altar_warded", "The altar sleeps. Wards still standing in the fortress: %s. The nearest is %s blocks to the %s. Defeat their keepers"},
            {"message.veilrealms.direction.north", "north"}, {"message.veilrealms.direction.south", "south"}, {"message.veilrealms.direction.east", "east"}, {"message.veilrealms.direction.west", "west"},
            {"message.veilrealms.ward.broken", "A ward breaks. Wards left: %s"}, {"message.veilrealms.ward.all", "The last ward breaks. The altar can be woken now"}, {"message.veilrealms.ward.done", "This ward is broken"},
            {"message.veilrealms.ward.guarded", "Its keeper is still alive, %s blocks from you"}, {"message.veilrealms.ward.called", "A new Ward Keeper answers"},
            {"message.veilrealms.hydra.cut", "A head is off. Burn the stump within %s seconds"}, {"message.veilrealms.hydra.two", "Two heads grow out of the stump"}, {"message.veilrealms.hydra.fire", "Only fire closes the wound. Go to a bowl of fire"},
            {"message.veilrealms.hydra.ember", "Your weapon burns for %s seconds. Hit a stump"}, {"message.veilrealms.hydra.burned", "The stump is burned. Double damage for %s s"},
            {"message.veilrealms.hydra.wrath", "Wrath of the Hydra: walk with the gaps, close to its body"}, {"message.veilrealms.hydra.tired", "The heads are tired. Double damage for %s s"},
            {"message.veilrealms.knight.hunted", "The Forsaken Knight is after you"}, {"message.veilrealms.knight.final", "Final Stand"}, {"message.veilrealms.knight.shield", "The Royal Shield stops magic and projectiles. Use a sword"},
            {"message.veilrealms.curtain.title", "Curtain Call"}, {"message.veilrealms.curtain.begin", "Three boxes. What is still whole at the end will happen"}, {"message.veilrealms.curtain.left", "Boxes left: %s, %s s"},
            {"message.veilrealms.curtain.broken_death", "Death is broken"}, {"message.veilrealms.curtain.broken_illusion", "Illusion is broken"}, {"message.veilrealms.curtain.broken_rebirth", "Rebirth is broken"},
            {"message.veilrealms.curtain.exposed", "The trick has failed. Double damage for %s s"}, {"message.veilrealms.curtain.failed", "The show is over"},
            {"message.veilrealms.curtain.big", "GO CLOSE TO SEE WHAT IS INSIDE"}, {"message.veilrealms.curtain.big_death", "DEATH"}, {"message.veilrealms.curtain.big_illusion", "ILLUSION"}, {"message.veilrealms.curtain.big_rebirth", "REBIRTH"},
            {"message.veilrealms.magician.end", "Ladies and gentlemen,"}, {"message.veilrealms.magician.end2", "this is the end of the show."}, {"message.veilrealms.magician.reality", "Reality is merely an illusion."},
            {"message.veilrealms.shark.prey", "YOU ARE THE PREY"}, {"message.veilrealms.shark.marked", "The shark hunts %s"}, {"message.veilrealms.shark.below", "Death Below: keep away from the fins"},
            {"message.veilrealms.shark.whirl", "Swamp Devourer: run against the current"}, {"message.veilrealms.shark.apex", "The mire rises. Something is hunting in it"},
            {"entity.veilrealms.shadow_mask", "Pandea"}, {"entity.veilrealms.lost_star", "Lost Star"},
            {"message.veilrealms.masquerade.title", "Shadow Masquerade"}, {"message.veilrealms.masquerade.begin", "Pandea hides among her shadows"}, {"message.veilrealms.masquerade.watch", "Round %s of %s: the light shows which one she is"},
            {"message.veilrealms.masquerade.strike", "Round %s of %s: %s s left, mistakes left: %s"}, {"message.veilrealms.masquerade.found", "That is her"}, {"message.veilrealms.masquerade.wrong", "Only a shadow"},
            {"message.veilrealms.masquerade.exposed", "Pandea is helpless. Double damage for %s s"}, {"message.veilrealms.masquerade.failed", "The shadows have won"},
            {"message.veilrealms.masquerade.big_show", "WATCH HER"}, {"message.veilrealms.masquerade.big_dance", "KEEP YOUR EYES ON HER"}, {"message.veilrealms.masquerade.big_guess", "STRIKE HER"},
            {"entity.veilrealms.vigil_light", "Last Light"}, {"entity.veilrealms.night_stalker", "Night Stalker"},
            {"message.veilrealms.vigil.title", "The Last Light"}, {"message.veilrealms.vigil.begin", "Darkness falls. Carry the flame to every candle"}, {"message.veilrealms.vigil.left", "Candles lit: %s of %s, %s s left"},
            {"message.veilrealms.vigil.flame", "Flame %s   Candles lit: %s of %s, %s s left"}, {"message.veilrealms.vigil.out", "Your flame went out. Fetch a new one"}, {"message.veilrealms.vigil.caught", "A shadow has caught you"},
            {"message.veilrealms.vigil.exposed", "Pandea is helpless. Double damage for %s s"}, {"message.veilrealms.vigil.failed", "The darkness has won"}, {"message.veilrealms.vigil.big_take", "FETCH THE FLAME"},
            {"message.veilrealms.vigil.big_light", "LIGHT A CANDLE"}, {"message.veilrealms.vigil.big_walk", "DO NOT RUN"}, {"message.veilrealms.vigil.big_behind", "BEHIND YOU"},
            {"message.veilrealms.starfall.title", "Feed the Black Hole"}, {"message.veilrealms.starfall.begin", "The black hole flies around. It eats stars only while its circle is green"}, {"message.veilrealms.starfall.left", "Stars in the black hole: %s of %s, %s s left"},
            {"message.veilrealms.starfall.exposed", "The black hole has collapsed. Double damage for %s s"}, {"message.veilrealms.starfall.failed", "The black hole swallows the light"}, {"message.veilrealms.starfall.big", "HIT THE STARS INTO THE BLACK HOLE"},
            {"entity.veilrealms.baby_dragon", "Baby Dragon"}, {"entity.veilrealms.exile_chain", "Chain of Exile"}, {"message.veilrealms.exile.title", "Chains of Exile"}, {"message.veilrealms.exile.begin", "Jenivia breaks out! Grab the chains and pull her down"}, {"message.veilrealms.exile.left", "Chains locked: %s of %s, %s s left"},
            {"message.veilrealms.exile.pinned", "Jenivia is chained down. Double damage for %s s"}, {"message.veilrealms.exile.failed", "She has broken free"}, {"message.veilrealms.exile.grab", "Right-click a chain"},
            {"message.veilrealms.exile.pull", "PULL"}, {"message.veilrealms.exile.pull_how", "Walk away from her"}, {"message.veilrealms.exile.brace", "BRACE"}, {"message.veilrealms.exile.brace_how", "Hold sneak"},
            {"entity.veilrealms.armageddon", "ARMAGEDDON"}, {"entity.veilrealms.power_device", "Power Device"},
            {"message.veilrealms.sanctuary.begin", "Protect sanctuary %s of %s"}, {"message.veilrealms.sanctuary.left", "Protect the sanctuary: %s s left"}, {"message.veilrealms.sanctuary.saved", "Sanctuary saved. Shield: %s%% less damage is now %s%%"}, {"message.veilrealms.sanctuary.shield_gone", "The last sanctuary is saved. The shield is broken"}, {"message.veilrealms.sanctuary.lost", "The sanctuary has fallen. The Dark Angel is fully healed"}, {"message.veilrealms.sanctuary.holds", "The shield holds until the sanctuary of this phase is saved"}, {"entity.veilrealms.sanctuary", "Sanctuary"}, {"entity.veilrealms.fallen_one", "Fallen One"},
            {"message.veilrealms.trial.devices", "Start the three power devices"}, {"message.veilrealms.trial.devices_left", "Power devices: %s of %s, %s s left"}, {"message.veilrealms.trial.shield_down", "The shield is down for %s seconds"}, {"message.veilrealms.trial.failed", "Too late"},
            {"message.veilrealms.trial.bombs", "Bombardment: get out of the red circles"}, {"message.veilrealms.trial.floor", "The floor is breaking: keep moving"}, {"entity.veilrealms.hell_thrall", "Hell Thrall"}, {"entity.veilrealms.boss_echo", "Echo"}, {"entity.veilrealms.storm_crystal", "Storm Crystal"}, {"entity.veilrealms.magic_circle", "Magic Circle"}, {"entity.veilrealms.sky_missile", "Dark Magic"},
            {"item.veilrealms.inferno_dagger.tip", "Use to charge through monsters and leave a trail of fire, %s mana"},
            {"message.veilrealms.wind_rescue", "The wind throws you back onto the island"},
            {"item.veilrealms.skysail.tip1", "Hold in either hand to glide where you look"}, {"item.veilrealms.skysail.tip2", "Sneak to drop. Gale vents carry you up"},
            {"structure.veilrealms.howling_den", "Howling Den"}, {"structure.veilrealms.silk_hollow", "Silk Hollow"}, {"structure.veilrealms.crag_altar", "Crag Altar"}, {"structure.veilrealms.observatory", "Observatory"}, {"structure.veilrealms.hollow_crypt", "Hollow Crypt"},
            {"message.veilrealms.altar_peaceful", "Nothing answers on Peaceful difficulty"}, {"message.veilrealms.no_mana", "Not enough mana"},
            {"message.veilrealms.need_pool", "Use the key on a 2x2 pool of water with solid ground around it"}, {"message.veilrealms.no_dungeon", "The key stays cold. No dungeon is near"},
            {"message.veilrealms.dungeon_distance", "The key pulls towards the %s, %s blocks away"}, {"message.veilrealms.spell_known", "You already know this spell"}, {"message.veilrealms.spell_learned", "Learned %s"},
        };
        for (String[] r : rest) lang.put(r[0], r[1]);
        json("assets/veilrealms/lang/en_us", "{\n" + lang.entrySet().stream().map(e -> "  '" + e.getKey() + "': '" + e.getValue() + "'").collect(Collectors.joining(",\n")) + "\n}");
    }
    static String title(String id) {
        return Stream.of(id.split("_")).map(w -> Character.toUpperCase(w.charAt(0)) + w.substring(1)).collect(Collectors.joining(" "));
    }
}
