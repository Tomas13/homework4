package com.example.homework4.user;

import com.example.homework4.PostgresTestContainer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

@SpringBootTest
@AutoConfigureMockMvc
class UserRepositoryTest extends PostgresTestContainer {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void demoUsersAreStoredInDatabase() {
        UserAccount user = userRepository.findByEmailIgnoreCase("user@example.com").orElseThrow();
        UserAccount admin = userRepository.findByEmailIgnoreCase("admin@example.com").orElseThrow();

        assertThat(user.getRoles()).containsExactly("USER");
        assertThat(admin.getRoles()).containsExactlyInAnyOrder("USER", "ADMIN");
        assertThat(user.isEnabled()).isTrue();
    }

    @Test
    void passwordsAreStoredAsBcryptHashes() {
        UserAccount user = userRepository.findByEmailIgnoreCase("user@example.com").orElseThrow();

        assertThat(user.getPassword()).startsWith("$2").isNotEqualTo("password");
        assertThat(passwordEncoder.matches("password", user.getPassword())).isTrue();
    }

    @Test
    void emailLookupIsCaseInsensitive() {
        assertThat(userRepository.findByEmailIgnoreCase("USER@Example.COM")).isPresent();
    }

    @Test
    void newUserSavedToDatabaseCanLogIn() throws Exception {
        String email = "new.user@example.com";
        if (!userRepository.existsByEmailIgnoreCase(email)) {
            userRepository.save(new UserAccount(email, passwordEncoder.encode("secret"), Set.of("USER")));
        }

        mockMvc.perform(formLogin("/login").userParameter("email").user(email).password("secret"))
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated().withUsername(email));
    }

    @Test
    void disabledUserCannotLogIn() throws Exception {
        String email = "disabled@example.com";
        if (!userRepository.existsByEmailIgnoreCase(email)) {
            UserAccount account = new UserAccount(email, passwordEncoder.encode("secret"), Set.of("USER"));
            account.setEnabled(false);
            userRepository.save(account);
        }

        mockMvc.perform(formLogin("/login").userParameter("email").user(email).password("secret"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }
}
