package com.trainingdummy.event;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.trainingdummy.TrainingDummyMod;
import com.trainingdummy.rank.GlobalLeaderboardState;
import com.trainingdummy.rank.LeaderboardCache;
import com.trainingdummy.rank.LeaderboardEntry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = TrainingDummyMod.MODID)
public final class ScoreboardCommands {

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("trainingdummy")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("scoreboard")
                        .then(Commands.literal("global")
                                .then(Commands.literal("reload").executes(ScoreboardCommands::reloadGlobal)))
                        .then(Commands.literal("local")
                                .then(Commands.literal("reset").executes(ScoreboardCommands::resetLocal))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("player", StringArgumentType.greedyString())
                                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                        LeaderboardCache.localEntries().stream().map(LeaderboardEntry::playerName), builder))
                                                .executes(ScoreboardCommands::removeLocal))))));
    }

    private static int reloadGlobal(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (LeaderboardCache.globalState() != GlobalLeaderboardState.ENABLED) {
            source.sendFailure(Component.translatable("trainingdummy.command.scoreboard.global.disabled"));
            return 0;
        }
        LeaderboardCache.reloadGlobal(source.getServer(), ok -> {
            if (ok) {
                int count = LeaderboardCache.globalEntries().size();
                source.sendSuccess(() -> Component.translatable("trainingdummy.command.scoreboard.global.reload", count), true);
            } else {
                source.sendFailure(Component.translatable("trainingdummy.command.scoreboard.global.failed"));
            }
        });
        return 1;
    }

    private static int resetLocal(CommandContext<CommandSourceStack> context) {
        int count = LeaderboardCache.clearLocal();
        context.getSource().sendSuccess(() -> Component.translatable("trainingdummy.command.scoreboard.local.reset", count), true);
        return 1;
    }

    private static int removeLocal(CommandContext<CommandSourceStack> context) {
        String playerName = StringArgumentType.getString(context, "player");
        if (!LeaderboardCache.removeLocal(playerName)) {
            context.getSource().sendFailure(Component.translatable("trainingdummy.command.scoreboard.local.not_found", playerName));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.translatable("trainingdummy.command.scoreboard.local.remove", playerName), true);
        return 1;
    }

    private ScoreboardCommands() {
    }
}
