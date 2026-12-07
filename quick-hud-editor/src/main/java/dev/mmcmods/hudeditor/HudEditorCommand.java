package dev.mmcmods.hudeditor;

import cc.polyfrost.oneconfig.internal.gui.HudGui;
import cc.polyfrost.oneconfig.utils.gui.GuiUtils;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;

import java.util.Arrays;
import java.util.List;

public class HudEditorCommand extends CommandBase {

    @Override
    public String getCommandName() {
        return "hud";
    }

    @Override
    public List<String> getCommandAliases() {
        return Arrays.asList("edithud", "hudeditor");
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/hud";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        GuiUtils.displayScreen(new HudGui());
    }
}
