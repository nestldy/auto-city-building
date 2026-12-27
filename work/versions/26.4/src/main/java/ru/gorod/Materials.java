package ru.gorod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Set;

final class Materials {
    // Stable building blocks only. Gravity, ticking blocks and containers do not belong in a facade.
    private static final Set<String> STONE = Set.of(("stone smooth_stone cobblestone mossy_cobblestone granite diorite andesite polished_granite polished_diorite polished_andesite tuff polished_tuff calcite deepslate cobbled_deepslate polished_deepslate blackstone polished_blackstone gilded_blackstone sandstone cut_sandstone smooth_sandstone red_sandstone smooth_red_sandstone cut_red_sandstone bricks terracotta mud packed_mud prismarine dark_prismarine sea_lantern glowstone obsidian crying_obsidian end_stone purpur_block purpur_pillar quartz_block smooth_quartz chiseled_quartz_block quartz_pillar bone_block glass tinted_glass packed_ice blue_ice snow_block mushroom_stem brown_mushroom_block red_mushroom_block iron_block gold_block diamond_block emerald_block lapis_block coal_block netherite_block amethyst_block raw_iron_block raw_gold_block raw_copper_block ochre_froglight pearlescent_froglight verdant_froglight dried_kelp_block hay_block bamboo_mosaic bamboo_block stripped_bamboo_block nether_wart_block warped_wart_block netherrack smooth_basalt basalt polished_basalt shroomlight").split(" "));
    static boolean allowed(String id) {
        if (id.startsWith("infested_")) return false;
        return STONE.contains(id) || id.endsWith("_bricks") || id.endsWith("_tiles") || id.endsWith("_planks")
            || id.endsWith("_wood") || id.endsWith("_log") || id.endsWith("_hyphae")
            || id.endsWith("_concrete") || id.endsWith("_terracotta") || id.endsWith("_stained_glass")
            || id.endsWith("_wool") || id.endsWith("_ore") || id.endsWith("_copper") || id.equals("copper_block")
            || id.endsWith("_copper_block") || id.equals("chiseled_tuff") || id.equals("chiseled_deepslate");
    }
    static void validate(Settings s) {
        for(String id:s.materials)if(!id.isEmpty() && (!allowed(id)||!BuiltInRegistries.BLOCK.containsKey(Identifier.withDefaultNamespace(id))))
            throw new IllegalArgumentException("Недоступный материал");
    }
    static List<Block> catalog(){
        return BuiltInRegistries.BLOCK.stream().filter(b->{
            Identifier id=BuiltInRegistries.BLOCK.getKey(b);
            return "minecraft".equals(id.getNamespace())&&allowed(id.getPath());
        }).toList();
    }
}
