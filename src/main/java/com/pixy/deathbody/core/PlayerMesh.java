package com.pixy.deathbody.core;

import java.util.ArrayList;
import java.util.List;

/**
 * The vanilla player model as textured boxes, using the standard 64x64 skin layout.
 * Standing frame, in skin pixels: feet at y=0, facing +Z, the player's right hand toward -X.
 */
public final class PlayerMesh {
    public static final int HEAD = 0;
    public static final int TORSO = 1;
    public static final int RIGHT_ARM = 2;
    public static final int LEFT_ARM = 3;
    public static final int RIGHT_LEG = 4;
    public static final int LEFT_LEG = 5;
    public static final int PART_COUNT = 6;

    /** Corners are ordered top-left, bottom-left, bottom-right, top-right as seen from outside. */
    public record Face(float[][] corners, float[][] uvs) {
    }

    /** One layer of one body part: its box (already inflated) and six faces. */
    public record Box(int part, boolean outer, float[] min, float[] max, List<Face> faces) {
    }

    private static final List<Box> WIDE = build(false);
    private static final List<Box> SLIM = build(true);

    private PlayerMesh() {
    }

    public static List<Box> boxes(boolean slim) {
        return slim ? SLIM : WIDE;
    }

    private static List<Box> build(boolean slim) {
        int arm = slim ? 3 : 4;
        List<Box> out = new ArrayList<>();
        // part, x, y, z (min corner), width, height, depth, base u/v, outer u/v, outer inflation
        add(out, HEAD, -4, 24, -4, 8, 8, 8, 0, 0, 32, 0, 0.5f);
        add(out, TORSO, -4, 12, -2, 8, 12, 4, 16, 16, 16, 32, 0.25f);
        add(out, RIGHT_ARM, -4 - arm, 12, -2, arm, 12, 4, 40, 16, 40, 32, 0.25f);
        add(out, LEFT_ARM, 4, 12, -2, arm, 12, 4, 32, 48, 48, 48, 0.25f);
        add(out, RIGHT_LEG, -4, 0, -2, 4, 12, 4, 0, 16, 0, 32, 0.25f);
        add(out, LEFT_LEG, 0, 0, -2, 4, 12, 4, 16, 48, 0, 48, 0.25f);
        return List.copyOf(out);
    }

    private static void add(List<Box> out, int part, float x, float y, float z, int w, int h, int d,
                            int u, int v, int outerU, int outerV, float inflate) {
        out.add(box(part, false, x, y, z, w, h, d, u, v, 0));
        out.add(box(part, true, x, y, z, w, h, d, outerU, outerV, inflate));
    }

    private static Box box(int part, boolean outer, float x, float y, float z, int w, int h, int d,
                           int u, int v, float grow) {
        float x0 = x - grow, y0 = y - grow, z0 = z - grow;
        float x1 = x + w + grow, y1 = y + h + grow, z1 = z + d + grow;
        List<Face> faces = new ArrayList<>(6);
        // player's right side (-X)
        faces.add(face(p(x0, y1, z0), p(x0, y0, z0), p(x0, y0, z1), p(x0, y1, z1), u, v + d, d, h));
        // front (+Z)
        faces.add(face(p(x0, y1, z1), p(x0, y0, z1), p(x1, y0, z1), p(x1, y1, z1), u + d, v + d, w, h));
        // player's left side (+X)
        faces.add(face(p(x1, y1, z1), p(x1, y0, z1), p(x1, y0, z0), p(x1, y1, z0), u + d + w, v + d, d, h));
        // back (-Z)
        faces.add(face(p(x1, y1, z0), p(x1, y0, z0), p(x0, y0, z0), p(x0, y1, z0), u + 2 * d + w, v + d, w, h));
        // top (+Y)
        faces.add(face(p(x0, y1, z0), p(x0, y1, z1), p(x1, y1, z1), p(x1, y1, z0), u + d, v, w, d));
        // bottom (-Y)
        faces.add(face(p(x0, y0, z1), p(x0, y0, z0), p(x1, y0, z0), p(x1, y0, z1), u + d + w, v, w, d));
        return new Box(part, outer, p(x0, y0, z0), p(x1, y1, z1), List.copyOf(faces));
    }

    private static float[] p(float x, float y, float z) {
        return new float[] {x, y, z};
    }

    private static Face face(float[] tl, float[] bl, float[] br, float[] tr, int u, int v, int w, int h) {
        float u0 = u / 64f, u1 = (u + w) / 64f, v0 = v / 64f, v1 = (v + h) / 64f;
        return new Face(new float[][] {tl, bl, br, tr},
                new float[][] {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}});
    }
}
