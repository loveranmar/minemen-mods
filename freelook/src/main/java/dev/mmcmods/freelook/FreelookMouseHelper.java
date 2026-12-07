package dev.mmcmods.freelook;

import net.minecraft.client.Minecraft;
import net.minecraft.util.MouseHelper;

/**
 * Intercepts mouse deltas while Freelook is active so the camera orbits freely
 * without turning the player's actual yaw/pitch or sending modified look packets.
 */
public class FreelookMouseHelper extends MouseHelper {

    @Override
    public void mouseXYChange() {
        super.mouseXYChange();
        if (!FreelookController.isActive()) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || !mc.inGameHasFocus || mc.currentScreen != null) return;

        float sens = mc.gameSettings.mouseSensitivity * 0.6F + 0.2F;
        float mult = sens * sens * sens * 8.0F;
        float dx = (float) this.deltaX * mult * 0.15F;
        float dy = (float) this.deltaY * mult * 0.15F;

        FreelookController.addMouseDelta(dx, dy);

        // Zero out deltas so EntityRenderer does not rotate the player
        this.deltaX = 0;
        this.deltaY = 0;
    }
}
