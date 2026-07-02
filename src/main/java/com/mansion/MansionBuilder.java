package com.mansion;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.Bed;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the full job list for the mansion. Nothing here touches the world directly -
 * it only produces BlockChange / EntityJob objects that BuildTask applies gradually.
 *
 * Coordinate system: local (lx, ly, lz) matches the spec's X/Z grid.
 * ly = 0 is the Floor 1 walking surface. Negative ly is the basement.
 * World coords = origin + local.
 */
public class MansionBuilder {

    private final int ox, oy, oz;
    private final List<BlockChange> blocks = new ArrayList<>();
    private final List<EntityJob> entities = new ArrayList<>();

    // Floor geometry
    private static final int F1_H = 6;      // floor 1 wall height
    private static final int F1_CEIL = F1_H; // local y of floor1 ceiling / floor2 floor
    private static final int FOYER_CEIL = 12; // double height ceiling
    private static final int F2_H = 5;      // floor 2 wall height
    private static final int F2_CEIL = F1_CEIL + F2_H + 1; // roof deck level
    private static final int BASE_H = 5;    // basement height
    private static final int BASE_FLOOR = -BASE_H;

    // Palette
    private static final Material WALL_MAIN = Material.SMOOTH_QUARTZ;
    private static final Material WALL_TRIM = Material.CHISELED_QUARTZ_BLOCK;
    private static final Material FLOOR_MAIN = Material.POLISHED_DIORITE;
    private static final Material FLOOR_WOOD = Material.DARK_OAK_PLANKS;
    private static final Material ROOF_MAT = Material.DEEPSLATE_TILES;
    private static final Material WINDOW = Material.GLASS;
    private static final Material WINDOW_PANE = Material.GLASS_PANE;
    private static final Material ACCENT_GOLD = Material.GOLD_BLOCK;
    private static final Material LIGHT = Material.SEA_LANTERN;

    public MansionBuilder(int ox, int oy, int oz) {
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
    }

    public List<BlockChange> getBlocks() {
        return blocks;
    }

    public List<EntityJob> getEntities() {
        return entities;
    }

    public void buildAll() {
        buildBasement();
        buildFloor1();
        buildFloor2();
        buildRoof();
    }

    // ================================================================
    //  Low level helpers (local coords in, world coords out)
    // ================================================================

    private void set(int lx, int ly, int lz, Material mat) {
        blocks.add(new BlockChange(ox + lx, oy + ly, oz + lz, mat));
    }

    private void set(int lx, int ly, int lz, BlockData data) {
        blocks.add(new BlockChange(ox + lx, oy + ly, oz + lz, data.getMaterial(), data));
    }

    /** Solid fill, inclusive on all bounds. */
    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Material mat) {
        int xa = Math.min(x1, x2), xb = Math.max(x1, x2);
        int ya = Math.min(y1, y2), yb = Math.max(y1, y2);
        int za = Math.min(z1, z2), zb = Math.max(z1, z2);
        for (int x = xa; x <= xb; x++)
            for (int y = ya; y <= yb; y++)
                for (int z = za; z <= zb; z++)
                    set(x, y, z, mat);
    }

    private void air(int x1, int y1, int z1, int x2, int y2, int z2) {
        fill(x1, y1, z1, x2, y2, z2, Material.AIR);
    }

    /** Hollow room: floor, ceiling, 4 walls, cleared interior. y1 = floor level, y2 = ceiling level. */
    private void room(int x1, int z1, int x2, int z2, int y1, int y2, Material wallMat, Material floorMat) {
        int xa = Math.min(x1, x2), xb = Math.max(x1, x2);
        int za = Math.min(z1, z2), zb = Math.max(z1, z2);
        fill(xa, y1, za, xb, y1, zb, floorMat);          // floor
        fill(xa, y2, za, xb, y2, zb, wallMat);            // ceiling
        fill(xa, y1 + 1, za, xa, y2 - 1, zb, wallMat);    // west wall
        fill(xb, y1 + 1, za, xb, y2 - 1, zb, wallMat);    // east wall
        fill(xa, y1 + 1, za, xb, y2 - 1, za, wallMat);    // north wall
        fill(xa, y1 + 1, zb, xb, y2 - 1, zb, wallMat);    // south wall
        if (xb - xa > 1 && zb - za > 1) {
            air(xa + 1, y1 + 1, za + 1, xb - 1, y2 - 1, zb - 1); // interior
        }
    }

    private void windowStripX(int x, int z1, int z2, int y1, int y2) {
        fill(x, y1, z1, x, y2, z2, WINDOW);
    }

    private void windowStripZ(int x1, int x2, int z, int y1, int y2) {
        fill(x1, y1, z, x2, y2, z, WINDOW);
    }

    private void doorGap(int x1, int y1, int z1, int x2, int y2, int z2) {
        air(x1, y1, z1, x2, y2, z2);
    }

    private void spawnItemFrame(int lx, int ly, int lz, org.bukkit.block.BlockFace facing, Material item) {
        final int wx = ox + lx, wy = oy + ly, wz = oz + lz;
        entities.add(world -> {
            org.bukkit.Location loc = new org.bukkit.Location(world, wx + 0.5, wy + 0.5, wz + 0.5);
            world.spawn(loc, org.bukkit.entity.ItemFrame.class, frame -> {
                frame.setFacingDirection(facing, true);
                frame.getPersistentDataContainer(); // no-op touch
                frame.setItem(new org.bukkit.inventory.ItemStack(item));
            });
        });
    }

    private void spawnArmorStand(int lx, int ly, int lz, float yaw, Material helmet, Material chest, Material legs, Material boots) {
        final int wx = ox + lx, wy = oy + ly, wz = oz + lz;
        entities.add(world -> {
            org.bukkit.Location loc = new org.bukkit.Location(world, wx + 0.5, wy, wz + 0.5, yaw, 0);
            world.spawn(loc, org.bukkit.entity.ArmorStand.class, stand -> {
                stand.setBasePlate(true);
                stand.setArms(true);
                var eq = stand.getEquipment();
                if (eq != null) {
                    if (helmet != null) eq.setHelmet(new org.bukkit.inventory.ItemStack(helmet));
                    if (chest != null) eq.setChestplate(new org.bukkit.inventory.ItemStack(chest));
                    if (legs != null) eq.setLeggings(new org.bukkit.inventory.ItemStack(legs));
                    if (boots != null) eq.setBoots(new org.bukkit.inventory.ItemStack(boots));
                }
            });
        });
    }

    // ================================================================
    //  FLOOR 1  (y: 0 walking surface, walls 0..5, ceiling at 6)
    // ================================================================

    private void buildFloor1() {
        // Overall shell of the building footprint (excluding the open-air courtyard)
        // Slab under everything except the courtyard (which gets grass instead).
        fill(0, -1, 0, 160, -1, 40, Material.SMOOTH_STONE);   // foyer band foundation
        fill(0, -1, 0, 50, -1, 100, Material.SMOOTH_STONE);   // west wing foundation
        fill(110, -1, 0, 160, -1, 100, Material.SMOOTH_STONE);// east wing foundation
        fill(50, -1, 41, 110, -1, 100, Material.GRASS_BLOCK); // courtyard ground

        buildFoyer();
        buildWestWingFloor1();
        buildEastWingFloor1();
        buildCourtyard();

        // Perimeter exterior wall + windows around the whole floor1 footprint
        perimeterWallFloor1();
    }

    private void perimeterWallFloor1() {
        // North exterior wall (Z=0), full width, with big windows in foyer band
        fill(0, 0, 0, 160, F1_H, 0, WALL_MAIN);
        windowStripX0to(0, 160, 0, 2, 5);
        // South exterior wall only where floor1 rooms exist (not courtyard, which is open)
        fill(0, 0, 100, 50, F1_H, 100, WALL_MAIN);
        fill(110, 0, 100, 160, F1_H, 100, WALL_MAIN);
        // West exterior wall (X=0)
        fill(0, 0, 0, 0, F1_H, 100, WALL_MAIN);
        // East exterior wall (X=160)
        fill(160, 0, 0, 160, F1_H, 100, WALL_MAIN);
        // Trim / plinth line
        fill(0, 0, 0, 160, 0, 0, WALL_TRIM);
        fill(0, 0, 100, 50, 0, 100, WALL_TRIM);
        fill(110, 0, 100, 160, 0, 100, WALL_TRIM);
        // Grand entrance doorway on the north wall, centered on the foyer
        doorGap(76, 1, 0, 84, 4, 0);
    }

    private void windowStripX0to(int x1, int x2, int z, int y1, int y2) {
        for (int x = x1 + 4; x <= x2 - 4; x += 8) {
            fill(x, y1, z, x + 3, y2, z, WINDOW);
        }
    }

    /** Grand Foyer & Atrium: X 50-110, Z 0-40, double-height ceiling to y=12, split staircase. */
    private void buildFoyer() {
        int x1 = 50, x2 = 110, z1 = 0, z2 = 40;
        fill(x1, 0, z1, x2, 0, z2, Material.POLISHED_BLACKSTONE); // grand floor
        // checkerboard accent
        for (int x = x1; x <= x2; x += 2) {
            for (int z = z1; z <= z2; z += 2) {
                set(x, 0, z, Material.POLISHED_BLACKSTONE_BRICKS);
            }
        }
        // Interior walls separating foyer from wings already handled by wing walls.
        // Double-height ceiling cap at y=12 (glass skylight strip down the middle)
        fill(x1, FOYER_CEIL, z1, x2, FOYER_CEIL, z2, WALL_MAIN);
        fill(x1 + 20, FOYER_CEIL, z1 + 5, x2 - 20, FOYER_CEIL, z2 - 5, WINDOW); // skylight
        // Gold trim ring at floor1 ceiling height around the atrium opening
        fill(x1, F1_CEIL, z1, x2, F1_CEIL, z1, ACCENT_GOLD);
        fill(x1, F1_CEIL, z2, x2, F1_CEIL, z2, ACCENT_GOLD);

        buildSplitStaircase(x1, x2, z1, z2);

        // Chandelier-ish center light
        set((x1 + x2) / 2, FOYER_CEIL - 1, (z1 + z2) / 2, Material.SEA_LANTERN);
    }

    /** A split staircase: one flight up the center back wall, splitting left/right up to Floor 2. */
    private void buildSplitStaircase(int x1, int x2, int z1, int z2) {
        int centerX = (x1 + x2) / 2;
        int startZ = z2 - 3;
        // Straight run of 6 steps to a landing at y=6 (half the total rise, remaining rise handled by landing height)
        for (int i = 0; i < 6; i++) {
            int y = i + 1;
            int z = startZ - i;
            fill(centerX - 3, 0, z, centerX + 3, y, z, WALL_TRIM); // riser block
            BlockData data = stairData(org.bukkit.block.BlockFace.SOUTH);
            fill(centerX - 3, y, z, centerX + 3, y, z, WALL_TRIM);
            for (int sx = centerX - 3; sx <= centerX + 3; sx++) {
                set(sx, y, z, data);
            }
        }
        int landingZ = startZ - 6;
        int landingY = 6;
        fill(centerX - 4, landingY, landingZ - 3, centerX + 4, landingY, landingZ, WALL_TRIM); // landing platform

        // Left flight up to Floor 2 (y 6 -> 11), curving toward -X
        for (int i = 0; i < 5; i++) {
            int y = landingY + i + 1;
            int x = centerX - 4 - i;
            fill(x, 0, landingZ - 3, x, y, landingZ, WALL_TRIM);
            BlockData data = stairData(org.bukkit.block.BlockFace.EAST);
            for (int z = landingZ - 3; z <= landingZ; z++) {
                set(x, y, z, data);
            }
        }
        // Right flight up to Floor 2, curving toward +X
        for (int i = 0; i < 5; i++) {
            int y = landingY + i + 1;
            int x = centerX + 4 + i;
            fill(x, 0, landingZ - 3, x, y, landingZ, WALL_TRIM);
            BlockData data = stairData(org.bukkit.block.BlockFace.WEST);
            for (int z = landingZ - 3; z <= landingZ; z++) {
                set(x, y, z, data);
            }
        }
        // Gold railings along the staircase edges
        fill(centerX - 4, 1, startZ - 5, centerX - 4, F1_CEIL, startZ, Material.AIR);
    }

    private BlockData stairData(org.bukkit.block.BlockFace facing) {
        Stairs stairs = (Stairs) Material.SMOOTH_QUARTZ_STAIRS.createBlockData();
        stairs.setFacing(facing);
        stairs.setHalf(Bisected.Half.BOTTOM);
        return stairs;
    }

    /** West wing floor 1: ballroom/dining (Z0-50) and kitchen/pantry/cold storage (Z51-100). */
    private void buildWestWingFloor1() {
        room(1, 1, 49, 49, 0, F1_CEIL, WALL_MAIN, FLOOR_WOOD);
        // Divider between ballroom (Z1-49) and dining sub-area handled as one open hall,
        // with a colonnade of pillars down the middle for grandeur.
        for (int z = 5; z <= 45; z += 10) {
            fill(24, 1, z, 26, F1_H - 1, z, WALL_TRIM);
        }
        // gold chandelier strip
        for (int z = 5; z <= 45; z += 10) {
            set(25, F1_H - 1, z, LIGHT);
        }
        // Windows along the west exterior wall of the ballroom
        for (int z = 5; z <= 45; z += 10) {
            fill(0, 2, z, 0, 4, z + 2, WINDOW);
        }

        // Kitchen / pantry / cold storage: Z 51-100
        room(1, 51, 49, 99, 0, F1_CEIL, WALL_MAIN, Material.SMOOTH_STONE);
        // divider wall splitting kitchen (Z51-75) from pantry+cold storage (Z76-100)
        fill(1, 1, 75, 49, F1_H - 1, 75, WALL_TRIM);
        doorGap(24, 1, 75, 27, 3, 75);
        // Kitchen counters + furnaces along the north wall of the kitchen block
        fill(2, 1, 52, 48, 1, 52, Material.SMOOTH_QUARTZ);
        for (int x = 3; x <= 47; x += 2) {
            set(x, 2, 52, Material.FURNACE);
        }
        fill(2, 1, 54, 20, 1, 74, Material.CUT_COPPER); // island counters

        // Pantry (Z76-88) - shelving via bookshelvesque barrels
        for (int x = 2; x <= 48; x += 2) {
            fill(x, 1, 77, x, 3, 77, Material.BARREL);
        }
        // Walk-in cold storage room (Z 89-99), packed ice themed, insulated door
        fill(2, 1, 89, 48, F1_H - 1, 89, WALL_TRIM); // cold room front wall
        doorGap(24, 1, 89, 26, 3, 89);
        room(3, 90, 47, 98, 0, F1_H, Material.PACKED_ICE, Material.BLUE_ICE);
        fill(4, 1, 91, 46, F1_H - 1, 97, Material.AIR); // hollow interior for storage racks below
        for (int x = 6; x <= 44; x += 4) {
            fill(x, 1, 92, x, 3, 96, Material.WHITE_STAINED_GLASS); // frosted shelving uprights
        }
    }

    /** East wing floor 1: indoor pool (Z0-60) and garage/repair bay (Z61-100). */
    private void buildEastWingFloor1() {
        // Pool hall shell - the ceiling here is GLASS (skylight) instead of solid,
        // since Floor 2 guest suites sit above it.
        int x1 = 111, x2 = 159, z1 = 1, z2 = 59;
        fill(x1, 0, z1, x2, 0, z2, Material.PRISMARINE);
        fill(x1, F1_CEIL, z1, x2, F1_CEIL, z2, WINDOW); // glass ceiling
        fill(x1, 1, z1, x1, F1_H - 1, z2, WALL_MAIN);
        fill(x2, 1, z1, x2, F1_H - 1, z2, WALL_MAIN);
        fill(x1, 1, z1, x2, F1_H - 1, z1, WALL_MAIN);
        fill(x1, 1, z2, x2, F1_H - 1, z2, WALL_MAIN);

        // Multi-level pool: deep end + shallow end with a mid step ledge
        fill(115, -3, 5, 155, -1, 30, Material.WATER);     // deep end
        fill(115, -1, 5, 155, -1, 30, Material.PRISMARINE);
        fill(115, -1, 31, 155, -1, 45, Material.WATER);    // shallow end (1 block deep)
        fill(115, -1, 46, 155, -1, 55, Material.PRISMARINE_BRICKS); // pool deck
        for (int x = 118; x <= 152; x += 6) {
            set(x, 0, 50, Material.SEA_LANTERN); // deck lighting
        }
        // Poolside loungers
        for (int x = 120; x <= 150; x += 10) {
            set(x, 0, 53, Material.QUARTZ_SLAB);
        }

        // 3-car decorative garage + redstone repair bay: Z61-100
        int gz1 = 61, gz2 = 99;
        room(111, gz1, 159, gz2, 0, F1_CEIL, WALL_MAIN, Material.SMOOTH_STONE);
        // three garage bays divided by iron-block pillars, each with a piston "door"
        int[] bayStarts = {112, 128, 144};
        for (int bx : bayStarts) {
            fill(bx, 1, gz1, bx, F1_H - 1, gz1, Material.IRON_BLOCK);
            // roller door: piston-backed iron block row, lever to trigger
            fill(bx + 1, 1, gz1, bx + 13, 4, gz1, Material.STICKY_PISTON);
            fill(bx + 1, 1, gz1 + 1, bx + 13, 4, gz1 + 1, Material.IRON_BLOCK);
            set(bx + 1, 4, gz1, Material.LEVER);
        }
        // Redstone repair bay at the back with a hopper/dispenser tool rack
        fill(120, 1, 90, 150, 1, 96, Material.SMOOTH_STONE_SLAB);
        for (int x = 122; x <= 148; x += 4) {
            set(x, 1, 92, Material.DISPENSER);
            set(x, 1, 93, Material.CRAFTING_TABLE);
        }
    }

    /** Courtyard: X50-110, Z41-100, fully open to the sky. */
    private void buildCourtyard() {
        int x1 = 50, x2 = 110, z1 = 41, z2 = 100;
        // Infinity pool
        fill(x1 + 10, -2, z1 + 5, x2 - 10, -1, z1 + 30, Material.WATER);
        fill(x1 + 9, -1, z1 + 4, x2 - 9, -1, z1 + 31, Material.SEA_LANTERN); // infinity edge glow
        fill(x1 + 10, -1, z1 + 5, x2 - 10, -1, z1 + 30, Material.PRISMARINE);
        fill(x1 + 10, -2, z1 + 5, x2 - 10, -2, z1 + 30, Material.WATER);

        // Lounge chair area
        for (int x = x1 + 15; x <= x2 - 15; x += 6) {
            Stairs chair = (Stairs) Material.QUARTZ_STAIRS.createBlockData();
            chair.setFacing(org.bukkit.block.BlockFace.NORTH);
            set(x, 0, z1 + 35, chair);
            set(x, 0, z1 + 36, Material.QUARTZ_SLAB);
        }

        // Custom trees dotted around the lawn
        int[][] treeSpots = {{x1 + 8, z1 + 45}, {x1 + 25, z1 + 50}, {x2 - 25, z1 + 50}, {x2 - 8, z1 + 45}, {(x1 + x2) / 2, z2 - 5}};
        for (int[] spot : treeSpots) {
            buildCustomTree(spot[0], spot[1]);
        }
        // Perimeter hedge / low wall since the courtyard is open air
        fill(x1, 0, z1, x2, 0, z1, Material.GRASS_BLOCK);
    }

    private void buildCustomTree(int x, int z) {
        fill(x, 0, z, x, 4, z, Material.DARK_OAK_LOG);
        fill(x - 2, 4, z - 2, x + 2, 6, z + 2, Material.AZALEA_LEAVES);
        fill(x - 1, 7, z - 1, x + 1, 7, z + 1, Material.AZALEA_LEAVES);
    }

    // ================================================================
    //  FLOOR 2  (local y 6..11)
    // ================================================================

    private void buildFloor2() {
        buildMezzanine();
        buildMasterSuite();
        buildGuestSuites();
        buildTheaterLibrary();
    }

    /** Center Mezzanine: X50-110, Z0-25. Balcony ring overlooking the foyer; center stays open. */
    private void buildMezzanine() {
        int x1 = 50, x2 = 110, z1 = 0, z2 = 25;
        int y = F1_CEIL; // 6
        int ringWidth = 4;
        // Balcony ring floor (perimeter only - the middle stays open down to the foyer)
        fill(x1, y, z1, x2, y, z1 + ringWidth, FLOOR_MAIN);      // north strip
        fill(x1, y, z1, x1 + ringWidth, y, z2, FLOOR_MAIN);      // west strip
        fill(x2 - ringWidth, y, z1, x2, y, z2, FLOOR_MAIN);      // east strip
        fill(x1, y, z2 - ringWidth, x2, y, z2, FLOOR_MAIN);      // south strip (rail edge over foyer)
        // Glass balustrade overlooking the foyer below
        fill(x1 + ringWidth, y, z2 - ringWidth, x2 - ringWidth, y + 1, z2 - ringWidth, WINDOW_PANE);
        fill(x1, y, z1, x2, y + F2_H, z1, WALL_MAIN); // back wall of mezzanine hallway
        fill(x1, y + F2_H, z1, x2, y + F2_H, z2, WALL_MAIN); // ceiling over the ring only (center left open)
        air(x1 + ringWidth, y + F2_H, z1 + ringWidth, x2 - ringWidth, y + F2_H, z2 - 0); // keep atrium void open to roof glass
        // Hallway lighting
        for (int x = x1 + 6; x <= x2 - 6; x += 8) {
            set(x, y + F2_H - 1, z1 + 2, LIGHT);
        }
    }

    /** Master Suite: X0-50, Z0-60. Bed platform (X0-30) + closet/en-suite (X31-50). */
    private void buildMasterSuite() {
        int y = F1_CEIL;
        room(1, 1, 49, 59, y, y + F2_H, WALL_MAIN, FLOOR_WOOD);

        // Bed platform, X0-30
        fill(2, y + 1, 5, 29, y + 1, 30, Material.DARK_OAK_PLANKS); // raised platform
        fill(2, y + 2, 5, 29, y + 2, 30, Material.AIR);
        int bedX = 10, bedZ = 15;
        placeBed(bedX, y + 2, bedZ, org.bukkit.block.BlockFace.SOUTH, Material.RED_BED);
        // Floor-to-ceiling glass windows on the west exterior wall (X=0)
        fill(0, y + 1, 2, 0, y + F2_H - 1, 30, WINDOW);

        // Walk-in armor closet + en-suite bathroom, X31-50
        fill(31, y + 1, 1, 31, y + F2_H - 1, 59, WALL_TRIM); // divider wall
        doorGap(31, y + 1, 29, 31, y + 3, 31);
        // Closet: armor stand rows
        for (int x = 33; x <= 48; x += 3) {
            spawnArmorStand(x, y + 1, 5, 180f, Material.NETHERITE_HELMET, Material.NETHERITE_CHESTPLATE, Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS);
            fill(x - 1, y + 1, 6, x + 1, y + 1, 6, Material.WHITE_STAINED_GLASS_PANE);
        }
        // En-suite bathroom fixtures (simple representation)
        fill(38, y + 1, 40, 48, y + 1, 55, Material.WHITE_TERRACOTTA);
        set(40, y + 1, 42, Material.CAULDRON);
        set(45, y + 1, 42, Material.CAULDRON);
    }

    private void placeBed(int lx, int ly, int lz, org.bukkit.block.BlockFace facing, Material bedMat) {
        Bed foot = (Bed) bedMat.createBlockData();
        foot.setFacing(facing);
        foot.setPart(Bed.Part.FOOT);
        Bed head = (Bed) bedMat.createBlockData();
        head.setFacing(facing);
        head.setPart(Bed.Part.HEAD);
        org.bukkit.block.BlockFace headOffset = facing;
        set(lx, ly, lz, foot);
        int hx = lx + headOffset.getModX();
        int hz = lz + headOffset.getModZ();
        set(hx, ly, hz, head);
    }

    /** Guest Suites: X110-160, Z0-100, three 16x30 luxury bedrooms with private balconies. */
    private void buildGuestSuites() {
        int y = F1_CEIL;
        int x1 = 111, x2 = 159;
        // Hallway spine along the west edge of the wing
        fill(x1, y, 1, x1 + 15, y, 99, FLOOR_MAIN);
        fill(x1, y + F2_H, 0, x2, y + F2_H, 100, WALL_MAIN); // wing ceiling
        for (int z = 5; z <= 95; z += 10) {
            set(x1 + 7, y + F2_H - 1, z, LIGHT);
        }

        int[] roomStartsZ = {1, 34, 67};
        for (int rz : roomStartsZ) {
            buildGuestRoom(x1 + 16, rz, x2, rz + 31, y);
        }
    }

    private void buildGuestRoom(int x1, int z1, int x2, int z2, int y) {
        room(x1, z1, x2 - 4, z2, y, y + F2_H, WALL_MAIN, FLOOR_WOOD);
        placeBed(x1 + 4, y + 1, z1 + 4, org.bukkit.block.BlockFace.EAST, Material.BLUE_BED);
        // Private balcony facing outward (east, toward X=160)
        fill(x2 - 3, y + 1, z1 + 8, x2, y + 1, z2 - 8, FLOOR_MAIN);   // balcony deck
        fill(x2, y, z1 + 8, x2, y + F2_H, z2 - 8, Material.AIR);      // opening
        fill(x2, y + 1, z1 + 8, x2, y + 2, z1 + 8, WINDOW_PANE);      // railing sides
        fill(x2, y + 1, z2 - 8, x2, y + 2, z2 - 8, WINDOW_PANE);
        fill(x2, y + 1, z1 + 8, x2, y + 1, z2 - 8, WINDOW_PANE);      // balcony railing front (low)
        // Glass door to balcony
        fill(x2 - 4, y + 1, (z1 + z2) / 2, x2 - 4, y + 2, (z1 + z2) / 2, Material.AIR);
    }

    /** Home Theater & Library: X0-50, Z61-100. */
    private void buildTheaterLibrary() {
        int y = F1_CEIL;
        // Theater half, Z61-80
        room(1, 61, 49, 80, y, y + F2_H, Material.BLACK_WOOL, Material.BLACK_CONCRETE);
        for (int z = 65; z <= 76; z += 4) {
            fill(5, y + 3, z, 45, y + 3, z, Material.REDSTONE_LAMP);
        }
        // Screen wall
        fill(3, y + 1, 62, 47, y + 4, 62, Material.WHITE_CONCRETE);
        // Theater seating rows (stairs as reclined seats)
        for (int z = 68; z <= 78; z += 3) {
            Stairs seat = (Stairs) Material.DARK_OAK_STAIRS.createBlockData();
            seat.setFacing(org.bukkit.block.BlockFace.NORTH);
            for (int x = 6; x <= 44; x += 4) {
                set(x, y + 1, z, seat);
            }
        }

        // Library half, Z81-100, multi-tier bookshelves + lecterns
        room(1, 81, 49, 99, y, y + F2_H, WALL_MAIN, FLOOR_WOOD);
        for (int tier = 0; tier < 2; tier++) {
            int by = y + 1 + tier * 2;
            fill(3, by, 83, 47, by + 1, 83, Material.BOOKSHELF);
            fill(3, by, 97, 47, by + 1, 97, Material.BOOKSHELF);
        }
        for (int x = 10; x <= 40; x += 10) {
            set(x, y + 1, 90, Material.LECTERN);
        }
        // Catwalk railing for the upper bookshelf tier
        fill(3, y + 4, 84, 47, y + 4, 96, WINDOW_PANE);
    }

    // ================================================================
    //  ROOF (caps floor 2, leaves courtyard + atrium skylight open)
    // ================================================================

    private void buildRoof() {
        int y = F2_CEIL;
        fill(0, y, 0, 50, y, 100, ROOF_MAT);
        fill(110, y, 0, 160, y, 100, ROOF_MAT);
        fill(50, y, 0, 110, y, 40, ROOF_MAT); // sits above the already-capped foyer skylight
        // leave courtyard (50-110, 41-100) open to sky entirely
        // parapet trim
        fill(0, y, 0, 160, y, 0, WALL_TRIM);
    }

    // ================================================================
    //  BASEMENT (local y -5..-1)
    // ================================================================

    private void buildBasement() {
        // Shell
        int y1 = BASE_FLOOR, y2 = -1;
        fill(0, y1, 0, 160, y1, 100, Material.SMOOTH_STONE);   // floor
        fill(0, y2, 0, 160, y2, 100, Material.SMOOTH_STONE);   // ceiling (= floor1 foundation)
        fill(0, y1, 0, 0, y2, 100, Material.DEEPSLATE_BRICKS);
        fill(160, y1, 0, 160, y2, 100, Material.DEEPSLATE_BRICKS);
        fill(0, y1, 0, 160, y2, 0, Material.DEEPSLATE_BRICKS);
        fill(0, y1, 100, 160, y2, 100, Material.DEEPSLATE_BRICKS);
        air(1, y1 + 1, 1, 159, y2 - 1, 99);
        for (int x = 10; x <= 150; x += 15) {
            for (int z = 10; z <= 90; z += 15) {
                set(x, y2 - 1, z, LIGHT);
            }
        }

        buildStorageSilo();
        buildSmelterArray();
        buildVault();
    }

    /** Central Storage Silo: X50-110, Z20-80. Chests stacked 4 high + item frame labels. */
    private void buildStorageSilo() {
        int x1 = 51, x2 = 109, z1 = 21, z2 = 79;
        fill(x1 - 1, BASE_FLOOR, z1 - 1, x2 + 1, -2, z1 - 1, WALL_TRIM);
        fill(x1 - 1, BASE_FLOOR, z2 + 1, x2 + 1, -2, z2 + 1, WALL_TRIM);
        fill(x1 - 1, BASE_FLOOR, z1 - 1, x1 - 1, -2, z2 + 1, WALL_TRIM);
        fill(x2 + 1, BASE_FLOOR, z1 - 1, x2 + 1, -2, z2 + 1, WALL_TRIM);

        Material[] labelItems = {Material.COBBLESTONE, Material.IRON_INGOT, Material.GOLD_INGOT,
                Material.DIAMOND, Material.REDSTONE, Material.OAK_LOG, Material.WHEAT, Material.EMERALD};
        int row = 0;
        for (int x = x1 + 1; x <= x2 - 2; x += 3) {
            int itemIdx = (row) % labelItems.length;
            for (int stack = 0; stack < 4; stack++) {
                int cy = BASE_FLOOR + 1 + stack;
                set(x, cy, z1 + 1, Material.CHEST);
                set(x + 1, cy, z1 + 1, Material.CHEST);
            }
            spawnItemFrame(x, BASE_FLOOR + 5, z1 + 1, org.bukkit.block.BlockFace.SOUTH, labelItems[itemIdx]);
            row++;
        }
        // Hopper sorting spine feeding a central output row of barrels
        fill(x1 + 1, BASE_FLOOR + 1, z2 - 3, x2 - 2, BASE_FLOOR + 1, z2 - 3, Material.HOPPER);
        fill(x1 + 1, BASE_FLOOR, z2 - 2, x2 - 2, BASE_FLOOR, z2 - 2, Material.BARREL);
        // Support pillars every 20 blocks
        for (int x = x1 + 10; x <= x2 - 10; x += 20) {
            fill(x, BASE_FLOOR, z1, x, -2, z1 + 55, WALL_TRIM);
        }
    }

    /** Super-Smelter Array: X0-50, Z0-50. Multi-hopper automated furnace bank. */
    private void buildSmelterArray() {
        int x1 = 2, x2 = 48, z1 = 2, z2 = 48;
        fill(x1 - 1, BASE_FLOOR, z1 - 1, x2 + 1, -2, z1 - 1, WALL_TRIM);
        fill(x1 - 1, BASE_FLOOR, z2 + 1, x2 + 1, -2, z2 + 1, WALL_TRIM);
        fill(x1 - 1, BASE_FLOOR, z1 - 1, x1 - 1, -2, z2 + 1, WALL_TRIM);
        fill(x2 + 1, BASE_FLOOR, z1 - 1, x2 + 1, -2, z2 + 1, WALL_TRIM);

        // Input hopper rail feeding rows of furnaces, each furnace over a hopper into a chest below
        for (int z = z1 + 2; z <= z2 - 6; z += 4) {
            fill(x1, BASE_FLOOR + 2, z, x2, BASE_FLOOR + 2, z, Material.HOPPER);   // feed line
            for (int x = x1 + 2; x <= x2 - 2; x += 2) {
                set(x, BASE_FLOOR + 1, z, Material.FURNACE);
                set(x, BASE_FLOOR, z, Material.HOPPER);   // output collection
            }
        }
        fill(x1, BASE_FLOOR, z2 - 4, x2, BASE_FLOOR, z2 - 4, Material.CHEST); // output storage row
        // Fuel supply chest + lever-triggered redstone clock (simplified visual)
        set(x1 + 1, BASE_FLOOR + 1, z2 - 2, Material.CHEST);
        set(x1 + 1, BASE_FLOOR + 1, z2 - 1, Material.LEVER);
        fill(x1 + 1, BASE_FLOOR, z2 - 1, x2 - 1, BASE_FLOOR, z2 - 1, Material.REDSTONE_WIRE);
    }

    /** Netherite Armor Vault: X110-160, Z40-90. Obsidian-lined, piston door, armor stand displays. */
    private void buildVault() {
        int x1 = 111, x2 = 159, z1 = 41, z2 = 89;
        room(x1, z1, x2, z2, BASE_FLOOR, -1, Material.OBSIDIAN, Material.OBSIDIAN);

        // Piston-secured entrance on the north wall
        int doorX = (x1 + x2) / 2;
        fill(doorX - 1, BASE_FLOOR + 1, z1, doorX + 1, BASE_FLOOR + 3, z1, Material.STICKY_PISTON);
        fill(doorX - 1, BASE_FLOOR + 1, z1 - 1, doorX + 1, BASE_FLOOR + 3, z1 - 1, Material.OBSIDIAN);
        set(doorX + 3, BASE_FLOOR + 1, z1 - 1, Material.LEVER);
        fill(doorX - 1, BASE_FLOOR + 1, z1 - 1, doorX + 3, BASE_FLOOR + 1, z1 - 1, Material.REDSTONE_WIRE);

        // Armor stand displays around the walls
        int stands = 0;
        for (int x = x1 + 4; x <= x2 - 4; x += 6) {
            spawnArmorStand(x, BASE_FLOOR + 1, z1 + 3, 180f, Material.NETHERITE_HELMET, Material.NETHERITE_CHESTPLATE, Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS);
            spawnArmorStand(x, BASE_FLOOR + 1, z2 - 3, 0f, Material.NETHERITE_HELMET, Material.NETHERITE_CHESTPLATE, Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS);
            fill(x - 1, BASE_FLOOR, z1 + 3, x + 1, BASE_FLOOR, z1 + 3, Material.GOLD_BLOCK); // display plinth
            fill(x - 1, BASE_FLOOR, z2 - 3, x + 1, BASE_FLOOR, z2 - 3, Material.GOLD_BLOCK);
            stands++;
        }
        // Center display case for a netherite ingot trophy
        fill(x1 + 20, BASE_FLOOR, (z1 + z2) / 2, x2 - 20, BASE_FLOOR, (z1 + z2) / 2, Material.GOLD_BLOCK);
        spawnItemFrame((x1 + x2) / 2, BASE_FLOOR + 1, (z1 + z2) / 2, org.bukkit.block.BlockFace.UP, Material.NETHERITE_INGOT);
        // Ambient lighting
        for (int x = x1 + 8; x <= x2 - 8; x += 12) {
            set(x, -2, (z1 + z2) / 2, LIGHT);
        }
    }
}
