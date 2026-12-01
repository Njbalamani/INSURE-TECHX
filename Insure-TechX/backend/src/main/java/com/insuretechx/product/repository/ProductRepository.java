package com.insuretechx.product.repository;

import com.insuretechx.common.enums.ProductType;
import com.insuretechx.product.entity.InsuranceProduct;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<InsuranceProduct, Long> {

    Optional<InsuranceProduct> findByCodeAndProductVersion(String code, int productVersion);
    List<InsuranceProduct> findByCode(String code);

    @Query("select p from InsuranceProduct p where (:q is null or :q = '' or " +
            "lower(p.name) like lower(concat('%', :q, '%')) or lower(p.code) like lower(concat('%', :q, '%'))) " +
            "and (:type is null or p.type = :type) and (:active is null or p.active = :active)")
    Page<InsuranceProduct> search(@Param("q") String q, @Param("type") ProductType type,
                                  @Param("active") Boolean active, Pageable pageable);

    List<InsuranceProduct> findByTypeAndActiveTrue(ProductType type);

    List<InsuranceProduct> findByActiveTrue();
}
