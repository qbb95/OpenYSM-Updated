package rip.ysm.compat.smartnpc.mixin;

import com.pla.smart_npc.client.compat.YesSteveModelClientCompat.Renderer;
import com.pla.smart_npc.client.compat.ysm.fabric.YsmRendererFactoryImpl;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import rip.ysm.compat.smartnpc.SmartNpcRenderer;

@Mixin(value = YsmRendererFactoryImpl.class, remap = false)
abstract class SmartNpcRendererFactoryMixin {
    @Inject(method = "create", at = @At("HEAD"), cancellable = true)
    private static void openysm$createRenderer(EntityRendererProvider.Context context, CallbackInfoReturnable<Renderer> callback) {
        callback.setReturnValue(new SmartNpcRenderer(context));
    }
}
