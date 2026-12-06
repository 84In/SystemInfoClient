package vn.com.stapimex.collector;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

public class SystemInfoCollector {

    public static String collect() {
        String hostName = "N/A";
        String ipAddress = "N/A";
        String macAddress = "N/A";

        try {
            InetAddress localHost = InetAddress.getLocalHost();
            hostName = localHost.getHostName();
            ipAddress = localHost.getHostAddress();
            macAddress = resolveMacAddress(localHost);
        } catch (Exception ignored) {
        }

        String osName = System.getProperty("os.name");
        String osVersion = System.getProperty("os.version");
        String osArch = System.getProperty("os.arch");
        String userName = System.getProperty("user.name");
        int cores = Runtime.getRuntime().availableProcessors();

        long totalRamMB = -1;
        long freeRamMB = -1;
        var osBean = ManagementFactory.getOperatingSystemMXBean();
        if (osBean instanceof com.sun.management.OperatingSystemMXBean sunBean) {
            totalRamMB = sunBean.getTotalMemorySize() / (1024 * 1024);
            freeRamMB = sunBean.getFreeMemorySize() / (1024 * 1024);
        }

        File root = new File("C:\\");
        long totalDiskGB = root.exists() ? root.getTotalSpace() / (1024L * 1024L * 1024L) : -1;
        long freeDiskGB = root.exists() ? root.getFreeSpace() / (1024L * 1024L * 1024L) : -1;

        StringBuilder sb = new StringBuilder();
        sb.append("Hostname: ").append(hostName).append("\n");
        sb.append("IP Address: ").append(ipAddress).append("\n");
        sb.append("MAC Address: ").append(macAddress).append("\n");
        sb.append("User: ").append(userName).append("\n");
        sb.append("OS: ").append(osName).append(" (").append(osVersion).append(")\n");
        sb.append("Architecture: ").append(osArch).append("\n");
        sb.append("CPU Cores: ").append(cores).append("\n");
        if (totalRamMB >= 0) {
            sb.append("RAM: ").append(freeRamMB).append(" / ").append(totalRamMB).append(" MB free/total\n");
        }
        if (totalDiskGB >= 0) {
            sb.append("Disk C: ").append(freeDiskGB).append(" / ").append(totalDiskGB).append(" GB free/total\n");
        }
        return sb.toString();
    }

    private static String resolveMacAddress(InetAddress localHost) {
        try {
            NetworkInterface ni = NetworkInterface.getByInetAddress(localHost);
            byte[] mac = (ni != null) ? ni.getHardwareAddress() : null;

            if (mac == null) {
                Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
                while (interfaces != null && interfaces.hasMoreElements()) {
                    NetworkInterface current = interfaces.nextElement();
                    byte[] candidate = current.getHardwareAddress();
                    if (candidate != null && candidate.length == 6 && !current.isLoopback()) {
                        mac = candidate;
                        break;
                    }
                }
            }

            if (mac == null) {
                return "N/A";
            }

            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < mac.length; i++) {
                hex.append(String.format("%02X", mac[i]));
                if (i < mac.length - 1) {
                    hex.append("-");
                }
            }
            return hex.toString();
        } catch (Exception e) {
            return "N/A";
        }
    }
}

