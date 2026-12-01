package com.example.secretprovider.config;

import com.example.secretprovider.user.Permission;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Both the sender and the recipient of a secret must be logged in and have
 * the STANDARD permission:
 * <ul>
 *   <li>Public: the login page, CSS and the error page.</li>
 *   <li>GET /logout (confirmation page): any logged-in user, so users without
 *       STANDARD can still log out.</li>
 *   <li>Everything else (creating, opening and revealing secrets): STANDARD.
 *       Logged-in users without it get a 403 page.</li>
 * </ul>
 * A recipient who opens a link while logged out is sent to the login page and,
 * after logging in, back to that link (saved request).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // /error must be reachable, otherwise the 403/404 error pages are denied too
                        .antMatchers("/login", "/css/**", "/error").permitAll()
                        .antMatchers("/logout").authenticated()
                        .anyRequest().hasAuthority(Permission.STANDARD.name()))
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/")          // not "always": a saved one-time link wins
                        .failureUrl("/login?error"))
                .logout(logout -> logout
                        .logoutUrl("/logout")            // only POST (CSRF-protected) logs out
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID"));
        return http.build();
    }

    /** BCrypt: salted, slow hashing of user passwords. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }
}
