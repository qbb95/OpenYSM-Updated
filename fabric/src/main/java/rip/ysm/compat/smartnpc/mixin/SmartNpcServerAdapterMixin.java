package rip.ysm.compat.smartnpc.mixin;

import com.elfmcys.yesstevemodel.model.ServerModelManager;
import com.elfmcys.yesstevemodel.model.format.ServerModelData;
import com.pla.smart_npc.compat.YesSteveModelCompat.ModelChoice;
import com.pla.smart_npc.compat.ysm.fabric.Ysm265ServerAdapterImpl;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rip.ysm.compat.smartnpc.SmartNpcModels;

import java.util.Map;

@Mixin(value = Ysm265ServerAdapterImpl.class, remap = false)
abstract class SmartNpcServerAdapterMixin {
    @Unique private static MinecraftServer openysm$server;
    @Unique private static Map<String, ServerModelData> openysm$previousRegistry;

    @Inject(method = "beginServer", at = @At("HEAD"), cancellable = true)
    private static void openysm$beginServer(MinecraftServer server, CallbackInfo callback) {
        openysm$server = server;
        openysm$previousRegistry = ServerModelManager.getServerModelInfo();
        SmartNpcModels.clearIndex();
        callback.cancel();
    }

    @Inject(method = "endServer", at = @At("HEAD"), cancellable = true)
    private static void openysm$endServer(CallbackInfo callback) {
        openysm$server = null;
        openysm$previousRegistry = null;
        SmartNpcModels.clearIndex();
        callback.cancel();
    }

    @Inject(method = "isServerReady", at = @At("HEAD"), cancellable = true)
    private static void openysm$isServerReady(MinecraftServer server, CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(server == openysm$server && ServerModelManager.getServerModelInfo() != openysm$previousRegistry);
    }

    @Inject(method = "chooseServerModel", at = @At("HEAD"), cancellable = true)
    private static void openysm$chooseServerModel(RandomSource random, CallbackInfoReturnable<ModelChoice> callback) {
        callback.setReturnValue(SmartNpcModels.randomModel(random));
    }

    @Inject(method = "chooseBaseServerModel", at = @At("HEAD"), cancellable = true)
    private static void openysm$chooseBaseServerModel(boolean slim, CallbackInfoReturnable<ModelChoice> callback) {
        callback.setReturnValue(SmartNpcModels.choice(slim ? SmartNpcModels.ALEX : SmartNpcModels.STEVE, null));
    }

    @Inject(method = "hasServerModel", at = @At("HEAD"), cancellable = true)
    private static void openysm$hasServerModel(String id, String texture, CallbackInfoReturnable<Boolean> callback) {
        callback.setReturnValue(SmartNpcModels.hasModel(id, texture));
    }

    @Inject(method = "recoverServerModel", at = @At("HEAD"), cancellable = true)
    private static void openysm$recoverServerModel(String id, String texture, RandomSource random, CallbackInfoReturnable<ModelChoice> callback) {
        ModelChoice existing = SmartNpcModels.choice(id, texture);
        callback.setReturnValue(existing != null ? existing : SmartNpcModels.randomModel(random));
    }

    @Inject(method = "chooseNamedServerModelOrDefault", at = @At("HEAD"), cancellable = true)
    private static void openysm$chooseNamedServerModelOrDefault(String filename, CallbackInfoReturnable<ModelChoice> callback) {
        callback.setReturnValue(SmartNpcModels.namedModelOrDefault(filename));
    }

    @Inject(method = "chooseServerEmote", at = @At("HEAD"), cancellable = true)
    private static void openysm$chooseServerEmote(String id, RandomSource random, CallbackInfoReturnable<String> callback) {
        callback.setReturnValue(SmartNpcModels.emote(id, random));
    }
}
