package com.rbdip.bookstore.order;

import com.rbdip.bookstore.customer.CustomerName;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    boolean existsByProductIdAndOrderCustomerName(Long productId, CustomerName name);
}
