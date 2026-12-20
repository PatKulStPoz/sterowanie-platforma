package platformaserver.user;

import com.google.gson.reflect.TypeToken;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import platformaserver.util.Util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UserManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserManager.class);

    private static final Map<String, User> users = new HashMap<>();
    private static boolean initialized = false;

    @Nullable
    public static User getUser(String login, String password) {
        var user = users.get(login);

        return user.checkPassword(password) ? user : null;
    }

    public static void loadAndInit() {
        if (initialized) {
            return;
        }

        try {
            for (var user : Util.GSON.fromJson(Files.readString(Path.of("./users.json")), new TypeToken<List<User>>() {})) {
                users.put(user.login(), user);
            }
        } catch (Throwable e) {
            LOGGER.warn("Failed to load user data", e);
            throw new IllegalStateException(e);
        }
        initialized = true;
    }

    public static void save() {
        if (!initialized) {
            return;
        }

        try {
            Files.writeString(Path.of("./users.json"), Util.GSON.toJson(users.values()),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.SYNC);
        } catch (Throwable e) {
            LOGGER.warn("Failed to save platform data", e);
        }
    }
}
