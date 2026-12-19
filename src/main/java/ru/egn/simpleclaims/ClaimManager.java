package ru.egn.simpleclaims;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.lang.reflect.Type;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Хранилище приватов: загружается при старте сервера, сохраняется при каждом изменении. */
public class ClaimManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static final int MAX_CLAIMS_PER_PLAYER = 10;
    public static final int MAX_SIZE = 128;

    private static final Map<String, List<Claim>> claims = new HashMap<>();

    public static List<Claim> claimsIn(String dimension) {
        return claims.computeIfAbsent(dimension, k -> new ArrayList<>());
    }

    public static Claim get(String dimension, int x, int z) {
        for (Claim c : claimsIn(dimension)) {
            if (c.contains(dimension, x, z)) return c;
        }
        return null;
    }

    public static Claim byName(String name) {
        for (List<Claim> list : claims.values()) {
            for (Claim c : list) {
                if (c.name.equalsIgnoreCase(name)) return c;
            }
        }
        return null;
    }

    public static int countByOwner(java.util.UUID owner) {
        int n = 0;
        for (List<Claim> list : claims.values()) {
            for (Claim c : list) {
                if (c.isOwner(owner)) n++;
            }
        }
        return n;
    }

    public static void add(Claim claim) {
        claimsIn(claim.dimension).add(claim);
    }

    public static boolean remove(Claim claim) {
        return claimsIn(claim.dimension).remove(claim);
    }

    public static Map<String, List<Claim>> view() {
        return claims;
    }

    public static void save(MinecraftServer server) {
        try {
            Path dir = server.getWorldPath(LevelResource.ROOT_DOT_MINECRAFT);
            Path file = dir.resolve("simpleclaims.json");
            Files.createDirectories(dir);
            Files.writeString(file, GSON.toJson(claims), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[SimpleClaims] Не удалось сохранить приваты: " + e.getMessage());
        }
    }

    public static void load(MinecraftServer server) {
        claims.clear();
        try {
            Path file = server.getWorldPath(LevelResource.ROOT_DOT_MINECRAFT).resolve("simpleclaims.json");
            if (Files.exists(file)) {
                Type type = new TypeToken<Map<String, List<Claim>>>() {}.getType();
                Map<String, List<Claim>> data = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), type);
                if (data != null) claims.putAll(data);
            }
        } catch (Exception e) {
            System.err.println("[SimpleClaims] Не удалось загрузить приваты: " + e.getMessage());
        }
    }
}
