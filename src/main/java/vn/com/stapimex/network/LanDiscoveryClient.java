package vn.com.stapimex.network;

import vn.com.stapimex.collector.SystemInfoCollector;
import vn.com.stapimex.config.ClientConfig;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class LanDiscoveryClient {
    private final ClientConfig config;

    public LanDiscoveryClient(ClientConfig config) {
        this.config = config;
    }

    public void start() {
        Thread tcpThread = new Thread(this::startTcpInfoServer, "tcp-info-server");
        tcpThread.setDaemon(true);
        tcpThread.start();

        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "udp-beacon-scheduler");
            t.setDaemon(true);
            return t;
        });

        scheduler.scheduleAtFixedRate(() -> {
            try {
                String payload = buildSignedBeaconPayload();
                broadcastUdp(payload);
            } catch (Exception ignored) {
            }
        }, 0, config.beaconIntervalSeconds(), TimeUnit.SECONDS);
    }

    private String buildSignedBeaconPayload() {
        String baseInfo = SystemInfoCollector.collect().trim();
        String body = "SYSINFO_BEACON\n"
                + baseInfo
                + "\nTCP_PORT=" + config.tcpPort();
        String signature = HmacPacketSigner.sign(body, config.hmacSecret());
        return body + "\nHMAC=" + signature + "\n---END---";
    }

    private void broadcastUdp(String message) throws IOException {
        byte[] data = message.getBytes(StandardCharsets.UTF_8);
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);

            DatagramPacket globalPacket = new DatagramPacket(
                    data, data.length, InetAddress.getByName("255.255.255.255"), config.udpPort());
            socket.send(globalPacket);

            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces != null) {
                while (interfaces.hasMoreElements()) {
                    NetworkInterface ni = interfaces.nextElement();
                    if (!ni.isUp() || ni.isLoopback()) {
                        continue;
                    }
                    for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                        InetAddress broadcast = ia.getBroadcast();
                        if (broadcast != null) {
                            DatagramPacket subnetPacket = new DatagramPacket(
                                    data, data.length, broadcast, config.udpPort());
                            socket.send(subnetPacket);
                        }
                    }
                }
            }
        }
    }

    private void startTcpInfoServer() {
        try (ServerSocket serverSocket = new ServerSocket(config.tcpPort())) {
            while (true) {
                Socket client = serverSocket.accept();
                Thread worker = new Thread(() -> {
                    try (Socket s = client;
                         PrintWriter out = new PrintWriter(
                                 new BufferedWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8)), true)) {
                        out.print(SystemInfoCollector.collect());
                        out.println("---END---");
                    } catch (IOException ignored) {
                    }
                });
                worker.setDaemon(true);
                worker.start();
            }
        } catch (IOException ignored) {
        }
    }
}