package rip.ysm.compat.smartnpc.mixin;

import com.elfmcys.yesstevemodel.YesSteveModel;
import com.pla.smart_npc.compat.YesSteveModelCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = YesSteveModelCompat.class, remap = false)
abstract class SmartNpcCompatMixin {
    @Shadow private static boolean failed;
    @Shadow private static Boolean supportedVersion;

    @Inject(method = "isSupported", at = @At("HEAD"), cancellable = true)
    private static void openysm$useCurrentApi(CallbackInfoReturnable<Boolean> callback) {
        supportedVersion = YesSteveModel.isAvailable();
        callback.setReturnValue(supportedVersion && !failed);
    }
}
