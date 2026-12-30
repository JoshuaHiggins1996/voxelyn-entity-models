package net.voxelyn.entitymodels.anim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.FoxRenderState;
import net.minecraft.util.Mth;
import net.voxelyn.entitymodels.jem.JemData;
import net.voxelyn.entitymodels.jem.PartData;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Where a pack's model holds things ({@code "attachments"}). The game hangs a held item from an arm, or from a fox's
 * head: once the model is posed and before the item is placed, that part is moved to where the pack wants the item.
 * The game poses the model again when it draws it, so the part itself is not drawn there.
 *
 * <p>The names and what they are measured from follow Entity Model Features' {@code EMFAttachment} (LGPL-3.0, see
 * NOTICE.md).
 */
final class Anchors {
    /** The parts from below the whole model down to the one that holds the item, and the point on that one. */
    private record Anchor(List<ModelPart> path, Vector3f point) {
        Matrix4f place() {
            Matrix4f place = new Matrix4f();
            for (ModelPart part : path) {
                move(place, part);
            }
            return place.translate(point);
        }
    }

    private final Map<String, Anchor> byName = new HashMap<>();

    Anchors(ModelPart root, JemData jem, Map<PartData, ModelPart> built) {
        for (PartData part : jem.models) {
            collect(root, part, built);
        }
    }

    private void collect(ModelPart root, PartData data, Map<PartData, ModelPart> built) {
        ModelPart part = built.get(data);
        if (part == null) {
            return;
        }
        if (data.attachments != null) {
            data.attachments.forEach((name, at) -> {
                List<ModelPart> path = new ArrayList<>();
                if (at != null && at.length == 3 && path(root, part, path)) {
                    byName.putIfAbsent(name, new Anchor(List.copyOf(path), new Vector3f(
                            data.invertAxis.contains("x") ? -at[0] : at[0],
                            data.invertAxis.contains("y") ? -at[1] : at[1],
                            data.invertAxis.contains("z") ? -at[2] : at[2])));
                }
            });
        }
        for (PartData sub : data.submodels) {
            collect(root, sub, built);
        }
    }

    private static boolean path(ModelPart from, ModelPart to, List<ModelPart> path) {
        for (ModelPart child : from.children.values()) {
            path.add(child);
            if (child == to || path(child, to, path)) {
                return true;
            }
            path.removeLast();
        }
        return false;
    }

    /** Moves the parts things hang from. Returns what puts the entity's state back after they are placed, if anything. */
    @Nullable Runnable place(Model<?> model, Object state) {
        if (byName.isEmpty()) {
            return null;
        }
        if (model instanceof HumanoidModel<?> humanoid) {
            Anchor right = byName.get("right_handheld_item");
            Anchor left = byName.get("left_handheld_item");
            // Both worked out before either is moved.
            Matrix4f rightPlace = right == null ? null : right.place();
            Matrix4f leftPlace = left == null ? null : left.place();
            if (rightPlace != null) {
                put(humanoid.rightArm, rightPlace);
            }
            if (leftPlace != null) {
                put(humanoid.leftArm, leftPlace);
            }
            return null;
        }
        Anchor mouth = byName.get("fox_item");
        ModelPart head = model.root().children.get("head");
        if (mouth == null || head == null || !(state instanceof FoxRenderState fox)) {
            return null;
        }
        // The game takes the place from the head but the turn from what it knows about the fox.
        Matrix4f place = new Matrix4f();
        move(place, model.root());
        place.mul(mouth.place());
        head.x = place.m30();
        head.y = place.m31();
        head.z = place.m32();
        Vector3f turn = turn(place);
        float roll = fox.headRollAngle;
        float yaw = fox.yRot;
        float pitch = fox.xRot;
        fox.headRollAngle = turn.z;
        fox.yRot = turn.y * Mth.RAD_TO_DEG;
        fox.xRot = turn.x * Mth.RAD_TO_DEG;
        return () -> {
            fox.headRollAngle = roll;
            fox.yRot = yaw;
            fox.xRot = pitch;
        };
    }

    /** As the game's {@code ModelPart.translateAndRotate}, in the model's own units. */
    static void move(Matrix4f place, ModelPart part) {
        place.translate(part.x, part.y, part.z).rotateZYX(part.zRot, part.yRot, part.xRot)
                .scale(part.xScale, part.yScale, part.zScale);
    }

    /** Poses a part so that {@link #move} comes out as this place. */
    static void put(ModelPart part, Matrix4f place) {
        Vector3f turn = turn(place);
        Vector3f scale = place.getScale(new Vector3f());
        part.x = place.m30();
        part.y = place.m31();
        part.z = place.m32();
        part.xRot = turn.x;
        part.yRot = turn.y;
        part.zRot = turn.z;
        part.xScale = scale.x;
        part.yScale = scale.y;
        part.zScale = scale.z;
    }

    private static Vector3f turn(Matrix4f place) {
        return place.normalize3x3(new Matrix3f()).getEulerAnglesZYX(new Vector3f());
    }
}
