package net.voxelyn.entitymodels.anim;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.Map;
import net.minecraft.advancements.predicates.NbtPredicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The numbered rules in a model's {@code .properties} file. Animations read the number of the first rule that fits as
 * {@code rule_index}: a cow over grass can graze, say. Rules can go by the block an entity stands in or on
 * ({@code blocks.1}) and by its data ({@code nbt.1.Name}); a rule asking for anything else never fits. Choosing
 * between different models by rule isn't done.
 */
final class Rules {
    private static final Logger LOGGER = LoggerFactory.getLogger("Voxelyn Entity Models");

    private record Data(String[] path, String wanted) {}

    private record Rule(int number, Set<Block> blocks, List<Data> data) {}

    private final List<Rule> rules;

    private Rules(List<Rule> rules) {
        this.rules = rules;
    }

    static @Nullable Rules read(ResourceManager resources, Identifier file) {
        var resource = resources.getResource(file);
        if (resource.isEmpty()) {
            return null;
        }
        Properties lines = new Properties();
        try (Reader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
            lines.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("Can't read {}: {}", file, e.toString());
            return null;
        }
        Map<Integer, Rule> byNumber = new TreeMap<>();
        Set<Integer> unknown = new HashSet<>();
        for (String key : lines.stringPropertyNames()) {
            String[] words = key.split("\\.", 3);
            int number;
            try {
                number = words.length < 2 ? 0 : Integer.parseInt(words[1]);
            } catch (NumberFormatException e) {
                continue;
            }
            if (number < 1) {
                continue;
            }
            Rule rule = byNumber.computeIfAbsent(number, k -> new Rule(k, new HashSet<>(), new ArrayList<>()));
            String value = lines.getProperty(key).trim();
            switch (words[0]) {
                case "models", "weights" -> {}
                case "blocks", "block" -> {
                    for (String name : value.split("\\s+")) {
                        Identifier id = Identifier.tryParse(name);
                        if (id != null) {
                            BuiltInRegistries.BLOCK.getOptional(id).ifPresent(rule.blocks::add);
                        }
                    }
                    if (rule.blocks.isEmpty()) {
                        unknown.add(number); // none of its blocks are in this version of the game
                    }
                }
                case "nbt" -> {
                    if (words.length == 3) {
                        rule.data.add(new Data(words[2].split("\\."), value));
                    }
                }
                default -> {
                    LOGGER.info("{}: rule {} asks for \"{}\", which isn't supported, so it never fits", file, number, words[0]);
                    unknown.add(number);
                }
            }
        }
        byNumber.keySet().removeAll(unknown);
        return byNumber.isEmpty() ? null : new Rules(List.copyOf(byNumber.values()));
    }

    /** The number of the first rule that fits, or 0. */
    int match(Entity entity) {
        BlockState in = null;
        BlockState on = null;
        CompoundTag data = null;
        for (Rule rule : rules) {
            if (!rule.blocks.isEmpty()) {
                if (in == null) {
                    in = entity.level().getBlockState(entity.blockPosition());
                    on = entity.getBlockStateOn();
                }
                if (!rule.blocks.contains(in.getBlock()) && !rule.blocks.contains(on.getBlock())) {
                    continue;
                }
            }
            if (!rule.data.isEmpty()) {
                if (data == null) {
                    try {
                        data = NbtPredicate.getEntityTagToCompare(entity);
                    } catch (RuntimeException e) {
                        data = new CompoundTag();
                    }
                }
                CompoundTag tag = data;
                if (!rule.data.stream().allMatch(wanted -> fits(tag, wanted.path, wanted.wanted))) {
                    continue;
                }
            }
            return rule.number;
        }
        return 0;
    }

    static boolean fits(CompoundTag data, String[] path, String wanted) {
        Tag tag = data;
        for (String step : path) {
            tag = tag instanceof CompoundTag compound ? compound.get(step) : null;
        }
        if (wanted.startsWith("exists:")) {
            return (tag != null) == Boolean.parseBoolean(wanted.substring(7));
        }
        if (tag == null) {
            return false;
        }
        if (wanted.startsWith("raw:")) {
            return tag.toString().equals(wanted.substring(4));
        }
        return switch (tag) {
            case NumericTag number -> {
                try {
                    yield number.doubleValue() == Double.parseDouble(wanted);
                } catch (NumberFormatException e) {
                    yield false;
                }
            }
            case StringTag text -> text.value().equals(wanted);
            default -> tag.toString().equals(wanted);
        };
    }
}
