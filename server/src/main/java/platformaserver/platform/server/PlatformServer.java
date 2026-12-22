package platformaserver.platform.server;

import platformaserver.Config;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PlatformServer {
    private static ServerSocket socketServer;
    private static final List<PlatformConnection> CONNECTIONS = Collections.synchronizedList(new ArrayList<>());

    public static void init() throws Exception {
        socketServer = new ServerSocket(Config.INSTANCE.platformPort(), 0, InetAddress.getByName( Config.INSTANCE.platformHost()));

        var thread = new Thread(() -> {
            while (!socketServer.isClosed()) {
                try {
                    var connection = new PlatformConnection(socketServer.accept(), CONNECTIONS::remove);
                    var t = new Thread(connection::socketLoop) {

                    };
                    connection.setThread(t);
                    t.start();
                    CONNECTIONS.add(connection);
                } catch (Throwable _) {

                }
            }
        });

        thread.setDaemon(true);
        thread.setName("Platform Server");
        thread.start();
    }

    public static void stop() {
        if (socketServer == null) {
            return;
        }

        CONNECTIONS.forEach(PlatformConnection::disconnect);

        try {
            socketServer.close();
        } catch (IOException e) {

        }

        socketServer = null;
    }

}
