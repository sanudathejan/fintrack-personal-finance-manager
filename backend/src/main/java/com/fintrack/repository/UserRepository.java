package com.fintrack.repository;

import java.util.Optional;
import java.util.UUID;

import com.fintrack.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

/** Email queries require the canonical, stripped and lowercase value. */
public interface UserRepository extends JpaRepository<User, UUID> {

	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);
}
