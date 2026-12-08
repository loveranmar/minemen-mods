package dev.mmcmods.freelook.tweaker;

import net.minecraft.launchwrapper.ITweaker;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraftforge.fml.relauncher.CoreModManager;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.Mixins;

import java.io.File;
import java.lang.reflect.Field;
import java.net.URI;
import java.net.URL;
import java.util.List;

/**
 * Registers mixins.freelook.json after OneConfig boots Mixin, and ensures FML
 * still loads our @Mod class from this JAR.
 *
 * Kept in its own subpackage so LaunchWrapper's automatic classloader exclusion
 * (derived from the tweaker's package) only excludes this tweaker and NOT the
 * mod/mixin classes under dev.mmcmods.freelook.
 */
public class FreelookTweaker implements ITweaker {

    @Override
    public void acceptOptions(List<String> args, File gameDir, File assetsDir, String profile) {
    }

    @Override
    public void injectIntoClassLoader(LaunchClassLoader classLoader) {
        try {
            MixinBootstrap.init();
        } catch (Throwable ignored) {
        }
        try {
            Mixins.addConfiguration("mixins.freelook.json");
        } catch (Throwable t) {
            t.printStackTrace();
        }
        ensureLoadedAsMod();
    }

    @SuppressWarnings("unchecked")
    private void ensureLoadedAsMod() {
        try {
            URL loc = getClass().getProtectionDomain().getCodeSource().getLocation();
            if (loc == null) return;
            URI uri = loc.toURI();
            File file = new File(uri);
            String name = file.getName();
            if (!name.endsWith(".jar")) return;

            Field ignoredField = CoreModManager.class.getDeclaredField("ignoredModFiles");
            ignoredField.setAccessible(true);
            List<String> ignored = (List<String>) ignoredField.get(null);
            if (ignored != null) {
                ignored.remove(name);
            }
            List<String> reparse = CoreModManager.getReparseableCoremods();
            if (reparse != null && !reparse.contains(name)) {
                reparse.add(name);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public String getLaunchTarget() {
        return "net.minecraft.client.main.Main";
    }

    @Override
    public String[] getLaunchArguments() {
        return new String[0];
    }
}
