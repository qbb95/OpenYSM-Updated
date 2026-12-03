package com.elfmcys.yesstevemodel.fabric;

import com.elfmcys.yesstevemodel.YesSteveModel;
import com.elfmcys.yesstevemodel.capability.ModelInfoCapability;
import com.elfmcys.yesstevemodel.capability.ProjectileModelCapability;
import com.elfmcys.yesstevemodel.capability.VehicleModelCapability;
import com.elfmcys.yesstevemodel.network.NetworkHandler;
import com.elfmcys.yesstevemodel.network.message.S2CSyncProjectileModelPacket;
import com.elfmcys.yesstevemodel.network.message.S2CSyncVehicleModelPacket;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

public final class YesSteveModelFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        YesSteveModel.init();
        EntityTrackingEvents.START_TRACKING.register((entity, viewer) -> {
            if (!YesSteveModel.isAvailable() || !ServerPlayNetworking.canSend(viewer, NetworkHandler.CHANNEL_ID)) {
                return;
            }
            if (!(entity instanceof ServerPlayer trackedPlayer)) {
                // The projectile owner can be assigned before vanilla has any tracking recipients.
                // These packets use the client entity-join callback, so they may precede the spawn packet.
                ProjectileModelCapability.get(entity).filter(ProjectileModelCapability::isInitialized)
                        .ifPresent(cap -> NetworkHandler.sendToClientPlayer(new S2CSyncProjectileModelPacket(entity.getId(), cap), viewer));
                VehicleModelCapability.get(entity).filter(VehicleModelCapability::isInitialized)
                        .ifPresent(cap -> NetworkHandler.sendToClientPlayer(new S2CSyncVehicleModelPacket(entity.getId(), cap), viewer));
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
