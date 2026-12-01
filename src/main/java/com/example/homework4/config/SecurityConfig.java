package com.example.homework4.config;

import com.example.homework4.user.Permission;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.ExceptionMappingAuthenticationFailureHandler;

import java.time.Clock;
import java.util.Map;

import static org.springframework.security.config.Customizer.withDefaults;

/**
 * Security rules:
 * <ul>
 *   <li>Public: the login page, static CSS and GET /about.</li>
 *   <li>GET /info requires VIEW_INFO, GET /admin and /admin/** (e.g. /admin/blocked) require
 *       VIEW_ADMIN; everything else requires login.</li>
 *   <li>Users authenticate with email + password via the custom login page
 *       (login.html) or HTTP Basic; users are loaded from PostgreSQL by
 *       {@link com.example.homework4.user.DatabaseUserDetailsService}.</li>
 *   <li>Logout uses the custom confirmation page (logout.html) and POST /logout.</li>
 *   <li>Brute-force protection: see {@link com.example.homework4.security.LoginAttemptService}.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .antMatchers("/login", "/css/**").permitAll()
                        .antMatchers(HttpMethod.GET, "/about").permitAll()
                        .antMatchers(HttpMethod.GET, "/info").hasAuthority(Permission.VIEW_INFO.name())
                        .antMatchers(HttpMethod.GET, "/admin", "/admin/**").hasAuthority(Permission.VIEW_ADMIN.name())
                        // GET /logout (confirmation page) falls under this rule: anonymous users go to /login
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")                 // custom page: GET /login -> login.html
                        .loginProcessingUrl("/login")        // POST /login is handled by Spring Security
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/", true)
                        .failureHandler(loginFailureHandler()))
                .httpBasic(withDefaults())
                .logout(logout -> logout
                        .logoutUrl("/logout")                // only POST (CSRF-protected) performs the logout
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID"));
        return http.build();
    }

    /** Blocked emails go to /login?locked, all other failures to /login?error. */
    private AuthenticationFailureHandler loginFailureHandler() {
        ExceptionMappingAuthenticationFailureHandler handler = new ExceptionMappingAuthenticationFailureHandler();
        handler.setDefaultFailureUrl("/login?error");
        handler.setExceptionMappings(Map.of(LockedException.class.getName(), "/login?locked"));
        return handler;
    }

    /** Time source for the brute-force block (replaceable in tests). */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /** BCrypt cost factor: 2^10 hashing rounds. */
    static final int BCRYPT_STRENGTH = 10;

    /**
     * Passwords are salted and hashed with BCrypt: every encode() generates a
     * fresh random 16-byte salt, which is stored inside the resulting hash
     * string ($2a$&lt;cost&gt;$&lt;22-char salt&gt;&lt;31-char hash&gt;), so the same
     * password never produces the same stored value twice.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }
}
