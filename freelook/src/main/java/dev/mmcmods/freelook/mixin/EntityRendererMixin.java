package dev.mmcmods.freelook.mixin;

import dev.mmcmods.freelook.FreelookController;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    @Redirect(
        method = "func_78467_g(F)V",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;field_70177_z:F", opcode = Opcodes.GETFIELD),
        remap = false
    )
    private float freelook$getYaw(Entity entity) {
        return FreelookController.isActive() ? FreelookController.getCameraYaw() : entity.rotationYaw;
    }

    @Redirect(
        method = "func_78467_g(F)V",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;field_70126_B:F", opcode = Opcodes.GETFIELD),
        remap = false
    )
    private float freelook$getPrevYaw(Entity entity) {
        return FreelookController.isActive() ? FreelookController.getCameraYaw() : entity.prevRotationYaw;
    }

    @Redirect(
        method = "func_78467_g(F)V",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;field_70125_A:F", opcode = Opcodes.GETFIELD),
        remap = false
    )
    private float freelook$getPitch(Entity entity) {
        return FreelookController.isActive() ? FreelookController.getCameraPitch() : entity.rotationPitch;
    }

    @Redirect(
        method = "func_78467_g(F)V",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;field_70127_C:F", opcode = Opcodes.GETFIELD),
        remap = false
    )
    private float freelook$getPrevPitch(Entity entity) {
        return FreelookController.isActive() ? FreelookController.getCameraPitch() : entity.prevRotationPitch;
    }
}
