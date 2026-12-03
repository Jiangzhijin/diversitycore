package net.aquiferic.diversitycore.command;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

final class UtilityData {
    private static final Gson GSON = new Gson();
    final Map<String, Position> warps = new LinkedHashMap<>();
    final Map<UUID, Profile> profiles = new HashMap<>();

    static final class Profile {
        String name;
        String nickname;
        String indicator;
        long muteUntil;
        Position last;
        final Map<String, Position> homes = new LinkedHashMap<>();
        final java.util.ArrayList<Position> back = new java.util.ArrayList<>();
    }

    record Position(String dimension, double x, double y, double z, float yaw, float pitch) {
        static Position of(ServerPlayer p) {
            return new Position(p.level().dimension().identifier().toString(), p.getX(), p.getY(), p.getZ(),
                p.getYRot(), p.getXRot());
        }
    }

    Profile profile(ServerPlayer player) {
        var profile = profiles.computeIfAbsent(player.getUUID(), ignored -> new Profile());
        profile.name = player.getScoreboardName();
        return profile;
    }

    Profile named(String name) {
        return profiles.values().stream().filter(p -> name.equalsIgnoreCase(p.name)).findFirst().orElse(null);
    }

    static UtilityData load(MinecraftServer server) throws IOException {
        Path file = file(server);
        if (!Files.exists(file)) return new UtilityData();
        try (var reader = Files.newBufferedReader(file)) {
            return java.util.Objects.requireNonNull(GSON.fromJson(reader, UtilityData.class));
        }
    }

    void save(MinecraftServer server) throws IOException {
        Path file = file(server);
        Path temporary = Files.createTempFile(file.getParent(), "diversitycore-commands-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temporary)) {
                GSON.toJson(this, writer);
            }
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("diversitycore-commands.json");
    }
}
