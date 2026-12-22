package platformaserver.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.javalin.websocket.WsBinaryMessageContext;
import io.javalin.websocket.WsMessageContext;
import org.eclipse.jetty.websocket.api.Callback;
import org.eclipse.jetty.websocket.api.Session;
import org.jetbrains.annotations.Nullable;
import platformaserver.platform.PlatformData;
import platformaserver.platform.PlatformHandler;
import platformaserver.platform.ReceivedData;
import platformaserver.user.User;
import platformaserver.util.Util;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class WebUser {
    private final User user;
    private final Session session;
    volatile int missedHeartbeats;
    private PlatformHandler platformHandler;

    public WebUser(User user, Session session) {
        this.user = user;
        this.session = session;
    }

    public User user() {
        return this.user;
    }

    public Session session() {
        return this.session;
    }

    public void setPlatform(PlatformHandler platformHandler) {
        this.platformHandler = platformHandler;
    }

    public PlatformHandler platformHandler() {
        return platformHandler;
    }

    public void handleMessage(WsMessageContext ctx) {
        var json = ctx.messageAsClass(JsonObject.class);

        var type = json.getAsJsonPrimitive("type").getAsString();

        if (type.equals("command")) {
            this.platformHandler.executeCommandFrom(this, json.getAsJsonPrimitive("value").getAsString());
        } else if (type.equals("heartbeat")) {
            this.missedHeartbeats--;
        }
    }

    public void handleBinaryMessage(WsBinaryMessageContext ctx) {
    }

    public void sendStatusUpdate(PlatformData data) {
        this.send("status_update", obj -> {
            obj.addProperty("status", data.status().toString());
            obj.addProperty("ping", data.ping());
            obj.addProperty("last_ping_time", data.lastPingTime());
        });
    }

    public void sendCommandOutput(int id, String command) {
        this.send("command_output", obj -> {
            obj.addProperty("id", id);
            obj.addProperty("value", command);
        });
    }

    public void sendTimedData(Instant now, Map<String, Object> value) {
        this.send("data", obj -> writeDataObject(obj, now, value));
    }

    private void send(String type, Consumer<JsonObject> objectConsumer) {
        var obj = new JsonObject();
        obj.addProperty("type", type);
        objectConsumer.accept(obj);

        this.session.sendText(obj.toString(), Callback.NOOP);
    }

    public void sendConfigAndInitialData(ReceivedData data) {
        this.send("config", obj -> obj.add("entries", Util.GSON.toJsonTree(data.types())));
        if (!data.entries().isEmpty()) {
            this.send("data_initial", base -> {
                var arr = new JsonArray();
                data.forEach((now, value) -> {
                    var obj = new JsonObject();
                    writeDataObject(obj, now, value);
                    arr.add(obj);
                });

                base.add("values", arr);
            });
        }
    }

    private static void writeDataObject(JsonObject obj, Instant now, Map<String, Object> value) {
        obj.addProperty("at", now.toString());
        var valueMap = new JsonObject();
        for (var key : value.keySet()) {
            switch(value.get(key)) {
                case Number val -> valueMap.addProperty(key, val);
                case String val -> valueMap.addProperty(key, val);
                default -> valueMap.addProperty(key, value.get(key).toString());
            };
        }
        obj.add("values", valueMap);
    }

    public void disconnect() {
        if (this.platformHandler != null) {
            this.platformHandler.disconnectUser(this);
            this.platformHandler = null;
        }
    }

    public void sendHeartbeat() {
        this.send("heartbeat", _ -> {});
        this.missedHeartbeats++;
    }
}
