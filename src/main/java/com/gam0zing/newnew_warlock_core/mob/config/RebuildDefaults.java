package com.gam0zing.newnew_warlock_core.mob.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.resources.Identifier;

/**
 * 生物重建的内建默认值。
 * <p>生物参数来自设计表（定位/感知/稀有度/强度 → 权重与点数），
 * 维度与群系难度来自实测调整后的配置；这些都只作为新生成配置的默认值，
 * 已有配置里的数值不会被覆盖。</p>
 */
final class RebuildDefaults {

    /** 定位 → 灵巧/力量/坚韧 权重。 */
    private static final Map<String, double[]> POSITION_WEIGHTS = Map.of(
        "重型", new double[] {5.0D, 10.0D, 10.0D},
        "中型", new double[] {10.0D, 10.0D, 10.0D},
        "轻型", new double[] {10.0D, 10.0D, 5.0D});

    /** 感知 → 灵性权重。 */
    private static final Map<String, Double> SENSE_WEIGHTS = Map.of(
        "高", 10.0D,
        "中", 7.5D,
        "低", 5.0D);

    /** 强度 → 每难度点数/基础点数/击杀基准点数。 */
    private static final Map<String, double[]> TIER_VALUES = Map.of(
        "BOSS", new double[] {2.0D, 30.0D, 2.0D},
        "小BOSS", new double[] {1.75D, 15.0D, 1.0D},
        "精英", new double[] {1.5D, 10.0D, 0.5D},
        "高级", new double[] {1.25D, 5.0D, 0.2D},
        "主力", new double[] {1.0D, 0.0D, 0.1D},
        "较弱", new double[] {0.75D, -5.0D, 0.05D},
        "炮灰", new double[] {0.5D, -10.0D, 0.02D},
        "被动", new double[] {0.0D, 0.0D, 0.01D});

    /** 稀有度 → 击杀基准点数乘数。 */
    private static final Map<String, Double> RARITY_MULTIPLIERS = Map.of(
        "唯一", 5.0D,
        "缓慢再生", 3.0D,
        "稀有刷新", 2.0D,
        "常规刷新", 1.0D);

    /** 设计表里填过的生物：注册名|定位|感知|稀有度|强度。 */
    private static final String[] MOB_TABLE = {
        "alexscaves:atlatitan|重型|中|缓慢再生|BOSS",
        "alexscaves:boundroid|重型|高|常规刷新|高级",
        "alexscaves:boundroid_winch|重型|高|常规刷新|高级",
        "alexscaves:brainiac|重型|高|稀有刷新|精英",
        "alexscaves:candicorn|轻型|低|常规刷新|高级",
        "alexscaves:caniac|中型|高|常规刷新|高级",
        "alexscaves:caramel_cube|重型|低|常规刷新|较弱",
        "alexscaves:corrodent|轻型|高|常规刷新|高级",
        "alexscaves:deep_one|中型|中|常规刷新|高级",
        "alexscaves:deep_one_knight|中型|高|稀有刷新|精英",
        "alexscaves:deep_one_mage|轻型|高|稀有刷新|精英",
        "alexscaves:ferrouslime|重型|低|常规刷新|主力",
        "alexscaves:forsaken|轻型|高|缓慢再生|BOSS",
        "alexscaves:gammaroach|轻型|低|常规刷新|炮灰",
        "alexscaves:gingerbread_man|轻型|中|常规刷新|较弱",
        "alexscaves:gloomoth|轻型|低|常规刷新|被动",
        "alexscaves:gossamer_worm|轻型|低|常规刷新|被动",
        "alexscaves:grottoceratops|重型|低|常规刷新|精英",
        "alexscaves:gum_worm|中型|低|缓慢再生|小BOSS",
        "alexscaves:gumbeeper|轻型|中|常规刷新|高级",
        "alexscaves:gummy_bear|重型|低|常规刷新|高级",
        "alexscaves:hullbreaker|中型|中|稀有刷新|BOSS",
        "alexscaves:lanternfish|轻型|低|常规刷新|被动",
        "alexscaves:licowitch|轻型|高|稀有刷新|精英",
        "alexscaves:luxtructosaurus|重型|高|缓慢再生|BOSS",
        "alexscaves:magnetron|重型|中|稀有刷新|小BOSS",
        "alexscaves:mine_guardian|轻型|低|常规刷新|主力",
        "alexscaves:notor|轻型|高|常规刷新|炮灰",
        "alexscaves:nucleeper|重型|低|稀有刷新|精英",
        "alexscaves:radgill|轻型|低|常规刷新|被动",
        "alexscaves:raycat|轻型|低|稀有刷新|炮灰",
        "alexscaves:relicheirus|中型|低|稀有刷新|小BOSS",
        "alexscaves:sea_pig|轻型|低|常规刷新|被动",
        "alexscaves:subterranodon|轻型|高|常规刷新|较弱",
        "alexscaves:sweetish_fish|轻型|低|常规刷新|被动",
        "alexscaves:teletor|轻型|中|稀有刷新|高级",
        "alexscaves:tremorsaurus|重型|低|稀有刷新|小BOSS",
        "alexscaves:tremorzilla|重型|低|缓慢再生|BOSS",
        "alexscaves:trilocaris|轻型|低|常规刷新|炮灰",
        "alexscaves:tripodfish|轻型|低|常规刷新|被动",
        "alexscaves:underzealot|轻型|中|常规刷新|高级",
        "alexscaves:vallumraptor|轻型|低|常规刷新|高级",
        "alexscaves:vesper|轻型|高|稀有刷新|高级",
        "alexscaves:watcher|轻型|高|缓慢再生|精英",
        "alexsmobs:alligator_snapping_turtle|重型|低|常规刷新|较弱",
        "alexsmobs:anaconda|重型|低|稀有刷新|精英",
        "alexsmobs:anaconda_part|重型|低|稀有刷新|被动",
        "alexsmobs:anteater|中型|低|常规刷新|较弱",
        "alexsmobs:bald_eagle|轻型|高|常规刷新|被动",
        "alexsmobs:banana_slug|重型|低|常规刷新|被动",
        "alexsmobs:bison|重型|中|常规刷新|高级",
        "alexsmobs:blobfish|重型|低|常规刷新|被动",
        "alexsmobs:blue_jay|轻型|高|稀有刷新|炮灰",
        "alexsmobs:bone_serpent|重型|中|稀有刷新|精英",
        "alexsmobs:bone_serpent_part|重型|中|稀有刷新|被动",
        "alexsmobs:bunfungus|中型|低|常规刷新|主力",
        "alexsmobs:cachalot_whale|中型|高|缓慢再生|小BOSS",
        "alexsmobs:caiman|中型|中|常规刷新|主力",
        "alexsmobs:capuchin_monkey|轻型|高|常规刷新|炮灰",
        "alexsmobs:catfish|重型|低|常规刷新|被动",
        "alexsmobs:centipede_body|重型|低|稀有刷新|被动",
        "alexsmobs:centipede_head|重型|低|稀有刷新|精英",
        "alexsmobs:centipede_tail|重型|低|稀有刷新|被动",
        "alexsmobs:cockroach|轻型|高|常规刷新|炮灰",
        "alexsmobs:comb_jelly|重型|低|常规刷新|被动",
        "alexsmobs:cosmaw|轻型|高|常规刷新|炮灰",
        "alexsmobs:cosmic_cod|轻型|低|常规刷新|被动",
        "alexsmobs:crimson_mosquito|轻型|低|常规刷新|高级",
        "alexsmobs:crocodile|重型|中|稀有刷新|精英",
        "alexsmobs:crow|轻型|低|常规刷新|炮灰",
        "alexsmobs:devils_hole_pupfish|轻型|低|唯一|被动",
        "alexsmobs:dropbear|中型|高|稀有刷新|高级",
        "alexsmobs:elephant|重型|高|常规刷新|精英",
        "alexsmobs:emu|轻型|中|常规刷新|较弱",
        "alexsmobs:endergrade|重型|低|常规刷新|较弱",
        "alexsmobs:enderiophage|轻型|低|常规刷新|较弱",
        "alexsmobs:farseer|中型|高|稀有刷新|精英",
        "alexsmobs:flutter|轻型|低|常规刷新|较弱",
        "alexsmobs:fly|轻型|低|常规刷新|被动",
        "alexsmobs:flying_fish|轻型|低|常规刷新|炮灰",
        "alexsmobs:frilled_shark|中型|高|稀有刷新|主力",
        "alexsmobs:froststalker|轻型|中|稀有刷新|精英",
        "alexsmobs:gazelle|轻型|高|常规刷新|炮灰",
        "alexsmobs:gelada_monkey|中型|高|常规刷新|高级",
        "alexsmobs:giant_squid|重型|低|稀有刷新|小BOSS",
        "alexsmobs:gorilla|重型|中|常规刷新|精英",
        "alexsmobs:grizzly_bear|中型|中|稀有刷新|精英",
        "alexsmobs:guster|轻型|中|常规刷新|高级",
        "alexsmobs:hammerhead_shark|中型|高|稀有刷新|高级",
        "alexsmobs:hummingbird|轻型|高|常规刷新|被动",
        "alexsmobs:jerboa|轻型|高|常规刷新|被动",
        "alexsmobs:kangaroo|中型|中|常规刷新|较弱",
        "alexsmobs:komodo_dragon|重型|中|稀有刷新|精英",
        "alexsmobs:laviathan|重型|低|稀有刷新|主力",
        "alexsmobs:leafcutter_ant|轻型|低|常规刷新|炮灰",
        "alexsmobs:lobster|中型|低|常规刷新|炮灰",
        "alexsmobs:maned_wolf|轻型|高|常规刷新|较弱",
        "alexsmobs:mantis_shrimp|中型|低|稀有刷新|精英",
        "alexsmobs:mimic_octopus|轻型|低|稀有刷新|较弱",
        "alexsmobs:mimicube|重型|低|常规刷新|高级",
        "alexsmobs:moose|重型|中|稀有刷新|精英",
        "alexsmobs:mudskipper|轻型|低|常规刷新|较弱",
        "alexsmobs:mungus|中型|低|常规刷新|炮灰",
        "alexsmobs:murmur|中型|高|稀有刷新|精英",
        "alexsmobs:murmur_head|中型|高|稀有刷新|被动",
        "alexsmobs:orca|中型|高|稀有刷新|精英",
        "alexsmobs:platypus|轻型|中|稀有刷新|被动",
        "alexsmobs:potoo|轻型|低|常规刷新|炮灰",
        "alexsmobs:raccoon|轻型|中|常规刷新|炮灰",
        "alexsmobs:rain_frog|轻型|中|常规刷新|被动",
        "alexsmobs:rattlesnake|轻型|低|常规刷新|较弱",
        "alexsmobs:rhinoceros|重型|低|稀有刷新|精英",
        "alexsmobs:roadrunner|轻型|高|常规刷新|较弱",
        "alexsmobs:rocky_roller|重型|中|稀有刷新|高级",
        "alexsmobs:sea_bear|重型|低|唯一|BOSS",
        "alexsmobs:seagull|轻型|高|常规刷新|炮灰",
        "alexsmobs:seal|中型|中|常规刷新|炮灰",
        "alexsmobs:shoebill|轻型|高|常规刷新|较弱",
        "alexsmobs:skelewag|轻型|中|常规刷新|高级",
        "alexsmobs:skreecher|轻型|高|稀有刷新|主力",
        "alexsmobs:skunk|轻型|低|常规刷新|炮灰",
        "alexsmobs:snow_leopard|轻型|高|常规刷新|较弱",
        "alexsmobs:soul_vulture|轻型|高|稀有刷新|高级",
        "alexsmobs:spectre|中型|低|稀有刷新|精英",
        "alexsmobs:straddler|重型|中|稀有刷新|精英",
        "alexsmobs:stradpole|轻型|低|常规刷新|炮灰",
        "alexsmobs:sugar_glider|轻型|中|常规刷新|炮灰",
        "alexsmobs:sunbird|轻型|低|稀有刷新|精英",
        "alexsmobs:tarantula_hawk|轻型|中|常规刷新|高级",
        "alexsmobs:tasmanian_devil|轻型|低|常规刷新|较弱",
        "alexsmobs:terrapin|重型|低|常规刷新|被动",
        "alexsmobs:tiger|中型|高|稀有刷新|精英",
        "alexsmobs:toucan|轻型|中|常规刷新|被动",
        "alexsmobs:triops|重型|低|常规刷新|被动",
        "alexsmobs:tusklin|重型|低|常规刷新|高级",
        "alexsmobs:underminer|中型|低|稀有刷新|高级",
        "alexsmobs:void_worm|中型|高|常规刷新|BOSS",
        "alexsmobs:void_worm_part|中型|高|缓慢再生|被动",
        "alexsmobs:warped_mosco|重型|中|缓慢再生|小BOSS",
        "alexsmobs:warped_toad|重型|低|常规刷新|较弱",
        "minecraft:allay|轻型|低|稀有刷新|较弱",
        "minecraft:armadillo|重型|低|常规刷新|被动",
        "minecraft:armor_stand|中型|低|常规刷新|被动",
        "minecraft:axolotl|中型|低|稀有刷新|较弱",
        "minecraft:bat|轻型|低|常规刷新|被动",
        "minecraft:bee|轻型|中|稀有刷新|炮灰",
        "minecraft:blaze|中型|高|常规刷新|高级",
        "minecraft:bogged|中型|中|常规刷新|高级",
        "minecraft:breeze|中型|高|常规刷新|高级",
        "minecraft:camel|重型|低|常规刷新|较弱",
        "minecraft:camel_husk|重型|低|稀有刷新|高级",
        "minecraft:cat|轻型|高|常规刷新|炮灰",
        "minecraft:cave_spider|轻型|中|常规刷新|高级",
        "minecraft:chicken|轻型|低|常规刷新|被动",
        "minecraft:cod|轻型|低|常规刷新|被动",
        "minecraft:copper_golem|中型|低|常规刷新|炮灰",
        "minecraft:cow|重型|低|常规刷新|被动",
        "minecraft:creaking|中型|中|常规刷新|高级",
        "minecraft:creeper|轻型|中|常规刷新|主力",
        "minecraft:dolphin|轻型|低|常规刷新|较弱",
        "minecraft:donkey|中型|低|常规刷新|较弱",
        "minecraft:drowned|中型|高|常规刷新|主力",
        "minecraft:elder_guardian|中型|中|缓慢再生|精英",
        "minecraft:ender_dragon|中型|高|缓慢再生|BOSS",
        "minecraft:enderman|中型|低|常规刷新|高级",
        "minecraft:endermite|中型|低|缓慢再生|炮灰",
        "minecraft:evoker|中型|高|稀有刷新|精英",
        "minecraft:fox|轻型|中|常规刷新|较弱",
        "minecraft:frog|中型|低|常规刷新|炮灰",
        "minecraft:ghast|轻型|高|稀有刷新|高级",
        "minecraft:giant|重型|高|稀有刷新|小BOSS",
        "minecraft:glow_squid|中型|低|常规刷新|被动",
        "minecraft:goat|中型|低|常规刷新|较弱",
        "minecraft:guardian|中型|中|常规刷新|高级",
        "minecraft:happy_ghast|中型|低|常规刷新|高级",
        "minecraft:hoglin|重型|中|常规刷新|高级",
        "minecraft:horse|中型|低|常规刷新|较弱",
        "minecraft:husk|中型|高|常规刷新|主力",
        "minecraft:illusioner|中型|高|稀有刷新|精英",
        "minecraft:llama|重型|低|常规刷新|较弱",
        "minecraft:magma_cube|重型|低|常规刷新|高级",
        "minecraft:mannequin|中型|高|常规刷新|被动",
        "minecraft:mooshroom|重型|低|常规刷新|被动",
        "minecraft:mule|中型|低|稀有刷新|较弱",
        "minecraft:nautilus|中型|低|常规刷新|主力",
        "minecraft:ocelot|轻型|高|常规刷新|炮灰",
        "minecraft:panda|重型|中|常规刷新|高级",
        "minecraft:parched|中型|中|常规刷新|高级",
        "minecraft:parrot|轻型|低|常规刷新|被动",
        "minecraft:phantom|轻型|高|常规刷新|主力",
        "minecraft:pig|重型|低|常规刷新|被动",
        "minecraft:piglin|轻型|中|常规刷新|高级",
        "minecraft:piglin_brute|中型|高|稀有刷新|精英",
        "minecraft:pillager|轻型|高|常规刷新|主力",
        "minecraft:polar_bear|重型|低|稀有刷新|主力",
        "minecraft:pufferfish|中型|低|稀有刷新|炮灰",
        "minecraft:rabbit|轻型|高|常规刷新|被动",
        "minecraft:ravager|重型|中|稀有刷新|精英",
        "minecraft:salmon|轻型|低|常规刷新|被动",
        "minecraft:sheep|中型|低|常规刷新|被动",
        "minecraft:shulker|重型|高|常规刷新|高级",
        "minecraft:silverfish|轻型|低|常规刷新|炮灰",
        "minecraft:skeleton|中型|中|常规刷新|高级",
        "minecraft:skeleton_horse|轻型|低|稀有刷新|高级",
        "minecraft:slime|重型|低|常规刷新|较弱",
        "minecraft:sniffer|重型|低|稀有刷新|较弱",
        "minecraft:spider|轻型|中|常规刷新|主力",
        "minecraft:squid|中型|中|常规刷新|被动",
        "minecraft:stray|中型|中|常规刷新|高级",
        "minecraft:strider|中型|低|常规刷新|较弱",
        "minecraft:sulfur_cube|中型|低|常规刷新|炮灰",
        "minecraft:tadpole|轻型|低|常规刷新|被动",
        "minecraft:trader_llama|重型|低|稀有刷新|主力",
        "minecraft:tropical_fish|轻型|低|常规刷新|被动",
        "minecraft:turtle|重型|低|常规刷新|较弱",
        "minecraft:vex|轻型|高|常规刷新|高级",
        "minecraft:villager|中型|低|常规刷新|炮灰",
        "minecraft:vindicator|中型|中|稀有刷新|高级",
        "minecraft:wandering_trader|中型|低|稀有刷新|较弱",
        "minecraft:warden|重型|低|常规刷新|BOSS",
        "minecraft:witch|中型|高|稀有刷新|高级",
        "minecraft:wither|重型|高|缓慢再生|BOSS",
        "minecraft:wither_skeleton|中型|中|常规刷新|高级",
        "minecraft:wolf|轻型|低|常规刷新|主力",
        "minecraft:zoglin|重型|低|常规刷新|高级",
        "minecraft:zombie|中型|高|常规刷新|主力",
        "minecraft:zombie_horse|重型|低|稀有刷新|高级",
        "minecraft:zombie_nautilus|重型|低|稀有刷新|高级",
        "minecraft:zombie_villager|中型|中|稀有刷新|高级",
        "minecraft:zombified_piglin|中型|低|常规刷新|主力",
    };

    /** 实测调整过的维度附加难度：注册名|难度。 */
    private static final String[] DIMENSION_TABLE = {
        "minecraft:overworld|0.0",
        "minecraft:the_end|40.0",
        "minecraft:the_nether|25.0",
        "neoorigins:personal_space|0.0",
        "unbound:aboard|0.0",
        "unbound:ash|100.0",
        "unbound:breath|200.0",
        "unbound:ceres|20.0",
        "unbound:charon|65.0",
        "unbound:depths|55.0",
        "unbound:enceladus|30.0",
        "unbound:europa|50.0",
        "unbound:eye|80.0",
        "unbound:facet|80.0",
        "unbound:forge|35.0",
        "unbound:freighter_decks|0.0",
        "unbound:hive|50.0",
        "unbound:interrift|100.0",
        "unbound:interstellar|100.0",
        "unbound:io|55.0",
        "unbound:jupiter|80.0",
        "unbound:lament|100.0",
        "unbound:low_sun|100.0",
        "unbound:mars|25.0",
        "unbound:mercury|45.0",
        "unbound:miranda|75.0",
        "unbound:moon|25.0",
        "unbound:mycelium|40.0",
        "unbound:neptune|120.0",
        "unbound:overlook|0.0",
        "unbound:pluto|160.0",
        "unbound:saturn|70.0",
        "unbound:solar_system|0.0",
        "unbound:thalassia|175.0",
        "unbound:thalassia_system|200.0",
        "unbound:titan|35.0",
        "unbound:triton|85.0",
        "unbound:underdeep|105.0",
        "unbound:underweave|125.0",
        "unbound:uranus|200.0",
        "unbound:venus|35.0",
        "unbound:wanderer|50.0",
    };

    /** 实测调整过的群系附加难度：注册名|难度（未列出的按 0）。 */
    private static final String[] BIOME_TABLE = {
        "alexscaves:abyssal_chasm|40.0",
        "alexscaves:candy_cavity|24.0",
        "alexscaves:forlorn_hollows|32.0",
        "alexscaves:magnetic_caves|16.0",
        "alexscaves:primordial_caves|12.0",
        "alexscaves:toxic_caves|20.0",
        "minecraft:badlands|8.0",
        "minecraft:basalt_deltas|20.0",
        "minecraft:beach|-12.0",
        "minecraft:cherry_grove|-12.0",
        "minecraft:cold_ocean|8.0",
        "minecraft:crimson_forest|12.0",
        "minecraft:dappled_forest|8.0",
        "minecraft:dark_forest|16.0",
        "minecraft:deep_cold_ocean|16.0",
        "minecraft:deep_dark|20.0",
        "minecraft:deep_frozen_ocean|20.0",
        "minecraft:deep_ocean|12.0",
        "minecraft:desert|8.0",
        "minecraft:dripstone_caves|12.0",
        "minecraft:end_highlands|20.0",
        "minecraft:eroded_badlands|8.0",
        "minecraft:flower_forest|-12.0",
        "minecraft:forest|-8.0",
        "minecraft:frozen_ocean|12.0",
        "minecraft:frozen_peaks|12.0",
        "minecraft:frozen_river|4.0",
        "minecraft:grove|8.0",
        "minecraft:ice_spikes|20.0",
        "minecraft:jagged_peaks|4.0",
        "minecraft:jungle|12.0",
        "minecraft:lukewarm_ocean|-8.0",
        "minecraft:lush_caves|-12.0",
        "minecraft:mangrove_swamp|8.0",
        "minecraft:meadow|-12.0",
        "minecraft:mushroom_fields|-20.0",
        "minecraft:old_growth_spruce_taiga|4.0",
        "minecraft:pale_garden|20.0",
        "minecraft:plains|-12.0",
        "minecraft:river|-12.0",
        "minecraft:savanna|-8.0",
        "minecraft:savanna_plateau|8.0",
        "minecraft:snowy_plains|8.0",
        "minecraft:snowy_slopes|8.0",
        "minecraft:snowy_taiga|4.0",
        "minecraft:soul_sand_valley|12.0",
        "minecraft:sparse_jungle|4.0",
        "minecraft:stony_peaks|12.0",
        "minecraft:stony_shore|-8.0",
        "minecraft:sulfur_caves|12.0",
        "minecraft:sunflower_plains|-12.0",
        "minecraft:swamp|12.0",
        "minecraft:the_end|8.0",
        "minecraft:warm_ocean|-12.0",
        "minecraft:warped_forest|16.0",
        "minecraft:windswept_gravelly_hills|8.0",
        "minecraft:windswept_hills|8.0",
        "minecraft:windswept_savanna|-8.0",
        "minecraft:wooded_badlands|8.0",
        "neoorigins:personal_space|-100.0",
        "unbound:ceres_faculae|25.0",
        "unbound:crab|100.0",
        "unbound:cygnus|100.0",
        "unbound:depths_soul|25.0",
        "unbound:enceladus_organ|10.0",
        "unbound:europa_chaos|35.0",
        "unbound:facet_spires|20.0",
        "unbound:helix|50.0",
        "unbound:hive_wells|15.0",
        "unbound:interrift_comb|12.0",
        "unbound:interrift_facet|20.0",
        "unbound:io_plains|-12.0",
        "unbound:low_sun_hearth|30.0",
        "unbound:low_sun_meadows|12.0",
        "unbound:miranda_inverness|20.0",
        "unbound:neptune_bright|50.0",
        "unbound:pleiades|50.0",
        "unbound:thalassia_mangrove|12.0",
        "unbound:thalassia_rifts|50.0",
        "unbound:titan_huygens|-12.0",
        "unbound:titan_kraken|25.0",
        "unbound:underdeep_iron|12.0",
        "unbound:underweave_sampler|10.0",
        "unbound:underweave_scarfield|12.0",
        "unbound:venus_volcanic_plains|-12.0",
        "unbound:wanderer_basalt|20.0",
    };

    private static final Map<Identifier, MobPointsConfig.Entry> MOB_ENTRIES = buildMobEntries();
    private static final Map<String, Double> DIMENSIONS = buildScalars(DIMENSION_TABLE);
    private static final Map<String, Double> BIOMES = buildScalars(BIOME_TABLE);

    private RebuildDefaults() {}

    /** {@return 设计表里该生物的参数}，没有配置时返回 null。 */
    @Nullable
    static MobPointsConfig.Entry pointsEntry(Identifier id) {
        return MOB_ENTRIES.get(id);
    }

    /** {@return 该维度的内建附加难度}，没有配置时返回 null。 */
    @Nullable
    static Double dimensionDifficulty(String dimension) {
        return DIMENSIONS.get(dimension);
    }

    /** {@return 该群系的内建附加难度}，没有配置时返回 null。 */
    @Nullable
    static Double biomeDifficulty(String biome) {
        return BIOMES.get(biome);
    }

    /** 按注册名升序遍历内建维度难度。 */
    static Map<String, Double> dimensions() {
        return DIMENSIONS;
    }

    /** 按注册名升序遍历内建群系难度。 */
    static Map<String, Double> biomes() {
        return BIOMES;
    }

    private static Map<Identifier, MobPointsConfig.Entry> buildMobEntries() {
        Map<Identifier, MobPointsConfig.Entry> map = new LinkedHashMap<>();
        for (String line : MOB_TABLE) {
            String[] parts = line.split("\\|");
            Identifier id = Identifier.tryParse(parts[0]);
            double[] weights = POSITION_WEIGHTS.get(parts[1]);
            double[] tier = TIER_VALUES.get(parts[4]);
            double basePoints = tier[2] * RARITY_MULTIPLIERS.get(parts[3]);
            if (id == null || weights == null || tier == null) {
                continue;
            }
            map.put(id, new MobPointsConfig.Entry(
                tier[1], tier[0],
                weights[1], weights[2], weights[0], SENSE_WEIGHTS.get(parts[2]),
                5.0D, 5.0D, 5.0D, 5.0D,
                basePoints));
        }
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, Double> buildScalars(String[] table) {
        Map<String, Double> map = new LinkedHashMap<>();
        for (String line : table) {
            int split = line.indexOf('|');
            map.put(line.substring(0, split), Double.parseDouble(line.substring(split + 1)));
        }
        return Collections.unmodifiableMap(map);
    }
}
