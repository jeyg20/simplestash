package com.simplestash;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;
import net.minecraftforge.items.wrapper.RangedWrapper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

/** Moves items from a player's inventory into nearby containers that already hold the same item. */
public final class StashLogic {
    private StashLogic() {}

    private static final class Target {
        final BlockPos pos;
        final double distSq;
        final IItemHandler handler;
        final Component name;
        final Set<Item> items = new HashSet<>();
        final Map<Item, Integer> received = new LinkedHashMap<>();
        boolean full;

        Target(BlockPos pos, double distSq, IItemHandler handler, Component name) {
            this.pos = pos; this.distSq = distSq; this.handler = handler; this.name = name;
        }
    }

    private static final Map<UUID, Long> LAST_USE = new HashMap<>();

    static void forget(UUID id) { LAST_USE.remove(id); }

    /** Returns the number of items moved. */
    public static int run(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        Long last = LAST_USE.get(p.getUUID());
        int cd = StashConfig.COOLDOWN_TICKS.get();
        if (last != null && now >= last && now - last < cd) return 0;
        LAST_USE.put(p.getUUID(), now);
        try {
            return doRun(p, level);
        } catch (RuntimeException e) {
            SimpleStash.LOG.error("[simplestash] stash failed for {}", p.getName().getString(), e);
            p.sendSystemMessage(Component.literal("Stash failed (see the server log).").withStyle(ChatFormatting.RED));
            return 0;
        }
    }

    private static int doRun(ServerPlayer p, ServerLevel level) {
        List<Target> targets = scan(p, level);
        if (targets.isEmpty()) {
            p.sendSystemMessage(Component.literal("No container you can use within " + StashConfig.RADIUS.get() + " blocks.")
                    .withStyle(ChatFormatting.YELLOW));
            return 0;
        }
        int from = StashConfig.INCLUDE_HOTBAR.get() ? 0 : 9;                 // slots 0-8 are the hotbar, 9-35 the main inventory
        IItemHandler inv = new RangedWrapper(new PlayerMainInvWrapper(p.getInventory()), from, 36);

        boolean moveTools = StashConfig.MOVE_TOOLS_AND_ARMOUR.get();
        Map<Item, Integer> fullLeft = new LinkedHashMap<>();
        int total = 0;
        for (int slot = 0; slot < inv.getSlots(); slot++) {
            ItemStack stack = inv.getStackInSlot(slot);
            if (stack.isEmpty() || (!moveTools && stack.isDamageableItem()) || neverMove(stack)) continue;
            Item item = stack.getItem();
            boolean hadHome = false;
            for (Target t : targets) {
                if (!t.items.contains(item)) continue;
                hadHome = true;
                total += moveAll(inv, slot, t, p);
                if (inv.getStackInSlot(slot).isEmpty()) break;
            }
            ItemStack rest = inv.getStackInSlot(slot);
            if (hadHome && !rest.isEmpty()) {
                for (Target t : targets) if (t.items.contains(item)) t.full = true;
                fullLeft.merge(item, rest.getCount(), Integer::sum);
            }
        }
        p.inventoryMenu.broadcastChanges();
        if (p.containerMenu != p.inventoryMenu) p.containerMenu.broadcastChanges();
        report(p, total, targets, fullLeft);
        return total;
    }

    private static boolean neverMove(ItemStack stack) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) return false;
        String full = id.toString(), modAll = id.getNamespace() + ":*";
        for (String s : StashConfig.NEVER_MOVE.get()) {
            String k = s.trim().toLowerCase(Locale.ROOT);
            if (k.equals(full) || k.equals(modAll)) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- scanning

    private static List<Target> scan(ServerPlayer p, ServerLevel level) {
        BlockPos c = p.blockPosition();
        int r = StashConfig.RADIUS.get(), v = StashConfig.VERTICAL_RADIUS.get();
        List<Target> out = new ArrayList<>();
        Set<IItemHandler> seen = new HashSet<>();
        Set<BlockPos> seenPos = new HashSet<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r) continue;
                for (int dy = -v; dy <= v; dy++) {
                    BlockPos pos = c.offset(dx, dy, dz);
                    if (!level.isLoaded(pos)) continue;
                    BlockEntity be = level.getBlockEntity(pos);
                    if (be == null || !Storage.isStorage(be) || !Storage.usable(p, level, pos, be)) continue;
                    IItemHandler h = Storage.handler(be);
                    if (h == null || !seen.add(h)) continue;
                    // the two halves of a double chest can wrap the same inventory in different handler objects
                    BlockPos key = pos.immutable();
                    BlockState bs = be.getBlockState();
                    if (be instanceof ChestBlockEntity && bs.hasProperty(ChestBlock.TYPE) && bs.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                        BlockPos other = pos.relative(ChestBlock.getConnectedDirection(bs)).immutable();
                        if (other.compareTo(key) < 0) key = other;
                    }
                    if (!seenPos.add(key)) continue;
                    Target t = new Target(pos.immutable(), pos.distSqr(c), h, name(be));
                    for (int i = 0; i < h.getSlots(); i++) {
                        ItemStack s = h.getStackInSlot(i);
                        if (!s.isEmpty()) t.items.add(s.getItem());
                    }
                    if (!t.items.isEmpty()) out.add(t);
                }
            }
        }
        out.sort(Comparator.comparingDouble(t -> t.distSq));
        return out;
    }

    private static Component name(BlockEntity be) {
        if (be instanceof net.minecraft.world.Nameable n && n.hasCustomName() && n.getCustomName() != null) return n.getCustomName();
        return be.getBlockState().getBlock().getName();
    }

    // ---------------------------------------------------------------- moving

    private static int moveAll(IItemHandler src, int slot, Target t, ServerPlayer p) {
        int moved = 0;
        for (int guard = 0; guard < 64; guard++) {
            int n = moveOnce(src, slot, t, p);
            if (n <= 0) break;
            moved += n;
            if (src.getStackInSlot(slot).isEmpty()) break;
        }
        return moved;
    }

    /**
     * Extract first, then insert, then put any remainder back, so items are never duplicated:
     * the target only receives items that were already removed from the source.
     */
    private static int moveOnce(IItemHandler src, int slot, Target t, ServerPlayer p) {
        ItemStack peek = src.getStackInSlot(slot);
        if (peek.isEmpty()) return 0;
        ItemStack sim = ItemHandlerHelper.insertItemStacked(t.handler, peek.copy(), true);
        int canTake = peek.getCount() - sim.getCount();
        if (canTake <= 0) return 0;

        ItemStack taken = src.extractItem(slot, canTake, false);
        if (taken.isEmpty()) return 0;
        int takenN = taken.getCount();
        Item item = taken.getItem();
        ItemStack rem;
        try {
            rem = ItemHandlerHelper.insertItemStacked(t.handler, taken, false);
        } catch (RuntimeException e) {
            // A broken modded container threw mid-insert: give back what we took (a part it kept may be duplicated; that beats losing items).
            ItemStack back = src.insertItem(slot, taken, false);
            if (!back.isEmpty()) ItemHandlerHelper.giveItemToPlayer(p, back);
            throw e;
        }
        int moved = takenN - rem.getCount();
        if (!rem.isEmpty()) {
            ItemStack back = src.insertItem(slot, rem, false);
            if (!back.isEmpty()) ItemHandlerHelper.giveItemToPlayer(p, back);
        }
        if (moved > 0) t.received.merge(item, moved, Integer::sum);
        return moved;
    }

    // ---------------------------------------------------------------- messages

    private static void report(ServerPlayer p, int total, List<Target> targets, Map<Item, Integer> fullLeft) {
        BlockPos me = p.blockPosition();
        List<Target> touched = new ArrayList<>();
        for (Target t : targets) if (!t.received.isEmpty()) touched.add(t);
        String summary = total == 0 ? "Nothing stashed"
                : "Stashed " + total + " items into " + touched.size() + (touched.size() == 1 ? " container" : " containers");
        p.displayClientMessage(Component.literal(summary).withStyle(total == 0 ? ChatFormatting.YELLOW : ChatFormatting.GREEN), true);

        if (total > 0) {
            MutableComponent hover = Component.literal("Where your items went:").withStyle(ChatFormatting.GOLD);
            int listed = 0;
            for (Target t : touched) {
                if (listed == 10) { hover.append("\n").append(Component.literal("...and " + (touched.size() - 10) + " more").withStyle(ChatFormatting.GRAY)); break; }
                hover.append("\n").append(t.name.copy().withStyle(ChatFormatting.YELLOW))
                     .append(Component.literal(" (" + direction(me, t.pos) + ")" + (t.full ? " FULL" : "")).withStyle(t.full ? ChatFormatting.RED : ChatFormatting.GRAY));
                hover.append("\n  ").append(itemList(t.received, 5).withStyle(ChatFormatting.WHITE));
                listed++;
            }
            MutableComponent m = Component.literal(summary).withStyle(ChatFormatting.GREEN);
            m.append(Component.literal(" [details]").withStyle(s -> s.withColor(ChatFormatting.AQUA).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover))));
            p.sendSystemMessage(m);
        } else if (fullLeft.isEmpty()) {
            p.sendSystemMessage(Component.literal("Nothing stashed: no nearby container holds any of those items.").withStyle(ChatFormatting.YELLOW));
        }
        if (!fullLeft.isEmpty()) {
            MutableComponent line = Component.literal("Containers full for: ");
            int i = 0;
            for (Map.Entry<Item, Integer> e : fullLeft.entrySet()) {
                if (i == 5) { line.append(", +" + (fullLeft.size() - 5) + " more"); break; }
                if (i++ > 0) line.append(", ");
                line.append(e.getKey().getDescription()).append(" (" + e.getValue() + " left)");
            }
            p.sendSystemMessage(line.append(" - kept with you").withStyle(ChatFormatting.GOLD));
        }
    }

    private static MutableComponent itemList(Map<Item, Integer> m, int max) {
        MutableComponent c = Component.literal("");
        int i = 0;
        for (Map.Entry<Item, Integer> e : m.entrySet()) {
            if (i == max) { c.append(", +" + (m.size() - max) + " more"); break; }
            if (i++ > 0) c.append(", ");
            c.append(e.getValue() + " ").append(e.getKey().getDescription());
        }
        return c;
    }

    /** "4 east, 2 north, 1 up" relative to the player. */
    static String direction(BlockPos from, BlockPos to) {
        int dx = to.getX() - from.getX(), dy = to.getY() - from.getY(), dz = to.getZ() - from.getZ();
        List<String> parts = new ArrayList<>();
        if (dx != 0) parts.add(Math.abs(dx) + (dx > 0 ? " east" : " west"));
        if (dz != 0) parts.add(Math.abs(dz) + (dz > 0 ? " south" : " north"));
        if (dy != 0) parts.add(Math.abs(dy) + (dy > 0 ? " up" : " down"));
        return parts.isEmpty() ? "here" : String.join(", ", parts);
    }
}
