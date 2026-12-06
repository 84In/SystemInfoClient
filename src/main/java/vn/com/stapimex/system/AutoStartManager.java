package vn.com.stapimex.system;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public class AutoStartManager {
    private static final String RUN_KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run";

    private AutoStartManager() {
    }

    public static void setEnabled(String appName, Path executablePath, boolean enabled)
            throws IOException, InterruptedException {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            configureWindows(appName, executablePath, enabled);
        } else if (os.contains("mac") || os.contains("darwin")) {
            configureMacOs(appName, executablePath, enabled);
        } else if (os.contains("nux") || os.contains("nix")) {
            configureLinux(appName, executablePath, enabled);
        } else {
            throw new UnsupportedOperationException("Chưa hỗ trợ tự khởi động trên OS: " + os);
        }
    }

    private static void configureLinux(String appName, Path executablePath, boolean enabled)
            throws IOException {
        String fileName = appName.toLowerCase(Locale.ROOT) + ".desktop";
        Path desktopEntry = Path.of(System.getProperty("user.home"), ".config", "autostart", fileName);

        if (!enabled) {
            Files.deleteIfExists(desktopEntry);
            return;
        }
        if (executablePath == null || !Files.exists(executablePath)) {
            throw new IOException("Không tìm thấy file thực thi Linux: " + executablePath);
        }

        Files.createDirectories(desktopEntry.getParent());
        String execTarget = executablePath.toAbsolutePath().toString();
        String execLine = execTarget.endsWith(".jar")
                ? "\"" + resolveJavaBinary(false) + "\" -jar \"" + execTarget + "\""
                : "\"" + execTarget + "\"";

        String content = """
                [Desktop Entry]
                Type=Application
                Name=%s
                Exec=%s
                Hidden=false
                NoDisplay=true
                X-GNOME-Autostart-enabled=true
                """.formatted(appName, execLine);

        Files.writeString(desktopEntry, content, StandardCharsets.UTF_8);
    }

    private static void configureWindows(String appName, Path executablePath, boolean enabled)
            throws IOException, InterruptedException {
        if (enabled) {
            if (executablePath == null || !Files.exists(executablePath)) {
                throw new IOException("Không tìm thấy file thực thi Windows: " + executablePath);
            }
            String fileName = executablePath.getFileName().toString().toLowerCase(Locale.ROOT);
            String command = fileName.endsWith(".jar")
                    ? "\"" + resolveJavaBinary(true) + "\" -jar \"" + executablePath.toAbsolutePath() + "\""
                    : "\"" + executablePath.toAbsolutePath() + "\"";

            runCommand("reg", "add", RUN_KEY, "/v", appName, "/t", "REG_SZ", "/d", command, "/f");
        } else {
            runCommand("reg", "delete", RUN_KEY, "/v", appName, "/f");
        }
    }

    private static void configureMacOs(String appName, Path executablePath, boolean enabled)
            throws IOException, InterruptedException {
        String label = "vn.com.stapimex." + appName.toLowerCase(Locale.ROOT);
        Path plistPath = Path.of(System.getProperty("user.home"), "Library", "LaunchAgents", label + ".plist");

        if (!enabled) {
            Files.deleteIfExists(plistPath);
            return;
        }
        if (executablePath == null || !Files.exists(executablePath)) {
            throw new IOException("Không tìm thấy file thực thi macOS: " + executablePath);
        }

        Files.createDirectories(plistPath.getParent());
        String execTarget = executablePath.toAbsolutePath().toString();

        // Nếu chạy từ file .jar trên macOS thì gọi java -jar, nếu là binary/app thì gọi trực tiếp
        String programArgsXml = execTarget.endsWith(".jar")
                ? "    <string>" + escapeXml(resolveJavaBinary(false)) + "</string>\n"
                  + "    <string>-jar</string>\n"
                  + "    <string>" + escapeXml(execTarget) + "</string>"
                : "    <string>" + escapeXml(execTarget) + "</string>";

        String plistContent = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                <plist version="1.0">
                <dict>
                  <key>Label</key>
                  <string>%s</string>
                  <key>ProgramArguments</key>
                  <array>
                %s
                  </array>
                  <key>RunAtLoad</key>
                  <true/>
                </dict>
                </plist>
                """.formatted(escapeXml(label), programArgsXml);

        Files.writeString(plistPath, plistContent, StandardCharsets.UTF_8);
    }

    public static String resolveJavaBinary(boolean preferJavawOnWindows) {
        String javaHome = System.getProperty("java.home");
        boolean isWin = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        String binName = isWin ? (preferJavawOnWindows ? "javaw.exe" : "java.exe") : "java";

        if (javaHome != null && !javaHome.isBlank()) {
            Path candidate = Path.of(javaHome, "bin", binName);
            if (Files.exists(candidate)) {
                return candidate.toAbsolutePath().toString();
            }
        }
        return isWin && preferJavawOnWindows ? "javaw" : "java";
    }

    private static void runCommand(String... cmd) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        int code = pb.start().waitFor();
        if (code != 0) {
            throw new IOException("Lệnh hệ thống thất bại (" + String.join(" ", cmd) + "), exitCode=" + code);
        }
    }

    private static String escapeXml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}