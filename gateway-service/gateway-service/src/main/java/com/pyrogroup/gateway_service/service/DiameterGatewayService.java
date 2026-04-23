package com.pyrogroup.gateway_service.service;

import com.pyrogroup.gateway_service.dto.ChargeRequest;
import com.pyrogroup.gateway_service.util.DiameterMessageBuilder;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class DiameterGatewayService {

    private static final Logger log =
            LoggerFactory.getLogger(DiameterGatewayService.class);

    private Socket socket;
    private InputStream in;
    private OutputStream out;

    private final AtomicInteger hopIdGenerator =
            new AtomicInteger(1000);

    private final ConcurrentHashMap<Integer,
            CompletableFuture<byte[]>> pendingMap =
            new ConcurrentHashMap<>();

    private final ExecutorService executor =
            new ThreadPoolExecutor(
                    20,
                    100,
                    60,
                    TimeUnit.SECONDS,
                    new ArrayBlockingQueue<>(500),
                    new ThreadPoolExecutor.CallerRunsPolicy()
            );

    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r);
                t.setName("diameter-watchdog");
                t.setDaemon(true);
                return t;
            });

    @PostConstruct
    public void init() {
        connect();
        startResponseListener();
        startWatchdog();
    }

    private void connect() {
        try {
            socket = new Socket("localhost", 3868);

            socket.setKeepAlive(true);
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(15000);

            in = socket.getInputStream();
            out = socket.getOutputStream();

            sendBinary(DiameterMessageBuilder.buildCER());

            log.info("Connected to Diameter simulator on port 3868");

        } catch (Exception e) {
            throw new RuntimeException("Unable to connect to simulator", e);
        }
    }

    public CompletableFuture<Map<String, Object>> charge(
            ChargeRequest request) {

        int hopId = hopIdGenerator.incrementAndGet();

        CompletableFuture<byte[]> future =
                new CompletableFuture<>();

        pendingMap.put(hopId, future);

        executor.submit(() -> {
            try {
                byte[] ccr =
                        DiameterMessageBuilder.buildCCR(
                                hopId,
                                request.getMsisdn(),
                                (int) request.getAmount());

                sendBinary(ccr);

            } catch (Exception e) {
                pendingMap.remove(hopId);
                future.completeExceptionally(e);
            }
        });

        return future
                .orTimeout(5, TimeUnit.SECONDS)
                .thenApply(resp ->
                        buildSuccess(hopId))
                .exceptionally(ex ->
                        buildFailure(hopId, ex));
    }

    private synchronized void sendBinary(byte[] data)
            throws Exception {

        out.write(data);
        out.flush();
    }

    private void startResponseListener() {

        Thread t = new Thread(() -> {

            while (true) {
                try {
                    byte[] header = in.readNBytes(20);

                    if (header.length < 20) {
                        reconnect();
                        continue;
                    }

                    int totalLen =
                            ((header[1] & 0xff) << 16) |
                                    ((header[2] & 0xff) << 8) |
                                    (header[3] & 0xff);

                    byte[] body =
                            in.readNBytes(totalLen - 20);

                    byte[] full =
                            new byte[totalLen];

                    System.arraycopy(header, 0,
                            full, 0, 20);

                    System.arraycopy(body, 0,
                            full, 20, body.length);

                    processIncoming(full);

                } catch (Exception e) {
                    reconnect();
                }
            }
        });
        t.setName("diameter-reader");
        t.setDaemon(true);
        t.start();
    }

    private void processIncoming(byte[] msg) {

        int commandCode =
                ((msg[5] & 0xff) << 16) |
                        ((msg[6] & 0xff) << 8) |
                        (msg[7] & 0xff);

        int hopId =
                ((msg[12] & 0xff) << 24) |
                        ((msg[13] & 0xff) << 16) |
                        ((msg[14] & 0xff) << 8) |
                        (msg[15] & 0xff);

        if (commandCode == 257) {
            log.info("CEA received");
            return;
        }

        if (commandCode == 280) {
            log.info("DWA received");
            return;
        }

        if (commandCode == 272) {
            CompletableFuture<byte[]> future =
                    pendingMap.remove(hopId);

            if (future != null) {
                future.complete(msg);
            }
        }
    }

    private Map<String, Object> buildSuccess(
            int hopId) {

        Map<String, Object> map =
                new HashMap<>();

        map.put("status", "SUCCESS");
        map.put("hopId", hopId);
        map.put("resultCode", "2001");
        map.put("message",
                "Charge processed successfully");

        return map;
    }

    private Map<String, Object> buildFailure(
            int hopId,
            Throwable ex) {

        pendingMap.remove(hopId);

        Map<String, Object> map =
                new HashMap<>();

        map.put("status", "FAILED");
        map.put("hopId", hopId);
        map.put("message", ex.getMessage());

        return map;
    }

    private void startWatchdog() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                sendBinary(
                        DiameterMessageBuilder.buildDWR()
                );
            } catch (Exception ignored) {
            }
        }, 10, 10, TimeUnit.SECONDS);
    }

    private synchronized void reconnect() {
        log.warn("Reconnecting to simulator...");

        closeResources();

        try {
            Thread.sleep(1000);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }

        connect();
    }

    private void closeResources() {
        try {
            if (in != null) in.close();
        } catch (Exception ignored) {
        }

        try {
            if (out != null) out.close();
        } catch (Exception ignored) {
        }

        try {
            if (socket != null) socket.close();
        } catch (Exception ignored) {
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
        scheduler.shutdownNow();
        closeResources();
    }
}