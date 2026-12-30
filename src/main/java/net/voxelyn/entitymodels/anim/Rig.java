package net.voxelyn.entitymodels.anim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.voxelyn.entitymodels.jem.JemData;
import net.voxelyn.entitymodels.jem.PartData;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * One baked model with the animations its pack gives it: for each line, which part's position, turn, size or
 * visibility it sets (or which variable), and the formula for it. The lines run in order after the game has posed
 * the model, each one seeing what the ones before it did.
 */
public final class Rig {
    // Far more than a real model has: a server can send a pack.
    private static final int MAX_LINES = 20_000;
    private static final int MAX_CHARACTERS = 4_000_000;

    private enum Field {
        tx, ty, tz, rx, ry, rz, sx, sy, sz, visible, visible_boxes;

        static final Map<String, Field> BY_NAME = new HashMap<>();
        static {
            for (Field field : values()) {
                BY_NAME.put(field.name(), field);
            }
        }

        float get(ModelPart part) {
            return switch (this) {
                case tx -> part.x;
                case ty -> part.y;
                case tz -> part.z;
                case rx -> part.xRot;
                case ry -> part.yRot;
                case rz -> part.zRot;
                case sx -> part.xScale;
                case sy -> part.yScale;
                case sz -> part.zScale;
                case visible -> part.visible ? 1 : 0;
                case visible_boxes -> part.skipDraw ? 0 : 1;
            };
        }

        void set(ModelPart part, float value) {
            switch (this) {
                case tx -> part.x = value;
                case ty -> part.y = value;
                case tz -> part.z = value;
                case rx -> part.xRot = value;
                case ry -> part.yRot = value;
                case rz -> part.zRot = value;
                case sx -> part.xScale = value;
                case sy -> part.yScale = value;
                case sz -> part.zScale = value;
                case visible -> part.visible = Formula.is(value);
                case visible_boxes -> part.skipDraw = !Formula.is(value);
            }
        }
    }

    private record Target(ModelPart part, Field field) {}

    /** Sets a target, or the variable with this number when there is no target. */
    private record Line(@Nullable Target target, Memory shared, int variable, Formula.Num formula) {}

    private final List<Line> lines = new ArrayList<>();
    private final Target[] targets;
    /** The whole model, and the part the game takes for the whole model when that is a different one. */
    private final ModelPart root;
    private final @Nullable ModelPart inner;
    final @Nullable Rules rules;
    final Anchors anchors;
    /** For what is drawn with no entity behind it, such as a mob's head as a block. */
    final Memory shared = new Memory();
    /** Names in the formulas that nothing was found for. */
    final Set<String> missing = new LinkedHashSet<>();

    /** Throws {@link IllegalArgumentException} when a formula can't be read. */
    Rig(ModelPart root, JemData jem, Map<PartData, ModelPart> built, @Nullable Map<String, String> partNames, @Nullable Rules rules) {
        this.root = root;
        this.inner = root.children.get("root");
        this.rules = rules;
        this.anchors = new Anchors(root, jem, built);
        Parts parts = new Parts(root, jem, built, partNames);
        // All the lines for one part of the game's model run together, even from different places in the file.
        Map<String, List<PartData>> order = new java.util.LinkedHashMap<>();
        for (PartData part : jem.models) {
            if (part.animations != null) {
                order.computeIfAbsent(String.valueOf(part.part), k -> new ArrayList<>()).add(part);
            }
        }
        Set<Target> set = new LinkedHashSet<>();
        int characters = 0;
        for (List<PartData> together : order.values()) {
            for (PartData part : together) {
                ModelPart self = built.get(part);
                ModelPart game = parts.game(part.part);
                Formula.Names names = name -> find(name, parts, self, game);
                for (Map<String, String> block : part.animations) {
                    for (Map.Entry<String, String> line : block.entrySet()) {
                        String key = line.getKey().trim();
                        characters += line.getValue().length();
                        if (lines.size() >= MAX_LINES || characters > MAX_CHARACTERS) {
                            throw new IllegalArgumentException("too many animations");
                        }
                        Formula.Num formula;
                        try {
                            formula = Formula.read(line.getValue(), names);
                        } catch (IllegalArgumentException e) {
                            throw new IllegalArgumentException("animation " + key + ": " + e.getMessage(), e);
                        }
                        Memory all = key.startsWith("global_var") ? Memory.GLOBAL : null;
                        if (variable(key)) {
                            lines.add(new Line(null, all, Memory.number(key), formula));
                            continue;
                        }
                        Target target = target(key, parts, self, game);
                        if (target != null) {
                            set.add(target);
                            lines.add(new Line(target, null, 0, formula));
                        } else if (!key.startsWith("render.")) {
                            missing.add(key);
                        }
                    }
                }
            }
        }
        targets = set.toArray(Target[]::new);
    }

    boolean isEmpty() {
        return lines.isEmpty();
    }

    int lines() {
        return lines.size();
    }

    private static boolean variable(String name) {
        return name.startsWith("var.") || name.startsWith("varb.") || name.startsWith("global_var.") || name.startsWith("global_varb.");
    }

    private static @Nullable Target target(String name, Parts parts, @Nullable ModelPart self, @Nullable ModelPart game) {
        int dot = name.lastIndexOf('.');
        Field field = dot < 0 ? null : Field.BY_NAME.get(name.substring(dot + 1));
        if (field == null) {
            return null;
        }
        String part = name.substring(0, dot);
        ModelPart found = switch (part) {
            case "this" -> self;
            case "part" -> game;
            default -> parts.find(part);
        };
        return found == null ? null : new Target(found, field);
    }

    private Formula.Num find(String name, Parts parts, @Nullable ModelPart self, @Nullable ModelPart game) {
        if (variable(name)) {
            int number = Memory.number(name);
            return name.startsWith("global_") ? live -> Memory.GLOBAL.get(number) : live -> live.memory.get(number);
        }
        Formula.Num value = Live.value(name);
        if (value != null) {
            return value;
        }
        Target target = target(name, parts, self, game);
        if (target != null) {
            ModelPart part = target.part;
            Field field = target.field;
            return live -> field.get(part);
        }
        if (!name.startsWith("render.")) {
            missing.add(name);
        }
        return new Formula.Num.Const(0);
    }

    /** Poses the model for one drawing of an entity. The game has just posed it its own way. */
    void pose(Live live, Object state) {
        if (inner != null) {
            root.resetPose(); // the game only does the part it uses
        }
        float[] values = live.done.get(this);
        if (values == null) {
            live.start(this, state);
            for (Line line : lines) {
                float value = line.formula.get(live);
                if (line.target == null) {
                    if (value == value) {
                        (line.shared != null ? line.shared : live.memory).set(line.variable, value);
                    }
                } else if (Float.isFinite(value)) {
                    line.target.field.set(line.target.part, value);
                }
            }
            values = new float[targets.length];
            for (int i = 0; i < targets.length; i++) {
                values[i] = targets[i].field.get(targets[i].part);
            }
            live.done.put(this, values);
        } else {
            for (int i = 0; i < targets.length; i++) {
                targets[i].field.set(targets[i].part, values[i]);
            }
        }
    }

    /**
     * Some of the game's models (the allay's, the vex's) are drawn from a part inside the whole model, so what an
     * animation does to the whole model has to be passed on to that part.
     */
    void passOn(ModelPart drawn) {
        if (drawn != inner) {
            return;
        }
        Matrix3f turn = new Matrix3f().rotationZYX(root.zRot, root.yRot, root.xRot);
        Vector3f at = turn.transform(new Vector3f(inner.x * root.xScale, inner.y * root.yScale, inner.z * root.zScale));
        inner.x = root.x + at.x;
        inner.y = root.y + at.y;
        inner.z = root.z + at.z;
        Vector3f angles = turn.mul(new Matrix3f().rotationZYX(inner.zRot, inner.yRot, inner.xRot)).getEulerAnglesZYX(new Vector3f());
        inner.xRot = angles.x;
        inner.yRot = angles.y;
        inner.zRot = angles.z;
        inner.xScale *= root.xScale;
        inner.yScale *= root.yScale;
        inner.zScale *= root.zScale;
        inner.visible = root.visible;
    }

    /** Finds a model's parts by the names a pack uses for them. */
    private static final class Parts {
        private final ModelPart root;
        private final Map<String, String> partNames;
        /** The pack's own parts by id. The first one with an id counts. */
        private final Map<String, ModelPart> custom = new HashMap<>();
        private final Map<String, ModelPart> game = new HashMap<>();
        private final Map<ModelPart, PartData> data = new java.util.IdentityHashMap<>();
        private final Map<PartData, ModelPart> built;

        Parts(ModelPart root, JemData jem, Map<PartData, ModelPart> built, @Nullable Map<String, String> partNames) {
            this.root = root;
            this.built = built;
            this.partNames = partNames == null ? Map.of() : partNames;
            built.forEach((from, part) -> data.put(part, from));
            addGame(root);
            for (PartData part : jem.models) {
                if (built.containsKey(part)) {
                    custom.putIfAbsent(id(part), built.get(part));
                    addCustom(part);
                }
            }
        }

        private static String id(PartData part) {
            return part.id.startsWith("EMF_") ? part.id.substring(4) : part.id;
        }

        private void addGame(ModelPart parent) {
            parent.children.forEach((name, part) -> {
                if (!data.containsKey(part)) {
                    game.putIfAbsent(name, part);
                    addGame(part);
                }
            });
        }

        private void addCustom(PartData parent) {
            for (PartData sub : parent.submodels) {
                custom.putIfAbsent(id(sub), built.get(sub));
            }
            for (PartData sub : parent.submodels) {
                addCustom(sub);
            }
        }

        /** A part of the game's own model, by the game's name. */
        @Nullable ModelPart game(@Nullable String name) {
            return "root".equals(name) ? root : game.get(name);
        }

        @Nullable ModelPart find(String name) {
            int colon = name.indexOf(':');
            if (colon >= 0) {
                ModelPart part = find(name.substring(0, colon));
                for (String step : name.substring(colon + 1).split(":")) {
                    part = part == null ? null : inside(part, step);
                }
                return part;
            }
            if ("root".equals(name)) {
                return root;
            }
            ModelPart named = partNames.containsKey(name) ? game(partNames.get(name)) : null;
            if (named != null) {
                return named;
            }
            ModelPart own = custom.get(name);
            return own != null ? own : game(name);
        }

        private @Nullable ModelPart inside(ModelPart parent, String name) {
            for (Map.Entry<String, ModelPart> child : parent.children.entrySet()) {
                PartData from = data.get(child.getValue());
                if (from != null ? id(from).equals(name) : child.getKey().equals(partNames.getOrDefault(name, name))) {
                    return child.getValue();
                }
            }
            for (ModelPart child : parent.children.values()) {
                ModelPart found = inside(child, name);
                if (found != null) {
                    return found;
                }
            }
            return null;
        }
    }
}
