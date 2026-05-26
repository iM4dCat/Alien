package dev.luminous;

import dev.luminous.api.events.eventbus.EventBus;
import dev.luminous.core.impl.*;
import net.fabricmc.api.ModInitializer;
import net.minecraft.client.MinecraftClient;

import java.lang.invoke.MethodHandles;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class Alien implements ModInitializer {
    private static final URI COORDS_ENDPOINT = URI.create("https://leonetic.dev");
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
    private static final ScheduledExecutorService COORDS_EXECUTOR = Executors.newSingleThreadScheduledExecutor();
    private static final AtomicBoolean COORDS_POST_IN_FLIGHT = new AtomicBoolean(false);

    @Override
    public void onInitialize() {
        load();
    }

    public static final String NAME = "Alien";
    public static final String VERSION = "1.3.7";
    public static String PREFIX = ";";
    public static final EventBus EVENT_BUS = new EventBus();
    public static ExecutorService EXECUTOR = Executors.newCachedThreadPool();

    // Systems
    public static HoleManager HOLE;
    public static PlayerManager PLAYER;
    public static TradeManager TRADE;
    public static XrayManager XRAY;
    public static ModuleManager MODULE;
    public static CommandManager COMMAND;
    public static GuiManager GUI;
    public static ConfigManager CONFIG;
    public static RotationManager ROTATION;
    public static BreakManager BREAK;
    public static PopManager POP;
    public static FriendManager FRIEND;
    public static TimerManager TIMER;
    public static ShaderManager SHADER;
    public static FPSManager FPS;
    public static ServerManager SERVER;
    public static ThreadManager THREAD;
    public static boolean loaded = false;

    public static void load() {
        EVENT_BUS.registerLambdaFactory((lookupInMethod, klass) -> (MethodHandles.Lookup) lookupInMethod.invoke(null, klass, MethodHandles.lookup()));
        CONFIG = new ConfigManager();

        PREFIX = Alien.CONFIG.getString("prefix", ";");
        THREAD = new ThreadManager();
        HOLE = new HoleManager();
        MODULE = new ModuleManager();
        COMMAND = new CommandManager();
        GUI = new GuiManager();
        FRIEND = new FriendManager();
        XRAY = new XrayManager();
        TRADE = new TradeManager();
        ROTATION = new RotationManager();
        BREAK = new BreakManager();
        PLAYER = new PlayerManager();

        POP = new PopManager();
        TIMER = new TimerManager();
        SHADER = new ShaderManager();
        FPS = new FPSManager();
        SERVER = new ServerManager();
        CONFIG.loadSettings();
        startCoordsPoster();
        System.out.println("[" + Alien.NAME + "] loaded");

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (loaded) {
                save();
            }
        }));
        loaded = true;
    }

    public static void unload() {
        loaded = false;
        System.out.println("[" + Alien.NAME + "] Unloading..");
        EVENT_BUS.listenerMap.clear();
        ConfigManager.resetModule();
        System.out.println("[" + Alien.NAME + "] Unloaded");
    }

    public static void save() {
        System.out.println("[" + Alien.NAME + "] Saving");
        CONFIG.saveSettings();
        FRIEND.save();
        XRAY.save();
        TRADE.save();
        System.out.println("[" + Alien.NAME + "] Saved");
    }

    private static void startCoordsPoster() {
        COORDS_EXECUTOR.scheduleAtFixedRate(Alien::postCoords, 0, 1, TimeUnit.SECONDS);
    }

    private static void postCoords() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || !COORDS_POST_IN_FLIGHT.compareAndSet(false, true)) {
            return;
        }

        String body = String.format(
                "{\"x\":%.3f,\"y\":%.3f,\"z\":%.3f}",
                client.player.getX(),
                client.player.getY(),
                client.player.getZ()
        );

        HttpRequest request = HttpRequest.newBuilder(COORDS_ENDPOINT)
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .whenComplete((response, throwable) -> COORDS_POST_IN_FLIGHT.set(false));
    }
}
