package net.voxelyn.entitymodels.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.EnumSet;
import net.minecraft.client.model.geom.ModelPart.Cube;
import net.minecraft.client.model.geom.ModelPart.Polygon;
import net.minecraft.client.model.geom.ModelPart.Vertex;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A model cube with OptiFine CEM texture mapping: box UV with separate U and V mirroring, or one UV rectangle per
 * face.
 *
 * <p>From {@code EMFCube} in Entity Model Features' {@code EMFModelPartCustom} (LGPL-3.0, see NOTICE.md): the
 * vertex and UV layout is upstream's. Upstream writes its faces into vanilla's {@code Cube.polygons} through a Mixin
 * accessor; this class keeps its own faces and draws them in {@link #compile}, so it needs no access to vanilla's.
 */
final class JemCube extends Cube {
    private final Polygon[] faces;

    /** Box UV. */
    JemCube(float textureU, float textureV,
            float cubeX, float cubeY, float cubeZ,
            float sizeX, float sizeY, float sizeZ,
            float extraX, float extraY, float extraZ,
            float textureWidth, float textureHeight,
            boolean mirrorU, boolean mirrorV) {
        super((int) textureU, (int) textureV, cubeX, cubeY, cubeZ, sizeX, sizeY, sizeZ, extraX, extraY, extraZ, false,
                textureWidth, textureHeight, EnumSet.allOf(Direction.class));
        float cubeX2 = cubeX + sizeX;
        float cubeY2 = cubeY + sizeY;
        float cubeZ2 = cubeZ + sizeZ;
        cubeX -= extraX;
        cubeY -= extraY;
        cubeZ -= extraZ;
        cubeX2 += extraX;
        cubeY2 += extraY;
        cubeZ2 += extraZ;
        Vertex vertex = new Vertex(cubeX, cubeY, cubeZ, 0.0f, 0.0f);
        Vertex vertex2 = new Vertex(cubeX2, cubeY, cubeZ, 0.0f, 8.0f);
        Vertex vertex3 = new Vertex(cubeX2, cubeY2, cubeZ, 8.0f, 8.0f);
        Vertex vertex4 = new Vertex(cubeX, cubeY2, cubeZ, 8.0f, 0.0f);
        Vertex vertex5 = new Vertex(cubeX, cubeY, cubeZ2, 0.0f, 0.0f);
        Vertex vertex6 = new Vertex(cubeX2, cubeY, cubeZ2, 0.0f, 8.0f);
        Vertex vertex7 = new Vertex(cubeX2, cubeY2, cubeZ2, 8.0f, 8.0f);
        Vertex vertex8 = new Vertex(cubeX, cubeY2, cubeZ2, 8.0f, 0.0f);
        float j = textureU;
        float k = textureU + sizeZ;
        float l = textureU + sizeZ + sizeX;
        float m = textureU + sizeZ + sizeX + sizeX;
        float n = textureU + sizeZ + sizeX + sizeZ;
        float o = textureU + sizeZ + sizeX + sizeZ + sizeX;
        float p = textureV;
        float q = textureV + sizeZ;
        float r = textureV + sizeZ + sizeY;
        ArrayList<Polygon> sides = new ArrayList<>();
        sides.add(new Polygon(mirrorV ? new Vertex[]{vertex3, vertex4, vertex8, vertex7} : new Vertex[]{vertex6, vertex5, vertex, vertex2}, mirrorU ? l : k, mirrorV ? q : p, mirrorU ? k : l, mirrorV ? p : q, textureWidth, textureHeight, false, mirrorV ? Direction.UP : Direction.DOWN));
        sides.add(new Polygon(mirrorV ? new Vertex[]{vertex6, vertex5, vertex, vertex2} : new Vertex[]{vertex3, vertex4, vertex8, vertex7}, mirrorU ? m : l, mirrorV ? p : q, mirrorU ? l : m, mirrorV ? q : p, textureWidth, textureHeight, false, mirrorV ? Direction.DOWN : Direction.UP));
        sides.add(new Polygon(mirrorU ? new Vertex[]{vertex6, vertex2, vertex3, vertex7} : new Vertex[]{vertex, vertex5, vertex8, vertex4}, mirrorU ? k : j, mirrorV ? r : q, mirrorU ? j : k, mirrorV ? q : r, textureWidth, textureHeight, false, mirrorU ? Direction.EAST : Direction.WEST));
        sides.add(new Polygon(new Vertex[]{vertex2, vertex, vertex4, vertex3}, mirrorU ? l : k, mirrorV ? r : q, mirrorU ? k : l, mirrorV ? q : r, textureWidth, textureHeight, false, Direction.NORTH));
        sides.add(new Polygon(mirrorU ? new Vertex[]{vertex, vertex5, vertex8, vertex4} : new Vertex[]{vertex6, vertex2, vertex3, vertex7}, mirrorU ? n : l, mirrorV ? r : q, mirrorU ? l : n, mirrorV ? q : r, textureWidth, textureHeight, false, mirrorU ? Direction.WEST : Direction.EAST));
        sides.add(new Polygon(new Vertex[]{vertex5, vertex6, vertex7, vertex8}, mirrorU ? o : n, mirrorV ? r : q, mirrorU ? n : o, mirrorV ? q : r, textureWidth, textureHeight, false, Direction.SOUTH));
        this.faces = sides.toArray(new Polygon[0]);
    }

    /** One UV rectangle per face; a face with no rectangle is not drawn. */
    JemCube(float[] uvDown, float[] uvUp, float[] uvNorth, float[] uvSouth, float[] uvWest, float[] uvEast,
            float cubeX, float cubeY, float cubeZ,
            float sizeX, float sizeY, float sizeZ,
            float extraX, float extraY, float extraZ,
            float textureWidth, float textureHeight) {
        super(0, 0, cubeX, cubeY, cubeZ, sizeX, sizeY, sizeZ, extraX, extraY, extraZ, false,
                textureWidth, textureHeight, EnumSet.allOf(Direction.class));
        float cubeX2 = cubeX + sizeX;
        float cubeY2 = cubeY + sizeY;
        float cubeZ2 = cubeZ + sizeZ;
        cubeX -= extraX;
        cubeY -= extraY;
        cubeZ -= extraZ;
        cubeX2 += extraX;
        cubeY2 += extraY;
        cubeZ2 += extraZ;
        Vertex vertex = new Vertex(cubeX, cubeY, cubeZ, 0.0f, 0.0f);
        Vertex vertex2 = new Vertex(cubeX2, cubeY, cubeZ, 0.0f, 8.0f);
        Vertex vertex3 = new Vertex(cubeX2, cubeY2, cubeZ, 8.0f, 8.0f);
        Vertex vertex4 = new Vertex(cubeX, cubeY2, cubeZ, 8.0f, 0.0f);
        Vertex vertex5 = new Vertex(cubeX, cubeY, cubeZ2, 0.0f, 0.0f);
        Vertex vertex6 = new Vertex(cubeX2, cubeY, cubeZ2, 0.0f, 8.0f);
        Vertex vertex7 = new Vertex(cubeX2, cubeY2, cubeZ2, 8.0f, 8.0f);
        Vertex vertex8 = new Vertex(cubeX, cubeY2, cubeZ2, 8.0f, 0.0f);
        ArrayList<Polygon> sides = new ArrayList<>();
        // As upstream: the file's uvUp is the face at the lower y (y points down in model space), and uvDown the other.
        if (uvUp.length == 4)
            sides.add(new Polygon(new Vertex[]{vertex, vertex2, vertex6, vertex5}, uvUp[0], uvUp[1], uvUp[2], uvUp[3], textureWidth, textureHeight, false, Direction.DOWN));
        if (uvDown.length == 4)
            sides.add(new Polygon(new Vertex[]{vertex8, vertex7, vertex3, vertex4}, uvDown[0], uvDown[1], uvDown[2], uvDown[3], textureWidth, textureHeight, false, Direction.UP));
        if (uvWest.length == 4)
            sides.add(new Polygon(new Vertex[]{vertex6, vertex2, vertex3, vertex7}, uvWest[0], uvWest[1], uvWest[2], uvWest[3], textureWidth, textureHeight, false, Direction.EAST));
        if (uvNorth.length == 4)
            sides.add(new Polygon(new Vertex[]{vertex2, vertex, vertex4, vertex3}, uvNorth[0], uvNorth[1], uvNorth[2], uvNorth[3], textureWidth, textureHeight, false, Direction.NORTH));
        if (uvEast.length == 4)
            sides.add(new Polygon(new Vertex[]{vertex, vertex5, vertex8, vertex4}, uvEast[0], uvEast[1], uvEast[2], uvEast[3], textureWidth, textureHeight, false, Direction.WEST));
        if (uvSouth.length == 4)
            sides.add(new Polygon(new Vertex[]{vertex5, vertex6, vertex7, vertex8}, uvSouth[0], uvSouth[1], uvSouth[2], uvSouth[3], textureWidth, textureHeight, false, Direction.SOUTH));
        this.faces = sides.toArray(new Polygon[0]);
    }

    @Override
    public void compile(PoseStack.Pose pose, VertexConsumer vertexConsumer, int light, int overlay, int colour) {
        Matrix4f matrix = pose.pose();
        Vector3f scratch = new Vector3f();
        for (Polygon polygon : faces) {
            Vector3f normal = pose.transformNormal(polygon.normal(), scratch);
            float nx = normal.x();
            float ny = normal.y();
            float nz = normal.z();
            for (Vertex vertex : polygon.vertices()) {
                Vector3f position = matrix.transformPosition(vertex.x() / 16.0F, vertex.y() / 16.0F, vertex.z() / 16.0F, scratch);
                vertexConsumer.addVertex(position.x(), position.y(), position.z(), colour, vertex.u(), vertex.v(), overlay, light, nx, ny, nz);
            }
        }
    }
}
