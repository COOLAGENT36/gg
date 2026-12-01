package com.pixy.deathbody.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Poses the mesh. At progress 0 the player stands; at progress 1 they lie on their back,
 * centred on the death position, with every part resting on the ground.
 * Output is in skin pixels, in the same axes as {@link PlayerMesh}, before the facing rotation.
 */
public final class DeathPose {
    /** Joint each part turns around, in standing-frame pixels. */
    private static final float[][] PIVOTS = {
            {0, 24, 0}, {0, 18, 0}, {-5, 22, 0}, {5, 22, 0}, {-2, 12, 0}, {2, 12, 0}
    };
    /** Twist around the part's own long axis, degrees (turns the head to one side). */
    private static final float[] TWIST = {14, 0, 0, 0, 0, 0};
    /** Swing in the ground plane once lying, degrees. Negative moves toward the player's right. */
    private static final float[] SWING = {-6, 0, -24, 38, -7, 11};
    /** Tiny height differences so overlapping faces never flicker. */
    private static final float[] LAYER_LIFT = {0.06f, 0.0f, 0.09f, 0.12f, 0.03f, 0.045f};

    public record Quad(boolean outer, float[][] corners, float[][] uvs, float[] normal) {
    }

    private DeathPose() {
    }

    public static List<Quad> pose(boolean slim, boolean separateParts, float progress) {
        float t = Math.max(0, Math.min(1, progress));
        float eased = t * t * (3 - 2 * t);
        List<PlayerMesh.Box> boxes = PlayerMesh.boxes(slim);

        float[] drop = new float[PlayerMesh.PART_COUNT];
        if (separateParts) {
            // every part settles onto the ground on its own
            for (int part = 0; part < PlayerMesh.PART_COUNT; part++) {
                drop[part] = LAYER_LIFT[part] - lowest(boxes, part, true, 1);
            }
        } else {
            // one rigid body: a single shared offset keeps the parts joined
            float low = Float.MAX_VALUE;
            for (int part = 0; part < PlayerMesh.PART_COUNT; part++) {
                low = Math.min(low, lowest(boxes, part, false, 1));
            }
            java.util.Arrays.fill(drop, -low);
        }

        float[] lift = new float[PlayerMesh.PART_COUNT];
        float global = Float.MAX_VALUE;
        for (int part = 0; part < PlayerMesh.PART_COUNT; part++) {
            lift[part] = drop[part] * eased;
            global = Math.min(global, lowest(boxes, part, separateParts, eased) + lift[part]);
        }
        float floorFix = Math.max(0, -global); // nothing may dip below the ground mid-fall

        List<Quad> quads = new ArrayList<>(boxes.size() * 6);
        for (PlayerMesh.Box box : boxes) {
            for (PlayerMesh.Face face : box.faces()) {
                float[][] corners = new float[4][];
                for (int i = 0; i < 4; i++) {
                    float[] c = transform(face.corners()[i], box.part(), separateParts, eased);
                    c[1] += lift[box.part()] + floorFix;
                    corners[i] = c;
                }
                quads.add(new Quad(box.outer(), corners, face.uvs(), normal(corners)));
            }
        }
        return quads;
    }

    private static float lowest(List<PlayerMesh.Box> boxes, int part, boolean separate, float progress) {
        float low = Float.MAX_VALUE;
        for (PlayerMesh.Box box : boxes) {
            if (box.part() != part || !box.outer()) {
                continue;
            }
            for (PlayerMesh.Face face : box.faces()) {
                for (float[] corner : face.corners()) {
                    low = Math.min(low, transform(corner, part, separate, progress)[1]);
                }
            }
        }
        return low;
    }

    private static float[] transform(float[] vertex, int part, boolean separate, float t) {
        float[] pivot = PIVOTS[part];
        float[] local = {vertex[0] - pivot[0], vertex[1] - pivot[1], vertex[2] - pivot[2]};
        if (separate) {
            local = rotateY(local, TWIST[part] * t);
        }
        local = rotateX(local, -90 * t);
        if (separate) {
            local = rotateY(local, SWING[part] * t);
        }
        // the whole body tips backward around the heels, then slides to centre on the death spot
        float[] joint = rotateX(pivot.clone(), -90 * t);
        joint[2] += 16 * t;
        return new float[] {joint[0] + local[0], joint[1] + local[1], joint[2] + local[2]};
    }

    private static float[] rotateX(float[] v, float degrees) {
        double a = Math.toRadians(degrees);
        float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
        return new float[] {v[0], v[1] * cos - v[2] * sin, v[1] * sin + v[2] * cos};
    }

    public static float[] rotateY(float[] v, float degrees) {
        double a = Math.toRadians(degrees);
        float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
        return new float[] {v[0] * cos + v[2] * sin, v[1], -v[0] * sin + v[2] * cos};
    }

    private static float[] normal(float[][] c) {
        float ax = c[1][0] - c[0][0], ay = c[1][1] - c[0][1], az = c[1][2] - c[0][2];
        float bx = c[2][0] - c[0][0], by = c[2][1] - c[0][1], bz = c[2][2] - c[0][2];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        return new float[] {nx / length, ny / length, nz / length};
    }
}
