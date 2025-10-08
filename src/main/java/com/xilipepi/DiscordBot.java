package com.xilipepi;

import com.xilipepi.config.BotConfig;
import com.xilipepi.commands.ValorantMatchesCommand;
import com.xilipepi.listeners.CommandListener;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.requests.GatewayIntent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumSet;
import java.util.List;

public class DiscordBot {
        private static final Logger logger = LoggerFactory.getLogger(DiscordBot.class);
        private static JDA jda;

        public static void main(String[] args) {
                String botToken = BotConfig.getBotToken();
                String apiKey = BotConfig.getApiKey();

                if (botToken == null || botToken.isEmpty()) {
                        logger.error("Bot token not found in config.properties.");
                        return;
                }
                if (apiKey == null || apiKey.isEmpty()) {
                        logger.error("Valorant API key not found in config.properties.");
                        return;
                }

                try {
                        jda = JDABuilder.createDefault(botToken)
                                .enableIntents(EnumSet.allOf(GatewayIntent.class))
                                .build();
                        jda.awaitReady();
                        logger.info("Bot is online and ready");

                        ValorantMatchesCommand valorantCommand = new ValorantMatchesCommand(apiKey, null);
                        CommandListener listener = new CommandListener(List.of(valorantCommand));
                        valorantCommand.setListener(listener);
                        jda.addEventListener(listener);

                        jda.updateCommands()
                                .addCommands(
                                        Commands.slash("ping", "Checks the bot's latency"),
                                        Commands.slash("valorant", "Mostra as últimas partidas de um jogador do Valorant")
                                                .addOption(OptionType.STRING, "region", "Região do jogador (ex: eu, na, ap)", true)
                                                .addOption(OptionType.STRING, "name", "Nome do jogador", true)
                                                .addOption(OptionType.STRING, "tag", "Tag do jogador", true)
                                )
                                .queue();

                } catch (Exception e) {
                        logger.error("Error starting the bot: ", e);
                }
        }
}
