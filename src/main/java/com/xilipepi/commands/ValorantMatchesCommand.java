package com.xilipepi.commands;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.xilipepi.listeners.CommandListener;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.utils.FileUpload;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class ValorantMatchesCommand implements Commands {

    private final String apiKey;
    private CommandListener listener;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public ValorantMatchesCommand(String apiKey, CommandListener listener) {
        this.apiKey = apiKey;
        this.listener = listener;
    }

    public void setListener(CommandListener listener) {
        this.listener = listener;
    }

    @Override
    public String getName() {
        return "valorant";
    }

    @Override
    public String getDescription() {
        return "Mostra as últimas partidas de um jogador do Valorant";
    }

    @Override
    public void executeSlash(SlashCommandInteractionEvent event) {
        String region = event.getOption("region").getAsString();
        String name = event.getOption("name").getAsString();
        String tag = event.getOption("tag").getAsString();

        String encodedName = URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
        String encodedTag = URLEncoder.encode(tag, StandardCharsets.UTF_8);

        String url = String.format("https://api.henrikdev.xyz/valorant/v3/matches/%s/%s/%s",
                region, encodedName, encodedTag);

        event.deferReply().queue();

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Authorization", apiKey)
                .GET()
                .build();

        httpClient.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenAccept(response -> {
                    try {
                        if (response.statusCode() != 200) {
                            event.getHook().sendMessage("Erro: API retornou status " + response.statusCode()).queue();
                            return;
                        }

                        ObjectMapper mapper = new ObjectMapper();
                        JsonNode root = mapper.readTree(response.body());
                        JsonNode data = root.get("data");
                        if (data == null || !data.isArray() || data.size() == 0) {
                            event.getHook().sendMessage("Nenhuma partida encontrada para " + name + "#" + tag).queue();
                            return;
                        }

                        List<EmbedBuilder> embeds = new ArrayList<>();
                        List<File> images = new ArrayList<>();

                        for (JsonNode match : data) {
                            EmbedBuilder embed = processMatch(match, name, tag);
                            embeds.add(embed);
                            File grid = createGrid(match);
                            images.add(grid);
                            if (grid != null) embed.setImage("attachment://" + grid.getName());
                        }

                        if (embeds.isEmpty()) {
                            event.getHook().sendMessage("Nenhuma partida válida encontrada.").queue();
                            return;
                        }

                        int currentIndex = 0;
                        File firstImage = images.get(currentIndex);
                        if (firstImage != null && firstImage.exists()) {
                            event.getHook()
                                    .sendFiles(FileUpload.fromData(firstImage, firstImage.getName()))
                                    .setEmbeds(embeds.get(currentIndex).build())
                                    .setActionRow(Button.primary("prev", "◀️"), Button.primary("next", "▶️"))
                                    .queue(msg -> listener.registerValorantPages(msg.getId(),
                                            new MatchPage(embeds, images, currentIndex)));
                        } else {
                            event.getHook()
                                    .sendMessageEmbeds(embeds.get(currentIndex).build())
                                    .setActionRow(Button.primary("prev", "◀️"), Button.primary("next", "▶️"))
                                    .queue(msg -> listener.registerValorantPages(msg.getId(),
                                            new MatchPage(embeds, images, currentIndex)));
                        }

                    } catch (Exception e) {
                        e.printStackTrace();
                        event.getHook().sendMessage("Erro ao processar dados da API.").queue();
                    }
                }).exceptionally(ex -> {
                    ex.printStackTrace();
                    event.getHook().sendMessage("Erro ao conectar com a API.").queue();
                    return null;
                });
    }

    private EmbedBuilder processMatch(JsonNode match, String playerName, String playerTag) {
        String map = match.path("metadata").path("map").asText("");
        String mode = match.path("metadata").path("mode").asText("");

        JsonNode players = match.path("players").path("all_players");
        if (players == null || !players.isArray()) return new EmbedBuilder().setDescription("Sem dados");

        JsonNode mainPlayer = null;
        for (JsonNode p : players) {
            if (p.path("name").asText().equalsIgnoreCase(playerName) &&
                    p.path("tag").asText().equalsIgnoreCase(playerTag)) {
                mainPlayer = p;
                break;
            }
        }
        if (mainPlayer == null) return new EmbedBuilder().setDescription("Jogador não encontrado");

        String team = mainPlayer.path("team").asText("");
        boolean hasTeams = match.has("teams") && match.get("teams").has(team.toLowerCase());
        boolean won = false;
        if (hasTeams) {
            JsonNode teamNode = match.get("teams").get(team.toLowerCase());
            if (teamNode != null && teamNode.has("has_won")) won = teamNode.get("has_won").asBoolean();
        }

        EmbedBuilder embed = new EmbedBuilder();
        embed.setTitle("Partida - " + playerName + "#" + playerTag);
        embed.setColor(hasTeams ? (won ? Color.GREEN : Color.RED) : Color.ORANGE);
        embed.setDescription(hasTeams ? (won ? "✅ Vitória" : "❌ Derrota") : "🟡 Modo sem times");

        if (match.path("metadata").has("map_image")) {
            String mapImg = match.get("metadata").get("map_image").asText();
            if (!mapImg.isBlank()) embed.setImage(mapImg);
        }

        if (mainPlayer.path("assets").has("agent")) {
            String agentThumb = mainPlayer.get("assets").get("agent").path("small").asText("");
            if (!agentThumb.isBlank()) embed.setThumbnail(agentThumb);
        }

        embed.addField("Mapa", map.isEmpty() ? "—" : map, true);
        embed.addField("Modo", mode.isEmpty() ? "—" : mode, true);
        embed.addField("Agente", mainPlayer.path("character").asText("—"), true);
        embed.addField("Rank", mainPlayer.path("currenttier_patched").asText("—"), true);
        embed.addField("K/D/A",
                mainPlayer.path("stats").path("kills").asInt(0) + "/" +
                        mainPlayer.path("stats").path("deaths").asInt(0) + "/" +
                        mainPlayer.path("stats").path("assists").asInt(0), true);

        return embed;
    }

    // --------------------------
    // FUNÇÃO MODIFICADA
    // --------------------------
    private File createGrid(JsonNode match) {
        try {
            JsonNode players = match.path("players").path("all_players");
            if (players == null || !players.isArray()) return null;

            List<JsonNode> teamRed = new ArrayList<>();
            List<JsonNode> teamBlue = new ArrayList<>();
            for (JsonNode p : players) {
                if ("Red".equalsIgnoreCase(p.path("team").asText())) teamRed.add(p);
                else if ("Blue".equalsIgnoreCase(p.path("team").asText())) teamBlue.add(p);
            }

            int size = 100; // tamanho de cada célula
            int width = size * 5;
            int height = size * 2;

            BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = canvas.createGraphics();

            // fundo
            g.setColor(new Color(54, 57, 63));
            g.fillRect(0, 0, width, height);

            // anti-aliasing e fonte
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setFont(new Font("SansSerif", Font.BOLD, 12));

            // desenhar times
            drawTeam(g, httpClient, teamRed, 0, 0, size);
            drawTeam(g, httpClient, teamBlue, 0, size, size);

            g.dispose();

            File tmp = File.createTempFile("agents_grid_", ".png");
            ImageIO.write(canvas, "PNG", tmp);
            tmp.deleteOnExit();
            return tmp;

        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private void drawTeam(Graphics2D g, HttpClient httpClient, List<JsonNode> team, int offsetX, int offsetY, int size) {
        for (int i = 0; i < 5; i++) {
            int x = offsetX + (i * size);
            int y = offsetY;

            // fundo da célula
            g.setColor(new Color(40, 42, 46));
            g.fillRect(x, y, size, size);

            if (i >= team.size()) continue; // se time tiver menos de 5

            JsonNode p = team.get(i);
            String url = p.path("assets").path("agent").path("small").asText("");
            String name = p.path("name").asText("");

            // desenha agente
            if (!url.isBlank()) {
                try {
                    HttpRequest r = HttpRequest.newBuilder().uri(URI.create(url)).GET().build();
                    HttpResponse<InputStream> res = httpClient.send(r, HttpResponse.BodyHandlers.ofInputStream());
                    if (res.statusCode() == 200) {
                        BufferedImage img = ImageIO.read(res.body());
                        if (img != null) {
                            int iconSize = size - 24;
                            g.drawImage(img.getScaledInstance(iconSize, iconSize, Image.SCALE_SMOOTH),
                                    x + (size - iconSize) / 2, y + 4, null);
                        }
                    }
                } catch (Exception ignored) {
                }
            }

            // desenha nome do jogador (ajuste dinâmico)
            if (!name.isBlank()) {
                g.setColor(Color.WHITE);
                Font font = new Font("SansSerif", Font.BOLD, 12);
                g.setFont(font);
                FontMetrics fm = g.getFontMetrics();

                // ajusta fonte se o nome for largo demais
                int maxWidth = size - 8;
                while (fm.stringWidth(name) > maxWidth && font.getSize() > 8) {
                    font = font.deriveFont((float) (font.getSize() - 1));
                    g.setFont(font);
                    fm = g.getFontMetrics();
                }

                // se ainda for grande, corta com "..."
                if (fm.stringWidth(name) > maxWidth) {
                    while (fm.stringWidth(name + "...") > maxWidth && name.length() > 0) {
                        name = name.substring(0, name.length() - 1);
                    }
                    name += "...";
                }

                int textWidth = fm.stringWidth(name);
                int textX = x + (size - textWidth) / 2;
                int textY = y + size - 6;
                g.drawString(name, textX, textY);
            }
        }
    }
}