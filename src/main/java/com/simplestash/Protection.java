package com.simplestash;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;

/**
 * Claim and protection mods (FTB Chunks, Open Parties and Claims, Flan, ...) veto a right-click by
 * cancelling Forge's RightClickBlock event. We ask the same question: post that event for the
 * player and see whether it is vetoed. Nothing is actually opened.
 */
final class Protection {
    private Protection() {}

    private static boolean probing;

    static boolean isProbing() { return probing; }

    static boolean blocked(ServerPlayer p, BlockPos pos) {
        boolean wasSneaking = p.isShiftKeyDown();
        probing = true;
        try {
            // Sneaking + empty hand is a gesture other mods act on (e.g. picking up chests); ask as a plain right-click.
            if (wasSneaking) p.setShiftKeyDown(false);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            PlayerInteractEvent.RightClickBlock ev = new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, pos, hit);
            MinecraftForge.EVENT_BUS.post(ev);
            return ev.isCanceled() || ev.getUseBlock() == Event.Result.DENY;
        } catch (Throwable t) {
            SimpleStash.LOG.warn("[simplestash] protection check failed at {}; treating as protected", pos, t);
            return true;
        } finally {
            if (wasSneaking) p.setShiftKeyDown(true);
            probing = false;
        }
    }
}
