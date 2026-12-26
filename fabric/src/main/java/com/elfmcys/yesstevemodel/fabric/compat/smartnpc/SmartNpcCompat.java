package com.elfmcys.yesstevemodel.fabric.compat.smartnpc;

import net.fabricmc.loader.api.FabricLoader;

public final class SmartNpcCompat {
    private SmartNpcCompat() {
    }

    public static boolean isSupported() {
        return FabricLoader.getInstance().getModContainer("smart_npc")
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString().equals("2.0.3"))
                .orElse(false);
    }
}
