package edu.lastavengers.resume;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class WebSecurity {
    @org.springframework.beans.factory.annotation.Value("${resume.mail-enabled:false}")
    private boolean mailEnabled;

    @Bean
    org.springframework.security.core.session.SessionRegistry sessionRegistry() {
        return new org.springframework.security.core.session.SessionRegistryImpl();
    }

    @Bean
    org.springframework.security.web.session.HttpSessionEventPublisher sessionEvents() {
        return new org.springframework.security.web.session.HttpSessionEventPublisher();
    }

    @Bean
    @Profile("postgres")
    PasswordEncoder passwordEncoder(org.springframework.core.env.Environment env) {
        var encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        return env.matchesProfiles("production") ? ProductionSettings.protect(encoder) : encoder;
    }

    @Bean
    @Profile("postgres")
    UserDetailsService students(UserRepository users) {
        return email -> {
            UserAccount account = users.findByEmailIgnoreCase(email.strip())
                .orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
            return User.withUsername(account.getEmail())
                .password(account.passwordHash())
                .disabled(mailEnabled && !account.verified())
                .roles("STUDENT")
                .build();
        };
    }

    @Bean
    SecurityFilterChain pages(HttpSecurity http) throws Exception {
        return http.addFilterBefore(new AccountRequestLimit(java.time.Clock.systemUTC()),
                org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(access -> access
                .requestMatchers("/", "/style.css", "/error").permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/stage/**").permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/gallery", "/ready").permitAll()
                .requestMatchers("/register", "/account/**").anonymous()
                .anyRequest().authenticated())
            // Always return to the gallery, even after a protected page triggered login.
            .formLogin(login -> login.loginPage("/login").defaultSuccessUrl("/", true).permitAll())
            .sessionManagement(sessions -> sessions.maximumSessions(-1).sessionRegistry(sessionRegistry()))
            .logout(logout -> logout.logoutSuccessUrl("/"))
            .build();
    }
}
