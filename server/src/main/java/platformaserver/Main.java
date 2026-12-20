package platformaserver;

import platformaserver.platform.PlatformManager;
import platformaserver.platform.server.PlatformServer;
import platformaserver.user.UserManager;
import platformaserver.web.WebMain;

public class Main {
    static void main(String[] args) throws Exception {
        WebMain.init();
        PlatformManager.loadAndInit();
        UserManager.loadAndInit();
        PlatformServer.init();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            PlatformManager.save();
            UserManager.save();
        }));
    }
}
