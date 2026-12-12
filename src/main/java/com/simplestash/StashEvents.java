package com.simplestash;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Registers /stash and handles the wand (right-click a container holding an item renamed "stash"). */
public final class StashEvents {

    /** Game tick of each player's last wand click. One click can arrive as several packets, and holding the button repeats it. */
    private static final Map<UUID, Long> LAST_WAND = new HashMap<>();
    private static final long HOLD_TICKS = 5;

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        StashCommand.register(event.getDispatcher());
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (Protection.isProbing()) return;                                   // our own claim check
        if (!(event.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (!StashConfig.WAND.get() || p.isSpectator()) return;
        if (!isWand(p.getMainHandItem()) && !isWand(p.getOffhandItem())) return;

        BlockEntity be = p.serverLevel().getBlockEntity(event.getPos());
        if (be == null || !Storage.isStorage(be)) {
            // Not a container: the block still works as normal, but the wand item itself is never used (no placing it, etc.).
            if (isWand(p.getItemInHand(event.getHand()))) {
                event.setUseItem(Event.Result.DENY);
                p.containerMenu.sendAllDataToRemote();
            }
            return;
        }
        event.setCanceled(true);                                              // no chest GUI, no item use
        event.setCancellationResult(InteractionResult.SUCCESS);
        long now = p.serverLevel().getGameTime();
        Long last = LAST_WAND.put(p.getUUID(), now);
        if (last == null || now < last || now - last > HOLD_TICKS) StashLogic.run(p);
        p.containerMenu.sendAllDataToRemote();                                // undo the client's prediction
    }

    /** Swallow the use-item packet a sneaking client sends right after a wand click. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Long last = LAST_WAND.get(p.getUUID());
        if (last == null) return;
        long now = p.serverLevel().getGameTime();
        if (now < last || now - last > 1) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        p.containerMenu.sendAllDataToRemote();
    }

    static boolean isWand(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasCustomHoverName()) return false;
        String n = stack.getHoverName().getString().trim().toLowerCase(Locale.ROOT);
        for (String w : StashConfig.WAND_NAMES.get()) if (n.equals(w.trim().toLowerCase(Locale.ROOT))) return true;
        return false;
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        LAST_WAND.remove(id);
        StashLogic.forget(id);
    }
}
