package com.inventory.service;

import com.inventory.model.Product;
import com.inventory.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.StreamSupport;

/**
 * Service layer containing all business logic for Product operations.
 */
@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Fetch all products from Redis.
     * Equivalent to: [format(pk) for pk in Product.all_pks()]
     */
    public List<Product> getAllProducts() {
        return StreamSupport
                .stream(productRepository.findAll().spliterator(), false)
                .toList();
    }

    /**
     * Get a single product by ID.
     * Equivalent to: Product.get(pk)
     */
    public Optional<Product> getProductById(String id) {
        return productRepository.findById(id);
    }

    /**
     * Create and save a new product.
     * Equivalent to: product.save()
     */
    public Product createProduct(Product product) {
        return productRepository.save(product);
    }

    /**
     * Delete a product by ID.
     * Equivalent to: Product.delete(pk)
     */
    public void deleteProduct(String id) {
        productRepository.deleteById(id);
    }

    /**
     * Update quantity of a product (called by the Redis Stream consumer
     * after an order is completed).
     */
    public void updateQuantity(String productId, int quantityOrdered) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Product not found: " + productId));
        product.setQuantity(product.getQuantity() - quantityOrdered);
        productRepository.save(product);
    }
}
