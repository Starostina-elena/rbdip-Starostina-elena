package com.rbdip.bookstore.customer;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

  Optional<Customer> findByFullNameAndAddressAndPhone(String fullName,
                                                      String address,
                                                      String phone);

  @Modifying
  @Query(value = """
            INSERT INTO customers (full_name, address, phone)
            VALUES (:fullName, :address, :phone)
            ON CONFLICT (full_name, address, phone) DO NOTHING
            """, nativeQuery = true)
  void insertIfAbsent(@Param("fullName") String fullName,
                      @Param("address") String address,
                      @Param("phone") String phone);

  @Transactional
  default Customer findOrCreate(String fullName, String address, String phone) {
    insertIfAbsent(fullName, address, phone);
    return findByFullNameAndAddressAndPhone(fullName, address, phone)
        .orElseThrow();
  }
}
