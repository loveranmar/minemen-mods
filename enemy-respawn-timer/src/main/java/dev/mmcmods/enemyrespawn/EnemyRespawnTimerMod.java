package dev.mmcmods.enemyrespawn;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

@Mod(modid = "enemyrespawntimer", name = "Enemy Respawn Timer", version = "1.0.0",
     clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class EnemyRespawnTimerMod {

    public static EnemyRespawnConfig config;
    public static EnemyRespawnTracker tracker;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        tracker = new EnemyRespawnTracker();
        config = new EnemyRespawnConfig();
        MinecraftForge.EVENT_BUS.register(tracker);
    }
}
