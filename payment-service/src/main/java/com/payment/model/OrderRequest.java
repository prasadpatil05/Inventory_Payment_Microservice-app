package com.payment.model;

import lombok.Data;

/**
 * DTO for incoming order creation requests from the frontend.
 * Body: { "id": "product_id", "quantity": 2 }
 */
@Data
public class OrderRequest {
    private String id;        // product ID
    private int quantity;
}
