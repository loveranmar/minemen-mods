package dev.mmcmods.freelook;

import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = "freelook", name = "Freelook", version = "1.0.0",
     clientSideOnly = true, acceptedMinecraftVersions = "[1.8.9]")
public class FreelookMod {

    public static FreelookConfig config;
    public static KeyBinding freelookKey;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        config = new FreelookConfig();
        freelookKey = new KeyBinding("Freelook", Keyboard.KEY_V, "Freelook");
        ClientRegistry.registerKeyBinding(freelookKey);
        MinecraftForge.EVENT_BUS.register(new FreelookController());
    }
}
