package com.payment.controller;

import com.payment.model.Order;
import com.payment.model.OrderRequest;
import com.payment.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for Order endpoints.
 *
 * Equivalent to the FastAPI routes in payment/main.py:
 *   GET  /orders/{pk}  -> get a single order
 *   POST /orders       -> create a new order
 */
@RestController
@RequestMapping("/orders")
@CrossOrigin(origins = "*")  // equivalent to CORSMiddleware allow_origins=['*']
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * GET /orders/{id}
     * Returns a single order by ID.
     */
    @GetMapping("/{id}")
    public ResponseEntity<Order> getOrder(@PathVariable String id) {
        return orderService.getOrderById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * POST /orders
     * Creates a new order. Body: { "id": "product_id", "quantity": 2 }
     * Returns the created order (with status = "pending") immediately.
     * Order completion happens in the background via @Async.
     */
    @PostMapping
    public ResponseEntity<Order> createOrder(@RequestBody OrderRequest request) {
        Order order = orderService.createOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(order);
    }
}
