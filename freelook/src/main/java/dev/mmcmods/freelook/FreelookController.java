package dev.mmcmods.freelook;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Manages Freelook activation state (default: hold V -> 3rd-person orbit, release -> snap back).
 */
public class FreelookController {

    private static boolean active = false;
    private static float cameraYaw = 0.0F;
    private static float cameraPitch = 0.0F;
    private static int previousPerspective = 0;
    private static boolean wasKeyDown = false;

    public static boolean isActive() {
        return active;
    }

    public static float getCameraYaw() {
        return cameraYaw;
    }

    public static float getCameraPitch() {
        return cameraPitch;
    }

    public static void addMouseDelta(float dx, float dy) {
        FreelookConfig cfg = FreelookMod.config;
        boolean invYaw = cfg != null && cfg.invertYaw;
        boolean invPitch = cfg != null && cfg.invertPitch;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null && mc.gameSettings.invertMouse) {
            invPitch = !invPitch;
        }

        cameraYaw += invYaw ? -dx : dx;
        cameraPitch += invPitch ? dy : -dy;
        if (cameraPitch > 90.0F) cameraPitch = 90.0F;
        if (cameraPitch < -90.0F) cameraPitch = -90.0F;
    }

    private static void enterFreelook(Minecraft mc) {
        if (active || mc.thePlayer == null) return;
        previousPerspective = mc.gameSettings.thirdPersonView;
        cameraYaw = mc.thePlayer.rotationYaw;
        cameraPitch = mc.thePlayer.rotationPitch;

        FreelookConfig cfg = FreelookMod.config;
        int targetPersp = (cfg != null && cfg.perspective == 1) ? 2 : 1;
        mc.gameSettings.thirdPersonView = targetPersp;
        active = true;
    }

    public static void exitFreelook(Minecraft mc) {
        if (!active) return;
        active = false;
        if (mc != null && mc.gameSettings != null) {
            mc.gameSettings.thirdPersonView = previousPerspective;
        }
    }

    private static boolean isKeyBindingPhysicallyDown(KeyBinding kb) {
        if (kb == null) return false;
        int code = kb.getKeyCode();
        if (code == 0) return false;
        if (code < 0) {
            int btn = code + 100;
            return btn >= 0 && btn < Mouse.getButtonCount() && Mouse.isButtonDown(btn);
        }
        return Keyboard.isKeyDown(code);
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null || mc.theWorld == null) {
            if (active) exitFreelook(mc);
            wasKeyDown = false;
            return;
        }

        // Ensure our FreelookMouseHelper is installed
        if (!(mc.mouseHelper instanceof FreelookMouseHelper)) {
            mc.mouseHelper = new FreelookMouseHelper();
        }

        FreelookConfig cfg = FreelookMod.config;
        if (cfg == null || !cfg.enabled) {
            if (active) exitFreelook(mc);
            wasKeyDown = false;
            return;
        }

        // Close freelook cleanly if a GUI opens (chat, inventory, Esc, OneConfig)
        if (mc.currentScreen != null) {
            if (active && !cfg.toggleMode) {
                exitFreelook(mc);
            }
            wasKeyDown = false;
            return;
        }

        boolean keyDown = isKeyBindingPhysicallyDown(FreelookMod.freelookKey);
        if (cfg.toggleMode) {
            if (keyDown && !wasKeyDown) {
                if (active) {
                    exitFreelook(mc);
                } else {
                    enterFreelook(mc);
                }
            }
        } else {
            if (keyDown && !active) {
                enterFreelook(mc);
            } else if (!keyDown && active) {
                exitFreelook(mc);
            }
        }
        wasKeyDown = keyDown;
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        exitFreelook(Minecraft.getMinecraft());
        wasKeyDown = false;
    }
}
