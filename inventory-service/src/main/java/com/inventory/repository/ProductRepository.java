package com.inventory.repository;

import com.inventory.model.Product;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data Redis repository for Product.
 * Provides CRUD operations out of the box — save(), findById(), findAll(), deleteById().
 */
@Repository
public interface ProductRepository extends CrudRepository<Product, String> {
}
