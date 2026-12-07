package dev.mmcmods.lefthandfireball;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;

@Mod(modid = "lefthandfireball", name = "Left-Hand Fireball", version = "1.0.0",
     clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class LeftHandFireballMod {

    public static LeftHandFireballConfig config;
    public static FireballVisualTracker tracker;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        tracker = new FireballVisualTracker();
        config = new LeftHandFireballConfig();
        MinecraftForge.EVENT_BUS.register(tracker);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        if (tracker != null) {
            tracker.ensureRenderersInstalled();
        }
    }
}
