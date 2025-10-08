package com.xilipepi.commands;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;

public interface Commands {
    String getName();

    String getDescription();

    void executeSlash(SlashCommandInteractionEvent event);
}
