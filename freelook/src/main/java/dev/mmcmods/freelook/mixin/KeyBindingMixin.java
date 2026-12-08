package dev.mmcmods.freelook.mixin;

import dev.mmcmods.freelook.FreelookController;
import net.minecraft.client.settings.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyBinding.class)
public class KeyBindingMixin {

    @Shadow(remap = false)
    private int field_151474_i;

    @Inject(method = "func_151468_f()Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void freelook$suppressTogglePerspective(CallbackInfoReturnable<Boolean> cir) {
        if (FreelookController.shouldSuppressKeyBinding((KeyBinding) (Object) this)) {
            this.field_151474_i = 0;
            cir.setReturnValue(false);
        }
    }
}
