package com.cts.springboot.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.cts.springboot.model.User;
import com.cts.springboot.model.User.Role;
import com.cts.springboot.model.User.Status;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    List<User> findByRoleAndStatus(Role role, Status status);
}
