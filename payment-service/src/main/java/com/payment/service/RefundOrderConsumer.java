package com.payment.service;

import com.payment.model.Order;
import com.payment.repository.OrderRepository;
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
 * Payment Consumer — listens to the 'refund_order' Redis Stream.
 *
 * Equivalent to payment/consumer.py:
 *   - Reads from stream 'refund_order'
 *   - Marks the order status as 'refunded'
 *   (This is triggered when inventory consumer can't find the product)
 */
@Service
@EnableScheduling
public class RefundOrderConsumer {

    private static final Logger log = LoggerFactory.getLogger(RefundOrderConsumer.class);

    private static final String STREAM_KEY = "refund_order";
    private static final String GROUP_NAME = "payment-group";
    private static final String CONSUMER_NAME = "payment-consumer-1";

    private final RedisTemplate<String, String> redisTemplate;
    private final OrderRepository orderRepository;

    public RefundOrderConsumer(RedisTemplate<String, String> redisTemplate,
                                OrderRepository orderRepository) {
        this.redisTemplate = redisTemplate;
        this.orderRepository = orderRepository;
    }

    /**
     * Create the consumer group on startup.
     * Equivalent to: redis.xgroup_create(key, group)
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
     * Poll the 'refund_order' stream every second.
     * Equivalent to the while True loop in payment/consumer.py.
     */
    @Scheduled(fixedDelay = 1000)
    public void consumeRefundOrder() {
        try {
            List<MapRecord<String, Object, Object>> messages = redisTemplate.opsForStream()
                    .read(Consumer.from(GROUP_NAME, CONSUMER_NAME),
                            StreamReadOptions.empty().count(10),
                            StreamOffset.create(STREAM_KEY, ReadOffset.lastConsumed()));

            if (messages == null || messages.isEmpty()) return;

            for (MapRecord<String, Object, Object> message : messages) {
                Map<Object, Object> body = message.getValue();
                String orderId = (String) body.get("pk");

                try {
                    Order order = orderRepository.findById(orderId)
                            .orElseThrow(() -> new RuntimeException("Order not found: " + orderId));

                    order.setStatus("refunded");
                    orderRepository.save(order);
                    log.info("Order {} marked as refunded", orderId);

                    redisTemplate.opsForStream().acknowledge(STREAM_KEY, GROUP_NAME, message.getId());

                } catch (Exception e) {
                    log.error("Failed to process refund for order {}: {}", orderId, e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("Error consuming refund_order stream: {}", e.getMessage());
        }
    }
}
