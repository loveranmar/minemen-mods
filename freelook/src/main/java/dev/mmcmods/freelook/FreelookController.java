package dev.mmcmods.freelook;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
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

        FreelookConfig cfg = FreelookMod.config;
        boolean front = (cfg == null || cfg.perspective == 1);
        if (front) {
            cameraYaw = mc.thePlayer.rotationYaw + 180.0F;
            cameraPitch = -mc.thePlayer.rotationPitch;
        } else {
            cameraYaw = mc.thePlayer.rotationYaw;
            cameraPitch = mc.thePlayer.rotationPitch;
        }
        if (cameraPitch > 90.0F) cameraPitch = 90.0F;
        if (cameraPitch < -90.0F) cameraPitch = -90.0F;

        // Always render in thirdPersonView = 1 (with +180 yaw / -pitch for front)
        // so camera snaps instantly with no transition and mouse orbit is never inverted.
        mc.gameSettings.thirdPersonView = 1;
        active = true;
        if (mc.renderGlobal != null) {
            mc.renderGlobal.setDisplayListEntitiesDirty();
        }
    }

    public static void exitFreelook(Minecraft mc) {
        if (!active) return;
        active = false;
        if (mc != null && mc.gameSettings != null) {
            mc.gameSettings.thirdPersonView = previousPerspective;
            if (mc.renderGlobal != null) {
                mc.renderGlobal.setDisplayListEntitiesDirty();
            }
        }
    }

    /**
     * Suppresses vanilla Toggle Perspective (F5) before Minecraft.runTick() or
     * Patcher handles it whenever Freelook is active or shares the same keybind.
     */
    public static boolean shouldSuppressKeyBinding(KeyBinding kb) {
        FreelookConfig cfg = FreelookMod.config;
        if (cfg == null || !cfg.enabled) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.gameSettings == null || kb != mc.gameSettings.keyBindTogglePerspective) {
            return false;
        }
        if (active) return true;
        KeyBinding flKey = FreelookMod.freelookKey;
        return flKey != null && flKey.getKeyCode() != 0 && flKey.getKeyCode() == kb.getKeyCode();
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

        // Keep perspective locked to 1 while Freelook is active so nothing can flash/cycle it
        if (active && mc.gameSettings.thirdPersonView != 1) {
            mc.gameSettings.thirdPersonView = 1;
        }
    }

    /**
     * Suppresses vanilla Toggle Perspective (F5) when it shares the same key as Freelook
     * (e.g. both bound to V) or while Freelook is active, preventing back/front flashing.
     */
    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        FreelookConfig cfg = FreelookMod.config;
        if (cfg == null || !cfg.enabled) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.gameSettings == null) return;

        KeyBinding togglePersp = mc.gameSettings.keyBindTogglePerspective;
        KeyBinding flKey = FreelookMod.freelookKey;
        if (togglePersp == null || flKey == null) return;

        boolean sharedKey = flKey.getKeyCode() != 0 && flKey.getKeyCode() == togglePersp.getKeyCode();
        if (active || sharedKey) {
            while (togglePersp.isPressed()) {
                // Consume press so vanilla does not cycle thirdPersonView
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        exitFreelook(Minecraft.getMinecraft());
        wasKeyDown = false;
    }
}
