package vn.com.stapimex;

import vn.com.stapimex.config.ClientConfig;
import vn.com.stapimex.config.ConfigLoader;
import vn.com.stapimex.network.LanDiscoveryClient;
import vn.com.stapimex.system.AutoStartManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class Main {
    private static final String APP_NAME = "SystemInfoClient";
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) {
        Path logFile = resolveDataDir().resolve("client.log");
        try {
            ClientConfig config = ConfigLoader.load();
            log(logFile, "Đã nạp cấu hình (UDP=" + config.udpPort()
                    + ", TCP=" + config.tcpPort()
                    + ", Interval=" + config.beaconIntervalSeconds() + "s).");

            if (config.autoStartEnabled()) {
                Path currentExec = resolveCurrentExecutable();
                try {
                    AutoStartManager.setEnabled(APP_NAME, currentExec, true);
                    log(logFile, "Đã cấu hình tự khởi động cho: " + currentExec);
                } catch (Exception ex) {
                    log(logFile, "Cảnh báo tự khởi động: " + ex.getMessage());
                }
            }

            new LanDiscoveryClient(config).start();
            log(logFile, "Client đang chạy ngầm, phát beacon LAN và lắng nghe TCP.");

            Thread.currentThread().join();
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            log(logFile, "Tiến trình chính bị ngắt.");
        } catch (Exception ex) {
            log(logFile, "Lỗi khởi động Client: " + ex.getMessage());
        }
    }

    private static Path resolveCurrentExecutable() {
        try {
            var cmdOpt = ProcessHandle.current().info().command();
            if (cmdOpt.isPresent()) {
                Path p = Path.of(cmdOpt.get());
                String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
                // Nếu đang chạy qua java/javaw với .jar thì ưu tiên lấy đường dẫn file .jar
                if (name.startsWith("java")) {
                    Path jarPath = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
                    if (Files.exists(jarPath)) {
                        return jarPath;
                    }
                }
                if (Files.exists(p)) {
                    return p;
                }
            }
            return Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (Exception e) {
            return Path.of("SystemInfoClient.jar");
        }
    }

    private static Path resolveDataDir() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String home = System.getProperty("user.home", ".");
        if (os.contains("mac") || os.contains("darwin")) {
            return Path.of(home, "Library", "Application Support", APP_NAME);
        }
        String programData = System.getenv("ProgramData");
        if (programData != null && !programData.isBlank()) {
            return Path.of(programData, APP_NAME);
        }
        return Path.of(home, "." + APP_NAME.toLowerCase(Locale.ROOT));
    }

    private static void log(Path logFile, String message) {
        try {
            if (logFile.getParent() != null) {
                Files.createDirectories(logFile.getParent());
            }
            String line = "[" + LocalDateTime.now().format(TS_FMT) + "] " + message + System.lineSeparator();
            Files.writeString(
                    logFile,
                    line,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (Exception ignored) {
        }
    }
}