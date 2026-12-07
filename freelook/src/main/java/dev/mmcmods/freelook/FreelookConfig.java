package dev.mmcmods.freelook;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Dropdown;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;

public class FreelookConfig extends Config {

    @Switch(name = "Toggle Mode (Off = Hold Key)")
    public boolean toggleMode = false;

    @Dropdown(name = "Camera Perspective", options = {"Third Person Back", "Third Person Front"})
    public int perspective = 0;

    @Switch(name = "Invert Pitch")
    public boolean invertPitch = false;

    @Switch(name = "Invert Yaw")
    public boolean invertYaw = false;

    public FreelookConfig() {
        super(new Mod("Freelook", ModType.PVP), "freelook.json");
        initialize();
    }
}
