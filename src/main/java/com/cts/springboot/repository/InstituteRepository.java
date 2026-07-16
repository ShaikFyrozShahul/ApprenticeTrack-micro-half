package com.cts.springboot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.cts.springboot.model.Institute;

@Repository
public interface InstituteRepository extends JpaRepository<Institute, Long> {
}
