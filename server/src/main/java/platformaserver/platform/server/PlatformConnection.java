package platformaserver.platform.server;

import platformaserver.platform.PlatformHandler;
import platformaserver.platform.PlatformManager;
import platformaserver.platform.ReceivedData;
import platformaserver.util.packet.Packet;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;

public class PlatformConnection {
    public static final int PING_INTERVAL_MS = 5_000;

    private final Socket socket;
    private final Consumer<PlatformConnection> cleanup;
    private final Collection<Packet> sendingQueue = Collections.synchronizedCollection(new ArrayDeque<>());
    private long ping = -1;
    private long lastPingSent = -2;
    private long lastPingReceived = -1;
    private PlatformHandler handler;
    private List<ReceivedData.Config> providedData = List.of();

    public PlatformConnection(Socket socket, Consumer<PlatformConnection> cleanup) throws SocketException {
        this.socket = socket;
        this.cleanup = cleanup;
        socket.setKeepAlive(true);
        socket.setTcpNoDelay(true);
    }

    private void handle(Packet packet) {
        if (packet instanceof Packets.Ping(long data)) {
            this.lastPingReceived = System.currentTimeMillis();
            var oldPing = this.ping;
            this.ping = this.lastPingReceived - data;
            this.handler.setStatus(this.handler.data().status(), this.ping, this.lastPingReceived);
            if (this.ping != oldPing) {
                this.handler.handleReceivedData(Instant.now(), Map.of("ping", String.valueOf(this.ping)));
            }
        } else if (packet instanceof Packets.Command(int id, String command)) {
            this.handler.handleReceivedCommandOutput(id, command);
        } else if (packet instanceof Packets.UpdateData(Map<String, String> value)) {
            this.handler.handleReceivedData(Instant.now(), value);
        }
    }

    public void disconnect() {
        try {
            this.socket.close();
        } catch (IOException e) {
            // Ignore
        }
        this.cleanup.accept(this);
    }

    public void send(Packet packet) {
        this.sendingQueue.add(packet);
    }

    public void socketLoop() {
        try {
            var inputStream = new DataInputStream(this.socket.getInputStream());
            var outputStream = new DataOutputStream(this.socket.getOutputStream());

            { // Auth
                // Rozmiar pakietu, ale nie jest potrzebny w javie do odczytu poprawnego.
                inputStream.readShort();
                var uuid = new UUID(inputStream.readLong(), inputStream.readLong());
                var handler = PlatformManager.getPlatform(uuid);

                // Todo: Chociaż proste szyfrowanie by się przydało,
                // 1 para kluczy prywatny/publiczny, a potem szyfr kluczem (lub dwoma) symetrycznymi dla sesji.

                if (handler == null) {
                    return;
                }

                inputStream.readShort();
                var providedData = new ArrayList<ReceivedData.Config>();

                providedData.add(new ReceivedData.Config("ping", "Ping", "ms", PING_INTERVAL_MS, ReceivedData.Config.Type.NUMERIC));

                while (true) {
                    var id = inputStream.readUTF();
                    if (id.isEmpty()) {
                        break;
                    }

                    var name = inputStream.readUTF();
                    var unit = inputStream.readUTF();
                    var updateRate = inputStream.readInt();
                    var type = ReceivedData.Config.Type.values()[inputStream.readUnsignedByte()];

                    providedData.add(new ReceivedData.Config(id, name, unit, updateRate, type));
                }

                this.providedData = providedData;
                this.handler = handler;
                this.handler.setPlatformConnection(this);
            }

            while (!this.socket.isClosed()) {
                if (inputStream.available() > 0) {
                    this.handle(Packets.HANDLER.readPacket(inputStream));
                }

                this.tick();

                synchronized (this.sendingQueue) {
                    for (var packet : this.sendingQueue) {
                        Packets.HANDLER.writePacket(outputStream, packet);
                    }
                    this.sendingQueue.clear();
                }

                Thread.yield();
                LockSupport.parkNanos("loop-handler", 100000L);
            }
        } catch (Throwable e) {
            e.printStackTrace();
        } finally {
            try {
                if (this.handler != null) {
                    this.handler.setPlatformConnection(null);
                }
                this.socket.close();
            } catch (IOException _) {}
        }
    }

    private void tick() {
        var timeSinceLastPing = System.currentTimeMillis() - this.lastPingReceived;
        if (timeSinceLastPing > PING_INTERVAL_MS && this.lastPingSent < this.lastPingReceived) {
            this.lastPingSent = System.currentTimeMillis();
            this.send(new Packets.Ping(this.lastPingSent));
        } else if (timeSinceLastPing > PING_INTERVAL_MS * 3 && this.lastPingSent > this.lastPingReceived) {
            this.disconnect();
        }
    }

    public List<ReceivedData.Config> providedData() {
        return this.providedData;
    }
}
