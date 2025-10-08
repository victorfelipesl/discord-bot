package com.xilipepi.commands;

import net.dv8tion.jda.api.EmbedBuilder;
import java.io.File;
import java.util.List;

public class MatchPage {
    public final List<EmbedBuilder> embeds;
    public final List<File> images;
    public int currentIndex;

    public MatchPage(List<EmbedBuilder> embeds, List<File> images, int currentIndex) {
        this.embeds = embeds;
        this.images = images;
        this.currentIndex = currentIndex;
    }
}
