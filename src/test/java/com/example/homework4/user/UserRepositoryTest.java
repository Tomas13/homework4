package com.example.homework4.user;

import com.example.homework4.PostgresTestContainer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.EnumSet;
import java.util.Set;

import static com.example.homework4.user.Permission.VIEW_ADMIN;
import static com.example.homework4.user.Permission.VIEW_INFO;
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
    void threeDemoUsersHaveDifferentPermissionCombinations() {
        assertThat(permissionsOf("user@example.com")).containsExactly(VIEW_INFO);
        assertThat(permissionsOf("admin@example.com")).containsExactly(VIEW_ADMIN);
        assertThat(permissionsOf("superadmin@example.com")).containsExactlyInAnyOrder(VIEW_INFO, VIEW_ADMIN);
    }

    @Test
    void passwordsAreStoredAsBcryptHashes() {
        UserAccount user = userRepository.findByEmailIgnoreCase("user@example.com").orElseThrow();

        assertThat(user.getPassword()).startsWith("$2").isNotEqualTo("password");
        assertThat(passwordEncoder.matches("password", user.getPassword())).isTrue();
    }

    @Test
    void samePasswordIsStoredWithDifferentSaltAndHash() {
        UserAccount first = saveIfMissing("salt.one@example.com", "samePassword");
        UserAccount second = saveIfMissing("salt.two@example.com", "samePassword");

        String hash1 = first.getPassword();
        String hash2 = second.getPassword();

        // format: $2a$10$ + 22-char salt + 31-char hash = 60 chars
        assertThat(hash1).matches("^\\$2a\\$10\\$[./A-Za-z0-9]{53}$");
        assertThat(hash2).matches("^\\$2a\\$10\\$[./A-Za-z0-9]{53}$");
        // different random salts -> different stored values for the same password
        assertThat(hash1.substring(7, 29)).isNotEqualTo(hash2.substring(7, 29));
        assertThat(hash1).isNotEqualTo(hash2);
        // both still verify against the original password, and not against a wrong one
        assertThat(passwordEncoder.matches("samePassword", hash1)).isTrue();
        assertThat(passwordEncoder.matches("samePassword", hash2)).isTrue();
        assertThat(passwordEncoder.matches("wrongPassword", hash1)).isFalse();
    }

    @Test
    void emailLookupIsCaseInsensitive() {
        assertThat(userRepository.findByEmailIgnoreCase("USER@Example.COM")).isPresent();
    }

    @Test
    void newUserWithoutPermissionsCanLogIn() throws Exception {
        String email = "new.user@example.com";
        saveIfMissing(email, "secret");

        mockMvc.perform(formLogin("/login").userParameter("email").user(email).password("secret"))
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated().withUsername(email));
    }

    @Test
    void disabledUserCannotLogIn() throws Exception {
        String email = "disabled@example.com";
        if (!userRepository.existsByEmailIgnoreCase(email)) {
            UserAccount account = new UserAccount(email, passwordEncoder.encode("secret"), EnumSet.of(VIEW_INFO));
            account.setEnabled(false);
            userRepository.save(account);
        }

        mockMvc.perform(formLogin("/login").userParameter("email").user(email).password("secret"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    private Set<Permission> permissionsOf(String email) {
        return userRepository.findByEmailIgnoreCase(email).orElseThrow().getPermissions();
    }

    private UserAccount saveIfMissing(String email, String rawPassword) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() ->
                userRepository.save(new UserAccount(email, passwordEncoder.encode(rawPassword),
                        EnumSet.noneOf(Permission.class))));
    }
}
