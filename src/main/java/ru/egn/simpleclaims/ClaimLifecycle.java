package ru.egn.simpleclaims;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** Загрузка и сохранение приватов. */
public class ClaimLifecycle {

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        ClaimManager.load(event.getServer());
        System.out.println("[SimpleClaims] Приваты загружены");
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        ClaimManager.save(event.getServer());
    }
}
