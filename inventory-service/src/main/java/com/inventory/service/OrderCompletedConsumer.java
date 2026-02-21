package com.inventory.service;

import com.inventory.model.Product;
import com.inventory.repository.ProductRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Inventory Consumer — listens to the 'order_completed' Redis Stream.
 *
 * Equivalent to inventory/consumer.py:
 *   - Reads from stream 'order_completed'
 *   - Decrements product quantity after a successful order
 *   - If product not found, publishes a 'refund_order' event
 */
@Service
@EnableScheduling
public class OrderCompletedConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderCompletedConsumer.class);

    private static final String STREAM_KEY = "order_completed";
    private static final String GROUP_NAME = "inventory-group";
    private static final String CONSUMER_NAME = "inventory-consumer-1";

    private final RedisTemplate<String, String> redisTemplate;
    private final ProductRepository productRepository;

    public OrderCompletedConsumer(RedisTemplate<String, String> redisTemplate,
                                   ProductRepository productRepository) {
        this.redisTemplate = redisTemplate;
        this.productRepository = productRepository;
    }

    /**
     * Create the consumer group on startup (equivalent to redis.xgroup_create in Python).
     * If the group already exists, we catch and ignore the error.
     */
    @PostConstruct
    public void initConsumerGroup() {
        try {
            redisTemplate.opsForStream()
                    .createGroup(STREAM_KEY, ReadOffset.from("0"), GROUP_NAME);
            log.info("Consumer group '{}' created for stream '{}'", GROUP_NAME, STREAM_KEY);
        } catch (Exception e) {
            log.info("Consumer group already exists: {}", e.getMessage());
        }
    }

    /**
     * Poll the 'order_completed' stream every second.
     * Equivalent to the while True loop with time.sleep(1) in Python.
     */
    @Scheduled(fixedDelay = 1000)
    public void consumeOrderCompleted() {
        try {
            List<MapRecord<String, Object, Object>> messages = redisTemplate.opsForStream()
                    .read(Consumer.from(GROUP_NAME, CONSUMER_NAME),
                            StreamReadOptions.empty().count(10),
                            StreamOffset.create(STREAM_KEY, ReadOffset.lastConsumed()));

            if (messages == null || messages.isEmpty()) return;

            for (MapRecord<String, Object, Object> message : messages) {
                Map<Object, Object> body = message.getValue();
                String productId = (String) body.get("product_id");
                int quantity = Integer.parseInt((String) body.get("quantity"));

                try {
                    // Decrement product quantity
                    Product product = productRepository.findById(productId)
                            .orElseThrow(() -> new RuntimeException("Product not found"));

                    product.setQuantity(product.getQuantity() - quantity);
                    productRepository.save(product);
                    log.info("Updated stock for product {}: -{}", productId, quantity);

                    // Acknowledge the message
                    redisTemplate.opsForStream().acknowledge(STREAM_KEY, GROUP_NAME, message.getId());

                } catch (Exception e) {
                    log.error("Product not found or error. Publishing refund event for: {}", body);
                    // Publish refund_order event — payment consumer will pick this up
                    redisTemplate.opsForStream().add(STREAM_KEY.replace("order_completed", "refund_order"),
                            (Map<String, ?>) (Map<?, ?>) body);
                    redisTemplate.opsForStream().add("refund_order", (Map<String, ?>) (Map<?, ?>) body);
                    redisTemplate.opsForStream().acknowledge(STREAM_KEY, GROUP_NAME, message.getId());
                }
            }
        } catch (Exception e) {
            log.error("Error consuming stream: {}", e.getMessage());
        }
    }
}
