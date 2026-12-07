package dev.mmcmods.bedbreak;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.HUD;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.internal.gui.HudGui;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;

public class BedbreakConfig extends Config {

    @HUD(name = "Bedbreak Timer")
    public BedbreakHud hud = new BedbreakHud();

    @Button(name = "Move & Preview All HUDs on Screen", text = "Edit HUD")
    public Runnable editHudButton = new Runnable() {
        @Override
        public void run() {
            GuiUtils.displayScreen(new HudGui());
        }
    };

    @Switch(name = "Sound Effects")
    public boolean soundEnabled = true;

    @Slider(name = "Sound Volume", min = 0.0f, max = 1.0f, step = 0)
    public float soundVolume = 0.85f;

    @Switch(name = "Flash Effect")
    public boolean flashEnabled = true;

    @Switch(name = "Also Pling & Flash at 4s")
    public boolean alertAtFour = false;

    @Button(name = "Test Live Sound & Timer (6s + Count-Up)", text = "Test")
    public Runnable testButton = new Runnable() {
        @Override
        public void run() {
            if (BedbreakTimerMod.tracker != null) {
                BedbreakTimerMod.tracker.startTest();
                net.minecraft.client.Minecraft.getMinecraft().displayGuiScreen(null);
            }
        }
    };

    public BedbreakConfig() {
        super(new Mod("Bedbreak Timer", ModType.HUD), "bedbreaktimer.json");
        initialize();
    }
}
