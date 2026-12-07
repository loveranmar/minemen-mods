package dev.mmcmods.bedbreak;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

@Mod(modid = "bedbreaktimer", name = "Bedbreak Timer", version = "1.0.0",
     clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class BedbreakTimerMod {

    public static BedbreakConfig config;
    public static FireballMatchTracker tracker;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        tracker = new FireballMatchTracker();
        config = new BedbreakConfig();
        MinecraftForge.EVENT_BUS.register(tracker);
    }
}
