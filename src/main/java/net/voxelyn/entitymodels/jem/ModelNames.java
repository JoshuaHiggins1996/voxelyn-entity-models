package net.voxelyn.entitymodels.jem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The names a pack may give the file for one of the game's models, best first. Most are the game's own name; the
 * others are OptiFine's, from Entity Model Features (LGPL-3.0, see NOTICE.md; {@code EMFModelHandler}).
 */
public final class ModelNames {
    private static final Map<String, String> OPTIFINE = Map.ofEntries(
            Map.entry("creeper_armor", "creeper_charge"),
            Map.entry("creeper_head", "head_creeper"),
            Map.entry("dragon_skull", "head_dragon"),
            Map.entry("ender_dragon", "dragon"),
            Map.entry("leash_knot", "lead_knot"),
            Map.entry("piglin_head", "head_piglin"),
            Map.entry("player_head", "head_player"),
            Map.entry("skeleton_skull", "head_skeleton"),
            Map.entry("wither_skeleton_skull", "head_wither_skeleton"),
            Map.entry("zombie_head", "head_zombie"),
            Map.entry("pufferfish_big", "puffer_fish_big"),
            Map.entry("pufferfish_medium", "puffer_fish_medium"),
            Map.entry("pufferfish_small", "puffer_fish_small"),
            Map.entry("tropical_fish_large", "tropical_fish_b"),
            Map.entry("tropical_fish_large_pattern", "tropical_fish_pattern_b"),
            Map.entry("tropical_fish_small", "tropical_fish_a"),
            Map.entry("tropical_fish_small_pattern", "tropical_fish_pattern_a"));

    /** Models that use another's file when they have none of their own. */
    private static final Map<String, String> FALLBACK = Map.ofEntries(
            Map.entry("evoker", "evocation_illager"),
            Map.entry("evoker_fangs", "evocation_fangs"),
            Map.entry("vindicator", "vindication_illager"),
            Map.entry("salmon_small", "salmon"),
            Map.entry("salmon_large", "salmon"),
            Map.entry("player_slim", "player"),
            Map.entry("cold_pig_baby", "pig_baby"),
            Map.entry("warm_pig_baby", "pig_baby"),
            Map.entry("cold_cow_baby", "cow_baby"),
            Map.entry("warm_cow_baby", "cow_baby"),
            Map.entry("cold_chicken_baby", "chicken_baby"),
            Map.entry("warm_chicken_baby", "chicken_baby"),
            Map.entry("villager_no_hat", "villager"),
            Map.entry("villager_baby_no_hat", "villager_baby"),
            Map.entry("zombie_villager_no_hat", "zombie_villager"),
            Map.entry("zombie_villager_baby_no_hat", "zombie_villager_baby"),
            Map.entry("sheep_wool_undercoat", "sheep"),
            Map.entry("sheep_baby_wool_undercoat", "sheep_baby"),
            Map.entry("wolf_collar", "wolf"),
            Map.entry("wolf_baby_collar", "wolf_baby"),
            Map.entry("cat_collar", "cat"),
            Map.entry("cat_baby_collar", "cat_baby"));

    // The game uses one model for two mobs here and only the order it asks in tells them apart: a mob's body first,
    // then what it wears.
    private String lastUndeadHorse = "zombie_horse";
    private boolean traderLlama;

    public synchronized List<String> of(String name) {
        List<String> names = new ArrayList<>(3);
        switch (name) {
            case "zombie_horse", "skeleton_horse" -> lastUndeadHorse = name;
            case "llama", "llama_baby" -> traderLlama = false;
            case "trader_llama", "trader_llama_baby" -> traderLlama = true;
            default -> {}
        }
        if (name.equals("undead_horse_armor")) {
            names.add(lastUndeadHorse + "_armor");
        } else if (traderLlama && (name.equals("llama_decor") || name.equals("llama_baby_decor"))) {
            return List.of("trader_" + name);
        } else if (List.of("cow", "chicken", "pig", "cow_baby", "chicken_baby", "pig_baby").contains(name)) {
            names.add("temperate_" + name);
        }
        names.add(OPTIFINE.getOrDefault(name, name));
        String other = FALLBACK.get(name);
        if (other != null) {
            names.add(other);
        }
        String armor = armor(name);
        if (armor != null) {
            names.add(armor);
        }
        return names;
    }

    /** The armour piece a model such as {@code zombie_baby_helmet} is, which every wearer shares. Null: not armour. */
    private static @Nullable String armor(String name) {
        for (String piece : List.of("helmet", "chestplate", "leggings", "boots")) {
            if (name.endsWith("_" + piece)) {
                return piece;
            }
        }
        return null;
    }

    /** OptiFine's part names for one of the game's models. Null: not a model OptiFine knows. */
    public static @Nullable Map<String, String> parts(String name, String file) {
        String armor = armor(name);
        if (armor != null) {
            return PartMappings.of(armor);
        }
        for (String known : List.of(file, OPTIFINE.getOrDefault(name, name), name, FALLBACK.getOrDefault(name, name))) {
            Map<String, String> parts = PartMappings.of(known);
            if (parts == null && known.contains("_baby")) {
                parts = PartMappings.of(known.replace("_baby", ""));
            }
            if (parts != null) {
                return parts;
            }
        }
        return null;
    }
}
