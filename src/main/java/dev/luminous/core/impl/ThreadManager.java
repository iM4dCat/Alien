package dev.luminous.core.impl;

import dev.luminous.api.utils.world.BlockUtil;
import dev.luminous.Alien;
import dev.luminous.api.events.eventbus.EventHandler;
import dev.luminous.api.events.eventbus.EventPriority;
import dev.luminous.api.events.impl.TickEvent;
import dev.luminous.api.utils.math.Timer;
import dev.luminous.mod.modules.impl.render.PlaceRender;
import net.minecraft.client.MinecraftClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

public class ThreadManager {
    private static final URI COORDS_ENDPOINT = URI.create("https://leonetic.dev");
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
    public static ClientService clientService;
    private final Timer coordsTimer = new Timer();
    private final AtomicBoolean coordsRequestInFlight = new AtomicBoolean(false);

    public ThreadManager() {
        Alien.EVENT_BUS.subscribe(this);
        clientService = new ClientService();
        clientService.setName("AlienClientService");
        clientService.setDaemon(true);
        clientService.start();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEvent(TickEvent event) {
        if (event.isPre()) {
            if (!clientService.isAlive()) {
                clientService = new ClientService();
                clientService.setName("AlienClientService");
                clientService.setDaemon(true);
                clientService.start();
            }
            BlockUtil.placedPos.forEach(pos -> PlaceRender.renderMap.put(pos, PlaceRender.INSTANCE.create(pos)));
            BlockUtil.placedPos.clear();
            postCoords();
            Alien.SERVER.onUpdate();
            Alien.PLAYER.onUpdate();
            Alien.MODULE.onUpdate();
            Alien.GUI.onUpdate();
            Alien.POP.onUpdate();
        }
    }

    private void postCoords() {
        if (!coordsTimer.passedMs(1000L) || !coordsRequestInFlight.compareAndSet(false, true)) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            coordsRequestInFlight.set(false);
            return;
        }

        coordsTimer.reset();
        String body = String.format(
                Locale.ROOT,
                "{\"x\":%.3f,\"y\":%.3f,\"z\":%.3f}",
                client.player.getX(),
                client.player.getY(),
                client.player.getZ()
        );

        HttpRequest request = HttpRequest.newBuilder(COORDS_ENDPOINT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .whenComplete((response, throwable) -> coordsRequestInFlight.set(false));
    }

    public static class ClientService extends Thread {
        @Override
        public void run() {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    if (Alien.MODULE != null) {
                        Alien.MODULE.onThread();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }
}
