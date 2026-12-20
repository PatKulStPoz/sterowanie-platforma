package platformaserver.web;

import io.javalin.Javalin;
import io.javalin.http.ContentType;
import io.javalin.http.Context;
import io.javalin.http.Header;
import io.javalin.http.HttpResponseException;
import io.javalin.http.servlet.JavalinServletContextKt;
import io.javalin.json.JavalinGson;
import io.javalin.rendering.template.JavalinJte;
import io.javalin.websocket.WsConnectContext;
import org.eclipse.jetty.websocket.api.Session;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import platformaserver.Config;
import platformaserver.platform.PlatformData;
import platformaserver.platform.PlatformManager;
import platformaserver.user.User;
import platformaserver.user.UserManager;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

public class WebMain {
    private static final Map<Session, WebUser> webUsers = new ConcurrentHashMap<>();

    public static void init() {
        var app = Javalin.create(config -> {
            config.fileRenderer(new JavalinJte());
            config.jsonMapper(new JavalinGson());
            config.staticFiles.add("static");

            config.routes.beforeMatched(ctx -> {
                if (getUserNullable(ctx) == null) {
                    ctx.header("WWW-Authenticate", "Basic realm=\"Main\", charset=\"UTF-8\"");
                    throw new HttpResponseException(401, "Login required");
                }
            });

            config.routes.wsBeforeUpgrade(ctx -> {
                if (getUserNullable(ctx) == null) {
                    throw new HttpResponseException(401, "Login required");
                }
            });

            config.routes.get("/", ctx -> {
                var user = getUserOrThrow(ctx);
                ctx.render("page/index.jte", Map.of(
                        "platforms", PlatformManager.getPlatformData(user),
                        "user", user
                ));
            });
            config.routes.get("/platform/{uuid}", ctx -> {
                var user = getUserOrThrow(ctx);
                var platform = PlatformManager.getPlatform(user, UUID.fromString(ctx.pathParam("uuid")));

                if (platform == null) {
                    throw new HttpResponseException(404, "Platform not found!");
                }

                ctx.render("page/platform.jte", Map.of(
                        "platform", platform.data(),
                        "user", user
                ));
            });

            config.routes.get("api/platform/{uuid}", ctx -> {
                var user = getUserOrThrow(ctx);
                var platform = PlatformManager.getPlatform(user, UUID.fromString(ctx.pathParam("uuid")));

                if (platform == null) {
                    throw new HttpResponseException(404, "{}");
                }

                ctx.contentType(ContentType.JSON);
                ctx.json(platform.data());
            });

            config.routes.delete("api/platform/{uuid}", ctx -> {
                var user = getUserOrThrow(ctx);
                var platform = PlatformManager.getPlatform(user, UUID.fromString(ctx.pathParam("uuid")));

                if (platform == null) {
                    throw new HttpResponseException(404, "{}");
                }

                ctx.contentType(ContentType.JSON);
                ctx.json(platform.data());

                PlatformManager.remove(platform.data().uuid());
            });

            record ModifiablePlatformProperties(String name, String owner) {
                private void apply(PlatformData data) {
                    if (name != null) data.setName(name);
                    if (owner != null) data.setOwner(owner);
                }
            }

            config.routes.post("/api/platform/new", ctx -> {
                var user = getUserOrThrow(ctx);
                UUID uuid = UUID.randomUUID();
                while (PlatformManager.getPlatform(uuid) != null) {
                    uuid = UUID.randomUUID();
                }

                var platform = new PlatformData(uuid);
                platform.setOwner(user.login());
                ctx.bodyAsClass(ModifiablePlatformProperties.class).apply(platform);
                PlatformManager.addPlatform(platform);
                
                ctx.contentType(ContentType.JSON);
                ctx.json(platform);

                PlatformManager.save();
            });

            config.routes.post("/api/platform/{uuid}", ctx -> {
                var user = getUserOrThrow(ctx);
                var platform = PlatformManager.getPlatform(user, UUID.fromString(ctx.pathParam("uuid")));
                if (platform == null) {
                    throw new HttpResponseException(404, "{}");
                }
                ctx.bodyAsClass(ModifiablePlatformProperties.class).apply(platform.data());
                ctx.contentType(ContentType.JSON);
                ctx.json(platform.data());

                PlatformManager.save();
            });

            config.routes.get("/api/platforms", ctx -> {
                var user = getUserOrThrow(ctx);
                var platform = PlatformManager.getPlatformData(user);

                if (platform == null) {
                    throw new HttpResponseException(404, "[]");
                }

                ctx.contentType(ContentType.JSON);
                ctx.json(platform);
            });


            config.routes.ws("/api/platform/{uuid}/ws", wsConfig -> {

                wsConfig.onConnect(ctx -> {
                    var user = getWebsocketUserOrThrow(ctx);
                    var platform = PlatformManager.getPlatform(user, UUID.fromString(ctx.pathParam("uuid")));
                    if (platform == null) {
                        throw new HttpResponseException(404, "Platform not found!");
                    }

                    ctx.enableAutomaticPings(10, TimeUnit.SECONDS);

                    var webUser = new WebUser(user, ctx.session);
                    webUsers.put(ctx.session, webUser);
                    webUser.setPlatform(platform);
                    platform.connectUser(webUser);
                });

                wsConfig.onMessage(ctx -> {
                    var user = webUsers.get(ctx.session);
                    if (user == null) {
                        return;
                    }
                    user.handleMessage(ctx);
                });

                wsConfig.onBinaryMessage(ctx -> {
                    var user = webUsers.get(ctx.session);
                    if (user == null) {
                        return;
                    }
                    user.handleBinaryMessage(ctx);
                });

                wsConfig.onError(ctx -> {
                    var user = webUsers.get(ctx.session);
                    if (user == null) {
                        return;
                    }
                    user.disconnect();
                });

                wsConfig.onClose(ctx -> {
                    var user = webUsers.get(ctx.session);
                    if (user == null) {
                        return;
                    }
                    user.disconnect();
                });
            });
        }).start(Config.INSTANCE.httpHost(), Config.INSTANCE.httpPort());

        var hb = new Thread(WebMain::heartbeat);
        hb.setDaemon(true);
        hb.setName("Websocket Hearbeat");
        hb.start();
    }

    private static void heartbeat() {
        while (true) {
            synchronized (webUsers) {
                for (var user : List.copyOf(webUsers.values())) {
                    if (user.missedHeartbeats > 3) {
                        webUsers.remove(user.session());
                        user.disconnect();
                    } else {
                        user.sendHeartbeat();
                    }
                }
            }


            LockSupport.parkNanos("ws-heartbeat", 2_000_000_000L);
        }
    }

    private static User getWebsocketUserOrThrow(WsConnectContext ctx) {
        var auth = JavalinServletContextKt.getBasicAuthCredentials(ctx.header(Header.AUTHORIZATION));
        if (auth == null) {
            throw new HttpResponseException(401, "Login Required");
        }

        return UserManager.getUser(auth.getUsername(), auth.getPassword());
    }

    private static User getUserOrThrow(@NotNull Context ctx) {
        var user = getUserNullable(ctx);

        if (user == null) {
            throw new HttpResponseException(401, "Login Required");
        }

        return user;
    }

    @Nullable
    private static User getUserNullable(@NotNull Context ctx) {
        var auth = ctx.basicAuthCredentials();
        if (auth == null) {
            return null;
        }

        return UserManager.getUser(auth.getUsername(), auth.getPassword());
    }
}
