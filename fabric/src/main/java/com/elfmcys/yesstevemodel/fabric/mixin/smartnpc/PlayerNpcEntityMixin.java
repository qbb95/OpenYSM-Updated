package com.elfmcys.yesstevemodel.fabric.mixin.smartnpc;

import com.elfmcys.yesstevemodel.fabric.compat.smartnpc.SmartNpcAnimatable;
import com.elfmcys.yesstevemodel.fabric.compat.smartnpc.SmartNpcRenderAccess;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = PlayerNpcEntity.class, remap = false)
public abstract class PlayerNpcEntityMixin implements SmartNpcRenderAccess {
    @Unique
    private SmartNpcAnimatable openYsm$animatable;

    @Override
    public SmartNpcAnimatable openYsm$animatable() {
        if (this.openYsm$animatable == null) {
            this.openYsm$animatable = new SmartNpcAnimatable((PlayerNpcEntity) (Object) this);
        }
        return this.openYsm$animatable;
    }
}
