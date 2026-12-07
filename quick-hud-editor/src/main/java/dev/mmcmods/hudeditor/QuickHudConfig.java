package dev.mmcmods.hudeditor;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.internal.gui.HudGui;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;

public class QuickHudConfig extends Config {

    @Button(name = "Open Live HUD Editor (All Mods)", text = "Edit HUD")
    public Runnable openHudButton = new Runnable() {
        @Override
        public void run() {
            GuiUtils.displayScreen(new HudGui());
        }
    };

    @Switch(name = "Show Controls Hint Bar in HUD Editor")
    public boolean showHintBar = true;

    public QuickHudConfig() {
        super(new Mod("Quick HUD Editor", ModType.HUD), "quickhudeditor.json");
        initialize();
    }
}
