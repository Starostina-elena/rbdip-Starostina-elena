package com.rbdip.bookstore.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final OrderValidator validator;
    private final PricingCalculator pricingCalculator;
    private final OrderPersistenceService persistenceService;
    private final OrderNotificationService notificationService;

    OrderService(
            OrderValidator validator,
            PricingCalculator pricingCalculator,
            OrderPersistenceService persistenceService,
            OrderNotificationService notificationService) {
        this.validator = validator;
        this.pricingCalculator = pricingCalculator;
        this.persistenceService = persistenceService;
        this.notificationService = notificationService;
    }

    @Transactional
    public Order createOrder(CreateOrderRequest request) {
        List<OrderLine> lines = validator.validateAndResolveItems(request);
        BigDecimal total = pricingCalculator.calculateOrderTotal(
                lines.stream().map(OrderLine::toPricingItem).toList(),
                Objects.requireNonNullElse(request.customerType(), "regular"),
                request.couponCode());

        Order order = persistenceService.save(request, lines);
        notificationService.sendConfirmation(request.customerFullName(), order.getId(), total);
        return order;
    }
}
