package net.voxelyn.entitymodels.anim;

import java.util.List;
import java.util.Set;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;

/**
 * How a pack posed something with arms and legs, so that armour (a model of its own, which the game poses its own
 * way) goes along with it.
 *
 * <p>From Entity Model Features' {@code EMFBipedPose} (LGPL-3.0, see NOTICE.md), including how it makes up for armour
 * whose limbs start from another point than the wearer's, as a baby zombie's do.
 */
record Limbs(List<PartPose> poses, List<PartPose> starts) {
    private static List<ModelPart> parts(HumanoidModel<?> model) {
        return List.of(model.root(), model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg);
    }

    static Limbs of(HumanoidModel<?> model) {
        List<ModelPart> parts = parts(model);
        return new Limbs(parts.stream().map(ModelPart::storePose).toList(), parts.stream().map(ModelPart::getInitialPose).toList());
    }

    /** @param fitted the armour's parts that a pack made: those already fit the wearer's own limbs */
    void apply(HumanoidModel<?> model, Set<ModelPart> fitted) {
        List<ModelPart> parts = parts(model);
        for (int i = 0; i < parts.size(); i++) {
            ModelPart part = parts.get(i);
            part.loadPose(poses.get(i));
            if (i > 0 && !fitted.contains(part)) {
                part.x += part.getInitialPose().x() - starts.get(i).x();
                part.y += part.getInitialPose().y() - starts.get(i).y();
                part.z += part.getInitialPose().z() - starts.get(i).z();
            }
        }
    }
}
