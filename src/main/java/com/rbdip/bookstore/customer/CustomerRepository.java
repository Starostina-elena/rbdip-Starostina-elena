package com.rbdip.bookstore.customer;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByNameAndAddressAndPhone(CustomerName name, String address, String phone);

    @Modifying
    @Query(value = """
            INSERT INTO customers (first_name, last_name, address, phone)
            VALUES (:#{#name.firstName()}, :#{#name.lastName()}, :address, :phone)
            ON CONFLICT (first_name, last_name, address, phone) DO NOTHING
            """, nativeQuery = true)
    void insertIfAbsent(
            @Param("name") CustomerName name,
            @Param("address") String address,
            @Param("phone") String phone);

    @Transactional
    default Customer findOrCreate(CustomerName name, String address, String phone) {
        insertIfAbsent(name, address, phone);
        return findByNameAndAddressAndPhone(name, address, phone).orElseThrow();
    }
}
