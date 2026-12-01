package com.pixy.deathbody.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** User settings, stored as JSON in config/pixydeathbody.json. */
public final class BodyConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public boolean spawnBodies = true;
    public boolean separateParts = true;
    public boolean persistBodies = true;
    /** Seconds of play time before a body is removed. 0 keeps it forever. */
    public int bodyLifetimeSeconds = 600;
    /** Oldest bodies are removed beyond this count. */
    public int maxBodies = 50;
    public boolean snapToGround = true;
    public boolean shadows = true;
    public boolean hideVanillaDeathAnimation = true;
    public int renderDistanceBlocks = 96;
    /** Length of the fall animation in ticks (20 ticks = 1 second). 0 disables it. */
    public int collapseTicks = 14;

    public static BodyConfig load(Path file) {
        BodyConfig config = new BodyConfig();
        if (Files.exists(file)) {
            try {
                BodyConfig read = GSON.fromJson(Files.readString(file), BodyConfig.class);
                if (read != null) {
                    config = read;
                }
            } catch (IOException | RuntimeException e) {
                System.err.println("[PIXY Death Body] Bad config, using defaults: " + e.getMessage());
                return config; // leave the broken file in place so it can be repaired
            }
        }
        config.clamp();
        config.save(file);
        return config;
    }

    public void clamp() {
        bodyLifetimeSeconds = Math.max(0, bodyLifetimeSeconds);
        maxBodies = Math.max(1, Math.min(500, maxBodies));
        renderDistanceBlocks = Math.max(16, Math.min(512, renderDistanceBlocks));
        collapseTicks = Math.max(0, Math.min(100, collapseTicks));
    }

    public void save(Path file) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(file, GSON.toJson(this));
        } catch (IOException e) {
            System.err.println("[PIXY Death Body] Could not save config: " + e.getMessage());
        }
    }
}
