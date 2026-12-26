package com.elfmcys.yesstevemodel.fabric;

import com.elfmcys.yesstevemodel.YesSteveModel;
import com.elfmcys.yesstevemodel.capability.ModelInfoCapability;
import com.elfmcys.yesstevemodel.fabric.compat.smartnpc.SmartNpcCompat;
import com.elfmcys.yesstevemodel.fabric.compat.smartnpc.SmartNpcModelComponent;
import com.elfmcys.yesstevemodel.network.NetworkHandler;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

public final class YesSteveModelFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        YesSteveModel.init();
        if (SmartNpcCompat.isSupported()) {
            ServerLifecycleEvents.SERVER_STOPPED.register(server -> SmartNpcModelComponent.onServerStopped());
        }
        EntityTrackingEvents.START_TRACKING.register((entity, viewer) -> {
            if (!YesSteveModel.isAvailable() || !(entity instanceof ServerPlayer trackedPlayer)
                    || !ServerPlayNetworking.canSend(viewer, NetworkHandler.CHANNEL_ID)) {
                return;
            }
            // Re-tracking creates a new client entity even if the model selection never changed.
            ModelInfoCapability.get(trackedPlayer).ifPresent(cap -> {
                if (NetworkHandler.isPlayerConnected(trackedPlayer) || cap.isMandatory()) {
                    cap.createSyncMessage(trackedPlayer, false)
                            .ifPresent(message -> NetworkHandler.sendToClientPlayer(message, viewer));
                }
            });
        });
    }
}
