package com.mansion;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * A single queued block placement. World coordinates are already resolved
 * (origin offset applied) by the time this is created.
 */
public record BlockChange(int x, int y, int z, Material material, BlockData data) {

    public BlockChange(int x, int y, int z, Material material) {
        this(x, y, z, material, null);
    }
}
