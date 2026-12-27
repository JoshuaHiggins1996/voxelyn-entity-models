package net.voxelyn.entitymodels.jem;

import java.util.Arrays;

/**
 * One box of a model part, as written in a {@code .jem} or {@code .jpm} file (the field names are the file's keys).
 *
 * <p>From Entity Model Features' {@code EMFBoxData} (LGPL-3.0, see NOTICE.md); logging of suspicious UVs is left out.
 */
@SuppressWarnings("CanBeFinal")
public class BoxData {
    public float[] textureOffset = {};
    public float[] uvDown = {};
    public float[] uvUp = {};
    public float[] uvFront = {};
    public float[] uvBack = {};
    public float[] uvLeft = {};
    public float[] uvRight = {};
    public float[] uvNorth = {};
    public float[] uvSouth = {};
    public float[] uvWest = {};
    public float[] uvEast = {};
    public float[] coordinates = {};
    public float sizeAdd = 0.0f;
    public float sizeAddX = 0.0f;
    public float sizeAddY = 0.0f;
    public float sizeAddZ = 0.0f;
    public float[] sizesAdd = {};

    public void prepare(boolean invertX, boolean invertY, boolean invertZ) {
        try {
            if (sizeAdd != 0.0f && sizeAddX == 0.0f && sizeAddY == 0.0f && sizeAddZ == 0.0f) {
                sizeAddX = sizeAdd;
                sizeAddY = sizeAdd;
                sizeAddZ = sizeAdd;
            }
            if (sizesAdd.length == 3) {
                sizeAddX = sizesAdd[0];
                sizeAddY = sizesAdd[1];
                sizeAddZ = sizesAdd[2];
            }
            if (coordinates.length != 6) {
                throw new IllegalArgumentException("coordinates must have 6 values: " + Arrays.toString(coordinates));
            }
            if (invertX) {
                coordinates[0] = -coordinates[0] - coordinates[3];
            }
            if (invertY) {
                coordinates[1] = -coordinates[1] - coordinates[4];
            }
            if (invertZ) {
                coordinates[2] = -coordinates[2] - coordinates[5];
            }
            boolean offsetValid = textureOffset.length == 2;
            if (!offsetValid && textureOffset.length != 0) {
                throw new IllegalArgumentException("Invalid textureOffset data: " + Arrays.toString(textureOffset));
            }
            if (!offsetValid) {
                checkAndFixUVLegacyDirections();
                validateUV(uvDown, "uvDown");
                validateUV(uvUp, "uvUp");
                validateUV(uvNorth, "uvNorth");
                validateUV(uvSouth, "uvSouth");
                validateUV(uvWest, "uvWest");
                validateUV(uvEast, "uvEast");
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("Error preparing box data: " + e.getMessage(), e);
        }
    }

    private void validateUV(float[] uv, String name) {
        if (uv.length != 0 && uv.length != 4) {
            throw new IllegalArgumentException("Invalid UV data for [" + name + "], must have 4 or 0 values: " + Arrays.toString(uv));
        }
    }

    public void checkAndFixUVLegacyDirections() {
        if (uvFront.length == 4)
            uvNorth = uvFront;
        if (uvBack.length == 4)
            uvWest = uvBack;
        if (uvLeft.length == 4)
            uvNorth = uvLeft;
        if (uvRight.length == 4)
            uvEast = uvRight;
    }
}
