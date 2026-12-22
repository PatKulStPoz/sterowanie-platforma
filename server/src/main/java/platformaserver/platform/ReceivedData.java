package platformaserver.platform;

import com.google.gson.annotations.SerializedName;
import org.jetbrains.annotations.Nullable;
import platformaserver.util.Util;

import java.io.DataInput;
import java.io.DataOutput;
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

public record ReceivedData(
        UUID platform,
        @SerializedName("session_start") Instant sessionStart,
        @SerializedName("session_end") @Nullable Instant sessionEnd,
        List<ReceivedData.Config> types,
        List<Entry> entries) {
    public ReceivedData(UUID uuid, Instant now, List<ReceivedData.Config> types) {
        this(uuid, now, null, types, new ArrayList<>());
    }

    public void add(Instant instant, Map<String, Object> data) {
        this.entries.add(new Entry(instant, data));
    }

    public void forEach(BiConsumer<Instant, Map<String, Object>> consumer) {
        for (var x : this.entries) {
            consumer.accept(x.at, x.values);
        }
    }

    public ReceivedData finish(Instant sessionEnd) {
        return new ReceivedData(this.platform, this.sessionStart, sessionEnd, List.copyOf(this.types), List.copyOf(this.entries));
    }

    public void save() {
        if (this.entries.isEmpty()) {
            return;
        }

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

    public record Entry(Instant at, Map<String, Object> values) {}

    public record Config(String id, String name, String unit, @SerializedName("update_rate_ms") int updateRateMs, Type type) {
        public enum Type {
            CUSTOM(DataInput::readUTF, (o, v) -> o.writeUTF(String.valueOf(v))),
            NUMERIC(DataInput::readDouble, DataOutput::writeDouble);

            private final Reader reader;
            private final Writer writer;

            <T> Type(Reader reader, Writer<T> writer) {
                this.reader = reader;
                this.writer = writer;
            }

            public Object read(DataInput input) throws IOException {
                return this.reader.read(input);
            }

            public void write(DataOutput output, Object value) throws IOException {
                this.writer.write(output, value);
            }

            private interface Reader {
                Object read(DataInput input) throws IOException;
            }

            private interface Writer<T> {
                void write(DataOutput output, T data) throws IOException;
            }
        }
    }
}
