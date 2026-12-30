package net.voxelyn.entitymodels.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelPart.Cube;
import net.voxelyn.entitymodels.anim.Animator;
import net.voxelyn.entitymodels.jem.BoxData;
import net.voxelyn.entitymodels.jem.JemData;
import net.voxelyn.entitymodels.jem.PartData;

/**
 * Builds a model's parts from a {@code .jem} file on top of vanilla's baked parts.
 *
 * <p>The rules are Entity Model Features' (LGPL-3.0, see NOTICE.md; {@code EMFModelPartRoot.addAndSetVariantOfJem},
 * {@code EMFModelPartVanilla} and {@code EMFModelPartCustom}): every vanilla part keeps its name, place in the tree
 * and pose, so vanilla's model class and animation still find and move it. A jem part is added as a child of the
 * vanilla part it names; unless it says {@code "attach": true} the vanilla part's own boxes are removed, and so are
 * the boxes of its vanilla children that OptiFine has no name for. Upstream does this with {@code ModelPart}
 * subclasses that can switch between model variants at run time; this builds plain {@code ModelPart}s once, at bake.
 */
public final class JemModelBuilder {
    /** The finished model, and which of its parts was made from which part of the file. */
    public record Built(ModelPart root, Map<PartData, ModelPart> parts) {}

    private final Map<PartData, ModelPart> made = new IdentityHashMap<>();
    private final Map<String, List<PartData>> byPart = new HashMap<>();
    private final Collection<String> optifineParts;

    private JemModelBuilder(Collection<String> optifineParts) {
        this.optifineParts = optifineParts;
    }

    /**
     * @param optifineParts the vanilla part names OptiFine can address in this model (others are hidden along with
     *                      a replaced parent)
     */
    public static Built build(ModelPart vanillaRoot, JemData jem, Collection<String> optifineParts) {
        JemModelBuilder builder = new JemModelBuilder(optifineParts);
        for (PartData part : jem.models) {
            if (part.part != null) {
                builder.byPart.computeIfAbsent(part.part, k -> new ArrayList<>()).add(part);
            }
        }
        return new Built(builder.rebuild("root", vanillaRoot, false, true), builder.made);
    }

    private ModelPart rebuild(String name, ModelPart vanilla, boolean hidden, boolean whole) {
        List<PartData> custom = byPart.getOrDefault(name, List.of());
        boolean replaced = false;
        for (PartData part : custom) {
            replaced |= !part.attach;
        }
        // The whole model, and the part named "root" some models are drawn from instead, can carry animations.
        Map<String, ModelPart> children = "root".equals(name) ? new Animator.Carrier() : new HashMap<>();
        for (Map.Entry<String, ModelPart> child : vanilla.children.entrySet()) {
            // A part OptiFine has a name for stands by itself; anything else goes with its replaced or hidden parent.
            boolean hideChild = (replaced || hidden) && !optifineParts.contains(child.getKey());
            children.put(child.getKey(), rebuild(child.getKey(), child.getValue(), hideChild, false));
        }
        // With a part named "root" inside the whole model, only that one is sure to be drawn.
        for (PartData part : whole && children.containsKey("root") ? List.<PartData>of() : custom) {
            children.put(unique(children, part.id), custom(part));
        }
        ModelPart rebuilt = new ModelPart(replaced || hidden ? List.of() : vanilla.cubes, children);
        rebuilt.setInitialPose(vanilla.getInitialPose());
        rebuilt.loadPose(vanilla.getInitialPose());
        return rebuilt;
    }

    private ModelPart custom(PartData data) {
        Map<String, ModelPart> children = new HashMap<>();
        for (PartData sub : data.submodels) {
            children.put(unique(children, sub.id), custom(sub));
        }
        ModelPart part = new ModelPart(cubes(data), children);
        part.xScale = data.scale;
        part.yScale = data.scale;
        part.zScale = data.scale;
        part.x = data.translate[0];
        part.y = data.translate[1];
        part.z = data.translate[2];
        part.xRot = data.rotate[0];
        part.yRot = data.rotate[1];
        part.zRot = data.rotate[2];
        part.setInitialPose(part.storePose());
        made.put(data, part);
        return part;
    }

    private static List<Cube> cubes(PartData data) {
        List<Cube> cubes = new ArrayList<>();
        for (BoxData box : data.boxes) {
            if (box.textureOffset.length == 2) {
                cubes.add(new JemCube(box.textureOffset[0], box.textureOffset[1],
                        box.coordinates[0], box.coordinates[1], box.coordinates[2],
                        box.coordinates[3], box.coordinates[4], box.coordinates[5],
                        box.sizeAddX, box.sizeAddY, box.sizeAddZ,
                        data.textureSize[0], data.textureSize[1],
                        data.mirrorTexture.contains("u"), data.mirrorTexture.contains("v")));
            } else {
                cubes.add(new JemCube(box.uvDown, box.uvUp, box.uvNorth, box.uvSouth, box.uvWest, box.uvEast,
                        box.coordinates[0], box.coordinates[1], box.coordinates[2],
                        box.coordinates[3], box.coordinates[4], box.coordinates[5],
                        box.sizeAddX, box.sizeAddY, box.sizeAddZ,
                        data.textureSize[0], data.textureSize[1]));
            }
        }
        return cubes;
    }

    private static String unique(Map<String, ModelPart> taken, String id) {
        String name = id;
        for (int i = 2; taken.containsKey(name); i++) {
            name = id + "#" + i;
        }
        return name;
    }
}
