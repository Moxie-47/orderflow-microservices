package com.orderflow.inventory.service;

import com.orderflow.inventory.dto.OrderEvent;
import com.orderflow.inventory.kafka.InventoryEventProducer;
import com.orderflow.inventory.model.Product;
import com.orderflow.inventory.repository.ProductRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final ProductRepository productRepository;
    private final InventoryEventProducer producer;

    @Transactional
    public void processOrder(OrderEvent event) {
        productRepository.findById(event.getProductId()).ifPresentOrElse(product -> {
            if (product.getAvailableQuantity() >= event.getQuantity()) {
                product.setAvailableQuantity(product.getAvailableQuantity() - event.getQuantity());
                // Update price from actual inventory so order has correct amount
                event.setAmount(product.getPrice().multiply(BigDecimal.valueOf(event.getQuantity())));
                event.setProductName(product.getName());
                productRepository.save(product);
                producer.publishConfirmed(event);
            } else {
                producer.publishFailed(event,
                        "Insufficient stock. Available: " + product.getAvailableQuantity() +
                        ", Requested: " + event.getQuantity());
            }
        }, () -> producer.publishFailed(event, "Product not found: " + event.getProductId()));
    }

    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    // Seed sample products on startup if DB is empty
    @PostConstruct
    public void seedInventory() {
        if (productRepository.count() == 0) {
            productRepository.saveAll(List.of(
                    product("PROD-001", "Wireless Headphones", "1999.00", 50),
                    product("PROD-002", "Mechanical Keyboard",  "3499.00", 30),
                    product("PROD-003", "USB-C Hub",            "1299.00", 100),
                    product("PROD-004", "Monitor Stand",        "899.00",  20),
                    product("PROD-005", "Webcam HD 1080p",      "2499.00", 15)
            ));
            log.info("Seeded 5 products into inventory");
        }
    }

    private Product product(String id, String name, String price, int qty) {
        Product p = new Product();
        p.setId(id);
        p.setName(name);
        p.setPrice(new BigDecimal(price));
        p.setAvailableQuantity(qty);
        return p;
    }
}
