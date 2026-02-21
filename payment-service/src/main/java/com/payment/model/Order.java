package com.payment.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Order entity stored as a Redis Hash.
 *
 * Equivalent to the Python HashModel Order class in payment/main.py:
 *   product_id: str
 *   price: float
 *   fee: float
 *   total: float
 *   quantity: int
 *   status: str  (pending | completed | refunded)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@RedisHash("Order")
public class Order implements Serializable {

    @Id
    private String id;

    private String productId;
    private double price;
    private double fee;
    private double total;
    private int quantity;
    private String status;  // "pending" | "completed" | "refunded"
}
