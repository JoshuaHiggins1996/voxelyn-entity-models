package net.voxelyn.entitymodels.jem;

import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.Map;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * One model part of a {@code .jem} file, or the whole content of a {@code .jpm} file (the field names are the
 * file's keys).
 *
 * <p>From Entity Model Features' {@code EMFPartData} (LGPL-3.0, see NOTICE.md). Left out: per-part textures.
 */
@SuppressWarnings("CanBeFinal")
public class PartData {
    public String texture = "";
    public int[] textureSize = null;
    public String invertAxis = "";
    public float[] translate = null;
    public float[] rotate = null;
    public String mirrorTexture = "";
    public BoxData[] boxes = {};
    public PartData submodel = null;
    public LinkedList<PartData> submodels = new LinkedList<>();
    public String baseId = "";
    /** A {@code .jpm} file to load this part's definition from. */
    public String model = "";
    public String id = "";
    /** The entity part this model part is attached to (an OptiFine name until {@link JemData#prepare} maps it). */
    public String part = null;
    /** True: add to the entity part. False: replace it. */
    public boolean attach = false;
    public float scale = 1.0f;
    public LinkedList<LinkedHashMap<String, String>> animations = null;
    /** Points on this part that held items go to, by OptiFine's name for each. */
    public @Nullable Map<String, float[]> attachments = null;
    transient @Nullable String originalPart = null;

    private void copyFrom(PartData jpmModel) {
        if (submodels.isEmpty())
            this.submodels = jpmModel.submodels;
        if (submodel == null)
            this.submodel = jpmModel.submodel;
        if (textureSize == null)
            this.textureSize = jpmModel.textureSize;
        if (texture.isBlank())
            this.texture = jpmModel.texture;
        if (invertAxis.isBlank())
            this.invertAxis = jpmModel.invertAxis;
        if (translate == null)
            this.translate = jpmModel.translate;
        if (rotate == null)
            this.rotate = jpmModel.rotate;
        if (mirrorTexture.isBlank())
            this.mirrorTexture = jpmModel.mirrorTexture;
        if (boxes.length == 0)
            this.boxes = jpmModel.boxes;
        if (scale == 1f)
            this.scale = jpmModel.scale;
        if (animations == null || animations.isEmpty())
            this.animations = jpmModel.animations;
        if (attachments == null)
            this.attachments = jpmModel.attachments;
        if (baseId.isBlank())
            this.baseId = jpmModel.baseId;
    }

    public void prepare(int[] textureSize, JemData jem) {
        try {
            jem.enter();
            this.id = "EMF_" + (this.id.isBlank() ? Integer.toString(System.identityHashCode(this)) : this.id);
            if (!model.isEmpty()) {
                PartData jpm = jem.readPart(model);
                if (jpm != null) {
                    copyFrom(jpm);
                }
            }
            if (translate == null) translate = new float[]{0, 0, 0};
            if (rotate == null) rotate = new float[]{0, 0, 0};
            if (this.textureSize == null || this.textureSize.length != 2) this.textureSize = textureSize;

            boolean invX = invertAxis.contains("x");
            boolean invY = invertAxis.contains("y");
            boolean invZ = invertAxis.contains("z");

            translate[0] = invX ? -translate[0] : translate[0];
            translate[1] = invY ? -translate[1] : translate[1];
            translate[2] = invZ ? -translate[2] : translate[2];

            rotate[0] = (invX ? -rotate[0] : rotate[0]) * Mth.DEG_TO_RAD;
            rotate[1] = (invY ? -rotate[1] : rotate[1]) * Mth.DEG_TO_RAD;
            rotate[2] = (invZ ? -rotate[2] : rotate[2]) * Mth.DEG_TO_RAD;

            jem.countBoxes(boxes.length);
            for (BoxData box : boxes) {
                box.prepare(invX, invY, invZ);
            }
            if (submodel != null) {
                if (!submodels.contains(submodel)) {
                    submodels.add(submodel);
                }
                submodel = null;
            }
            for (PartData sub : submodels) {
                sub.prepare(this.textureSize, jem);
            }
            jem.leave();
        } catch (Exception e) {
            throw new IllegalArgumentException("Error preparing part data, for part [" + id + "]: " + e.getMessage(), e);
        }
    }

    @Override
    public String toString() {
        return "part{id='" + id + "', part='" + part + "', rawpart='" + originalPart + "', submodels=" + submodels.size() + '}';
    }
}
