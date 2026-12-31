package edu.lastavengers.resume;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.springframework.security.crypto.password.PasswordEncoder;

@Entity
@Table(name = "users")
public class UserAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    boolean verified() {
        return emailVerified;
    }

    void verifyAndSetPassword(String password, PasswordEncoder encoder) {
        passwordHash = encoder.encode(password);
        emailVerified = true;
    }

    protected UserAccount() {
        // Hibernate uses this constructor when reading a row.
    }

    public UserAccount(String email, CharSequence password, PasswordEncoder encoder) {
        this.email = email.strip();
        this.passwordHash = encoder.encode(password);
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    String passwordHash() {
        return passwordHash;
    }

    public boolean matchesPassword(CharSequence password, PasswordEncoder encoder) {
        return encoder.matches(password, passwordHash);
    }
}
