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
                        .executes(c -> awaken(c, c.getSource().getPlayerOrException(), Magic.TIME))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> awaken(c, EntityArgument.getPlayer(c, "player"), Magic.TIME)))
                        .then(magicLiteral(Magic.TIME))
                        .then(magicLiteral(Magic.LIGHTNING))
                        .then(magicLiteral(Magic.TRANSMUTATION))
                        .then(magicLiteral(Magic.LIGHT))
                        .then(magicLiteral(Magic.STAR))
                        .then(magicLiteral(Magic.ANTIMAGIC))
                        .then(magicLiteral(Magic.SPATIAL)))
                .then(Commands.literal("contract")                              // teste: dá (ou tira) o contrato da Antimagia
                        .executes(c -> contract(c, c.getSource().getPlayerOrException(), true))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> contract(c, EntityArgument.getPlayer(c, "player"), true))
                                .then(Commands.argument("on", com.mojang.brigadier.arguments.BoolArgumentType.bool())
                                        .executes(c -> contract(c, EntityArgument.getPlayer(c, "player"),
                                                com.mojang.brigadier.arguments.BoolArgumentType.getBool(c, "on"))))))
                .then(Commands.literal("frog")                                  // teste: transforma os alvos em sapo
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .executes(c -> {
                                    int n = 0;
                                    for (var e : EntityArgument.getEntities(c, "targets")) {
                                        if (e instanceof net.minecraft.world.entity.LivingEntity le && TransmutationMagic.hex(c.getSource().getEntity(), le)) n++;
                                    }
                                    int count = n;
                                    c.getSource().sendSuccess(() -> Component.translatable("msg.chrono_bubble.cmd_frog", count), true);
                                    return count;
                                })))
                .then(Commands.literal("golem")                                 // teste: o bloco na posição vira aliado
                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                .executes(c -> {
                                    var pos = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(c, "pos");
                                    boolean ok = MatterGolem.animate(c.getSource().getLevel(), pos, c.getSource().getPlayer());
                                    c.getSource().sendSuccess(() -> Component.translatable(ok ? "msg.chrono_bubble.cmd_golem" : "msg.chrono_bubble.golem_cannot"), true);
                                    return ok ? 1 : 0;
                                })))
                .then(Commands.literal("forget")
                        .executes(c -> setAwakened(c, c.getSource().getPlayerOrException(), false))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> setAwakened(c, EntityArgument.getPlayer(c, "player"), false)))));
    }

    /** {@code /chronobubble awaken time|lightning [jogador]} */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> magicLiteral(String magic) {
        return Commands.literal(magic)
                .executes(c -> awaken(c, c.getSource().getPlayerOrException(), magic))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(c -> awaken(c, EntityArgument.getPlayer(c, "player"), magic)));
    }

    private static int contract(CommandContext<CommandSourceStack> c, ServerPlayer p, boolean on) {
        p.setData(ChronoBubble.DEVIL_CONTRACT, on);
        c.getSource().sendSuccess(() -> Component.translatable(on ? "msg.chrono_bubble.cmd_contract" : "msg.chrono_bubble.cmd_contract_off",
                p.getDisplayName()), true);
        return 1;
    }

    private static int awaken(CommandContext<CommandSourceStack> c, ServerPlayer p, String magic) {
        TimeMagic.setMagic(p, Magic.NONE);
        TimeGrimoire.awaken(p, magic);
        c.getSource().sendSuccess(() -> Component.translatable("msg.chrono_bubble.cmd_awaken_" + magic, p.getDisplayName()), true);
        return 1;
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
