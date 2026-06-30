package com.orderflow.order.controller;

import com.orderflow.order.dto.OrderRequest;
import com.orderflow.order.model.Order;
import com.orderflow.order.model.OrderStatusHistory;
import com.orderflow.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Place and track orders")
@CrossOrigin(origins = "*")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @Operation(summary = "Place a new order. Supply X-Idempotency-Key header to prevent duplicates on retry.")
    public ResponseEntity<Order> placeOrder(@Valid @RequestBody OrderRequest request,
                                            @RequestHeader(value = "X-Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.placeOrder(request, idempotencyKey));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel an OPEN order")
    public ResponseEntity<Order> cancelOrder(@PathVariable UUID id) {
        return ResponseEntity.ok(orderService.cancelOrder(id));
    }

    @GetMapping
    @Operation(summary = "List all orders (paginated). Use ?page=0&size=20")
    public ResponseEntity<Page<Order>> getAllOrders(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(orderService.getOrdersPaged(pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get order by ID")
    public ResponseEntity<Order> getOrderById(@PathVariable UUID id) {
        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "Get full status transition history for an order")
    public ResponseEntity<List<OrderStatusHistory>> getOrderHistory(@PathVariable UUID id) {
        return ResponseEntity.ok(orderService.getOrderHistory(id));
    }
}
