package com.mansion;

import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class BuildTask extends BukkitRunnable {

    private static final int BLOCKS_PER_TICK = 15000;

    private final World world;
    private final List<BlockChange> blocks;
    private final List<EntityJob> entities;
    private final CommandSender notify;
    private final AtomicBoolean cancelled;

    private int index = 0;
    private boolean placingEntities = false;
    private int entityIndex = 0;

    public BuildTask(World world, List<BlockChange> blocks, List<EntityJob> entities, CommandSender notify, AtomicBoolean cancelled) {
        this.world = world;
        this.blocks = blocks;
        this.entities = entities;
        this.notify = notify;
        this.cancelled = cancelled;
    }

    @Override
    public void run() {
        if (cancelled.get()) {
            notify.sendMessage("§c[Mansion] Build cancelled.");
            this.cancel();
            return;
        }

        if (!placingEntities) {
            int placed = 0;
            int total = blocks.size();
            while (placed < BLOCKS_PER_TICK && index < total) {
                BlockChange bc = blocks.get(index);
                Block block = world.getBlockAt(bc.x(), bc.y(), bc.z());
                if (bc.data() != null) {
                    block.setBlockData(bc.data(), false);
                } else {
                    block.setType(bc.material(), false);
                }
                index++;
                placed++;
            }
            if (index % (BLOCKS_PER_TICK * 20) < BLOCKS_PER_TICK) {
                int pct = total == 0 ? 100 : (int) ((index * 100L) / total);
                notify.sendMessage("§b[Mansion] Building... " + pct + "% (" + index + "/" + total + " blocks)");
            }
            if (index >= total) {
                placingEntities = true;
                notify.sendMessage("§b[Mansion] Blocks placed. Spawning fixtures (chests, frames, armor stands)...");
            }
            return;
        }

        int placed = 0;
        while (placed < 200 && entityIndex < entities.size()) {
            entities.get(entityIndex).spawn(world);
            entityIndex++;
            placed++;
        }
        if (entityIndex >= entities.size()) {
            notify.sendMessage("§a[Mansion] Build complete! " + blocks.size() + " blocks, " + entities.size() + " fixtures placed.");
            this.cancel();
        }
    }
}
