package com.simplestash;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class StashCommand {
    private StashCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("stash")
                .executes(c -> StashLogic.run(c.getSource().getPlayerOrException()))
                .then(Commands.literal("help").executes(c -> help(c.getSource().getPlayerOrException()))));
    }

    private static int help(ServerPlayer p) throws CommandSyntaxException {
        p.sendSystemMessage(Component.literal("/stash moves items from your inventory into nearby containers that already hold the same item.").withStyle(ChatFormatting.GRAY));
        p.sendSystemMessage(Component.literal("The hotbar, armour and offhand are never touched" + (StashConfig.MOVE_TOOLS_AND_ARMOUR.get() ? "." : ", and neither are tools and gear.")).withStyle(ChatFormatting.GRAY));
        if (StashConfig.WAND.get() && !StashConfig.WAND_NAMES.get().isEmpty())
            p.sendSystemMessage(Component.literal("Wand: rename any item to \"" + StashConfig.WAND_NAMES.get().get(0) + "\" on an anvil, then right-click a container with it.").withStyle(ChatFormatting.GRAY));
        return 1;
    }
}
