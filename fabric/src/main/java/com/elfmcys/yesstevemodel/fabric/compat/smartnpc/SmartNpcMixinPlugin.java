package com.elfmcys.yesstevemodel.fabric.compat.smartnpc;

import com.elfmcys.yesstevemodel.mixin.plugin.MixinTweaker;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

import java.util.List;

public final class SmartNpcMixinPlugin extends MixinTweaker {
    @Override
    public List<String> getMixins() {
        return SmartNpcCompat.isSupported() && FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT
                ? List.of("FakePlayerRendererMixin", "PlayerNpcEntityMixin") : List.of();
    }
}
