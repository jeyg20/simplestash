package com.simplestash;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.LockCode;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Field;
import java.util.Locale;

/** Decides what counts as a storage container and whether a player may use it. */
final class Storage {
    private Storage() {}

    static final TagKey<Block> CONTAINERS = TagKey.create(Registries.BLOCK, new ResourceLocation(SimpleStash.MODID, "containers"));
    static final TagKey<Block> EXCLUDED = TagKey.create(Registries.BLOCK, new ResourceLocation(SimpleStash.MODID, "excluded"));

    // Protected vanilla fields, read without side effects (SRG names; remapped to the runtime names by Forge).
    private static final Field LOOT_TABLE = field(RandomizableContainerBlockEntity.class, "f_59605_"); // lootTable
    private static final Field LOCK_KEY = field(BaseContainerBlockEntity.class, "f_58621_");           // lockKey

    private static Field field(Class<?> c, String srg) {
        try { return ObfuscationReflectionHelper.findField(c, srg); }
        catch (RuntimeException e) { SimpleStash.LOG.warn("[simplestash] field {} not found on {}", srg, c.getName()); return null; }
    }

    static IItemHandler handler(BlockEntity be) {
        return be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
    }

    /** Is this block entity a storage container we may deposit into? */
    static boolean isStorage(BlockEntity be) {
        BlockState state = be.getBlockState();
        if (state.is(EXCLUDED)) return false;
        ResourceLocation id = ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(be.getType());
        String sid = id == null ? "" : id.toString();
        if (StashConfig.EXCLUDED_BLOCK_ENTITIES.get().contains(sid)) return false;

        boolean yes = be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity || be instanceof ShulkerBoxBlockEntity
                || state.is(CONTAINERS);
        IItemHandler h = null;
        if (!yes && StashConfig.AUTODETECT.get()) {
            h = handler(be);
            if (h == null) return false;
            if (be instanceof AbstractFurnaceBlockEntity || be instanceof HopperBlockEntity || be instanceof DispenserBlockEntity
                    || be instanceof BrewingStandBlockEntity) return false;
            String path = id == null ? "" : id.getPath().toLowerCase(Locale.ROOT);
            for (String k : StashConfig.NAME_KEYWORDS.get()) {
                if (!k.isEmpty() && path.contains(k.toLowerCase(Locale.ROOT))) { yes = true; break; }
            }
            if (!yes && be instanceof BaseContainerBlockEntity && h.getSlots() >= 9) yes = true;
        }
        return yes && (h != null || handler(be) != null);
    }

    /** true if this container, or the other half of a double chest, still has ungenerated structure loot. */
    static boolean lootPending(ServerLevel level, BlockEntity be) {
        if (hasLootTable(be)) return true;
        if (be instanceof ChestBlockEntity) {
            BlockState st = be.getBlockState();
            if (st.hasProperty(ChestBlock.TYPE) && st.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                BlockEntity o = level.getBlockEntity(be.getBlockPos().relative(ChestBlock.getConnectedDirection(st)));
                return o != null && hasLootTable(o);
            }
        }
        return false;
    }

    private static boolean hasLootTable(BlockEntity be) {
        if (!(be instanceof RandomizableContainerBlockEntity)) return false;
        if (LOOT_TABLE == null) return true; // unknown: play safe
        try { return LOOT_TABLE.get(be) != null; } catch (IllegalAccessException e) { return true; }
    }

    /** Vanilla lock check without the "is locked" message and sound that canOpen() produces. */
    static boolean lockedFor(BlockEntity be, ServerPlayer p) {
        if (!(be instanceof BaseContainerBlockEntity)) return false;
        if (LOCK_KEY == null) return false;
        try {
            LockCode lock = (LockCode) LOCK_KEY.get(be);
            return lock != null && lock != LockCode.NO_LOCK && !lock.unlocksWith(p.getMainHandItem());
        } catch (IllegalAccessException e) { return true; }
    }

    /** Spawn protection, world border, vanilla locks, unopened loot, and claims that cancel right-clicks. */
    static boolean usable(ServerPlayer p, ServerLevel level, BlockPos pos, BlockEntity be) {
        if (!StashConfig.RESPECT_PROTECTION.get()) return true;
        if (!level.mayInteract(p, pos)) return false;
        if (lootPending(level, be)) return false;
        if (lockedFor(be, p)) return false;
        return !Protection.blocked(p, pos);
    }
}
