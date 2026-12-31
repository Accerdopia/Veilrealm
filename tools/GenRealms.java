import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Writes the world generation, structures and loot of the realms after the Moonlit Realm (that one is hand-written
 * under src/main/resources). Run: java tools/GenRealms.java src/generated/resources
 */
public class GenRealms {
    static Path data;

    public static void main(String[] a) throws Exception {
        data = Path.of(a[0], "data/veilrealms");
        frozen();
        sky();
        fungal();
        trials();
        System.out.println("realms written");
    }

    /** Single quotes stand for double quotes, so the JSON stays readable here. */
    static void json(String path, String body) throws Exception {
        Path p = data.resolve(path + ".json");
        Files.createDirectories(p.getParent());
        Files.writeString(p, body.replace('\'', '"') + "\n");
    }

    // ------------------------------------------------------------------ density functions
    static String noise(String name) { return "{'type':'minecraft:noise','noise':'veilrealms:" + name + "','xz_scale':1.0,'y_scale':0.0}"; }
    static String add(Object a, Object b) { return "{'type':'minecraft:add','argument1':" + a + ",'argument2':" + b + "}"; }
    static String mul(Object a, Object b) { return "{'type':'minecraft:mul','argument1':" + a + ",'argument2':" + b + "}"; }
    static String max(Object a, Object b) { return "{'type':'minecraft:max','argument1':" + a + ",'argument2':" + b + "}"; }
    static String min(Object a, Object b) { return "{'type':'minecraft:min','argument1':" + a + ",'argument2':" + b + "}"; }
    static String flat(String f) { return "{'type':'minecraft:flat_cache','argument':{'type':'minecraft:cache_2d','argument':" + f + "}}"; }
    /** Changes by 1 every 64 blocks and is zero at the given height. */
    static String slope(int zero, int height, boolean down) {
        double from = zero / 64.0, to = (zero - height) / 64.0;
        return "{'type':'minecraft:y_clamped_gradient','from_y':0,'from_value':" + (down ? from : -from) + ",'to_y':" + height + ",'to_value':" + (down ? to : -to) + "}";
    }
    static String shifted(String noise, double scale) {
        return "{'type':'minecraft:shifted_noise','noise':'minecraft:" + noise + "','shift_x':'minecraft:shift_x','shift_y':0.0,'shift_z':'minecraft:shift_z','xz_scale':" + scale + ",'y_scale':0.0}";
    }

    // ------------------------------------------------------------------ surface rules
    static String block(String id) { return "{'type':'minecraft:block','result_state':{'Name':'" + id + "'}}"; }
    static String when(String condition, String then) { return "{'type':'minecraft:condition','if_true':" + condition + ",'then_run':" + then + "}"; }
    static String all(String... rules) { return "{'type':'minecraft:sequence','sequence':[" + String.join(",", rules) + "]}"; }
    static String biome(String name) { return "{'type':'minecraft:biome','biome_is':['veilrealms:" + name + "']}"; }
    static String above(int y) { return "{'type':'minecraft:y_above','anchor':{'absolute':" + y + "},'surface_depth_multiplier':0,'add_stone_depth':false}"; }
    static String not(String condition) { return "{'type':'minecraft:not','invert':" + condition + "}"; }
    static String patch(String noise, double from) { return "{'type':'minecraft:noise_threshold','noise':'minecraft:" + noise + "','min_threshold':" + from + ",'max_threshold':1000000.0}"; }
    static String depth(String side, boolean deep) { return "{'type':'minecraft:stone_depth','offset':0,'surface_type':'" + side + "','add_surface_depth':" + deep + ",'secondary_depth_range':0}"; }

    // ------------------------------------------------------------------ features
    static final String EVERYWHERE = "{'type':'minecraft:in_square'}", BIOME = "{'type':'minecraft:biome'}", AIR = "{'type':'minecraft:matching_blocks','blocks':'minecraft:air'}";
    static String count(int n) { return "{'type':'minecraft:count','count':" + n + "}"; }
    static String rarity(int n) { return "{'type':'minecraft:rarity_filter','chance':" + n + "}"; }
    /** The only way to find the ground below a roof: height maps end on top of it. */
    static String floors(int n) { return "{'type':'minecraft:count_on_every_layer','count':" + n + "}"; }
    /** From a random height up to the roof, then one block back into the air. */
    static final String ROOF = "{'type':'minecraft:height_range','height':{'type':'minecraft:uniform','min_inclusive':{'absolute':96},'max_inclusive':{'absolute':170}}},"
            + "{'type':'minecraft:environment_scan','direction_of_search':'up','max_steps':32,'target_condition':{'type':'minecraft:solid'},'allowed_search_condition':" + AIR + "},"
            + "{'type':'minecraft:random_offset','xz_spread':0,'y_spread':-1}";
    static void configured(String name, String type, String config) throws Exception { json("worldgen/configured_feature/" + name, "{'type':'" + type + "','config':" + config + "}"); }
    static void placed(String name, String feature, String... placement) throws Exception {
        json("worldgen/placed_feature/" + name, "{'feature':'veilrealms:" + feature + "','placement':[" + String.join(",", placement) + "]}");
    }
    static void spire(String name, String body, boolean hanging, int min, int max, double width) throws Exception {
        configured(name, "veilrealms:spire", "{'body':{'Name':'" + body + "'},'hanging':" + hanging + ",'min_length':" + min + ",'max_length':" + max + ",'width':" + width + "}");
    }
    static void plants(String name, String type, String plant, int tries) throws Exception {
        configured(name, "minecraft:" + type, "{'tries':" + tries + ",'xz_spread':7,'y_spread':3,'feature':{'feature':{'type':'minecraft:simple_block','config':{'to_place':{'type':'minecraft:simple_state_provider','state':{'Name':'veilrealms:" + plant
                + "'}}}},'placement':[{'type':'minecraft:block_predicate_filter','predicate':" + AIR + "}]}}");
    }
    static void tree(String name, String wood, String ground, String trunk, String foliage, String size) throws Exception {
        configured(name, "minecraft:tree", "{'decorators':[],'dirt_provider':{'type':'minecraft:simple_state_provider','state':{'Name':'veilrealms:" + ground + "'}},'trunk_provider':{'type':'minecraft:simple_state_provider','state':{'Name':'veilrealms:" + wood
                + "_log','Properties':{'axis':'y'}}},'foliage_provider':{'type':'minecraft:simple_state_provider','state':{'Name':'veilrealms:" + wood + "_leaves','Properties':{'distance':'7','persistent':'false','waterlogged':'false'}}},"
                + "'force_dirt':false,'ignore_vines':true,'trunk_placer':" + trunk + ",'foliage_placer':" + foliage + ",'minimum_size':" + size + "}");
    }

    // ------------------------------------------------------------------ loot
    static String item(String id, int weight, int min, int max) {
        String count = max > 1 ? ",'functions':[{'function':'minecraft:set_count','count':{'type':'minecraft:uniform','min':" + min + ",'max':" + max + "}}]" : "";
        return "{'type':'minecraft:item','name':'" + (id.contains(":") ? id : "veilrealms:" + id) + "','weight':" + weight + count + "}";
    }
    static String enchanted(String id, int min, int max) {
        return "{'type':'minecraft:item','name':'veilrealms:" + id + "','functions':[{'function':'minecraft:enchant_with_levels','levels':{'type':'minecraft:uniform','min':" + min + ",'max':" + max + "},'options':'#minecraft:on_random_loot'}]}";
    }
    static String gear(String set, int min, int max) {
        return Stream.of("sword", "pickaxe", "axe", "helmet", "chestplate", "leggings", "boots").map(p -> enchanted(set + "_" + p, min, max)).collect(Collectors.joining(","));
    }
    static String pool(int min, int max, String... entries) { return "{'rolls':{'type':'minecraft:uniform','min':" + min + ",'max':" + max + "},'entries':[" + String.join(",", entries) + "]}"; }
    static void loot(String path, String type, String... pools) throws Exception { json("loot_table/" + path, "{'type':'minecraft:" + type + "','pools':[" + String.join(",", pools) + "]}"); }

    // ------------------------------------------------------------------ the Frozen Underworld
    /** The realm is one endless cavern: ground around FLOOR, roof around ROOF_Y, and pillars where both meet. Below y 0 it is solid, with room for the prison of the Ember Keep. */
    static final int BOTTOM = -64, HEIGHT = 256, SEA = 50, FLOOR = 61, ROOF_Y = 157;

    static void frozen() throws Exception {
        json("worldgen/noise/frozen_hills", "{'firstOctave':-8,'amplitudes':[1.0,1.0,0.5,0.25]}");
        json("worldgen/noise/frozen_roof", "{'firstOctave':-7,'amplitudes':[1.0,0.5,0.5]}");
        json("worldgen/noise/frozen_pillars", "{'firstOctave':-7,'amplitudes':[1.0,1.0,0.25]}");
        json("worldgen/noise/frozen_detail", "{'firstOctave':-5,'amplitudes':[1.0,0.5]}");
        String floor = add(slope(FLOOR, HEIGHT, true), flat(mul(0.4, noise("frozen_hills"))));
        String roof = add(slope(ROOF_Y, HEIGHT, false), flat(mul(0.35, noise("frozen_roof"))));
        json("worldgen/density_function/frozen/cavern", add(max(floor, roof), flat(mul(3.5, max(0.0, add(-0.3, noise("frozen_pillars")))))));

        String detail = "{'type':'minecraft:noise','noise':'veilrealms:frozen_detail','xz_scale':1.0,'y_scale':1.0}";
        String density = "{'type':'minecraft:squeeze','argument':{'type':'minecraft:interpolated','argument':{'type':'minecraft:blend_density','argument':" + add("'veilrealms:frozen/cavern'", mul(0.12, detail)) + "}}}";
        String ground = all(
                when(biome("frostpine_hollow"), all(when(depth("floor", false), block("veilrealms:frostmoss")), when(depth("floor", true), block("veilrealms:permafrost")))),
                when(biome("glacier_fields"), when(depth("floor", true), all(when(patch("surface", 0.35), block("minecraft:packed_ice")), block("minecraft:snow_block")))),
                when(biome("soul_barrens"), when(depth("floor", true), all(when(patch("surface", 0.05), block("minecraft:soul_sand")), block("minecraft:soul_soil")))),
                when(biome("crystal_gardens"), when(depth("floor", true), all(when(patch("surface", 0.15), block("minecraft:blue_ice")), block("minecraft:calcite")))),
                when(depth("ceiling", true), when(patch("surface", 0.0), block("minecraft:packed_ice"))));
        String surface = all(
                when("{'type':'minecraft:vertical_gradient','random_name':'minecraft:bedrock_floor','true_at_and_below':{'above_bottom':0},'false_at_and_above':{'above_bottom':5}}", block("minecraft:bedrock")),
                when(not("{'type':'minecraft:vertical_gradient','random_name':'minecraft:bedrock_roof','true_at_and_below':{'below_top':5},'false_at_and_above':{'below_top':0}}"), block("minecraft:bedrock")),
                when(above(40), when(not(above(190)), ground)));
        // the lakes are solid ice: the realm's "water" is packed ice
        json("worldgen/noise_settings/frozen", "{'sea_level':" + SEA + ",'disable_mob_generation':false,'aquifers_enabled':false,'ore_veins_enabled':false,'legacy_random_source':false,'default_block':{'Name':'veilrealms:rimestone'},'default_fluid':{'Name':'minecraft:packed_ice'},"
                + "'noise':{'min_y':" + BOTTOM + ",'height':" + (HEIGHT - BOTTOM) + ",'size_horizontal':1,'size_vertical':2},'noise_router':{'barrier':0.0,'fluid_level_floodedness':0.0,'fluid_level_spread':0.0,'lava':0.0,'temperature':" + shifted("temperature", 0.4) + ",'vegetation':" + shifted("vegetation", 0.4)
                + ",'continents':0.0,'erosion':0.0,'depth':{'type':'minecraft:y_clamped_gradient','from_y':16,'from_value':1.0,'to_y':32,'to_value':0.0},'ridges':0.0,'initial_density_without_jaggedness':0.0,'final_density':" + density + ",'vein_toggle':0.0,'vein_ridged':0.0,'vein_gap':0.0},'spawn_target':[],'surface_rule':" + surface + "}");

        json("dimension_type/frozen", "{'fixed_time':18000,'has_skylight':false,'has_ceiling':true,'ultrawarm':false,'natural':true,'coordinate_scale':1.0,'bed_works':true,'respawn_anchor_works':false,'min_y':" + BOTTOM + ",'height':" + (HEIGHT - BOTTOM) + ",'logical_height':" + (HEIGHT - BOTTOM)
                + ",'infiniburn':'#minecraft:infiniburn_overworld','effects':'veilrealms:frozen','ambient_light':0.16,'piglin_safe':false,'has_raids':false,'monster_spawn_light_level':{'type':'minecraft:uniform','min_inclusive':0,'max_inclusive':7},'monster_spawn_block_light_limit':0}");
        json("dimension/frozen", "{'type':'veilrealms:frozen','generator':{'type':'minecraft:noise','settings':'veilrealms:frozen','biome_source':{'type':'minecraft:multi_noise','biomes':["
                + climate("soul_barrens", 0.14, 1, -1, 1) + "," + climate("frostpine_hollow", -1, 0.14, 0, 1) + "," + climate("glacier_fields", -1, -0.12, -1, 0) + "," + climate("crystal_gardens", -0.12, 0.14, -1, 0)
                + "," + climate("ember_depths", -2, 2, -2, 2).replace("'depth':0.0", "'depth':1.0") + "]}}}");

        frozenFeatures();
        String rimebound = mob("veilrealms:rimebound", 60, 1, 3), wraith = mob("veilrealms:frost_wraith", 35, 1, 2), giant = mob("veilrealms:frost_giant", 6, 1, 1), skeleton = mob("minecraft:skeleton", 40, 1, 2);
        // features that several biomes share must stand in the same order everywhere
        frozenBiome("frostpine_hollow", 0x1B3A4A, "minecraft:music.overworld.deep_dark", "minecraft:snowflake", 0.004, List.of("frostpines", "ice_fangs", "glow_clusters", "soulbloom", "rime_fern"), rimebound, wraith, skeleton, giant);
        frozenBiome("glacier_fields", 0x2A4C66, "minecraft:music.overworld.deep_dark", "minecraft:snowflake", 0.012, List.of("frostpines_sparse", "ice_spires", "ice_fangs", "glow_clusters"), rimebound, skeleton, mob("veilrealms:frost_giant", 14, 1, 2));
        frozenBiome("soul_barrens", 0x1F4E5C, "minecraft:music.nether.soul_sand_valley", "minecraft:ash", 0.006, List.of("giant_bones", "glow_clusters_many", "soulbloom", "minecraft:patch_soul_fire"), mob("veilrealms:frost_wraith", 80, 1, 3), rimebound, mob("minecraft:enderman", 8, 1, 2));
        frozenBiome("crystal_gardens", 0x3A3F78, "minecraft:music.overworld.deep_dark", "minecraft:end_rod", 0.002, List.of("glow_spires", "ice_fangs", "glow_clusters_many", "soulbloom"), wraith, rimebound, giant);

        // everything below y 24: ash instead of snow, and nobody but Jenivia lives there
        frozenBiome("ember_depths", 0x240C09, "minecraft:music.nether.basalt_deltas", "minecraft:white_ash", 0.02, List.of());

        structure("ember_keep", "ember_keep", "");
        structure("rime_tower", "frozen_ruin", ",'kind':'tower'");
        structure("giant_camp", "frozen_ruin", ",'kind':'camp'");
        structure("frozen_canopy", "frozen_lair", ",'kind':'canopy'");
        structure("rime_sanctum", "frozen_lair", ",'kind':'sanctum'");
        structure("yeti_hollow", "frozen_lair", ",'kind':'hollow'");
        structure("bloodfrost_graves", "frozen_lair", ",'kind':'graves'");
        // all lairs share one grid, so that they never touch: the prison below the keep reaches eight chunks
        json("worldgen/structure_set/frozen_lairs", "{'placement':{'type':'minecraft:random_spread','salt':913350427,'spacing':21,'separation':17},'structures':["
                + Stream.of("frozen_canopy", "rime_sanctum", "yeti_hollow", "bloodfrost_graves", "ember_keep").map(s -> "{'structure':'veilrealms:" + s + "','weight':" + (s.equals("bloodfrost_graves") ? 3 : 1) + "}").collect(Collectors.joining(",")) + "]}");
        json("worldgen/structure_set/frozen_ruins", "{'placement':{'type':'minecraft:random_spread','salt':640127755,'spacing':11,'separation':5,'exclusion_zone':{'other_set':'veilrealms:frozen_lairs','chunk_count':6}},"
                + "'structures':[{'structure':'veilrealms:rime_tower','weight':3},{'structure':'veilrealms:giant_camp','weight':2},{'structure':'veilrealms:rimeclaw_basin','weight':2},{'structure':'veilrealms:explorer_igloo','weight':2}]}");
        frozenLoot();
    }

    static String climate(String name, double t0, double t1, double h0, double h1) {
        return "{'biome':'veilrealms:" + name + "','parameters':{'temperature':[" + t0 + "," + t1 + "],'humidity':[" + h0 + "," + h1 + "],'continentalness':0.0,'erosion':0.0,'weirdness':0.0,'depth':0.0,'offset':0.0}}";
    }
    static String mob(String type, int weight, int min, int max) { return "{'type':'" + type + "','weight':" + weight + ",'minCount':" + min + ",'maxCount':" + max + "}"; }

    /** One proving ground for each world. Those of the frozen, sky and fungal realm share the grid of the ruins there. */
    static void trials() throws Exception {
        String[][] all = {{"elder_grove", "overworld", "minecraft:bone_meal"}, {"cinder_pit", "nether", "minecraft:blaze_powder"}, {"starless_ring", "end", "minecraft:ender_pearl"}, {"lantern_court", "moonlit", ""}, {"rimeclaw_basin", "frozen", ""}, {"skylash_nest", "sky", ""}, {"sporemother_hollow", "fungal", ""}};
        for (String[] s : all) json("worldgen/structure/" + s[0], "{'type':'veilrealms:trial','world':'" + s[1] + "','biomes':'#veilrealms:has_structure/" + s[0] + "','step':'" + (s[2].isEmpty() ? "vegetal_decoration" : "surface_structures") + "','spawn_overrides':{}}");
        // the camps of the travelers: in the same grids, so that they never stand in each other
        String[][] camps = {{"herbalist_hut", "overworld", "elder_grove"}, {"miner_dugout", "nether", "cinder_pit"}, {"stargazer_dome", "end", "starless_ring"}, {"pilgrim_rest", "moonlit", "lantern_court"}, {"explorer_igloo", "frozen", "rimeclaw_basin"}, {"wrecked_airship", "sky", "skylash_nest"}, {"forager_tents", "fungal", "sporemother_hollow"}};
        for (int i = 0; i < camps.length; i++) json("worldgen/structure/" + camps[i][0], "{'type':'veilrealms:trial','camp':true,'world':'" + camps[i][1] + "','biomes':'#veilrealms:has_structure/" + camps[i][2] + "','step':'" + (i > 2 ? "vegetal_decoration" : "surface_structures") + "','spawn_overrides':{}}");
        json("worldgen/structure_set/elder_grove", "{'placement':{'type':'minecraft:random_spread','salt':510227841,'spacing':20,'separation':10,'exclusion_zone':{'other_set':'minecraft:villages','chunk_count':7}},'structures':[{'structure':'veilrealms:elder_grove','weight':1},{'structure':'veilrealms:herbalist_hut','weight':1}]}");
        json("worldgen/structure_set/lantern_court", "{'placement':{'type':'minecraft:random_spread','salt':350918726,'spacing':9,'separation':4,'exclusion_zone':{'other_set':'veilrealms:lairs','chunk_count':8}},'structures':[{'structure':'veilrealms:lantern_court','weight':1},{'structure':'veilrealms:pilgrim_rest','weight':1}]}");
        json("worldgen/structure_set/cinder_pit", "{'placement':{'type':'minecraft:random_spread','salt':663019257,'spacing':11,'separation':5,'exclusion_zone':{'other_set':'minecraft:nether_complexes','chunk_count':5}},'structures':[{'structure':'veilrealms:cinder_pit','weight':1},{'structure':'veilrealms:miner_dugout','weight':1}]}");
        json("worldgen/structure_set/starless_ring", "{'placement':{'type':'minecraft:random_spread','salt':287745103,'spacing':11,'separation':5,'exclusion_zone':{'other_set':'minecraft:end_cities','chunk_count':5}},'structures':[{'structure':'veilrealms:starless_ring','weight':1},{'structure':'veilrealms:stargazer_dome','weight':1}]}");
        String[][] drops = {{"elderthorn", "minecraft:emerald", "3", "8"}, {"cinderhorn", "minecraft:gold_ingot", "6", "14"}, {"starless", "minecraft:ender_pearl", "4", "9"}, {"lantern_keeper", "moonsilver_ingot", "4", "9"}, {"rimeclaw", "frostite", "3", "6"}, {"skylash", "stormite", "3", "6"}, {"sporemother", "sporite", "3", "6"}};
        for (String[] d : drops) loot("entities/" + d[0], "entity", pool(1, 1, item(d[1], 1, Integer.parseInt(d[2]), Integer.parseInt(d[3]))), pool(1, 1, item("moon_dust", 1, 4, 9)), pool(1, 1, item("minecraft:golden_apple", 1, 1, 2), item("blank_tome", 1, 1, 1), item("minecraft:experience_bottle", 1, 4, 9)));
    }

    static void structure(String name, String type, String extra) throws Exception {
        json("worldgen/structure/" + name, "{'type':'veilrealms:" + type + "'" + extra + ",'biomes':'#veilrealms:has_structure/" + name + "','step':'vegetal_decoration','spawn_overrides':{}}");
    }

    static void frozenBiome(String name, int fog, String music, String particle, double chance, List<String> plants, String... monsters) throws Exception {
        String ores = Stream.of("coal_upper", "coal_lower", "iron_upper", "iron_middle", "iron_small", "gold", "redstone", "diamond", "lapis", "copper").map(o -> "'minecraft:ore_" + o + "'").collect(Collectors.joining(",")) + ",'veilrealms:ore_frostite_rimestone'";
        json("worldgen/biome/" + name, "{'has_precipitation':false,'temperature':0.0,'downfall':0.4,'effects':{'fog_color':" + fog + ",'sky_color':" + fog + ",'water_color':4159204,'water_fog_color':329011,'grass_color':9490656,'foliage_color':9490656,"
                + "'mood_sound':{'sound':'minecraft:ambient.cave','tick_delay':6000,'block_search_extent':8,'offset':2.0}," + (name.equals("soul_barrens") ? "'ambient_sound':'minecraft:ambient.soul_sand_valley.loop'," : "")
                + "'music':{'sound':'" + music + "','min_delay':6000,'max_delay':18000,'replace_current_music':false},'particle':{'options':{'type':'" + particle + "'},'probability':" + chance + "}},"
                + "'carvers':{'air':['minecraft:cave']},'features':[[],[],[],[],[],[],[" + ores + "],[],[],[" + plants.stream().map(p -> "'" + (p.contains(":") ? p : "veilrealms:" + p) + "'").collect(Collectors.joining(",")) + "],[]],'spawn_costs':{},"
                + "'spawners':{'ambient':[" + mob("minecraft:bat", 10, 2, 4) + "],'axolotls':[],'creature':[],'misc':[],'monster':[" + String.join(",", monsters) + "],'underground_water_creature':[],'water_ambient':[],'water_creature':[]}}");
    }

    static void frozenFeatures() throws Exception {
        configured("ore_frostite_rimestone", "minecraft:ore", "{'discard_chance_on_air_exposure':0.0,'size':6,'targets':[{'state':{'Name':'veilrealms:rimestone_frostite_ore'},'target':{'predicate_type':'minecraft:block_match','block':'veilrealms:rimestone'}}]}");
        placed("ore_frostite_rimestone", "ore_frostite_rimestone", count(9), EVERYWHERE, "{'type':'minecraft:height_range','height':{'type':'minecraft:uniform','min_inclusive':{'absolute':-50},'max_inclusive':{'absolute':90}}}", BIOME);

        String two = "{'type':'minecraft:two_layers_feature_size','limit':1,'lower_size':0,'upper_size':1}";
        tree("frostpine", "frostpine", "permafrost", "{'type':'minecraft:straight_trunk_placer','base_height':8,'height_rand_a':4,'height_rand_b':2}",
                "{'type':'minecraft:spruce_foliage_placer','radius':{'type':'minecraft:uniform','min_inclusive':2,'max_inclusive':3},'offset':{'type':'minecraft:uniform','min_inclusive':0,'max_inclusive':2},'trunk_height':{'type':'minecraft:uniform','min_inclusive':1,'max_inclusive':2}}", two);
        tree("frostpine_grand", "frostpine", "permafrost", "{'type':'minecraft:giant_trunk_placer','base_height':17,'height_rand_a':4,'height_rand_b':10}",
                "{'type':'minecraft:mega_pine_foliage_placer','radius':0,'offset':0,'crown_height':{'type':'minecraft:uniform','min_inclusive':13,'max_inclusive':17}}", "{'type':'minecraft:two_layers_feature_size','limit':1,'lower_size':1,'upper_size':2}");
        String survives = "[{'type':'minecraft:block_predicate_filter','predicate':{'type':'minecraft:would_survive','state':{'Name':'veilrealms:frostpine_sapling','Properties':{'stage':'0'}}}}]";
        configured("frostpine_mix", "minecraft:random_selector", "{'features':[{'chance':0.25,'feature':{'feature':'veilrealms:frostpine_grand','placement':" + survives + "}}],'default':{'feature':'veilrealms:frostpine','placement':" + survives + "}}");
        placed("frostpines", "frostpine_mix", floors(5), BIOME);
        placed("frostpines_sparse", "frostpine_mix", rarity(3), floors(1), BIOME);

        spire("ice_spire", "minecraft:packed_ice", false, 7, 24, 0.24);
        spire("ice_fang", "minecraft:packed_ice", true, 6, 24, 0.2);
        spire("glow_cluster", "veilrealms:frostglow", true, 3, 8, 0.4);
        spire("glow_spire", "veilrealms:frostglow", false, 4, 13, 0.2);
        spire("giant_bone", "minecraft:bone_block", false, 6, 15, 0.13);
        placed("ice_spires", "ice_spire", rarity(2), floors(1), BIOME);
        placed("ice_fangs", "ice_fang", count(4), EVERYWHERE, ROOF, BIOME);
        placed("glow_clusters", "glow_cluster", count(5), EVERYWHERE, ROOF, BIOME);
        placed("glow_clusters_many", "glow_cluster", count(12), EVERYWHERE, ROOF, BIOME);
        placed("glow_spires", "glow_spire", floors(1), BIOME);
        placed("giant_bones", "giant_bone", rarity(4), floors(1), BIOME);
        plants("patch_soulbloom", "flower", "soulbloom", 40);
        plants("patch_rime_fern", "random_patch", "rime_fern", 32);
        placed("soulbloom", "patch_soulbloom", rarity(3), floors(1), BIOME);
        placed("rime_fern", "patch_rime_fern", floors(2), BIOME);
    }

    // ------------------------------------------------------------------ the Sky Islands
    static final int SKY_HEIGHT = 256;

    /** One layer of islands around a height: flat above, and the deeper below the further away from the shore. */
    static String islands(String noise, int height, double hills, double shore, double depth) {
        String top = add(slope(height, SKY_HEIGHT, true), flat(mul(hills, noise("sky_hills")))), bottom = add(slope(height - 2, SKY_HEIGHT, false), flat(mul(depth, add(-shore, noise(noise)))));
        return min(top, bottom);
    }

    static void sky() throws Exception {
        json("worldgen/noise/sky_hills", "{'firstOctave':-6,'amplitudes':[1.0,0.6,0.3]}");
        json("worldgen/noise/sky_isles", "{'firstOctave':-8,'amplitudes':[1.0,0.8,0.5,0.2]}");
        json("worldgen/noise/sky_isles_high", "{'firstOctave':-7,'amplitudes':[1.0,0.7,0.3]}");
        json("worldgen/noise/sky_isles_low", "{'firstOctave':-7,'amplitudes':[1.0,0.7,0.3]}");
        json("worldgen/noise/sky_detail", "{'firstOctave':-4,'amplitudes':[1.0,0.6]}");
        json("worldgen/density_function/sky/islands", max(islands("sky_isles", 104, 0.16, 0.02, 1.5), max(islands("sky_isles_high", 168, 0.1, 0.42, 1.3), islands("sky_isles_low", 58, 0.1, 0.38, 1.1))));
        String detail = "{'type':'minecraft:noise','noise':'veilrealms:sky_detail','xz_scale':1.0,'y_scale':0.6}";
        String density = "{'type':'minecraft:squeeze','argument':{'type':'minecraft:interpolated','argument':{'type':'minecraft:blend_density','argument':" + add("'veilrealms:sky/islands'", mul(0.09, detail)) + "}}}";
        String grass = all(when(depth("floor", false), block("veilrealms:sky_grass")), when(depth("floor", true), block("veilrealms:sky_soil")));
        String surface = all(
                when(biome("stormreach"), when(depth("floor", true), when(patch("surface", 0.12), block("veilrealms:storm_cloud")))),
                when(biome("cloudfields"), when(depth("floor", true), when(patch("surface", -0.12), block("veilrealms:cloud")))),
                when(biome("stormreach"), when(depth("floor", false), when(not(patch("surface", -0.1)), block("veilrealms:sky_grass")))),
                when("{'type':'minecraft:biome','biome_is':['veilrealms:sunlit_meadows','veilrealms:golden_groves','veilrealms:cloudfields']}", grass));
        json("worldgen/noise_settings/sky", "{'sea_level':0,'disable_mob_generation':false,'aquifers_enabled':false,'ore_veins_enabled':false,'legacy_random_source':false,'default_block':{'Name':'veilrealms:galestone'},'default_fluid':{'Name':'minecraft:water','Properties':{'level':'0'}},"
                + "'noise':{'min_y':0,'height':" + SKY_HEIGHT + ",'size_horizontal':1,'size_vertical':1},'noise_router':{'barrier':0.0,'fluid_level_floodedness':0.0,'fluid_level_spread':0.0,'lava':0.0,'temperature':" + shifted("temperature", 0.4) + ",'vegetation':" + shifted("vegetation", 0.4)
                + ",'continents':0.0,'erosion':0.0,'depth':0.0,'ridges':0.0,'initial_density_without_jaggedness':0.0,'final_density':" + density + ",'vein_toggle':0.0,'vein_ridged':0.0,'vein_gap':0.0},'spawn_target':[],'surface_rule':" + surface + "}");
        json("dimension_type/sky", "{'fixed_time':12150,'has_skylight':true,'has_ceiling':false,'ultrawarm':false,'natural':true,'coordinate_scale':1.0,'bed_works':true,'respawn_anchor_works':false,'min_y':0,'height':" + SKY_HEIGHT + ",'logical_height':" + SKY_HEIGHT
                + ",'infiniburn':'#minecraft:infiniburn_overworld','effects':'veilrealms:sky','ambient_light':0.08,'piglin_safe':false,'has_raids':false,'monster_spawn_light_level':{'type':'minecraft:uniform','min_inclusive':0,'max_inclusive':7},'monster_spawn_block_light_limit':0}");
        json("dimension/sky", "{'type':'veilrealms:sky','generator':{'type':'minecraft:noise','settings':'veilrealms:sky','biome_source':{'type':'minecraft:multi_noise','biomes':["
                + climate("sunlit_meadows", 0, 1, -1, 0) + "," + climate("golden_groves", 0, 1, 0, 1) + "," + climate("cloudfields", -1, 0, 0, 1) + "," + climate("stormreach", -1, 0, -1, 0) + "]}}}");

        skyFeatures();
        String zephyr = mob("veilrealms:zephyr", 40, 1, 2), hawk = mob("veilrealms:stormhawk", 30, 1, 2), sentinel = mob("veilrealms:temple_sentinel", 8, 1, 1);
        String sheep = mob("minecraft:sheep", 12, 2, 4), chicken = mob("minecraft:chicken", 10, 2, 4), rabbit = mob("minecraft:rabbit", 6, 2, 3), cow = mob("minecraft:cow", 8, 2, 3);
        // features that several biomes share must stand in the same order everywhere
        skyBiome("sunlit_meadows", 0x8E9BE6, 0xF7C79C, "minecraft:music.overworld.meadow", "", false, List.of("galewoods_sparse", "stormglass_hanging", "sunpetal", "wind_reed", "gale_vents", "cloud_banks"), List.of(sheep, chicken, rabbit, cow), zephyr, sentinel);
        skyBiome("golden_groves", 0x9C90DE, 0xFFCB8C, "minecraft:music.overworld.cherry_grove", "", false, List.of("galewoods", "stormglass_hanging", "sunpetal", "wind_reed", "gale_vents", "cloud_banks"), List.of(sheep, chicken, rabbit), zephyr, hawk);
        skyBiome("cloudfields", 0xAAB2F2, 0xF9DCD4, "minecraft:music.overworld.snowy_slopes", "'particle':{'options':{'type':'minecraft:white_ash'},'probability':0.006}", false, List.of("stormglass_hanging", "sunpetal", "gale_vents", "cloud_banks", "cloud_towers"), List.of(rabbit, chicken), mob("veilrealms:zephyr", 80, 1, 3), hawk);
        skyBiome("stormreach", 0x3E3868, 0x62568C, "minecraft:music.overworld.stony_peaks", "'particle':{'options':{'type':'minecraft:ash'},'probability':0.01}", true, List.of("stormglass_spires", "stormglass_hanging", "wind_reed", "gale_vents", "storm_banks"), List.of(), mob("veilrealms:stormhawk", 70, 1, 3), zephyr, mob("veilrealms:temple_sentinel", 20, 1, 2));

        structure("tempest_coven", "sky_lair", ",'kind':'coven'");
        structure("inferno_crater", "sky_lair", ",'kind':'crater'");
        structure("storm_roost", "sky_lair", ",'kind':'roost'");
        structure("fallen_cathedral", "sky_lair", ",'kind':'cathedral'");
        structure("rift_temple", "rift_temple", "");
        structure("wind_shrine", "sky_ruin", ",'kind':'shrine'");
        structure("storm_ship", "sky_ruin", ",'kind':'ship'");
        json("worldgen/structure_set/sky_lairs", "{'placement':{'type':'minecraft:random_spread','salt':771209453,'spacing':21,'separation':17},'structures':["
                + Stream.of("tempest_coven", "inferno_crater", "storm_roost", "fallen_cathedral", "rift_temple").map(s -> "{'structure':'veilrealms:" + s + "','weight':1}").collect(Collectors.joining(",")) + "]}");
        json("worldgen/structure_set/sky_ruins", "{'placement':{'type':'minecraft:random_spread','salt':158330917,'spacing':9,'separation':4,'exclusion_zone':{'other_set':'veilrealms:sky_lairs','chunk_count':8}},"
                + "'structures':[{'structure':'veilrealms:wind_shrine','weight':3},{'structure':'veilrealms:storm_ship','weight':2},{'structure':'veilrealms:skylash_nest','weight':2},{'structure':'veilrealms:wrecked_airship','weight':2}]}");
        skyLoot();
    }

    static void skyBiome(String name, int sky, int fog, String music, String particle, boolean rain, List<String> plants, List<String> animals, String... monsters) throws Exception {
        String ores = Stream.of("coal_upper", "coal_lower", "iron_upper", "iron_middle", "iron_small", "gold", "redstone", "diamond", "lapis", "copper").map(o -> "'minecraft:ore_" + o + "'").collect(Collectors.joining(",")) + ",'veilrealms:ore_stormite_galestone'";
        json("worldgen/biome/" + name, "{'has_precipitation':" + rain + ",'temperature':0.6,'downfall':0.5,'effects':{'fog_color':" + fog + ",'sky_color':" + sky + ",'water_color':5224170,'water_fog_color':2775156,'grass_color':10214830,'foliage_color':10214830,"
                + (particle.isEmpty() ? "" : particle + ",") + "'music':{'sound':'" + music + "','min_delay':6000,'max_delay':18000,'replace_current_music':false}},"
                + "'carvers':{},'features':[[],['veilrealms:sky_pond'],[],[],[],[],[" + ores + "],[],['veilrealms:sky_falls'],[" + plants.stream().map(p -> "'veilrealms:" + p + "'").collect(Collectors.joining(",")) + "],[]],'spawn_costs':{},"
                + "'spawners':{'ambient':[],'axolotls':[],'creature':[" + String.join(",", animals) + "],'misc':[],'monster':[" + String.join(",", monsters) + "],'underground_water_creature':[],'water_ambient':[],'water_creature':[]}}");
    }

    /** From a random height up to the underside of an island, then one block back into the air. */
    static final String UNDERSIDE = "{'type':'minecraft:height_range','height':{'type':'minecraft:uniform','min_inclusive':{'absolute':20},'max_inclusive':{'absolute':165}}},"
            + "{'type':'minecraft:environment_scan','direction_of_search':'up','max_steps':32,'target_condition':{'type':'minecraft:solid'},'allowed_search_condition':" + AIR + "},{'type':'minecraft:random_offset','xz_spread':0,'y_spread':-1}";
    static String between(int low, int high) { return "{'type':'minecraft:height_range','height':{'type':'minecraft:uniform','min_inclusive':{'absolute':" + low + "},'max_inclusive':{'absolute':" + high + "}}}"; }

    static void skyFeatures() throws Exception {
        configured("ore_stormite_galestone", "minecraft:ore", "{'discard_chance_on_air_exposure':0.0,'size':6,'targets':[{'state':{'Name':'veilrealms:galestone_stormite_ore'},'target':{'predicate_type':'minecraft:block_match','block':'veilrealms:galestone'}}]}");
        placed("ore_stormite_galestone", "ore_stormite_galestone", count(16), EVERYWHERE, between(40, 180), BIOME);
        configured("sky_pond", "veilrealms:pond", "{}");
        placed("sky_pond", "sky_pond", rarity(7), EVERYWHERE, "{'type':'minecraft:heightmap','heightmap':'WORLD_SURFACE_WG'}", BIOME);
        configured("sky_falls", "minecraft:spring_feature", "{'hole_count':1,'requires_block_below':true,'rock_count':4,'state':{'Name':'minecraft:water','Properties':{'falling':'true'}},'valid_blocks':['veilrealms:galestone','veilrealms:sky_soil']}");
        placed("sky_falls", "sky_falls", count(10), EVERYWHERE, between(50, 170), BIOME);

        String two = "{'type':'minecraft:two_layers_feature_size','limit':1,'lower_size':0,'upper_size':1}";
        tree("galewood", "galewood", "sky_soil", "{'type':'minecraft:straight_trunk_placer','base_height':5,'height_rand_a':3,'height_rand_b':0}", "{'type':'minecraft:blob_foliage_placer','radius':2,'offset':0,'height':3}", two);
        tree("galewood_grand", "galewood", "sky_soil", "{'type':'minecraft:fancy_trunk_placer','base_height':8,'height_rand_a':8,'height_rand_b':0}", "{'type':'minecraft:fancy_foliage_placer','radius':2,'offset':4,'height':4}",
                "{'type':'minecraft:two_layers_feature_size','limit':0,'lower_size':0,'upper_size':0,'min_clipped_height':4}");
        String survives = "[{'type':'minecraft:block_predicate_filter','predicate':{'type':'minecraft:would_survive','state':{'Name':'veilrealms:galewood_sapling','Properties':{'stage':'0'}}}}]";
        configured("galewood_mix", "minecraft:random_selector", "{'features':[{'chance':0.35,'feature':{'feature':'veilrealms:galewood_grand','placement':" + survives + "}}],'default':{'feature':'veilrealms:galewood','placement':" + survives + "}}");
        placed("galewoods", "galewood_mix", floors(6), BIOME);
        placed("galewoods_sparse", "galewood_mix", rarity(2), floors(1), BIOME);
        spire("stormglass_spire", "veilrealms:stormglass", false, 4, 15, 0.17);
        spire("stormglass_fang", "veilrealms:stormglass", true, 3, 12, 0.24);
        placed("stormglass_spires", "stormglass_spire", rarity(2), floors(1), BIOME);
        placed("stormglass_hanging", "stormglass_fang", count(3), EVERYWHERE, UNDERSIDE, BIOME);
        plants("patch_sunpetal", "flower", "sunpetal", 40);
        plants("patch_wind_reed", "random_patch", "wind_reed", 40);
        placed("sunpetal", "patch_sunpetal", rarity(2), floors(1), BIOME);
        placed("wind_reed", "patch_wind_reed", floors(2), BIOME);
        configured("gale_vent", "minecraft:simple_block", "{'to_place':{'type':'minecraft:simple_state_provider','state':{'Name':'veilrealms:gale_vent'}}}");
        placed("gale_vents", "gale_vent", rarity(5), floors(1), "{'type':'minecraft:block_predicate_filter','predicate':{'type':'minecraft:matching_blocks','offset':[0,-1,0],'blocks':['veilrealms:sky_grass','veilrealms:sky_soil','veilrealms:galestone','veilrealms:cloud','veilrealms:storm_cloud']}}", BIOME);
        for (String c : new String[] {"cloud", "storm_cloud"}) configured(c + "_bank", "veilrealms:cloud_bank", "{'state':{'Name':'veilrealms:" + c + "'}}");
        placed("cloud_banks", "cloud_bank", rarity(5), EVERYWHERE, between(70, 135), BIOME);
        placed("cloud_towers", "cloud_bank", rarity(2), EVERYWHERE, between(90, 175), BIOME);
        placed("storm_banks", "storm_cloud_bank", rarity(4), EVERYWHERE, between(80, 160), BIOME);
    }

    static void skyLoot() throws Exception {
        String[] common = {item("minecraft:iron_ingot", 10, 2, 6), item("minecraft:gold_ingot", 7, 2, 6), item("moonsilver_ingot", 8, 1, 4), item("stormite", 6, 1, 2), item("moon_dust", 9, 2, 6), item("minecraft:bread", 9, 2, 5), item("minecraft:golden_carrot", 5, 2, 4),
                item("minecraft:arrow", 7, 6, 16), item("minecraft:wind_charge", 6, 3, 8), item("moonweave_cloth", 5, 1, 3), item("blank_tome", 2, 1, 1), item("minecraft:experience_bottle", 4, 2, 5), item("skysail", 2, 1, 1)};
        loot("chests/sky_common", "chest", pool(4, 7, common));
        loot("chests/sky_hoard", "chest", pool(1, 1, gear("stormite", 15, 28)), pool(1, 1, item("tome_chain_lightning", 2, 1, 1), item("tome_gale_leap", 2, 1, 1), item("stormite_ring", 2, 1, 1), item("stormite_amulet", 1, 1, 1), item("windstep_charm", 1, 1, 1)),
                pool(4, 6, item("stormite", 8, 2, 5), item("moonsilver_ingot", 5, 4, 8), item("minecraft:diamond", 4, 1, 4), item("minecraft:golden_apple", 3, 1, 2), item("moon_dust", 4, 5, 12)));
        String nothing = "{'type':'minecraft:empty','weight':";
        loot("entities/zephyr", "entity", pool(0, 2, item("minecraft:wind_charge", 2, 1, 2), item("minecraft:string", 2, 1, 2)), pool(1, 1, item("stormite", 1, 1, 1), nothing + "14}"));
        loot("entities/stormhawk", "entity", pool(1, 2, item("minecraft:feather", 1, 1, 3)), pool(1, 1, item("stormite", 1, 1, 1), nothing + "11}"));
        loot("entities/temple_sentinel", "entity", pool(1, 1, item("stormite", 1, 1, 2)), pool(0, 2, item("minecraft:gold_ingot", 1, 1, 3), item("chiseled_galestone", 1, 1, 2)));
        boss("tornado_witch", "stormite", 5, "storm_fan", item("minecraft:wind_charge", 1, 8, 16));
        boss("ghastanious", "stormite", 6, "inferno_dagger", item("minecraft:ghast_tear", 1, 2, 4));
        boss("dragoon", "stormite", 8, "tempest_edge", item("dragon_scale", 1, 2, 4));
        boss("dark_angel", "stormite", 10, "fallen_wings", item("black_feather", 1, 4, 6));
        lord("void", "stormite", "pocket_rift", "rift_core");
    }

    // ------------------------------------------------------------------ the Fungal Forest
    static final int FUNGAL_SEA = 62;
    static final String GROUND = "{'type':'minecraft:heightmap','heightmap':'WORLD_SURFACE_WG'}";
    static String clamp(Object a, double min, double max) { return "{'type':'minecraft:clamp','input':" + a + ",'min':" + min + ",'max':" + max + "}"; }
    static String vanilla(String noise, double xz, double y) { return "{'type':'minecraft:noise','noise':'minecraft:" + noise + "','xz_scale':" + xz + ",'y_scale':" + y + "}"; }
    /** Like climate, but the third range is how high the land lies: the marsh fills the low places. */
    static String land(String name, double t0, double t1, double h0, double h1, double c0, double c1) {
        return climate(name, t0, t1, h0, h1).replace("'continentalness':0.0", "'continentalness':[" + c0 + "," + c1 + "]");
    }
    static void mushroom(String name, String cap, String shape, int min, int max, double spread) throws Exception {
        configured(name, "veilrealms:giant_mushroom", "{'cap':{'Name':'veilrealms:" + cap + "'},'gills':{'Name':'veilrealms:cap_gills'},'stem':{'Name':'veilrealms:fungal_stem','Properties':{'axis':'y'}},'shape':'" + shape + "','min_height':" + min + ",'max_height':" + max + ",'spread':" + spread + "}");
    }

    static void fungal() throws Exception {
        json("worldgen/noise/fungal_hills", "{'firstOctave':-8,'amplitudes':[1.0,0.8,0.4,0.2]}");
        json("worldgen/noise/fungal_shelves", "{'firstOctave':-8,'amplitudes':[1.0,0.7,0.3]}");
        json("worldgen/noise/fungal_detail", "{'firstOctave':-5,'amplitudes':[1.0,0.5]}");
        // soft hills, and here and there a shelf of land that ends in a steep edge
        String shelf = mul(0.22, clamp(mul(6.0, add(-0.35, noise("fungal_shelves"))), 0, 1));
        json("worldgen/density_function/fungal/hills", flat(noise("fungal_hills")));
        json("worldgen/density_function/fungal/height", add(slope(72, 256, true), flat(add(add(mul(0.3, clamp(noise("fungal_hills"), -0.35, 2)), mul(-0.075, clamp(mul(8.0, add(-0.2, mul(-1.0, noise("fungal_hills")))), 0, 1))), shelf))));
        String detail = "{'type':'minecraft:noise','noise':'veilrealms:fungal_detail','xz_scale':1.0,'y_scale':1.0}";
        String density = min("{'type':'minecraft:squeeze','argument':{'type':'minecraft:interpolated','argument':{'type':'minecraft:blend_density','argument':" + add("'veilrealms:fungal/height'", mul(0.08, detail)) + "}}}", "'minecraft:overworld/caves/noodle'");
        String dry = "{'type':'minecraft:water','offset':0,'surface_depth_multiplier':0,'add_stone_depth':false}";
        String soil = block("veilrealms:fungal_soil"), moss = when(dry, block("veilrealms:spore_grass"));
        String top = all(when(biome("blighted_barrens"), when(dry, all(when(patch("surface", 0.18), block("minecraft:mycelium")), when(patch("surface", -0.12), block("veilrealms:spore_grass")), soil))),
                when(biome("spore_marsh"), when(patch("surface", 0.12), block("minecraft:mud"))), moss, soil);
        String surface = all(
                when("{'type':'minecraft:vertical_gradient','random_name':'minecraft:bedrock_floor','true_at_and_below':{'above_bottom':0},'false_at_and_above':{'above_bottom':5}}", block("minecraft:bedrock")),
                when("{'type':'minecraft:above_preliminary_surface'}", all(when(depth("floor", false), top), when(depth("floor", true), soil))));
        json("worldgen/noise_settings/fungal", "{'sea_level':" + FUNGAL_SEA + ",'disable_mob_generation':false,'aquifers_enabled':true,'ore_veins_enabled':false,'legacy_random_source':false,'default_block':{'Name':'veilrealms:sporestone'},'default_fluid':{'Name':'minecraft:water','Properties':{'level':'0'}},"
                + "'noise':{'min_y':-64,'height':320,'size_horizontal':1,'size_vertical':2},'noise_router':{'barrier':" + vanilla("aquifer_barrier", 1, 0.5) + ",'fluid_level_floodedness':" + vanilla("aquifer_fluid_level_floodedness", 1, 0.67) + ",'fluid_level_spread':" + vanilla("aquifer_fluid_level_spread", 1, 0.7142857142857143) + ",'lava':" + vanilla("aquifer_lava", 1, 1)
                + ",'temperature':" + shifted("temperature", 0.35) + ",'vegetation':" + shifted("vegetation", 0.4) + ",'continents':'veilrealms:fungal/hills','erosion':0.0,'depth':0.0,'ridges':0.0,'initial_density_without_jaggedness':" + add(0.2, "'veilrealms:fungal/height'") + ",'final_density':" + density
                + ",'vein_toggle':0.0,'vein_ridged':0.0,'vein_gap':0.0},'spawn_target':[],'surface_rule':" + surface + "}");
        json("dimension_type/fungal", "{'fixed_time':18000,'has_skylight':true,'has_ceiling':false,'ultrawarm':false,'natural':true,'coordinate_scale':1.0,'bed_works':true,'respawn_anchor_works':false,'min_y':-64,'height':320,'logical_height':320"
                + ",'infiniburn':'#minecraft:infiniburn_overworld','effects':'veilrealms:fungal','ambient_light':0.1,'piglin_safe':false,'has_raids':false,'monster_spawn_light_level':{'type':'minecraft:uniform','min_inclusive':0,'max_inclusive':8},'monster_spawn_block_light_limit':8}");
        json("dimension/fungal", "{'type':'veilrealms:fungal','generator':{'type':'minecraft:noise','settings':'veilrealms:fungal','biome_source':{'type':'minecraft:multi_noise','biomes':["
                + land("glowcap_forest", -1, 0.08, -1, 1, -0.2, 1) + "," + land("rosecap_groves", 0.08, 1, -0.05, 1, -0.2, 1) + "," + land("blighted_barrens", 0.08, 1, -1, -0.05, -0.2, 1) + "," + land("spore_marsh", -1, 1, -1, 1, -1, -0.2) + "]}}}");

        fungalFeatures();
        String sporeling = mob("veilrealms:sporeling", 60, 2, 4), beetle = mob("veilrealms:dusk_beetle", 30, 1, 2), myconid = mob("veilrealms:myconid", 7, 1, 1), spider = mob("minecraft:cave_spider", 12, 1, 2);
        String mooshroom = mob("minecraft:mooshroom", 8, 2, 4), rabbit = mob("minecraft:rabbit", 6, 2, 3), frog = mob("minecraft:frog", 10, 2, 4);
        // features that several biomes share must stand in the same order everywhere
        fungalBiome("glowcap_forest", 0x1D5560, 0x2FD6C0, "minecraft:music.overworld.lush_caves", "minecraft:spore_blossom_air", 0.006, List.of("boulders", "glowcaps_giant", "glowcaps", "rosecaps_rare", "glowshroom", "bellbloom", "spore_fern"), List.of(mooshroom, rabbit), sporeling, beetle, myconid);
        fungalBiome("rosecap_groves", 0x5A3A66, 0x8F7BE8, "minecraft:music.overworld.cherry_grove", "minecraft:crimson_spore", 0.004, List.of("rosecaps_giant", "rosecaps", "glowcaps_rare", "glowshroom", "bellbloom", "spore_fern"), List.of(mooshroom, rabbit), sporeling, beetle, spider);
        fungalBiome("spore_marsh", 0x3C5A36, 0x6FD65A, "minecraft:music.overworld.swamp", "minecraft:warped_spore", 0.012, List.of("mirecaps", "glowshroom", "spore_fern", "minecraft:patch_waterlily"), List.of(frog), mob("veilrealms:sporeling", 90, 2, 4), spider, mob("minecraft:slime", 6, 1, 1));
        fungalBiome("blighted_barrens", 0x2C2440, 0x5B4A9C, "minecraft:music.overworld.deep_dark", "minecraft:mycelium", 0.02, List.of("boulders", "blightcaps", "glowshroom"), List.of(), beetle, mob("veilrealms:myconid", 22, 1, 2), mob("minecraft:enderman", 6, 1, 2));

        structure("phantom_theatre", "fungal_lair", ",'kind':'theatre'");
        structure("abyssal_mire", "fungal_lair", ",'kind':'mire'");
        structure("serpent_sanctum", "fungal_lair", ",'kind':'sanctum'");
        structure("forsaken_citadel", "fungal_lair", ",'kind':'citadel'");
        structure("blighted_crown", "blighted_crown", "");
        structure("overgrown_maze", "fungal_ruin", ",'kind':'maze'");
        structure("toadstool_house", "fungal_ruin", ",'kind':'house'");
        // one grid for all lairs, like in the other realms; the four lesser bosses will share it
        json("worldgen/structure_set/fungal_lairs", "{'placement':{'type':'minecraft:random_spread','salt':402817733,'spacing':21,'separation':17},'structures':[{'structure':'veilrealms:phantom_theatre','weight':1},{'structure':'veilrealms:abyssal_mire','weight':1},{'structure':'veilrealms:serpent_sanctum','weight':1},{'structure':'veilrealms:forsaken_citadel','weight':1},{'structure':'veilrealms:blighted_crown','weight':1}]}");
        json("worldgen/structure_set/fungal_ruins", "{'placement':{'type':'minecraft:random_spread','salt':286114509,'spacing':10,'separation':5,'exclusion_zone':{'other_set':'veilrealms:fungal_lairs','chunk_count':8}},"
                + "'structures':[{'structure':'veilrealms:overgrown_maze','weight':3},{'structure':'veilrealms:toadstool_house','weight':3},{'structure':'veilrealms:sporemother_hollow','weight':3},{'structure':'veilrealms:forager_tents','weight':3}]}");
        fungalLoot();
    }

    static void fungalBiome(String name, int fog, int water, String music, String particle, double chance, List<String> plants, List<String> animals, String... monsters) throws Exception {
        String ores = Stream.of("coal_upper", "coal_lower", "iron_upper", "iron_middle", "iron_small", "gold", "redstone", "diamond", "lapis", "copper").map(o -> "'minecraft:ore_" + o + "'").collect(Collectors.joining(",")) + ",'veilrealms:ore_sporite_sporestone'";
        json("worldgen/biome/" + name, "{'has_precipitation':false,'temperature':0.7,'downfall':0.8,'effects':{'fog_color':" + fog + ",'sky_color':" + fog + ",'water_color':" + water + ",'water_fog_color':" + (water >> 2 & 0x3F3F3F) + ",'grass_color':5228696,'foliage_color':5228696,"
                + "'mood_sound':{'sound':'minecraft:ambient.cave','tick_delay':6000,'block_search_extent':8,'offset':2.0},'music':{'sound':'" + music + "','min_delay':6000,'max_delay':18000,'replace_current_music':false},'particle':{'options':{'type':'" + particle + "'},'probability':" + chance + "}},"
                + "'carvers':{'air':['minecraft:cave','minecraft:cave_extra_underground']},'features':[[],[],[],[],[],[],[" + ores + "],[],[],[" + plants.stream().map(p -> "'" + (p.contains(":") ? p : "veilrealms:" + p) + "'").collect(Collectors.joining(",")) + "],[]],'spawn_costs':{},"
                + "'spawners':{'ambient':[" + mob("minecraft:bat", 6, 2, 4) + "],'axolotls':[],'creature':[" + String.join(",", animals) + "],'misc':[],'monster':[" + String.join(",", monsters) + "],'underground_water_creature':[],'water_ambient':[" + mob("minecraft:tropical_fish", 8, 2, 4) + "],'water_creature':[]}}");
    }

    static void fungalFeatures() throws Exception {
        configured("ore_sporite_sporestone", "minecraft:ore", "{'discard_chance_on_air_exposure':0.0,'size':6,'targets':[{'state':{'Name':'veilrealms:sporestone_sporite_ore'},'target':{'predicate_type':'minecraft:block_match','block':'veilrealms:sporestone'}}]}");
        placed("ore_sporite_sporestone", "ore_sporite_sporestone", count(10), EVERYWHERE, between(-50, 80), BIOME);
        mushroom("glowcap_small", "glowcap", "dome", 6, 12, 0.5);
        mushroom("glowcap_giant", "glowcap", "dome", 20, 34, 0.38);
        mushroom("rosecap_small", "rosecap", "flat", 6, 13, 0.55);
        mushroom("rosecap_giant", "rosecap", "flat", 18, 28, 0.46);
        mushroom("mirecap", "mirecap", "bell", 7, 17, 0.36);
        mushroom("blightcap", "blightcap", "flat", 9, 26, 0.4);
        placed("glowcaps", "glowcap_small", count(4), EVERYWHERE, GROUND, BIOME);
        placed("glowcaps_giant", "glowcap_giant", count(2), EVERYWHERE, GROUND, BIOME);
        placed("glowcaps_rare", "glowcap_small", rarity(2), EVERYWHERE, GROUND, BIOME);
        placed("rosecaps", "rosecap_small", count(3), EVERYWHERE, GROUND, BIOME);
        placed("rosecaps_giant", "rosecap_giant", count(1), EVERYWHERE, GROUND, BIOME);
        placed("rosecaps_rare", "rosecap_small", rarity(3), EVERYWHERE, GROUND, BIOME);
        placed("mirecaps", "mirecap", count(4), EVERYWHERE, GROUND, BIOME);
        placed("blightcaps", "blightcap", rarity(2), EVERYWHERE, GROUND, BIOME);
        configured("sporestone_boulder", "veilrealms:boulder", "{'state':{'Name':'veilrealms:sporestone'}}");
        placed("boulders", "sporestone_boulder", rarity(5), EVERYWHERE, GROUND, BIOME);
        plants("patch_glowshroom", "random_patch", "glowshroom", 24);
        plants("patch_bellbloom", "flower", "bellbloom", 36);
        plants("patch_spore_fern", "random_patch", "spore_fern", 40);
        placed("glowshroom", "patch_glowshroom", count(2), EVERYWHERE, GROUND, BIOME);
        placed("bellbloom", "patch_bellbloom", rarity(2), EVERYWHERE, GROUND, BIOME);
        placed("spore_fern", "patch_spore_fern", count(4), EVERYWHERE, GROUND, BIOME);
    }

    static void fungalLoot() throws Exception {
        String[] common = {item("minecraft:iron_ingot", 10, 2, 6), item("minecraft:gold_ingot", 6, 2, 5), item("moonsilver_ingot", 8, 1, 4), item("sporite", 6, 1, 2), item("moon_dust", 9, 2, 6), item("minecraft:mushroom_stew", 6, 1, 1), item("minecraft:golden_carrot", 5, 2, 4),
                item("minecraft:arrow", 7, 6, 16), item("minecraft:milk_bucket", 6, 1, 1), item("moonweave_cloth", 5, 1, 3), item("blank_tome", 2, 1, 1), item("minecraft:experience_bottle", 4, 2, 5), item("glowcap_spore", 4, 1, 3)};
        loot("chests/fungal_common", "chest", pool(4, 7, common));
        loot("chests/fungal_hoard", "chest", pool(1, 1, gear("sporite", 15, 28)), pool(1, 1, item("tome_spore_burst", 2, 1, 1), item("tome_life_bloom", 2, 1, 1), item("sporite_ring", 2, 1, 1), item("sporite_amulet", 1, 1, 1), item("stoneheart_charm", 1, 1, 1)),
                pool(4, 6, item("sporite", 8, 2, 5), item("moonsilver_ingot", 5, 4, 8), item("minecraft:diamond", 4, 1, 4), item("minecraft:golden_apple", 3, 1, 2), item("moon_dust", 4, 5, 12)));
        String nothing = "{'type':'minecraft:empty','weight':";
        loot("entities/sporeling", "entity", pool(0, 2, item("minecraft:brown_mushroom", 1, 1, 1), item("minecraft:red_mushroom", 1, 1, 1)), pool(1, 1, item("sporite", 1, 1, 1), nothing + "17}"));
        loot("entities/dusk_beetle", "entity", pool(0, 2, item("moon_dust", 1, 1, 2)), pool(1, 1, item("sporite", 1, 1, 1), nothing + "8}"));
        loot("entities/myconid", "entity", pool(1, 1, item("sporite", 1, 1, 3)), pool(1, 1, item("glowcap_spore", 1, 1, 2)), pool(0, 2, item("minecraft:brown_mushroom", 1, 1, 3), item("minecraft:red_mushroom", 1, 1, 3)));
        boss("magician", "sporite", 6, "wild_card", item("minecraft:experience_bottle", 1, 8, 16));
        boss("shadow_shark", "sporite", 7, "tidefang", item("minecraft:nautilus_shell", 1, 2, 5));
        boss("hydra", "sporite", 8, "hydra_skull", item("minecraft:enchanted_golden_apple", 1, 1, 1));
        boss("forsaken_knight", "sporite", 9, "forsaken_greatsword", item("minecraft:golden_apple", 1, 3, 6));
        lord("pandea", "sporite", "pandeas_mask", "plague_heart");
        // the last five. A witch can be called back during the fight, so she carries little
        String[][] witches = {{"velgria", "moonsilver_ingot"}, {"ravenna", "sporite"}, {"elysara", "stormite"}, {"seraphine", "frostite"}};
        for (String[] w : witches) loot("entities/" + w[0], "entity", pool(1, 1, item(w[1], 1, 3, 6)), pool(1, 1, item("moon_dust", 1, 4, 8)), pool(1, 1, item("minecraft:golden_apple", 1, 1, 2)));
        // the blade and the heart of the first victory go straight to every player, see Astra.die
        loot("entities/astra", "entity", pool(1, 1, item("astral_blade", 1, 1, 1), item("astral_heart", 1, 1, 1)), pool(1, 1, item("minecraft:nether_star", 1, 1, 1)), pool(1, 1, item("minecraft:netherite_ingot", 1, 2, 4)),
                pool(1, 1, item("minecraft:enchanted_golden_apple", 1, 2, 3)), pool(1, 1, item("minecraft:diamond", 1, 12, 20)), pool(1, 1, item("minecraft:experience_bottle", 1, 24, 40)));
    }

    /** What a lesser boss drops: exactly one piece of equipment, always its own, and then materials. */
    static void boss(String name, String gem, int gems, String trophy, String... more) throws Exception {
        loot("entities/" + name, "entity", pool(1, 1, item(trophy, 1, 1, 1)) + Stream.of(more).map(m -> "," + pool(1, 1, m)).collect(Collectors.joining()), pool(1, 1, item(gem, 1, gems + 1, gems + 5)),
                pool(1, 1, item("moonsilver_ingot", 1, 8, 12)), pool(1, 1, item("moon_dust", 1, 8, 14)));
    }
    /** The same for the last boss of a realm; the relic opens the way to the next one. */
    static void lord(String name, String gem, String trophy, String relic) throws Exception {
        loot("entities/" + name, "entity", pool(1, 1, item(trophy, 1, 1, 1)), pool(1, 1, item(relic, 1, 2, 3)), pool(1, 1, item(gem, 1, 14, 20)), pool(1, 1, item("moonsilver_ingot", 1, 10, 16)), pool(1, 1, item("moon_dust", 1, 12, 20)), pool(1, 1, item("minecraft:diamond", 1, 4, 8)));
    }
    static void frozenLoot() throws Exception {
        String[] common = {item("minecraft:iron_ingot", 10, 2, 6), item("minecraft:gold_ingot", 6, 2, 5), item("moonsilver_ingot", 8, 1, 4), item("frostite", 6, 1, 2), item("moon_dust", 9, 2, 6), item("minecraft:cooked_beef", 9, 2, 5), item("minecraft:golden_carrot", 5, 2, 4),
                item("minecraft:arrow", 7, 6, 16), item("minecraft:ender_pearl", 3, 1, 2), item("moonweave_cloth", 4, 1, 3), item("blank_tome", 2, 1, 1), item("minecraft:experience_bottle", 4, 2, 5)};
        loot("chests/frozen_common", "chest", pool(4, 7, common));
        loot("chests/frozen_hoard", "chest", pool(1, 1, gear("frostite", 15, 28)), pool(1, 1, item("tome_glacial_lance", 2, 1, 1), item("tome_frost_nova", 2, 1, 1), item("frostite_ring", 2, 1, 1), item("frostite_amulet", 1, 1, 1), item("stoneheart_charm", 1, 1, 1)),
                pool(4, 6, item("frostite", 8, 2, 5), item("moonsilver_ingot", 5, 4, 8), item("minecraft:diamond", 4, 1, 4), item("minecraft:golden_apple", 3, 1, 2), item("moon_dust", 4, 5, 12)));
        String potion = "{'type':'minecraft:item','name':'minecraft:potion','functions':[{'function':'minecraft:set_potion','id':'minecraft:long_fire_resistance'}]}";
        loot("chests/exile", "chest", pool(3, 5, potion), pool(2, 3, item("minecraft:golden_apple", 1, 1, 3)), pool(2, 4, item("minecraft:golden_carrot", 3, 3, 8), item("minecraft:arrow", 2, 12, 32), item("moon_dust", 2, 4, 10)));
        loot("entities/rimebound", "entity", pool(0, 2, item("minecraft:bone", 3, 1, 1), item("moon_dust", 2, 1, 1)), pool(1, 1, item("frostite", 1, 1, 1), "{'type':'minecraft:empty','weight':14}"));
        loot("entities/frost_wraith", "entity", pool(0, 2, item("moon_dust", 1, 1, 1)), pool(1, 1, item("minecraft:ender_pearl", 1, 1, 1), "{'type':'minecraft:empty','weight':11}"));
        loot("entities/frost_giant", "entity", pool(1, 1, item("frostite", 1, 1, 3)), pool(1, 1, item("minecraft:blue_ice", 1, 2, 5)), pool(0, 2, item("minecraft:leather", 1, 1, 3), item("minecraft:bone_block", 1, 1, 2)));
        boss("icy_monkey", "frostite", 5, "frostleap_boots", item("banana", 1, 6, 12));
        boss("frozen_sorcerer", "frostite", 6, "icy_scythe", item("minecraft:experience_bottle", 1, 6, 12));
        boss("yeti", "frostite", 8, "avalanche", item("minecraft:blue_ice", 1, 6, 12));
        boss("vech", "frostite", 10, "bloodfrost_leggings", item("minecraft:golden_apple", 1, 2, 4));
        lord("jenivia", "frostite", "dragonfire_chestplate", "ember_heart");
    }
}
