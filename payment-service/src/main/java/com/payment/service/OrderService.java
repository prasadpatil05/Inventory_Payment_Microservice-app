package com.payment.service;

import com.payment.model.Order;
import com.payment.model.OrderRequest;
import com.payment.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Service layer for Order business logic.
 *
 * Equivalent to the POST /orders handler and order_completed() function
 * in payment/main.py.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final RedisTemplate<String, String> redisTemplate;
    private final RestTemplate restTemplate;

    @Value("${inventory.service.url}")
    private String inventoryServiceUrl;

    public OrderService(OrderRepository orderRepository,
                        RedisTemplate<String, String> redisTemplate,
                        RestTemplate restTemplate) {
        this.orderRepository = orderRepository;
        this.redisTemplate = redisTemplate;
        this.restTemplate = restTemplate;
    }

    /**
     * Get a single order by ID.
     * Equivalent to: GET /orders/{pk}
     */
    public Optional<Order> getOrderById(String id) {
        return orderRepository.findById(id);
    }

    /**
     * Create a new order.
     *
     * Equivalent to the async def create() in payment/main.py:
     *   1. Fetches product price from inventory service
     *   2. Creates order with status = 'pending'
     *   3. Kicks off background task to complete the order
     */
    public Order createOrder(OrderRequest request) {
        // Call inventory service to get the product details
        String productUrl = inventoryServiceUrl + "/products/" + request.getId();
        Map<?, ?> product = restTemplate.getForObject(productUrl, Map.class);

        if (product == null) {
            throw new RuntimeException("Product not found: " + request.getId());
        }

        double price = Double.parseDouble(product.get("price").toString());
        double fee = 0.2 * price;
        double total = 1.2 * price;

        Order order = new Order();
        order.setProductId(request.getId());
        order.setPrice(price);
        order.setFee(fee);
        order.setTotal(total);
        order.setQuantity(request.getQuantity());
        order.setStatus("pending");

        Order savedOrder = orderRepository.save(order);
        log.info("Order created with id={}, status=pending", savedOrder.getId());

        // Trigger background task (non-blocking)
        completeOrderAsync(savedOrder);

        return savedOrder;
    }

    /**
     * Background task that simulates order processing.
     *
     * Equivalent to the def order_completed() in payment/main.py:
     *   time.sleep(5)  -> Thread.sleep(5000)
     *   order.status = 'completed'
     *   redis.xadd('order_completed', order.dict(), '*')
     *
     * Note: Reduced from 15s to 5s for better UX.
     */
    @Async
    public void completeOrderAsync(Order order) {
        try {
            Thread.sleep(5000);  // Simulate processing delay
            order.setStatus("completed");
            orderRepository.save(order);
            log.info("Order {} marked as completed", order.getId());

            // Publish event to Redis Stream 'order_completed'
            // Inventory consumer will pick this up and decrement stock
            Map<String, String> streamData = new HashMap<>();
            streamData.put("pk", order.getId());
            streamData.put("product_id", order.getProductId());
            streamData.put("price", String.valueOf(order.getPrice()));
            streamData.put("fee", String.valueOf(order.getFee()));
            streamData.put("total", String.valueOf(order.getTotal()));
            streamData.put("quantity", String.valueOf(order.getQuantity()));
            streamData.put("status", order.getStatus());

            redisTemplate.opsForStream().add("order_completed", streamData);
            log.info("Published order_completed event for order {}", order.getId());

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Order completion interrupted for order {}", order.getId());
        }
    }
}
