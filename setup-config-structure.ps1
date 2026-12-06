# Chạy từ thư mục gốc dự án: D:\Project\SystemInfoClient
$ProjectRoot = Get-Location
$BasePkgDir  = Join-Path $ProjectRoot "src\main\java\vn\com\stapimex"
$ResourcesDir = Join-Path $ProjectRoot "src\main\resources"
$ConfigDir   = Join-Path $ProjectRoot "config"
$SecretsDir  = Join-Path $ProjectRoot "secrets"

# 1. Tạo các thư mục con cho cấu hình bảo mật và gói config/network/collector/system
$Folders = @(
    $ConfigDir,
    $SecretsDir,
    $ResourcesDir,
    (Join-Path $BasePkgDir "config"),
    (Join-Path $BasePkgDir "collector"),
    (Join-Path $BasePkgDir "network"),
    (Join-Path $BasePkgDir "system")
)

foreach ($dir in $Folders) {
    if (-not (Test-Path -Path $dir)) {
        New-Item -ItemType Directory -Path $dir -Force | Out-Null
        Write-Host "[CREATED DIR] $dir" -ForegroundColor Green
    }
}

# Giữ thư mục secrets trên Git nhưng bỏ qua nội dung khóa thật bên trong
$GitKeepPath = Join-Path $SecretsDir ".gitkeep"
if (-not (Test-Path -Path $GitKeepPath)) {
    New-Item -ItemType File -Path $GitKeepPath -Force | Out-Null
}

# 2. Tạo hoặc cập nhật .gitignore an toàn cho file nhạy cảm
$GitIgnorePath = Join-Path $ProjectRoot ".gitignore"
$IgnoreEntries = @(
    "# Secrets & local config",
    "config/client.properties",
    "secrets/*",
    "!secrets/.gitkeep",
    "*.key",
    "*.jks",
    "*.p12",
    "*.log"
)

if (-not (Test-Path -Path $GitIgnorePath)) {
    Set-Content -Path $GitIgnorePath -Value ($IgnoreEntries -join [Environment]::NewLine) -Encoding UTF8
    Write-Host "[CREATED] .gitignore" -ForegroundColor Green
} else {
    $existing = Get-Content -Path $GitIgnorePath -Raw
    foreach ($entry in $IgnoreEntries) {
        if ($existing -notmatch [regex]::Escape($entry)) {
            Add-Content -Path $GitIgnorePath -Value $entry -Encoding UTF8
        }
    }
    Write-Host "[UPDATED] .gitignore" -ForegroundColor Yellow
}

# 3. Tạo src/main/resources/default-client.properties (chỉ chứa thông số mặc định không nhạy cảm)
$DefaultPropsPath = Join-Path $ResourcesDir "default-client.properties"
if (-not (Test-Path -Path $DefaultPropsPath)) {
    $DefaultProps = @"
network.discovery.udp.port=5001
network.info.tcp.port=5002
network.beacon.interval.seconds=5
app.autostart.enabled=true
"@
    Set-Content -Path $DefaultPropsPath -Value $DefaultProps -Encoding UTF8
    Write-Host "[CREATED] src/main/resources/default-client.properties" -ForegroundColor Green
}

# 4. Tạo config/client.properties.example (file mẫu đẩy lên Git)
$ExamplePropsPath = Join-Path $ConfigDir "client.properties.example"
if (-not (Test-Path -Path $ExamplePropsPath)) {
    $ExampleProps = @"
# Cấu hình mạng nội bộ
network.discovery.udp.port=5001
network.info.tcp.port=5002
network.beacon.interval.seconds=5

# Khóa bí mật HMAC-SHA256 để xác thực gói tin LAN (thay bằng giá trị thực ở client.properties)
security.hmac.secret=CHANGE_ME_SECRET_KEY

# Tự động khởi động cùng hệ điều hành
app.autostart.enabled=true
"@
    Set-Content -Path $ExamplePropsPath -Value $ExampleProps -Encoding UTF8
    Write-Host "[CREATED] config/client.properties.example" -ForegroundColor Green
}

# 5. Tạo file mẫu config/client.properties cục bộ (đã nằm trong .gitignore)
$LocalPropsPath = Join-Path $ConfigDir "client.properties"
if (-not (Test-Path -Path $LocalPropsPath)) {
    Copy-Item -Path $ExamplePropsPath -Destination $LocalPropsPath
    Write-Host "[CREATED] config/client.properties (ignored by Git)" -ForegroundColor Cyan
}

# 6. Tạo khung ClientConfig.java và ConfigLoader.java đúng package vn.com.stapimex.config
$ClientConfigPath = Join-Path $BasePkgDir "config\ClientConfig.java"
if (-not (Test-Path -Path $ClientConfigPath)) {
    $ClientConfigCode = @"
package vn.com.stapimex.config;

public record ClientConfig(
        int udpPort,
        int tcpPort,
        int beaconIntervalSeconds,
        String hmacSecret,
        boolean autoStartEnabled
) {}
"@
    Set-Content -Path $ClientConfigPath -Value $ClientConfigCode -Encoding UTF8
    Write-Host "[CREATED] ClientConfig.java" -ForegroundColor Green
}

$ConfigLoaderPath = Join-Path $BasePkgDir "config\ConfigLoader.java"
if (-not (Test-Path -Path $ConfigLoaderPath)) {
    $ConfigLoaderCode = @"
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
"@
    Set-Content -Path $ConfigLoaderPath -Value $ConfigLoaderCode -Encoding UTF8
    Write-Host "[CREATED] ConfigLoader.java" -ForegroundColor Green
}

Write-Host "`nHoàn tất tạo cấu trúc cấu hình bảo mật cho dự án!" -ForegroundColor Magenta