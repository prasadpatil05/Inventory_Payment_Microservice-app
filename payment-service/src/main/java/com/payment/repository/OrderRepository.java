package com.payment.repository;

import com.payment.model.Order;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data Redis repository for Order.
 */
@Repository
public interface OrderRepository extends CrudRepository<Order, String> {
}
