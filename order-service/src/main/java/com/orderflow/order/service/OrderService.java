package com.orderflow.order.service;

import com.orderflow.order.dto.OrderEvent;
import com.orderflow.order.dto.OrderRequest;
import com.orderflow.order.kafka.OrderProducer;
import com.orderflow.order.model.Order;
import com.orderflow.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderProducer orderProducer;

    // Placeholder price lookup — in production this would call an inventory API or cache
    private static final BigDecimal DEFAULT_UNIT_PRICE = new BigDecimal("499.00");

    @Transactional
    public Order placeOrder(OrderRequest request) {
        Order order = new Order();
        order.setUserId(request.getUserId());
        order.setProductId(request.getProductId());
        order.setProductName("Product-" + request.getProductId());
        order.setQuantity(request.getQuantity());
        order.setAmount(DEFAULT_UNIT_PRICE.multiply(BigDecimal.valueOf(request.getQuantity())));
        Order saved = orderRepository.save(order);

        OrderEvent event = new OrderEvent(
                saved.getId(), saved.getUserId(), saved.getProductId(),
                saved.getProductName(), saved.getQuantity(), saved.getAmount(),
                "PENDING", null
        );
        orderProducer.publishOrderCreated(event);
        return saved;
    }

    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }

    public Order getOrderById(UUID id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found: " + id));
    }
}
