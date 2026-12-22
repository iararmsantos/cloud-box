package com.dgb.cloudbox.controller;

import com.dgb.cloudbox.messaging.OutboxMetricsResponse;
import com.dgb.cloudbox.messaging.OutboxMetricsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/outbox")
@RequiredArgsConstructor
public class OutboxController {

    private final OutboxMetricsService outboxMetricsService;

    @GetMapping("metrics")
    @Operation(responses = {
            @ApiResponse(description = "Success", responseCode = "200")
    })
    public ResponseEntity<OutboxMetricsResponse> getMetrics() {
        return ResponseEntity.ok(outboxMetricsService.getMetrics());
    }
}
