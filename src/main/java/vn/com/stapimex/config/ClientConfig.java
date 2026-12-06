package vn.com.stapimex.config;

public record ClientConfig(
        int udpPort,
        int tcpPort,
        int beaconIntervalSeconds,
        String hmacSecret,
        boolean autoStartEnabled
) {}
