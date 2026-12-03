package rip.ysm.api.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.architectury.injectables.annotations.ExpectPlatform;
import net.minecraft.client.KeyMapping;

public final class KeyMappingFactory {

    public static final String YSM_CATEGORY = "key.category.yes_steve_model.main";

    private KeyMappingFactory() {
    }

    @ExpectPlatform
    public static KeyMapping createInGameAlt(String name, InputConstants.Type type, int keyCode, String category) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static KeyMapping createInGameNone(String name, InputConstants.Type type, int keyCode, String category) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static boolean isActiveAndMatches(KeyMapping keyMapping, int keyCode, int scanCode) {
        throw new AssertionError();
    }
}
