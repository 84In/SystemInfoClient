package vn.com.stapimex.config;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class ConfigLoader {
    private static final Path EXTERNAL_CONFIG = Path.of("config", "client.properties");

    public static ClientConfig load() throws Exception {
        Properties props = new Properties();

        try (InputStream in = ConfigLoader.class.getResourceAsStream("/default-client.properties")) {
            if (in != null) {
                props.load(in);
            }
        }

        if (Files.exists(EXTERNAL_CONFIG)) {
            try (InputStream extIn = Files.newInputStream(EXTERNAL_CONFIG)) {
                props.load(extIn);
            }
        }

        int udpPort = Integer.parseInt(getEnvOrProp("SYSMONITOR_UDP_PORT", props, "network.discovery.udp.port", "5001"));
        int tcpPort = Integer.parseInt(getEnvOrProp("SYSMONITOR_TCP_PORT", props, "network.info.tcp.port", "5002"));
        int interval = Integer.parseInt(getEnvOrProp("SYSMONITOR_INTERVAL", props, "network.beacon.interval.seconds", "5"));
        String secret = getEnvOrProp("SYSMONITOR_HMAC_SECRET", props, "security.hmac.secret", "");
        boolean autoStart = Boolean.parseBoolean(getEnvOrProp("SYSMONITOR_AUTOSTART", props, "app.autostart.enabled", "true"));

        return new ClientConfig(udpPort, tcpPort, interval, secret, autoStart);
    }

    private static String getEnvOrProp(String envKey, Properties props, String propKey, String defaultVal) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        return props.getProperty(propKey, defaultVal).trim();
    }
}
