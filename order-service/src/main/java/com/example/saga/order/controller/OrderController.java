package com.example.saga.order.controller;

import com.example.saga.common.dto.OrderRequest;
import com.example.saga.common.dto.OrderResponse;
import com.example.saga.order.saga.SagaOrchestrator;
import com.example.saga.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Slf4j
public class OrderController {

    private final OrderService orderService;
    private final SagaOrchestrator sagaOrchestrator;

    /**
     * Create order using ORCHESTRATION pattern.
     * The orchestrator coordinates the saga synchronously using HTTP calls.
     * 
     * Example request:
     * POST /api/orders/orchestration
     * {
     *   "productId": "PROD-001",
     *   "quantity": 2,
     *   "amount": 99.99,
     *   "customerId": "CUST-001",
     *   "simulatePaymentFailure": false,
     *   "simulateInventoryFailure": false
     * }
     */
    @PostMapping("/orchestration")
    public ResponseEntity<OrderResponse> createOrderOrchestration(@RequestBody OrderRequest request) {
        log.info("Received order request (ORCHESTRATION): {}", request);
        OrderResponse response = sagaOrchestrator.executeSaga(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Create order using CHOREOGRAPHY pattern.
     * Each service reacts to events and the saga progresses asynchronously.
     * 
     * Example request:
     * POST /api/orders/choreography
     * {
     *   "productId": "PROD-001",
     *   "quantity": 2,
     *   "amount": 99.99,
     *   "customerId": "CUST-001",
     *   "simulatePaymentFailure": false,
     *   "simulateInventoryFailure": false
     * }
     */
    @PostMapping("/choreography")
    public ResponseEntity<OrderResponse> createOrderChoreography(@RequestBody OrderRequest request) {
        log.info("Received order request (CHOREOGRAPHY): {}", request);
        OrderResponse response = orderService.createOrderChoreography(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Get order by ID
     */
    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrder(@PathVariable String orderId) {
        OrderResponse response = orderService.getOrder(orderId);
        return ResponseEntity.ok(response);
    }

    /**
     * Get all orders
     */
    @GetMapping
    public ResponseEntity<List<OrderResponse>> getAllOrders() {
        List<OrderResponse> orders = orderService.getAllOrders();
        return ResponseEntity.ok(orders);
    }
}
