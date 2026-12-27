package com.rbdip.bookstore.order;

import com.rbdip.bookstore.product.Product;

record OrderLine(Product product, int quantity) {

    PricingCalculator.LineItem toPricingItem() {
        return new PricingCalculator.LineItem(product.getPrice(), quantity);
    }
}
