package com.rbdip.bookstore.order;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class OrderNotificationService {

  private static final Logger LOGGER =
      LoggerFactory.getLogger(OrderNotificationService.class);

  void sendConfirmation(Order order, BigDecimal total) {
    if (LOGGER.isInfoEnabled()) {
      LOGGER.info("[email] Dear {}, your order #{} for {} has been placed.",
                  order.getCustomerFullName(), order.getId(), total);
    }
  }
}
