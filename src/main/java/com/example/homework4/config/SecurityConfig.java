package com.example.homework4.config;

import com.example.homework4.user.Permission;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import static org.springframework.security.config.Customizer.withDefaults;

/**
 * Every resource requires authentication, except the login page and
 * GET /about, which are public. GET /info requires the VIEW_INFO permission
 * and GET /admin requires the VIEW_ADMIN permission.
 * Users authenticate with their
 * email address (used as the username) and password, either via the
 * custom login form at /login or via HTTP Basic. Users are loaded from
 * PostgreSQL by {@link com.example.homework4.user.DatabaseUserDetailsService}.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .antMatchers("/login").permitAll()
                        .antMatchers(HttpMethod.GET, "/about").permitAll()
                        .antMatchers(HttpMethod.GET, "/info").hasAuthority(Permission.VIEW_INFO.name())
                        .antMatchers(HttpMethod.GET, "/admin").hasAuthority(Permission.VIEW_ADMIN.name())
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/", true)
                        .permitAll())
                .httpBasic(withDefaults())
                .logout(logout -> logout
                        .logoutSuccessUrl("/login?logout")
                        .permitAll());
        return http.build();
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
