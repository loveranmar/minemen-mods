package dev.mmcmods.hudeditor;

import cc.polyfrost.oneconfig.internal.gui.HudGui;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = "quickhudeditor", name = "Quick HUD Editor", version = "1.0.0",
     clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class QuickHudEditorMod {

    public static QuickHudConfig config;
    public static KeyBinding editHudKey;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        config = new QuickHudConfig();
        editHudKey = new KeyBinding("Edit HUD (All Mods)", Keyboard.KEY_RCONTROL, "Quick HUD Editor");
        ClientRegistry.registerKeyBinding(editHudKey);
        ClientCommandHandler.instance.registerCommand(new HudEditorCommand());
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (config != null && !config.enabled) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.currentScreen != null) return;
        if (editHudKey != null && editHudKey.isPressed()) {
            GuiUtils.displayScreen(new HudGui());
        }
    }

    @SubscribeEvent
    public void onDrawScreenPost(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (config != null && (!config.enabled || !config.showHintBar)) return;
        if (!(event.gui instanceof HudGui)) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.fontRendererObj == null) return;

        ScaledResolution sr = new ScaledResolution(mc);
        FontRenderer fr = mc.fontRendererObj;
        String hint = "\u00a7fDrag\u00a77 to move  \u00a78|  \u00a7fCorner\u00a77 to resize  \u00a78|  \u00a7fArrows\u00a77 to nudge  \u00a78|  \u00a7fESC\u00a77 to save  \u00a78|  \u00a7fRShift\u00a77 Mod Menu";
        int w = fr.getStringWidth(hint);
        int x = (sr.getScaledWidth() - w) / 2;
        int y = sr.getScaledHeight() - 18;
        Gui.drawRect(x - 8, y - 4, x + w + 8, y + 12, 0xAA101016);
        fr.drawStringWithShadow(hint, x, y, 0xFFFFFFFF);
    }
}
