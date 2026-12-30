package dev.kdj.pathcreator;

import java.util.List;
import java.util.Random;

/** Block ids are strings; an id the game does not know is replaced by cobblestone at run time. */
public record Style(String name, String mix, String edge, String slab, String stairs,
                    String plants, String rock, String fence, String light) {
    private static Style s(String... f) { return new Style(f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8]); }

    /** Picks from "a:4,b,c:2" by weight. */
    public static String pick(String list, Random r) {
        String[] parts = list.split(",");
        int total = 0;
        for (String p : parts) total += weight(p);
        int n = r.nextInt(total);
        for (String p : parts) {
            n -= weight(p);
            if (n < 0) return p.split(":")[0];
        }
        return parts[0].split(":")[0];
    }

    private static int weight(String p) {
        int i = p.indexOf(':');
        return i < 0 ? 1 : Integer.parseInt(p.substring(i + 1));
    }

    public static final List<Style> ALL = List.of(
            s("Mossy Flagstone","mossy_cobblestone:4,mossy_stone_bricks:3,stone:2","moss_block,cobblestone","mossy_cobblestone_slab","mossy_cobblestone_stairs","fern,short_grass,azalea","mossy_cobblestone","oak_fence","lantern"),
            s("Gravel Lane","gravel:7,cobblestone:2,andesite:1","coarse_dirt,gravel","cobblestone_slab","cobblestone_stairs","short_grass,dandelion","cobblestone","oak_fence","lantern"),
            s("Packed Dirt","dirt_path:8,coarse_dirt:2","coarse_dirt,rooted_dirt","spruce_slab","spruce_stairs","short_grass,poppy","cobblestone","oak_fence","torch"),
            s("Brick Alley","bricks:8,granite:1,polished_granite:1","stone_bricks","brick_slab","brick_stairs","potted_fern,short_grass","bricks","brick_wall","lantern"),
            s("Slate Walk","deepslate_tiles:5,polished_deepslate:3,cobbled_deepslate:2","cobbled_deepslate,tuff","deepslate_tile_slab","deepslate_tile_stairs","fern","cobbled_deepslate","deepslate_tile_wall","lantern"),
            s("Autumn Leaf Trail","dirt_path:5,coarse_dirt:3,rooted_dirt:2","podzol,coarse_dirt","spruce_slab","spruce_stairs","leaf_litter,dead_bush,brown_mushroom","mossy_cobblestone","spruce_fence","lantern"),
            s("Snow-Covered Path","snow_block:4,packed_ice:1,stone:2","snow_block","stone_slab","stone_stairs","snow,dead_bush","stone","spruce_fence","lantern"),
            s("Lava Rock Trail","blackstone:5,basalt:2,magma_block:1","blackstone,basalt","blackstone_slab","blackstone_stairs","dead_bush","basalt","blackstone_wall","soul_lantern"),
            s("Crystal Path","calcite:5,amethyst_block:2,smooth_quartz:2","calcite,amethyst_block","smooth_quartz_slab","smooth_quartz_stairs","amethyst_cluster","amethyst_block","birch_fence","end_rod"),
            s("Vine-Wrapped Walk","mossy_stone_bricks:5,stone_bricks:2,moss_block:2","moss_block","mossy_stone_brick_slab","mossy_stone_brick_stairs","fern,flowering_azalea,moss_carpet","oak_leaves","jungle_fence","lantern"),
            s("Ancient Ruins","cracked_stone_bricks:4,mossy_stone_bricks:3,stone_bricks:2,cobblestone:1","cobblestone,mossy_cobblestone","stone_brick_slab","stone_brick_stairs","short_grass,dead_bush","chiseled_stone_bricks","mossy_stone_brick_wall","soul_lantern"),
            s("Mud Track","mud:5,packed_mud:3,coarse_dirt:2","mud,rooted_dirt","mud_brick_slab","mud_brick_stairs","short_grass,brown_mushroom","packed_mud","mangrove_fence","torch"),
            s("Sandstone Road","smooth_sandstone:5,cut_sandstone:3,sandstone:2","sandstone,sand","sandstone_slab","sandstone_stairs","dead_bush,short_dry_grass","chiseled_sandstone","sandstone_wall","lantern"),
            s("Bamboo Grove Path","bamboo_mosaic:4,bamboo_planks:3,dirt_path:2","podzol,moss_block","bamboo_mosaic_slab","bamboo_mosaic_stairs","bamboo_sapling,fern","mossy_cobblestone","bamboo_fence","lantern"),
            s("Cherry Blossom Walk","smooth_stone:3,calcite:3,cherry_planks:2","moss_block","cherry_slab","cherry_stairs","pink_petals,pink_tulip","cherry_leaves","cherry_fence","lantern"),
            s("Iron Gate Road","stone_bricks:6,polished_andesite:3,andesite:1","polished_andesite","stone_brick_slab","stone_brick_stairs","short_grass","polished_andesite","iron_bars","lantern"),
            s("Meadow Lane","dirt_path:6,moss_block:2,coarse_dirt:1","grass_block,moss_block","oak_slab","oak_stairs","short_grass,dandelion,poppy,cornflower,oxeye_daisy","oak_leaves","oak_fence","lantern"),
            s("Volcanic Ash Trail","tuff:4,light_gray_concrete_powder:2,basalt:2","tuff,blackstone","tuff_slab","tuff_stairs","dead_bush","smooth_basalt","blackstone_wall","torch"),
            s("Glowing Mushroom Path","mycelium:4,packed_mud:3,shroomlight:1","mycelium,podzol","mud_brick_slab","mud_brick_stairs","red_mushroom,brown_mushroom","shroomlight","dark_oak_fence","shroomlight"),
            s("Frostbite Trail","packed_ice:4,blue_ice:2,snow_block:3","snow_block","diorite_slab","diorite_stairs","snow","blue_ice","spruce_fence","soul_lantern"),
            s("Tropical Boardwalk","jungle_planks:6,stripped_jungle_wood:2","sand,jungle_planks","jungle_slab","jungle_stairs","fern,blue_orchid","jungle_leaves","jungle_fence","lantern"),
            s("Rustic Log Path","stripped_spruce_wood:4,spruce_planks:3,coarse_dirt:1","coarse_dirt,podzol","spruce_slab","spruce_stairs","short_grass,fern","spruce_wood","spruce_fence","lantern"),
            s("Marble Palace Walk","quartz_bricks:4,smooth_quartz:4,polished_diorite:2","quartz_pillar","smooth_quartz_slab","smooth_quartz_stairs","white_tulip,azure_bluet","chiseled_quartz_block","diorite_wall","end_rod"),
            s("Petrified Wood Trail","stripped_pale_oak_wood:3,tuff:3,stripped_dark_oak_wood:2","tuff,coarse_dirt","tuff_slab","tuff_stairs","dead_bush","tuff","pale_oak_fence","torch"),
            s("Lavender Garden Path","smooth_stone:3,diorite:3,dirt_path:2","grass_block,moss_block","stone_slab","stone_stairs","allium,allium,short_grass","flowering_azalea_leaves","birch_fence","lantern"),
            s("Obsidian Road","obsidian:5,crying_obsidian:1,polished_blackstone:3","polished_blackstone_bricks","polished_blackstone_slab","polished_blackstone_stairs","dead_bush","crying_obsidian","polished_blackstone_wall","soul_lantern"),
            s("Coral Reef Walk","prismarine:4,dark_prismarine:2,sandstone:2","sand,sandstone","prismarine_slab","prismarine_stairs","short_dry_grass","brain_coral_block","prismarine_wall","sea_lantern"),
            s("Autumn Maple Trail","dirt_path:4,stripped_mangrove_wood:2,granite:2","podzol","mangrove_slab","mangrove_stairs","leaf_litter,orange_tulip,red_tulip","red_wool","mangrove_fence","lantern"),
            s("Stone Circle Path","stone:4,andesite:3,cobblestone:2","chiseled_stone_bricks,cobblestone","andesite_slab","andesite_stairs","short_grass","stone","andesite_wall","torch"),
            s("Mystic Rune Walk","polished_blackstone_bricks:5,chiseled_polished_blackstone:1,crying_obsidian:1","blackstone","polished_blackstone_brick_slab","polished_blackstone_brick_stairs","warped_fungus,crimson_fungus","amethyst_block","warped_fence","soul_lantern"),
            s("Dune Trail","sand:5,sandstone:2,smooth_sandstone:1","sand","smooth_sandstone_slab","smooth_sandstone_stairs","dead_bush,short_dry_grass","terracotta","acacia_fence","torch"),
            s("Icicle Path","packed_ice:5,blue_ice:3,calcite:2","snow_block,packed_ice","diorite_slab","diorite_stairs","snow","packed_ice","diorite_wall","end_rod"),
            s("Thorn Hedge Lane","coarse_dirt:4,rooted_dirt:3,dirt_path:2","podzol","dark_oak_slab","dark_oak_stairs","sweet_berry_bush,dead_bush","dark_oak_leaves","dark_oak_fence","lantern"),
            s("Lantern-Lit Road","stone_bricks:4,cobblestone:3,gravel:1","cobblestone","cobblestone_slab","cobblestone_stairs","short_grass","stone_bricks","spruce_fence","lantern"),
            s("River Stone Walk","andesite:3,polished_andesite:2,stone:2,tuff:2,gravel:1","gravel","andesite_slab","andesite_stairs","fern,blue_orchid","andesite","oak_fence","lantern"));
}
