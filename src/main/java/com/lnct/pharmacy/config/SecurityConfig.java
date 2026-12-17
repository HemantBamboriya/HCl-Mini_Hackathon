package com.lnct.pharmacy.config;

import com.lnct.pharmacy.entity.Admin;
import com.lnct.pharmacy.repository.AdminRepository;
import com.lnct.pharmacy.security.PharmacyUserDetails;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Session-based form login for the web UI and Postman.
 * The only application role is ADMIN; every registered store owner has full access to that store.
 * CSRF protection is enabled for both browser forms and API writes.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(c -> {})
            .authorizeHttpRequests(a -> a
                .requestMatchers("/login", "/register", "/api/auth/register", "/css/**", "/js/**", "/images/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/medicines/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/medicines/**").hasRole("ADMIN")
                .requestMatchers("/api/audit-log", "/audit").hasRole("ADMIN")
                .anyRequest().authenticated())
            .exceptionHandling(e -> e.authenticationEntryPoint((request, response, exception) -> {
                String path = request.getRequestURI().substring(request.getContextPath().length());
                if (path.equals("/api") || path.startsWith("/api/")) response.sendError(401);
                else response.sendRedirect(request.getContextPath() + "/login");
            }))
            .formLogin(f -> f.loginPage("/login").defaultSuccessUrl("/", true).permitAll())
            .logout(l -> l.logoutUrl("/logout")
                    .invalidateHttpSession(true)
                    .clearAuthentication(true)
                    .deleteCookies("JSESSIONID")
                    .logoutSuccessUrl("/login?logout")
                    .permitAll())
            .headers(h -> h.cacheControl(cache -> {}))
            .httpBasic(basic -> basic.disable());
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    public UserDetailsService userDetailsService(AdminRepository repo) {
        return username -> {
            Admin a = repo.findByEmailIgnoreCase(username).or(() -> repo.findByUsername(username))
                    .orElseThrow(() -> new UsernameNotFoundException("No user " + username));
            String loginName = a.getEmail() == null || a.getEmail().isBlank() ? a.getUsername() : a.getEmail();
            return new PharmacyUserDetails(loginName, a.getPassword(),
                    User.withUsername(a.getUsername()).password(a.getPassword()).roles(a.getRole()).build().getAuthorities());
        };
    }
}
