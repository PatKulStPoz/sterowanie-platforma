package platformaserver.platform;

import org.jetbrains.annotations.Nullable;
import platformaserver.platform.server.Packets;
import platformaserver.platform.server.PlatformConnection;
import platformaserver.user.User;
import platformaserver.web.WebUser;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public class PlatformHandler {
    private final PlatformData platform;
    private final List<WebUser> watchingUsers = new ArrayList<>();
    @Nullable
    private WebUser controllingUser = null;
    @Nullable
    private PlatformConnection connection;
    private final Collection<String> scheduledCommands = new ArrayList<>();

    @Nullable
    private ReceivedData receivedData;

    public PlatformHandler(PlatformData platform) {
        this.platform = platform;
    }

    public synchronized boolean connectUser(WebUser user) {
        if (this.canView(user.user())) {
            this.watchingUsers.add(user);
        }
        if (this.canControl(user.user()) && this.controllingUser == null) {
            this.controllingUser = user;
            this.updateStatus();
        }

        user.setPlatform(this);
        user.sendStatusUpdate(this.platform);
        if (this.receivedData != null) {
            user.sendConfigAndInitialData(this.receivedData);
        }

        if (this.receivedData != null) {
            this.receivedData.forEach(user::sendTimedData);
        }

        return true;
    }

    public synchronized boolean disconnectUser(WebUser user) {
        this.watchingUsers.remove(user);

        if (this.controllingUser == user) {
            this.controllingUser = null;
        }
        this.updateStatus();

        return true;
    }

    public boolean canView(User user) {
        return true;
    }

    public boolean canControl(User user) {
        return true;
    }

    public void setStatus(PlatformData.Status status, long ping, long lastPingTime) {
        if (this.platform.status == status && this.platform.ping == ping && this.platform.lastPingTime == lastPingTime) {
            return;
        }
        this.platform.status = status;
        this.platform.ping = ping;
        this.platform.lastPingTime = lastPingTime;

        for (var user : List.copyOf(this.watchingUsers)) {
            user.sendStatusUpdate(this.platform);
        }
    }

    public void setPlatformConnection(@Nullable PlatformConnection connection) {
        this.connection = connection;
        if (connection != null) {
            if (this.receivedData != null) {
                this.receivedData.finish(Instant.now()).save();
            }

            this.receivedData = new ReceivedData(this.data().uuid(), Instant.now(), connection.providedData());
            synchronized (this.scheduledCommands) {
                this.scheduledCommands.forEach(x -> connection.send(new Packets.Command(0, x)));
                this.scheduledCommands.clear();
                connection.send(new Packets.Command(0, "stop"));
            }

            for (var user : this.watchingUsers) {
                user.sendConfigAndInitialData(this.receivedData);
            }
        } else {
            if (this.receivedData != null) {
                this.receivedData.finish(Instant.now()).save();
            }

            this.receivedData = null;
        }

        this.updateStatus();
    }

    private void updateStatus() {
        if (this.connection == null) {
            this.setStatus(PlatformData.Status.OFFLINE, -1, this.platform.lastPingTime);
        } else if (this.controllingUser == null) {
            this.setStatus(PlatformData.Status.READY, this.platform.ping, this.platform.lastPingTime);
        } else {
            this.setStatus(PlatformData.Status.CONTROLLED, this.platform.ping, this.platform.lastPingTime);
        }
    }

    public PlatformData data() {
        return this.platform;
    }

    public void executeCommandFrom(WebUser webUser, String value) {
        if (this.controllingUser != webUser) {
            return;
        }

        if (this.connection != null) {
            this.connection.send(new Packets.Command(0, value));
        } else {
            synchronized (this.scheduledCommands) {
                if (this.connection != null) {
                    this.connection.send(new Packets.Command(0, value));
                } else {
                    this.scheduledCommands.add(value);
                }
            }
        }
    }

    public void destroy() {
        for (var user : this.watchingUsers) {
            user.setPlatform(null);
            user.session().close();
        }
        this.watchingUsers.clear();
        this.controllingUser = null;
        if (this.receivedData != null) {
            this.receivedData.finish(Instant.now()).save();
            this.receivedData = null;
        }
    }

    public void handleReceivedCommandOutput(int id, String command) {
        for (var user : this.watchingUsers) {
            user.sendCommandOutput(id, command);
        }
    }

    public void handleReceivedData(Instant now, Map<String, Object> value) {
        for (var user : this.watchingUsers) {
            user.sendTimedData(now, value);
        }
        if (this.receivedData != null) {
            this.receivedData.add(now, value);
        }
    }

    @Nullable
    public ReceivedData receivedData() {
        return receivedData;
    }
}
