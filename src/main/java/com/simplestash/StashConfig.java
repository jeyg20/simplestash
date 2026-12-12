package com.simplestash;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class StashConfig {
    private StashConfig() {}

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue RADIUS, VERTICAL_RADIUS, COOLDOWN_TICKS;
    public static final ForgeConfigSpec.BooleanValue INCLUDE_HOTBAR, MOVE_TOOLS_AND_ARMOUR, RESPECT_PROTECTION,
            AUTODETECT, WAND;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> NEVER_MOVE, EXCLUDED_BLOCK_ENTITIES,
            NAME_KEYWORDS, WAND_NAMES;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Simple Stash. Everything here is server-side; players need no mod.").push("stash");
        RADIUS = b.comment("Horizontal search radius in blocks.").defineInRange("radius", 10, 1, 32);
        VERTICAL_RADIUS = b.comment("Vertical search radius in blocks.").defineInRange("verticalRadius", 5, 1, 32);
        COOLDOWN_TICKS = b.comment("Minimum ticks between two stashes by one player.").defineInRange("cooldownTicks", 10, 0, 1200);
        INCLUDE_HOTBAR = b.comment("Also stash the hotbar. Off: the hotbar, armour and offhand are never touched.")
                .define("includeHotbar", false);
        MOVE_TOOLS_AND_ARMOUR = b.comment("Also stash damageable items (tools, weapons, armour in the inventory).")
                .define("moveTools", false);
        NEVER_MOVE = b.comment("Items that are never stashed: \"modid:item\" or \"modid:*\".")
                .defineListAllowEmpty("neverMove", List.of(), o -> o instanceof String);
        b.pop();

        b.push("containers");
        AUTODETECT = b.comment("Guess which modded blocks are storage (a menu-opening container with 9+ slots, or a name containing a keyword below).",
                        "Turn off to use only vanilla containers and the block tag simplestash:containers.")
                .define("autodetect", true);
        NAME_KEYWORDS = b.comment("Block entity ids containing one of these words count as storage when autodetect is on.")
                .defineListAllowEmpty("nameKeywords", List.of("chest", "barrel", "crate", "cabinet", "locker", "sarcophagus", "coffin", "strongbox", "storage"),
                        o -> o instanceof String);
        EXCLUDED_BLOCK_ENTITIES = b.comment("Block entity ids that are never targets, e.g. \"mod:some_machine\". The block tag simplestash:excluded does the same.")
                .defineListAllowEmpty("excludedBlockEntities", List.of(), o -> o instanceof String);
        RESPECT_PROTECTION = b.comment("Skip containers the player could not open: spawn protection, vanilla locks, unopened loot chests,",
                        "and claims from mods that cancel the normal right-click event (FTB Chunks, Open Parties and Claims, ...).")
                .define("respectProtection", true);
        b.pop();

        b.push("wand");
        WAND = b.comment("Right-click a container while holding an item renamed to a wand name = /stash.").define("enabled", true);
        WAND_NAMES = b.comment("Item names that make a wand (case-insensitive). Rename any item on an anvil.")
                .defineListAllowEmpty("names", List.of("stash", "stash wand"), o -> o instanceof String);
        b.pop();
        SPEC = b.build();
    }
}
