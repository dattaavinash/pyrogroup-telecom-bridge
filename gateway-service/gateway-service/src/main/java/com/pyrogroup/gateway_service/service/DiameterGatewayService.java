package com.pyrogroup.gateway_service.service;

import com.pyrogroup.gateway_service.dto.ChargeRequest;
import com.pyrogroup.gateway_service.util.DiameterMessageBuilder;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

import java.io.*;
import java.net.Socket;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class DiameterGatewayService {

    private Socket socket;
    private BufferedReader reader;
    private BufferedWriter writer;

    private static final Logger log =
            LoggerFactory.getLogger(DiameterGatewayService.class);

    private final AtomicInteger hopIdGenerator = new AtomicInteger(1000);

    private final ConcurrentHashMap<Integer, CompletableFuture<String>> pendingMap =
            new ConcurrentHashMap<>();

    private final ExecutorService executor = Executors.newFixedThreadPool(200);

    private final ScheduledExecutorService scheduler =
            Executors.newScheduledThreadPool(1);

    @PostConstruct
    public void init() {
        connect();
        startResponseListener();
        startWatchdog();
    }

    private void connect() {
        try {
            socket = new Socket("localhost", 3868);
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));

            sendRaw("CER|CLIENT");
            log.info("Connected to simulator");

        } catch (Exception e) {
            throw new RuntimeException("Unable to connect to simulator", e);
        }
    }

    private void startResponseListener() {
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    String line = reader.readLine();

                    if (line == null) {
                        reconnect();
                        continue;
                    }

                    processIncoming(line);

                } catch (Exception e) {
                    reconnect();
                }
            }
        });

        t.setDaemon(true);
        t.start();
    }

    private void processIncoming(String line) {

        if (line.startsWith("CEA")) {
            log.info("Handshake success: {}" ,line);
            return;
        }

        if (line.startsWith("DWA")) {
            log.info("Watchdog response");
            return;
        }

        if (line.startsWith("CCA|")) {
            String[] arr = line.split("\\|");
            int hopId = Integer.parseInt(arr[1]);

            CompletableFuture<String> future = pendingMap.remove(hopId);

            if (future != null) {
                future.complete(line);
            }
        }
    }

    public CompletableFuture<Map<String, Object>> charge(ChargeRequest request) {

        int hopId = hopIdGenerator.incrementAndGet();

        CompletableFuture<String> rawFuture = new CompletableFuture<>();

        pendingMap.put(hopId, rawFuture);

        executor.submit(() -> {
            try {
                String ccr = "CCR|" + hopId + "|" +
                        request.getMsisdn() + "|" +
                        request.getAmount();

                sendRaw(ccr);
                log.info("Sent request {}", ccr);

            } catch (Exception e) {
                pendingMap.remove(hopId);
                rawFuture.completeExceptionally(e);
            }
        });

        return rawFuture
                .orTimeout(10, TimeUnit.SECONDS)
                .thenApply(resp -> buildSuccess(request, resp, hopId))
                .exceptionally(ex -> buildFailure(ex, hopId));
    }

    private Map<String, Object> buildSuccess(ChargeRequest req, String resp, int hopId) {
        Map<String, Object> map = new HashMap<>();
        map.put("status", "SUCCESS");
        map.put("message", "Charge processed successfully");
        map.put("resultCode", "2001");
        map.put("approval", "APPROVED");
        map.put("hopId", hopId);
        map.put("mode", "ASYNC_PERSISTENT");
        map.put("timestamp", java.time.LocalDateTime.now().toString());
        return map;
    }

    private Map<String, Object> buildFailure(Throwable ex, int hopId) {

        pendingMap.remove(hopId);

        Map<String, Object> map = new HashMap<>();
        map.put("status", "FAILED");
        map.put("hopId", hopId);
        map.put("message", ex.getMessage());

        if (ex.getMessage() != null &&
                ex.getMessage().contains("timed out")) {
            map.put("errorCode", "GATEWAY_TIMEOUT");
        } else {
            map.put("errorCode", "SERVICE_UNAVAILABLE");
        }

        return map;
    }

    private synchronized void sendRaw(String msg) throws IOException {
        writer.write(msg);
        writer.newLine();
        writer.flush();
    }

    private synchronized void reconnect() {
        try {
            closeResources();
        } catch (Exception ignored) {
        }

        try {
            Thread.sleep(1000);
            connect();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
        scheduler.shutdownNow();
        closeResources();
    }

    private void closeResources() {
        try {
            if (reader != null) reader.close();
        } catch (Exception ignored) {
        }
        try {
            if (writer != null) writer.close();
        } catch (Exception ignored) {
        }
        try {
            if (socket != null) socket.close();
        } catch (Exception ignored) {
        }
    }

    private void startWatchdog() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                sendRaw("DWR|PING");
                log.info("Sent watchdog");
            } catch (Exception e) {
                log.error("Watchdog failed", e);
            }
        }, 10, 10, TimeUnit.SECONDS);
    }
}