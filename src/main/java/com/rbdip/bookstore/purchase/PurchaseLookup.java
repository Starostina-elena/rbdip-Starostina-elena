package com.rbdip.bookstore.purchase;

public interface PurchaseLookup {

    boolean hasMatchingOrder(Long productId, String customerFullName);
}
