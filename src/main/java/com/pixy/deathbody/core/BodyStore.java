package com.pixy.deathbody.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The list of bodies for the current world, with JSON persistence. Thread safe. */
public final class BodyStore {
    /** A second report for the same player inside this window is the same death. */
    private static final long DUPLICATE_WINDOW_TICKS = 20;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final List<BodyRecord> bodies = new ArrayList<>();
    private boolean dirty;

    public synchronized boolean add(BodyRecord record, int maxBodies) {
        for (BodyRecord other : bodies) {
            if (other.playerId.equals(record.playerId)
                    && other.dimension.equals(record.dimension)
                    && other.ageTicks < DUPLICATE_WINDOW_TICKS) {
                return false;
            }
        }
        bodies.add(record);
        trim(maxBodies);
        dirty = true;
        return true;
    }

    public synchronized void trim(int maxBodies) {
        while (bodies.size() > maxBodies) {
            bodies.remove(0);
            dirty = true;
        }
    }

    public synchronized void tick(int lifetimeSeconds) {
        for (BodyRecord body : bodies) {
            body.ageTicks++;
        }
        if (lifetimeSeconds > 0 && bodies.removeIf(b -> b.ageTicks >= lifetimeSeconds * 20L)) {
            dirty = true;
        }
    }

    public synchronized int removeIf(Predicate<BodyRecord> filter) {
        int before = bodies.size();
        bodies.removeIf(filter);
        int removed = before - bodies.size();
        dirty |= removed > 0;
        return removed;
    }

    /** A copy that is safe to iterate while the store changes. */
    public synchronized List<BodyRecord> snapshot() {
        return new ArrayList<>(bodies);
    }

    public synchronized int size() {
        return bodies.size();
    }

    public synchronized boolean isDirty() {
        return dirty;
    }

    public synchronized void clear() {
        bodies.clear();
        dirty = false;
    }

    public synchronized void load(Path file) {
        clear();
        if (!Files.exists(file)) {
            return;
        }
        try {
            BodyRecord[] read = GSON.fromJson(Files.readString(file), BodyRecord[].class);
            if (read != null) {
                for (BodyRecord record : read) {
                    if (record != null && record.isValid()) {
                        bodies.add(record);
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[PIXY Death Body] Could not read " + file + ": " + e.getMessage());
            try {
                Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // nothing else we can do; the original is only overwritten on the next save
            }
        }
    }

    public synchronized void save(Path file) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temp, GSON.toJson(bodies));
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
        } catch (IOException e) {
            System.err.println("[PIXY Death Body] Could not save " + file + ": " + e.getMessage());
        }
    }
}
