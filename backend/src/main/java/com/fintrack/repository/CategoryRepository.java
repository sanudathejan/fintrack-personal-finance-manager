package com.fintrack.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.fintrack.entity.Category;
import com.fintrack.enums.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

	Optional<Category> findByIdAndUser_Id(UUID id, UUID ownerId);

	Optional<Category> findByIdAndUser_IdAndType(UUID id, UUID ownerId, TransactionType type);

	List<Category> findAllByUser_IdOrderByNameAscIdAsc(UUID ownerId);

	List<Category> findAllByUser_IdAndTypeOrderByNameAscIdAsc(UUID ownerId, TransactionType type);

	/** The caller strips surrounding whitespace, as the Category constructor does. */
	@Query("""
			select case when count(c) > 0 then true else false end
			from Category c
			where c.user.id = :ownerId and c.type = :type and lower(c.name) = lower(:name)
			""")
	boolean existsByOwnerAndTypeAndName(@Param("ownerId") UUID ownerId, @Param("type") TransactionType type,
			@Param("name") String name);
}
