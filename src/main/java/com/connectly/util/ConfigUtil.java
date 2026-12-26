package com.connectly.util;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Loads application configuration from src/main/resources/config.properties.
 * Environment variables (DB_URL, DB_USERNAME, DB_PASSWORD, DB_DRIVER) override file values.
 */
public final class ConfigUtil {
    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = ConfigUtil.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (in != null) {
                PROPS.load(in);
            } else {
                System.err.println("[ConfigUtil] WARNING: config.properties not found on classpath.");
            }
        } catch (IOException e) {
            System.err.println("[ConfigUtil] Failed to load config.properties: " + e.getMessage());
        }
    }

    private ConfigUtil() {}

    public static String get(String key, String defaultValue) {
        String envKey = key.toUpperCase().replace('.', '_');
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        String sysVal = System.getProperty(key);
        if (sysVal != null && !sysVal.isBlank()) {
            return sysVal.trim();
        }
        String val = PROPS.getProperty(key);
        return (val != null && !val.isBlank()) ? val.trim() : defaultValue;
    }

    public static boolean getBoolean(String key, boolean defaultValue) {
        String val = get(key, String.valueOf(defaultValue));
        return "true".equalsIgnoreCase(val) || "1".equals(val) || "yes".equalsIgnoreCase(val);
    }

    public static String getIceServersJson() {
        String stunRaw = get("webrtc.stun_urls", "stun:stun.l.google.com:19302,stun:stun1.l.google.com:19302");
        StringBuilder sb = new StringBuilder("[");
        String[] stuns = stunRaw.split(",");
        boolean first = true;
        for (String s : stuns) {
            String trimmed = s.trim();
            if (!trimmed.isEmpty()) {
                if (!first) sb.append(",");
                sb.append("{\"urls\":\"").append(escapeJson(trimmed)).append("\"}");
                first = false;
            }
        }
        String turnUrl = get("webrtc.turn_url", "");
        if (!turnUrl.isEmpty()) {
            if (!first) sb.append(",");
            sb.append("{\"urls\":\"").append(escapeJson(turnUrl)).append("\"");
            String turnUser = get("webrtc.turn_username", "");
            String turnCred = get("webrtc.turn_credential", "");
            if (!turnUser.isEmpty()) {
                sb.append(",\"username\":\"").append(escapeJson(turnUser)).append("\"");
            }
            if (!turnCred.isEmpty()) {
                sb.append(",\"credential\":\"").append(escapeJson(turnCred)).append("\"");
            }
            sb.append("}");
        }
        sb.append("]");
        return sb.toString();
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
