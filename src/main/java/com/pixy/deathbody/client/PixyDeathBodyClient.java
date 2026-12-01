package com.pixy.deathbody.client;

import com.pixy.deathbody.core.BodyConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.network.ServerPlayerEntity;

import java.nio.file.Path;

public final class PixyDeathBodyClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Path configFile = FabricLoader.getInstance().getConfigDir().resolve("pixydeathbody.json");
        BodyManager manager = new BodyManager(configFile, BodyConfig.load(configFile));
        BodyRenderer renderer = new BodyRenderer(manager);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> manager.onJoin(client));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> manager.onLeave());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> manager.onLeave());
        ClientTickEvents.END_CLIENT_TICK.register(manager::tick);

        // Your own world (also when opened to LAN): the built-in server reports every death,
        // however far away the player is. Capture on the server thread, finish on the client thread.
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity player) {
                BodyManager.Death death = new BodyManager.Death(
                        player.getUuid(), player.getGameProfile(),
                        player.getX(), player.getY(), player.getZ(), player.bodyYaw,
                        player.getEntityWorld().getRegistryKey().getValue().toString());
                MinecraftClient client = MinecraftClient.getInstance();
                client.execute(() -> manager.record(client, death));
            }
        });

        WorldRenderEvents.BEFORE_ENTITIES.register(renderer::render);
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess) -> BodyCommands.register(dispatcher, manager));
    }
}
