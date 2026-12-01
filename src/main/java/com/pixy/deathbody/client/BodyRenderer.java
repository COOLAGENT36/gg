package com.pixy.deathbody.client;

import com.pixy.deathbody.core.BodyConfig;
import com.pixy.deathbody.core.BodyRecord;
import com.pixy.deathbody.core.DeathPose;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/** Draws each body as textured quads using the dead player's skin. */
final class BodyRenderer {
    /** Vanilla draws players at 0.9375 of a block per 16 skin pixels. */
    private static final float SCALE = 0.9375f / 16f;
    private static final Identifier SHADOW = Identifier.ofVanilla("textures/misc/shadow.png");

    private final BodyManager manager;

    BodyRenderer(BodyManager manager) {
        this.manager = manager;
    }

    void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || context.matrices() == null) {
            return;
        }
        BodyConfig config = manager.config();
        String dimension = client.world.getRegistryKey().getValue().toString();
        Vec3d camera = context.worldState().cameraRenderState.pos;
        double maxSquared = (double) config.renderDistanceBlocks * config.renderDistanceBlocks;
        float partialTick = client.getRenderTickCounter().getTickProgress(false);

        for (BodyRecord body : manager.store().snapshot()) {
            if (!body.dimension.equals(dimension)) {
                continue;
            }
            double dx = body.x - camera.x, dy = body.restY - camera.y, dz = body.z - camera.z;
            if (dx * dx + dy * dy + dz * dz > maxSquared) {
                continue;
            }
            float progress = config.collapseTicks == 0
                    ? 1f : (body.ageTicks + partialTick) / config.collapseTicks;
            draw(context, client, body, dx, dy, dz, Math.min(1f, progress), config.shadows);
        }
    }

    private void draw(WorldRenderContext context, MinecraftClient client, BodyRecord body,
                      double dx, double dy, double dz, float progress, boolean shadows) {
        SkinTextures skin = manager.skin(client, body);
        Identifier texture = skin.body().texturePath();
        List<DeathPose.Quad> quads = DeathPose.pose(skin.model() == PlayerSkinType.SLIM, body.separateParts, progress);
        int light = WorldRenderer.getLightmapCoordinates(
                client.world, BlockPos.ofFloored(body.x, body.restY + 0.3, body.z));
        float facing = -body.yaw;

        MatrixStack matrices = context.matrices();
        matrices.push();
        matrices.translate(dx, dy + 0.002, dz);

        if (shadows) {
            float strength = progress;
            context.commandQueue().submitCustom(matrices, RenderLayers.entityShadow(SHADOW), (entry, consumer) -> {
                float[][] corners = {{-1, -1, 0, 0}, {-1, 1, 0, 1}, {1, 1, 1, 1}, {1, -1, 1, 0}};
                int color = ((int) (110 * strength) << 24) | 0xFFFFFF;
                for (float[] c : corners) {
                    float[] p = DeathPose.rotateY(new float[] {c[0] * 0.7f, 0.001f, c[1] * 1.15f}, facing);
                    vertex(consumer, entry, p[0], p[1], p[2], c[2], c[3], light, color, 0, 1, 0);
                }
            });
        }

        context.commandQueue().submitCustom(matrices, RenderLayers.entityTranslucent(texture), (entry, consumer) -> {
            for (DeathPose.Quad quad : quads) {
                float[] n = DeathPose.rotateY(quad.normal(), facing);
                for (int i = 0; i < 4; i++) {
                    float[] c = DeathPose.rotateY(quad.corners()[i], facing);
                    vertex(consumer, entry, c[0] * SCALE, c[1] * SCALE, c[2] * SCALE,
                            quad.uvs()[i][0], quad.uvs()[i][1], light, 0xFFFFFFFF, n[0], n[1], n[2]);
                }
            }
        });

        matrices.pop();
    }

    private static void vertex(VertexConsumer consumer, MatrixStack.Entry entry, float x, float y, float z,
                               float u, float v, int light, int color, float nx, float ny, float nz) {
        consumer.vertex(entry, x, y, z)
                .color(color)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(light)
                .normal(entry, nx, ny, nz);
    }
}
