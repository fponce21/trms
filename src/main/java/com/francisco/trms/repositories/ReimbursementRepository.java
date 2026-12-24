package com.francisco.trms.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.francisco.trms.models.ReimbursementRequest;

/**
 * @EntityGraph(attributePaths = "user") makes Hibernate load each request's user in the
 * SAME query (a join). Without it, showing 20 rows with usernames would run 1 query for the
 * rows plus 1 per row for its user: the "N+1 queries" problem.
 */
@Repository
public interface ReimbursementRepository extends JpaRepository<ReimbursementRequest, Long> {

    /** One employee's requests. Spring builds the WHERE from the method name: user.username = ? */
    @EntityGraph(attributePaths = "user")
    Page<ReimbursementRequest> findByUserUsername(String username, Pageable pageable);

    /** Everyone's requests (managers). */
    @Override
    @EntityGraph(attributePaths = "user")
    Page<ReimbursementRequest> findAll(Pageable pageable);
}
