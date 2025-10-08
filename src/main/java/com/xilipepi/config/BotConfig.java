package com.xilipepi.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class BotConfig {
    private static final Properties props = new Properties();

    static {
        try (InputStream in = BotConfig.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (in != null) {
                props.load(in);
            } else {
                System.err.println("⚠️ config.properties não encontrado!");
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static String getBotToken() {
        return props.getProperty("botToken");
    }

    public static String getApiKey() {
        return props.getProperty("valorantApiKey");
    }
}
