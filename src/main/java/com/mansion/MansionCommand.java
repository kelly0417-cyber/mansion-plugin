package com.mansion;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.concurrent.atomic.AtomicBoolean;

public class MansionCommand implements CommandExecutor {

    private final MansionPlugin plugin;
    private BuildTask activeTask;
    private AtomicBoolean cancelFlag;

    public MansionCommand(MansionPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("cancelmansion")) {
            if (cancelFlag != null) {
                cancelFlag.set(true);
                sender.sendMessage("§c[Mansion] Cancelling build...");
            } else {
                sender.sendMessage("§7[Mansion] No build is currently running.");
            }
            return true;
        }

        if (!command.getName().equalsIgnoreCase("buildmansion")) {
            return false;
        }

        World world;
        int x, y, z;

        if (args.length >= 3) {
            try {
                x = Integer.parseInt(args[0]);
                y = Integer.parseInt(args[1]);
                z = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                sender.sendMessage("§c[Mansion] Coordinates must be integers.");
                return true;
            }
            if (sender instanceof Player p) {
                world = p.getWorld();
            } else {
                world = plugin.getServer().getWorlds().get(0);
            }
        } else if (sender instanceof Player p) {
            Location loc = p.getLocation();
            world = p.getWorld();
            x = loc.getBlockX();
            y = loc.getBlockY();
            z = loc.getBlockZ();
        } else {
            sender.sendMessage("§c[Mansion] Console must supply coordinates: /buildmansion <x> <y> <z>");
            return true;
        }

        if (activeTask != null && cancelFlag != null && !cancelFlag.get()) {
            sender.sendMessage("§c[Mansion] A build is already in progress. Use /cancelmansion first.");
            return true;
        }

        sender.sendMessage("§a[Mansion] Generating layout... footprint is 160 x 100, spanning basement to roof.");
        sender.sendMessage("§7[Mansion] Origin set at " + x + ", " + y + ", " + z + " (north-west ground corner of Floor 1).");

        MansionBuilder builder = new MansionBuilder(x, y, z);
        builder.buildAll();

        cancelFlag = new AtomicBoolean(false);
        activeTask = new BuildTask(world, builder.getBlocks(), builder.getEntities(), sender, cancelFlag);
        activeTask.runTaskTimer(plugin, 1L, 1L);

        return true;
    }
}
