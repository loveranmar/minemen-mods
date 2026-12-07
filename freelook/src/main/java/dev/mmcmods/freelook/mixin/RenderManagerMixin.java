package dev.mmcmods.freelook.mixin;

import dev.mmcmods.freelook.FreelookController;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RenderManager.class)
public class RenderManagerMixin {

    @Redirect(
        method = "func_180597_a(Lnet/minecraft/world/World;Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lnet/minecraft/client/settings/GameSettings;F)V",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;field_70177_z:F", opcode = Opcodes.GETFIELD),
        remap = false
    )
    private float freelook$rmYaw(Entity entity) {
        return FreelookController.isActive() ? FreelookController.getCameraYaw() : entity.rotationYaw;
    }

    @Redirect(
        method = "func_180597_a(Lnet/minecraft/world/World;Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lnet/minecraft/client/settings/GameSettings;F)V",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;field_70126_B:F", opcode = Opcodes.GETFIELD),
        remap = false
    )
    private float freelook$rmPrevYaw(Entity entity) {
        return FreelookController.isActive() ? FreelookController.getCameraYaw() : entity.prevRotationYaw;
    }

    @Redirect(
        method = "func_180597_a(Lnet/minecraft/world/World;Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lnet/minecraft/client/settings/GameSettings;F)V",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;field_70125_A:F", opcode = Opcodes.GETFIELD),
        remap = false
    )
    private float freelook$rmPitch(Entity entity) {
        return FreelookController.isActive() ? FreelookController.getCameraPitch() : entity.rotationPitch;
    }

    @Redirect(
        method = "func_180597_a(Lnet/minecraft/world/World;Lnet/minecraft/client/gui/FontRenderer;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lnet/minecraft/client/settings/GameSettings;F)V",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;field_70127_C:F", opcode = Opcodes.GETFIELD),
        remap = false
    )
    private float freelook$rmPrevPitch(Entity entity) {
        return FreelookController.isActive() ? FreelookController.getCameraPitch() : entity.prevRotationPitch;
    }
}
