package dev.mmcmods.enemyrespawn;

import cc.polyfrost.oneconfig.config.Config;
import cc.polyfrost.oneconfig.config.annotations.Button;
import cc.polyfrost.oneconfig.config.annotations.HUD;
import cc.polyfrost.oneconfig.config.annotations.Slider;
import cc.polyfrost.oneconfig.config.annotations.Switch;
import cc.polyfrost.oneconfig.config.data.Mod;
import cc.polyfrost.oneconfig.config.data.ModType;
import cc.polyfrost.oneconfig.internal.gui.HudGui;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;

public class EnemyRespawnConfig extends Config {

    @HUD(name = "Enemy Respawn Timer")
    public EnemyRespawnHud hud = new EnemyRespawnHud();

    @Button(name = "Move & Preview All HUDs on Screen", text = "Edit HUD")
    public Runnable editHudButton = new Runnable() {
        @Override
        public void run() {
            GuiUtils.displayScreen(new HudGui());
        }
    };

    @Switch(name = "Show Spawn Protection Countdown")
    public boolean showSpawnProt = true;

    @Slider(name = "Respawn Duration (seconds)", min = 1.0f, max = 5.0f, step = 0)
    public float respawnSeconds = 3.0f;

    @Slider(name = "Spawn Protection Duration (seconds)", min = 1.0f, max = 5.0f, step = 0)
    public float spawnProtSeconds = 3.0f;

    @Button(name = "Preview 3s Respawn + 3s Spawn Prot", text = "Test")
    public Runnable testButton = new Runnable() {
        @Override
        public void run() {
            if (EnemyRespawnTimerMod.tracker != null) {
                EnemyRespawnTimerMod.tracker.startTest();
                net.minecraft.client.Minecraft.getMinecraft().displayGuiScreen(null);
            }
        }
    };

    public EnemyRespawnConfig() {
        super(new Mod("Enemy Respawn Timer", ModType.HUD), "enemyrespawntimer.json");
        initialize();
    }
}
