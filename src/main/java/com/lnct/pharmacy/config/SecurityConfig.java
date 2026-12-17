package com.lnct.pharmacy.config;

import com.lnct.pharmacy.entity.Admin;
import com.lnct.pharmacy.repository.AdminRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Form login for the web UI, HTTP Basic for Postman.
 * ADMIN: everything. CASHIER: can sell and view, cannot add/edit stock or read the audit log.
 * CSRF is disabled for /api/** (stateless API calls); the HTML login/logout forms keep CSRF protection.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(c -> c.ignoringRequestMatchers("/api/**"))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/login", "/css/**", "/js/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/medicines/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/medicines/**").hasRole("ADMIN")
                .requestMatchers("/api/audit-log", "/audit").hasRole("ADMIN")
                .anyRequest().authenticated())
            .formLogin(f -> f.loginPage("/login").defaultSuccessUrl("/", true).permitAll())
            .logout(l -> l.logoutSuccessUrl("/login?logout"))
            .httpBasic(Customizer.withDefaults());
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    public UserDetailsService userDetailsService(AdminRepository repo) {
        return username -> {
            Admin a = repo.findByUsername(username)
                    .orElseThrow(() -> new UsernameNotFoundException("No user " + username));
            return User.withUsername(a.getUsername()).password(a.getPassword()).roles(a.getRole()).build();
        };
    }
}
