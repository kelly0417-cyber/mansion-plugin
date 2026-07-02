package com.mansion;

import org.bukkit.World;

@FunctionalInterface
public interface EntityJob {
    void spawn(World world);
}
