package platformaserver.platform;

import com.google.gson.reflect.TypeToken;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import platformaserver.user.User;
import platformaserver.util.Util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;

public class PlatformManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(PlatformManager.class);

    private static boolean initialized = false;
    private static final List<PlatformData> platforms = new ArrayList<>();
    private static final Map<UUID, PlatformHandler> handlers = new HashMap<>();

    public static Collection<PlatformData> getPlatformData(User user) {
        return platforms;
    }

    @Nullable
    public static PlatformHandler getPlatform(User user, UUID uuid) {
        var handler = handlers.get(uuid);
        return handler != null && handler.canView(user) ? handler : null;
    }

    @Nullable
    public static PlatformHandler getPlatform(UUID uuid) {
        return handlers.get(uuid);
    }

    public static boolean addPlatform(PlatformData data) {
        if (handlers.containsKey(data.uuid())) {
            return false;
        }

        platforms.add(data);
        var handler = new PlatformHandler(data);
        handlers.put(data.uuid(), handler);
        handler.setStatus(PlatformData.Status.OFFLINE, -1, data.lastPingTime);

        return true;
    }

    public static void loadAndInit() {
        if (initialized) {
            return;
        }

        try {
            Util.GSON.fromJson(Files.readString(Path.of("platforms.json")), new TypeToken<List<PlatformData>>() {})
                    .forEach(PlatformManager::addPlatform);
        } catch (Throwable e) {
            LOGGER.warn("Failed to load platform data", e);
        }
        initialized = true;
        save();
    }

    public static void save() {
        if (!initialized) {
            return;
        }

        try {
            Files.writeString(Path.of("platforms.json"), Util.GSON.toJson(platforms).toString(),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.SYNC);
        } catch (Throwable e) {
            LOGGER.warn("Failed to save platform data", e);
        }
    }

    public static void remove(UUID uuid) {
        var handler = handlers.get(uuid);
        if (handler == null) {
            return;
        }

        handler.destroy();
        handlers.remove(uuid);
        platforms.remove(handler.data());
    }
}
