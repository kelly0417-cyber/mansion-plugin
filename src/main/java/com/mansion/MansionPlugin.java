package com.mansion;

import org.bukkit.plugin.java.JavaPlugin;

public class MansionPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        MansionCommand handler = new MansionCommand(this);
        getCommand("buildmansion").setExecutor(handler);
        getCommand("cancelmansion").setExecutor(handler);
        getLogger().info("MansionPlugin enabled. Use /buildmansion to generate the estate.");
    }

    @Override
    public void onDisable() {
        getLogger().info("MansionPlugin disabled.");
    }
}
