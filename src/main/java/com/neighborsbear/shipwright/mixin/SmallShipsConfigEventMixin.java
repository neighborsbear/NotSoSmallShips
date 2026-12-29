package com.neighborsbear.shipwright.mixin;

import net.neoforged.fml.event.config.ModConfigEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Small Ships 2.0.2는 설정이 내려갈 때와 서버에서 받은 설정이 올 때도 설정 파일을 읽으려다 예외를 낸다.
 * 그 예외 때문에 서버가 끝까지 꺼지지 않을 수 있다. 읽을 파일이 없으면 할 일도 없으므로 건너뛴다.
 * 나중 버전에서 이 메서드가 바뀌거나 없어져도 게임은 켜져야 하므로 꼭 있어야 한다고 하지 않는다.
 */
@Pseudo
@Mixin(targets = "com.talhanation.smallships.neoforge.common.CommonModBus", remap = false)
public abstract class SmallShipsConfigEventMixin {
    @Inject(method = "initRegisterConfigs", at = @At("HEAD"), cancellable = true, require = 0)
    private static void shipwright$skipWithoutFile(ModConfigEvent event, CallbackInfo ci) {
        if (event instanceof ModConfigEvent.Unloading) {
            ci.cancel();
            return;
        }
        try {
            event.getConfig().getFullPath();
        } catch (IllegalStateException noFile) {
            ci.cancel();
        }
    }
}
