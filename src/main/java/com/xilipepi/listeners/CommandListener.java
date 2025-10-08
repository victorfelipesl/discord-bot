package com.xilipepi.listeners;

import com.xilipepi.commands.MatchPage;
import com.xilipepi.commands.ValorantMatchesCommand;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.utils.FileUpload;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CommandListener extends ListenerAdapter {

    private final Map<String, MatchPage> valorantPages = new HashMap<>();
    private final List<ValorantMatchesCommand> commands;

    public CommandListener(List<ValorantMatchesCommand> commands) {
        this.commands = commands;
    }

    public void registerValorantPages(String messageId, MatchPage page) {
        valorantPages.put(messageId, page);
        System.out.println("✅ Página registrada para a mensagem " + messageId);
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        for (ValorantMatchesCommand cmd : commands) {
            if (cmd.getName().equalsIgnoreCase(event.getName())) {
                System.out.println("⚡ Slash command recebido: " + event.getName());
                cmd.executeSlash(event);
                break;
            }
        }
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        String buttonId = event.getComponentId();
        Message message = event.getMessage();

        if (!valorantPages.containsKey(message.getId())) return;

        MatchPage matchPage = valorantPages.get(message.getId());

        switch (buttonId) {
            case "prev" -> matchPage.currentIndex =
                    (matchPage.currentIndex - 1 + matchPage.embeds.size()) % matchPage.embeds.size();
            case "next" -> matchPage.currentIndex =
                    (matchPage.currentIndex + 1) % matchPage.embeds.size();
            default -> {
                System.out.println("⚠️ Botão desconhecido: " + buttonId);
                return;
            }
        }

        File file = null;
        if (matchPage.images != null && !matchPage.images.isEmpty()) {
            file = matchPage.images.get(matchPage.currentIndex);
        }

        if (file != null && file.exists()) {
            event.editMessageEmbeds(matchPage.embeds.get(matchPage.currentIndex).build())
                    .setFiles(FileUpload.fromData(file, file.getName()))
                    .queue();
        } else {
            event.editMessageEmbeds(matchPage.embeds.get(matchPage.currentIndex).build()).queue();
        }
    }
}
