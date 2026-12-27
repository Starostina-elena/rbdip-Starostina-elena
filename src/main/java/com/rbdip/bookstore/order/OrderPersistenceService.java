package com.rbdip.bookstore.order;

import com.rbdip.bookstore.customer.Customer;
import com.rbdip.bookstore.customer.CustomerName;
import com.rbdip.bookstore.customer.CustomerRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
class OrderPersistenceService {

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;

    OrderPersistenceService(CustomerRepository customerRepository, OrderRepository orderRepository) {
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
    }

    Order save(CreateOrderRequest request, List<OrderLine> lines) {
        CustomerName name = CustomerName.parse(request.customerFullName());
        Customer customer = customerRepository.findOrCreate(name, request.customerAddress(), request.customerPhone());
        Order order = new Order(customer, "new");
        for (OrderLine line : lines) {
            order.addItem(line.product(), line.quantity());
        }
        return orderRepository.save(order);
    }
}
