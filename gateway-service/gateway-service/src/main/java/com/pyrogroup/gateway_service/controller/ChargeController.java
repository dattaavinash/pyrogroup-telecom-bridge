package com.pyrogroup.gateway_service.controller;

import com.pyrogroup.gateway_service.dto.ChargeRequest;
import com.pyrogroup.gateway_service.service.DiameterGatewayService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/v1")
public class ChargeController {

    private final DiameterGatewayService gatewayService;

    public ChargeController(DiameterGatewayService gatewayService) {
        this.gatewayService = gatewayService;
    }

    @PostMapping("/charge")
    public CompletableFuture<ResponseEntity<Map<String, Object>>> charge(
            @RequestBody ChargeRequest request) {

        return gatewayService.charge(request)
                .thenApply(map -> {
                    if ("SUCCESS".equals(map.get("status"))) {
                        return ResponseEntity.ok(map);
                    }

                    String msg = String.valueOf(map.get("message"));

                    if (msg.contains("timed out")) {
                        return ResponseEntity.status(504).body(map);
                    }

                    return ResponseEntity.status(503).body(map);
                });
    }
}