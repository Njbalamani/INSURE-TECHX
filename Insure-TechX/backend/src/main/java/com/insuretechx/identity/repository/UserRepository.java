package com.insuretechx.identity.repository;

import com.insuretechx.common.enums.Role;
import com.insuretechx.identity.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsernameIgnoreCase(String username);
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByUsernameIgnoreCase(String username);
    boolean existsByEmailIgnoreCase(String email);

    @Query("select u from User u where lower(u.fullName) like lower(concat('%', :q, '%')) " +
            "or lower(u.email) like lower(concat('%', :q, '%')) or lower(u.username) like lower(concat('%', :q, '%'))")
    Page<User> search(@Param("q") String q, Pageable pageable);

    @Query("select u from User u join u.roles r where r = :role")
    List<User> findByRole(@Param("role") Role role);
}
