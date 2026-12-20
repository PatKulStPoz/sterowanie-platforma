package platformaserver.platform;

import com.google.gson.annotations.SerializedName;
import platformaserver.util.Util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

public record ReceivedData(UUID platform, @SerializedName("session_start") Instant sessionStart, List<ReceivedData.Config> types, List<Entry> entries) {
    public ReceivedData(UUID uuid, Instant now, List<ReceivedData.Config> types) {
        this(uuid, now, types, new ArrayList<>());
    }

    public void add(Instant instant, Map<String, String> data) {
        this.entries.add(new Entry(instant, data));
    }

    public void forEach(BiConsumer<Instant, Map<String, String>> consumer) {
        for (var x : this.entries) {
            consumer.accept(x.instant, x.data);
        }
    }

    public void save() {
        var path = Paths.get("data", platform.toString(), sessionStart.truncatedTo(ChronoUnit.SECONDS).toString().replace(':', '-') + ".json");
        try {
            Files.createDirectories(path.getParent());
        } catch (IOException e) {
            //throw new RuntimeException(e);
        }
        try {
            Files.writeString(path, Util.GSON.toJson(this));
        } catch (IOException e) {
            //throw new RuntimeException(e);
        }
    }

    public record Entry(Instant instant, Map<String, String> data) {}

    public record Config(String id, String name, String unit, int updateRateMs, Type type) {
        public enum Type {
            CUSTOM,
            NUMERIC
        }
    }
}
