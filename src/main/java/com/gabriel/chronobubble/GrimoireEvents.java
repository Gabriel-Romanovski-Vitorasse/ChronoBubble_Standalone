package com.gabriel.chronobubble;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Set;

/** O grimório nos baús das estruturas e o comando de teste {@code /chronobubble awaken|forget [jogador]}. */
final class GrimoireEvents {
    /** Baús de estruturas onde o grimório pode aparecer. */
    static final Set<String> CHESTS = Set.of(
            "chests/simple_dungeon", "chests/abandoned_mineshaft", "chests/desert_pyramid", "chests/jungle_temple",
            "chests/stronghold_library", "chests/woodland_mansion", "chests/ancient_city", "chests/end_city_treasure",
            "chests/bastion_treasure", "chests/pillager_outpost", "chests/igloo_chest", "chests/trial_chambers/reward_ominous_rare");

    private GrimoireEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener(GrimoireEvents::onLootLoad);
        bus.addListener((RegisterCommandsEvent e) -> registerCommands(e.getDispatcher()));
    }

    private static void onLootLoad(LootTableLoadEvent event) {
        if (!"minecraft".equals(event.getName().getNamespace()) || !CHESTS.contains(event.getName().getPath())) return;
        float chance = (float) (double) Config.GRIMOIRE_CHANCE.get();
        if (chance <= 0.0F) return;
        event.getTable().addPool(LootPool.lootPool()
                .name("chrono_bubble:time_grimoire")
                .add(LootItem.lootTableItem(ChronoBubble.TIME_GRIMOIRE.get()))
                .when(LootItemRandomChanceCondition.randomChance(chance))
                .build());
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
        if (on) TimeGrimoire.awaken(p);
        else TimeMagic.setAwakened(p, false);
        c.getSource().sendSuccess(() -> Component.translatable(on ? "msg.chrono_bubble.cmd_awaken" : "msg.chrono_bubble.cmd_forget",
                p.getDisplayName()), true);
        return 1;
    }
}
