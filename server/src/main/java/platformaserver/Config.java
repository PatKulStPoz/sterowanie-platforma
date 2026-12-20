package platformaserver;

import platformaserver.util.Util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public record Config(
        String httpHost,
        int httpPort,
        String platformHost,
        int platformPort
) {
    public static Config INSTANCE;

    static {
        Config config;
        var path = Path.of("config.json");

        try {
            config = Util.GSON.fromJson(Files.readString(path), Config.class);
            assert config != null;
        } catch (Throwable e) {
            config = new Config("0.0.0.0", 7070, "0.0.0.0", 7071);
        }

        try {
            Files.writeString(path, Util.GSON.toJson(config),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.SYNC);
        } catch (IOException e) {

        }
        INSTANCE = config;
    }
}
