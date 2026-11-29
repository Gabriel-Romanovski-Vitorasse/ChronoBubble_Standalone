package com.gabriel.chronobubble;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Comando de teste {@code /chronobubble awaken|forget [jogador]}. O grimório em si vem do altar da Torre dos Grimórios
 * ({@link GrimoireAltarBlock}); ele não aparece mais nos baús.
 */
final class GrimoireEvents {
    private GrimoireEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener((RegisterCommandsEvent e) -> registerCommands(e.getDispatcher()));
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("chronobubble")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("awaken")
                        .executes(c -> setAwakened(c, c.getSource().getPlayerOrException(), true))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> setAwakened(c, EntityArgument.getPlayer(c, "player"), true))))
                .then(Commands.literal("forget")
                        .executes(c -> setAwakened(c, c.getSource().getPlayerOrException(), false))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> setAwakened(c, EntityArgument.getPlayer(c, "player"), false)))));
    }

    private static int setAwakened(CommandContext<CommandSourceStack> c, ServerPlayer p, boolean on) throws CommandSyntaxException {
        if (on) {
            TimeGrimoire.awaken(p);
        } else {
            TimeMagic.setAwakened(p, false);
            p.setData(ChronoBubble.GRIMOIRE_RECEIVED, Boolean.FALSE);       // pode pegar de novo no altar
        }
        c.getSource().sendSuccess(() -> Component.translatable(on ? "msg.chrono_bubble.cmd_awaken" : "msg.chrono_bubble.cmd_forget",
                p.getDisplayName()), true);
        return 1;
    }
}
