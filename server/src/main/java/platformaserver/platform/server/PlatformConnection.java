package platformaserver.platform.server;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private static final Logger LOGGER = LoggerFactory.getLogger("PlatformConnection");
    public static final int PING_INTERVAL_MS = 1_500;

    private final Socket socket;
    private final Consumer<PlatformConnection> cleanup;
    private final Collection<Packet<PlatformConnection>> sendingQueue = Collections.synchronizedCollection(new ArrayDeque<>());
    private long ping = -1;
    private long lastPingSent = -2;
    private long lastPingReceived = -1;
    private PlatformHandler handler;
    private List<ReceivedData.Config> providedData = List.of();
    Map<Integer, TypedRead> typedDataReaderByRawId = new HashMap<>();
    Map<String, TypedRead> typedDataReaderById = new HashMap<>();
    private Thread thread;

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
                this.handler.handleReceivedData(Instant.now(), Map.of("ping", this.ping));
            }
        } else if (packet instanceof Packets.Command(int id, String command)) {
            this.handler.handleReceivedCommandOutput(id, command);
        } else if (packet instanceof Packets.UpdateData(long time, Map<String, Object> value)) {
            this.handler.handleReceivedData(Instant.ofEpochMilli(time), value);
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
                // Rozmiar pakietu, nie jest potrzebny do odczytu danych logowania.
                inputStream.readShort();

                // 'Plat' w ascii.
                if (inputStream.readInt() != 0x506C6174) {
                    this.disconnect();
                    return;
                }

                if (inputStream.readUnsignedShort() != 1) {
                    this.disconnect();
                    LOGGER.warn("Unsupported platform version tried to connect! {}", this.socket);
                    return;
                }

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
                    var rawId = inputStream.readUnsignedShort();
                    if (rawId == 0xFFFF) {
                        break;
                    }

                    var id = inputStream.readUTF();
                    var name = inputStream.readUTF();
                    var unit = inputStream.readUTF();
                    var updateRate = inputStream.readInt();
                    var type = ReceivedData.Config.Type.values()[inputStream.readUnsignedByte()];

                    providedData.add(new ReceivedData.Config(id, name, unit, updateRate, type));

                    var read = new TypedRead(rawId, id, type);
                    this.typedDataReaderByRawId.put(rawId, read);
                    this.typedDataReaderById.put(id, read);
                }

                this.providedData = providedData;
                this.handler = handler;
                this.handler.setPlatformConnection(this);
                LOGGER.info("Platform {} has been connected via {}!", this.handler.data().uuid(), this.socket);
                LOGGER.info("It provides:");
                for (var x : providedData) {
                    LOGGER.info(" - {} ({}) of type {} in {}", x.name(), x.id(), x.type(), x.unit());
                }
            }

            int readPacketLength = -1;
            while (!this.socket.isClosed()) {
                if (inputStream.available() > 0) {
                    if (readPacketLength == -1 && inputStream.available() >= 2) {
                        readPacketLength = inputStream.readShort();
                    }

                    if (readPacketLength != -1 && inputStream.available() >= readPacketLength) {
                        this.handle(Packets.HANDLER.readPacket(inputStream, this));
                        readPacketLength = -1;
                    }
                }

                this.tick();

                synchronized (this.sendingQueue) {
                    for (var packet : this.sendingQueue) {
                        Packets.HANDLER.writePacket(outputStream, this, packet);
                    }
                    this.sendingQueue.clear();
                }

                Thread.yield();
                LockSupport.parkNanos("loop-handler", 100000L);
            }
            LOGGER.info("{} for platform {} closed!", socket, this.handler != null ? this.handler.data().uuid() : "<null>");
        } catch (Throwable e) {
            LOGGER.error("Exception thrown for {} for platform {}!", socket, this.handler != null ? this.handler.data().uuid() : "<null>", e);
        } finally {
            if (this.handler != null) {
                this.handler.setPlatformConnection(null);
            }
            this.disconnect();
        }
    }

    private void tick() {
        if (System.currentTimeMillis() - this.lastPingReceived > PING_INTERVAL_MS && this.lastPingSent < this.lastPingReceived) {
            this.lastPingSent = System.currentTimeMillis();
            this.send(new Packets.Ping(this.lastPingSent));
        } else if (System.currentTimeMillis() - this.lastPingSent > PING_INTERVAL_MS * 5 && this.lastPingSent > this.lastPingReceived) {
            this.disconnect();
        }
    }

    public List<ReceivedData.Config> providedData() {
        return this.providedData;
    }

    public void setThread(Thread t) {
        this.thread = t;
        t.setName("Socket " + this.socket.getPort());
    }

    record TypedRead(int rawId, String id, ReceivedData.Config.Type type) {}
}
