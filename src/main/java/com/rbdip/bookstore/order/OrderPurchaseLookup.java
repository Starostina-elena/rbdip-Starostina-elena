package com.rbdip.bookstore.order;

import com.rbdip.bookstore.customer.CustomerName;
import com.rbdip.bookstore.purchase.PurchaseLookup;
import org.springframework.stereotype.Service;

@Service
class OrderPurchaseLookup implements PurchaseLookup {

    private final OrderItemRepository orderItems;

    OrderPurchaseLookup(OrderItemRepository orderItems) {
        this.orderItems = orderItems;
    }

    @Override
    public boolean hasMatchingOrder(Long productId, String customerFullName) {
        if (customerFullName == null || customerFullName.isBlank()) {
            return false;
        }
        return orderItems.existsByProductIdAndOrderCustomerName(productId, CustomerName.parse(customerFullName));
    }
}
