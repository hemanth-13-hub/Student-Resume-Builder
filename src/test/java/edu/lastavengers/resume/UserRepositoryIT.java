package edu.lastavengers.resume;

import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("postgres")
@Transactional
class UserRepositoryIT {
    @Autowired
    private UserRepository users;

    @Autowired
    private EntityManager entityManager;

    private final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    @Test
    void readsAccountFromPostgresAndChecksPassword() {
        String email = UUID.randomUUID() + "@example.org";
        String password = UUID.randomUUID().toString();
        UserAccount saved = users.saveAndFlush(new UserAccount(email, password, encoder));
        entityManager.clear(); // Force the next query to read from PostgreSQL.

        UserAccount found = users.findByEmailIgnoreCase(email.toUpperCase()).orElseThrow();
        assertNotNull(found.getId());
        assertEquals(saved.getId(), found.getId());
        assertEquals(email, found.getEmail());
        assertTrue(found.matchesPassword(password, encoder));
        assertFalse(found.matchesPassword("wrong", encoder));
    }

    @Test
    void rejectsDuplicateEmailRegardlessOfCase() {
        String email = UUID.randomUUID() + "@example.org";
        users.saveAndFlush(new UserAccount(email, "first", encoder));
        UserAccount duplicate = new UserAccount(email.toUpperCase(), "second", encoder);
        assertThrows(DataIntegrityViolationException.class, () -> users.saveAndFlush(duplicate));
    }
}
