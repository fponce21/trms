package com.francisco.trms.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.UUID;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import com.francisco.trms.dtos.ReimbursementResponse;
import com.francisco.trms.models.ReimbursementRequest;
import com.francisco.trms.models.ReimbursementStatus;
import com.francisco.trms.models.Users;

import jakarta.persistence.EntityManager;

/**
 * Runs against the real Postgres (with the Flyway schema), not an in-memory fake, so it
 * tests the actual SQL. Each test runs in a transaction that is rolled back afterwards.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReimbursementRepositoryTest {

    @Autowired
    private ReimbursementRepository repository;

    @Autowired
    private EntityManager entityManager;

    private String aliceName;
    private String bobName;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        aliceName = "alice_" + suffix;
        bobName = "bob_" + suffix;
        Users alice = user(aliceName);
        Users bob = user(bobName);
        for (int i = 0; i < 5; i++) {
            request(alice, "alice item " + i);
        }
        request(bob, "bob item");
        entityManager.flush();
        entityManager.clear(); // start each test with nothing cached, like a fresh HTTP request
    }

    @Test
    void findByUserUsername_returnsOnlyThatUsersRequests() {
        Page<ReimbursementRequest> page = repository.findByUserUsername(aliceName, PageRequest.of(0, 20));

        assertEquals(5, page.getTotalElements());
        assertTrue(page.getContent().stream().allMatch(r -> r.getUser().getUsername().equals(aliceName)));
    }

    @Test
    void loadingAPageWithUsernames_doesNotRunOneQueryPerRow() {
        Statistics stats = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        stats.clear();

        // Map to the API response, which reads each row's user.username.
        var rows = repository.findByUserUsername(aliceName, PageRequest.of(0, 20)).map(ReimbursementResponse::from);

        assertEquals(5, rows.getNumberOfElements());
        // 1 query for the rows (users joined in), maybe 1 count query. Never 1 + 5.
        assertTrue(stats.getPrepareStatementCount() <= 2,
                "expected at most 2 SQL statements but was " + stats.getPrepareStatementCount());
    }

    private Users user(String username) {
        Users u = new Users();
        u.setUsername(username);
        u.setEmail(username + "@example.test");
        u.setPassword("$2a$10$abcdefghijklmnopqrstuuabcdefghijklmnopqrstuvwxyzABCD"); // 60-char placeholder
        u.setRole("EMPLOYEE");
        entityManager.persist(u);
        return u;
    }

    private void request(Users owner, String description) {
        ReimbursementRequest r = new ReimbursementRequest();
        r.setUser(owner);
        r.setAmount(new BigDecimal("10.00"));
        r.setDescription(description);
        r.setStatus(ReimbursementStatus.PENDING);
        entityManager.persist(r);
    }
}
