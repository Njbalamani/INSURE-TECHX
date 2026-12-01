package com.insuretechx.customer.repository;

import com.insuretechx.common.enums.CustomerStatus;
import com.insuretechx.customer.entity.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByCustomerNumber(String customerNumber);
    Optional<Customer> findByUserId(Long userId);
    Optional<Customer> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByNationalId(String nationalId);

    @Query("select c from Customer c where (:q is null or :q = '' or " +
            "lower(c.firstName) like lower(concat('%', :q, '%')) or " +
            "lower(c.lastName) like lower(concat('%', :q, '%')) or " +
            "lower(c.customerNumber) like lower(concat('%', :q, '%')) or " +
            "lower(c.email) like lower(concat('%', :q, '%')) or " +
            "lower(c.phone) like lower(concat('%', :q, '%'))) and " +
            "(:status is null or c.status = :status) and " +
            "(:city is null or :city = '' or lower(c.city) = lower(:city))")
    Page<Customer> search(@Param("q") String q, @Param("status") CustomerStatus status,
                          @Param("city") String city, Pageable pageable);

    @Query("select c from Customer c where c.verificationStatus <> 'VERIFIED'")
    List<Customer> findPendingVerification();
}
