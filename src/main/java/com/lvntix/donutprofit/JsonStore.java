package com.lvntix.donutprofit;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.*;
import java.io.IOException;
import java.util.function.Supplier;

/** Never logs file contents, exceptions or credentials. Preserve invalid originals. */
public final class JsonStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static <T> T load(Path path, Class<T> type, Supplier<T> defaults) {
        if (!Files.exists(path)) return defaults.get();
        try (var reader = Files.newBufferedReader(path)) {
            T result = GSON.fromJson(reader, type);
            if (result == null) throw new IOException();
            if (result instanceof Config c) c.normalize();
            if (result instanceof Ledger l) l.validate();
            return result;
        } catch (Exception ignored) {
            try { Files.copy(path, path.resolveSibling(path.getFileName() + ".corrupt-" + System.currentTimeMillis())); }
            catch (Exception alsoIgnored) { }
            return defaults.get();
        }
    }
    public static boolean save(Path path, Object value) {
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        try {
            Files.createDirectories(path.getParent());
            try (var writer = Files.newBufferedWriter(temp)) { GSON.toJson(value, writer); }
            try { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING); }
            return true;
        } catch (Exception ignored) { return false; }
    }
}
