package platformaserver.platform;

import com.google.gson.annotations.Expose;

import java.util.UUID;

public class PlatformData {
    private final UUID uuid;
    private String name;
    private String owner;

    @Expose(deserialize = false, serialize = false)
    long ping = -1;
    long lastPingTime = -1;
    @Expose(deserialize = false, serialize = false)
    Status status = Status.OFFLINE;

    public PlatformData(UUID uuid) {
        this.name = "Unnamed (" + uuid.toString().substring(0, 8) + ")";
        this.uuid = uuid;
    }

    public UUID uuid() {
        return uuid;
    }

    public Status status() {
        return status;
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setOwner(String owner) {
        this.owner = owner;
    }

    public String owner() {
        return owner;
    }

    public long ping() {
        return ping;
    }

    public long lastPingTime() {
        return lastPingTime;
    }

    public enum Status {
        OFFLINE,
        READY,
        CONTROLLED
    }
}
