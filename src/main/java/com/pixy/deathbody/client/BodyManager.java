package com.pixy.deathbody.client;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.pixy.deathbody.core.BodyConfig;
import com.pixy.deathbody.core.BodyRecord;
import com.pixy.deathbody.core.BodyStore;
import com.pixy.deathbody.core.DeathTracker;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/** Owns the bodies of the current world: detection, skins, lifetime and saving. Client thread only. */
public final class BodyManager {
    private static final int AUTOSAVE_TICKS = 600;
    private static final int GROUND_SEARCH_BLOCKS = 64;

    /** A death as reported by either detection path. */
    public record Death(UUID id, GameProfile profile, double x, double y, double z, float yaw, String dimension) {
    }

    private final Path configFile;
    private BodyConfig config;
    private final BodyStore store = new BodyStore();
    private final DeathTracker tracker = new DeathTracker();
    private final Map<BodyRecord, Supplier<SkinTextures>> skins = new WeakHashMap<>();
    private Path saveFile;
    private int ticksSinceSave;

    BodyManager(Path configFile, BodyConfig config) {
        this.configFile = configFile;
        this.config = config;
    }

    BodyConfig config() {
        return config;
    }

    BodyStore store() {
        return store;
    }

    void reloadConfig() {
        config = BodyConfig.load(configFile);
        store.trim(config.maxBodies);
    }

    void saveConfig() {
        config.clamp();
        config.save(configFile);
        store.trim(config.maxBodies);
    }

    synchronized void onJoin(MinecraftClient client) {
        tracker.reset();
        skins.clear();
        store.clear();
        saveFile = resolveSaveFile(client);
        if (config.persistBodies) {
            store.load(saveFile);
            store.trim(config.maxBodies);
        }
    }

    synchronized void onLeave() {
        save();
        saveFile = null;
        store.clear();
        skins.clear();
        tracker.reset();
    }

    synchronized void save() {
        if (saveFile != null && config.persistBodies) {
            store.save(saveFile);
        }
        ticksSinceSave = 0;
    }

    private static Path resolveSaveFile(MinecraftClient client) {
        if (client.getServer() != null) {
            return client.getServer().getSavePath(WorldSavePath.ROOT).resolve("pixydeathbody_bodies.json");
        }
        String address = client.getCurrentServerEntry() == null ? "unknown" : client.getCurrentServerEntry().address;
        String safe = address.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.-]", "_");
        return FabricLoader.getInstance().getConfigDir().resolve("pixydeathbody").resolve(safe + ".json");
    }

    void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            return;
        }
        boolean ownWorld = client.getServer() != null;
        for (PlayerEntity player : client.world.getPlayers()) {
            boolean dead = player.isDead() && !player.isSpectator();
            if (tracker.update(player.getUuid(), dead) && !ownWorld) {
                // Someone else's server: we only see players that are close enough to be loaded.
                record(client, new Death(player.getUuid(), player.getGameProfile(),
                        player.getX(), player.getY(), player.getZ(), player.bodyYaw,
                        client.world.getRegistryKey().getValue().toString()));
            }
            if (dead && config.spawnBodies && config.hideVanillaDeathAnimation && player != client.player) {
                player.setInvisible(true);
            }
        }

        if (!client.isPaused()) {
            store.tick(config.bodyLifetimeSeconds);
            if (++ticksSinceSave >= AUTOSAVE_TICKS || (store.isDirty() && ticksSinceSave >= 20)) {
                save();
            }
        }
    }

    /** Creates a body for a death. Returns false if disabled or already recorded. */
    boolean record(MinecraftClient client, Death death) {
        if (!config.spawnBodies || client.world == null || client.getNetworkHandler() == null) {
            return false;
        }
        // Prefer the profile the client is already rendering the player with: it carries the skin.
        PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(death.id());
        GameProfile profile = entry != null ? entry.getProfile() : death.profile();
        Property textures = textures(profile);
        if (textures == null) {
            textures = textures(death.profile());
        }
        if (textures == null && client.player != null && death.id().equals(client.player.getUuid())) {
            textures = textures(client.getGameProfile());
        }

        BodyRecord body = new BodyRecord();
        body.playerId = death.id().toString();
        body.playerName = profile.name();
        if (textures != null) {
            body.textureValue = textures.value();
            body.textureSignature = textures.signature();
        }
        body.dimension = death.dimension();
        body.x = death.x();
        body.y = death.y();
        body.z = death.z();
        body.restY = death.y();
        if (config.snapToGround && death.dimension().equals(client.world.getRegistryKey().getValue().toString())) {
            body.restY = groundBelow(client.world, death.x(), death.y(), death.z());
        }
        body.yaw = death.yaw();
        body.separateParts = config.separateParts;

        if (!store.add(body, config.maxBodies)) {
            return false;
        }
        if (entry != null) {
            SkinTextures live = entry.getSkinTextures();
            // keep the live skin for this session when the profile has nothing to rebuild it from
            if (textures == null) {
                skins.put(body, () -> live);
            }
        }
        return true;
    }

    private static Property textures(GameProfile profile) {
        if (profile == null) {
            return null;
        }
        return profile.properties().get("textures").stream().findFirst().orElse(null);
    }

    /** The body's own skin, rebuilt from the saved profile (also after a restart). */
    SkinTextures skin(MinecraftClient client, BodyRecord body) {
        return skins.computeIfAbsent(body, record -> {
            ImmutableMultimap<String, Property> properties = record.textureValue == null
                    ? ImmutableMultimap.of()
                    : ImmutableMultimap.of("textures",
                            new Property("textures", record.textureValue, record.textureSignature));
            GameProfile profile = new GameProfile(record.uuid(), record.playerName, new PropertyMap(properties));
            return client.getSkinProvider().supplySkinTextures(profile, false);
        }).get();
    }

    /** Top of the first solid surface at or below the death position; the position itself if none. */
    private static double groundBelow(World world, double x, double y, double z) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int start = (int) Math.floor(y + 0.01);
        for (int by = start; by > start - GROUND_SEARCH_BLOCKS; by--) {
            pos.set((int) Math.floor(x), by, (int) Math.floor(z));
            BlockState state = world.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(world, pos);
            if (!shape.isEmpty()) {
                double top = by + shape.getMax(Direction.Axis.Y);
                if (top <= y + 0.6) {
                    return top;
                }
            }
        }
        return y;
    }
}
