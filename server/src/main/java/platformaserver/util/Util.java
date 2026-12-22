package platformaserver.util;

import com.google.gson.*;

import java.lang.reflect.Type;
import java.time.Instant;
import java.util.function.Function;

public class Util {
    public static final Gson GSON = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting()
            .registerTypeAdapter(Instant.class, new StringDeSerializer<>(Instant::toString, Instant::parse))
            .create();


    private record StringDeSerializer<T>(Function<T, String> stringify, Function<String, T> objectify) implements JsonDeserializer<T>, JsonSerializer<T> {
        @Override
        public T deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
            try {
                return objectify.apply(json.getAsString());
            } catch (JsonParseException e) {
                throw e;
            } catch (Throwable e) {
                throw new JsonParseException(e);
            }
        }

        @Override
        public JsonElement serialize(T src, Type typeOfSrc, JsonSerializationContext context) {
            return new JsonPrimitive(stringify.apply(src));
        }
    }
}
