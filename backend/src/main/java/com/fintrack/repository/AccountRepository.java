package com.fintrack.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.fintrack.entity.Account;
import com.fintrack.enums.AccountType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, UUID> {

	Optional<Account> findByIdAndUser_Id(UUID id, UUID ownerId);

	boolean existsByIdAndUser_Id(UUID id, UUID ownerId);

	List<Account> findAllByUser_IdOrderByNameAscIdAsc(UUID ownerId);

	List<Account> findAllByUser_IdAndTypeOrderByNameAscIdAsc(UUID ownerId, AccountType type);

	/** The caller strips surrounding whitespace, as the Account constructor does. */
	@Query("""
			select case when count(a) > 0 then true else false end
			from Account a
			where a.user.id = :ownerId and lower(a.name) = lower(:name)
			""")
	boolean existsByOwnerAndName(@Param("ownerId") UUID ownerId, @Param("name") String name);
}
