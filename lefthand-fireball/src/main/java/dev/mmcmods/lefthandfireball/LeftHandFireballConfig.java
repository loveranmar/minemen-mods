package dev.mmcmods.lefthandfireball;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;

public class LeftHandFireballConfig extends Config {

    @Slider(name = "Left Hand X Offset", min = 0.0f, max = 1.5f, step = 0)
    public float leftOffset = 0.62f;

    @Slider(name = "Left Hand Y Offset", min = -0.8f, max = 0.3f, step = 0)
    public float verticalOffset = -0.38f;

    @Slider(name = "Launch Depth (Blocks Ahead)", min = 0.4f, max = 1.6f, step = 0)
    public float forwardOffset = 0.78f;

    @Switch(name = "Smoothly Converge to True Impact")
    public boolean convergeToPath = true;

    @Slider(name = "Converge Distance (Blocks)", min = 3.0f, max = 30.0f, step = 0)
    public float convergeDistance = 12.0f;

    @Switch(name = "Scale Up From Hand")
    public boolean scaleFromHand = true;

    @Switch(name = "Apply to All Players' Fireballs")
    public boolean allPlayers = false;

    public LeftHandFireballConfig() {
        super(new Mod("Left-Hand Fireball", ModType.PVP), "lefthandfireball.json");
        initialize();
    }
}
