package com.inventory.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Product entity stored as a Redis Hash.
 * Equivalent to the Python HashModel Product class.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@RedisHash("Product")
public class Product implements Serializable {

    @Id
    private String id;

    private String name;
    private double price;
    private int quantity;

    // Constructor without id (for creation — Redis auto-generates the id)
    public Product(String name, double price, int quantity) {
        this.name = name;
        this.price = price;
        this.quantity = quantity;
    }
}
