package com.example.homework4;

import com.example.homework4.security.LoginAttemptService;
import com.example.homework4.security.MutableClock;
import com.example.homework4.user.Permission;
import com.example.homework4.user.UserAccount;
import com.example.homework4.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end brute-force protection through the real login flow and database. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BruteForceProtectionTest.TestClockConfig.class)
class BruteForceProtectionTest extends PostgresTestContainer {

    private static final String EMAIL = "bruteforce@example.com";
    private static final String PASSWORD = "correct-horse";
    private static final String UNKNOWN = "does-not-exist@example.com";

    @TestConfiguration
    static class TestClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.parse("2026-12-02T10:00:00Z"));
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MutableClock clock;

    @Autowired
    private LoginAttemptService loginAttemptService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        if (!userRepository.existsByEmailIgnoreCase(EMAIL)) {
            userRepository.save(new UserAccount(EMAIL, passwordEncoder.encode(PASSWORD), EnumSet.of(Permission.VIEW_INFO)));
        }
        loginAttemptService.reset(EMAIL);
        loginAttemptService.reset(UNKNOWN);
    }

    @Test
    void firstTwoFailuresShowNormalError() throws Exception {
        login(EMAIL, "wrong").andExpect(redirectedUrl("/login?error"));
        login(EMAIL, "wrong").andExpect(redirectedUrl("/login?error"));

        login(EMAIL, PASSWORD)
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated().withUsername(EMAIL));
    }

    @Test
    void threeFailuresBlockEvenTheCorrectPassword() throws Exception {
        failThreeTimes(EMAIL);

        login(EMAIL, PASSWORD)
                .andExpect(redirectedUrl("/login?locked"))
                .andExpect(unauthenticated());
    }

    @Test
    void loginPageExplainsTheBlock() throws Exception {
        mockMvc.perform(get("/login").param("locked", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Too many failed login attempts")))
                .andExpect(content().string(containsString("5</span> minutes")));
    }

    @Test
    void blockAlsoAppliesToHttpBasic() throws Exception {
        failThreeTimes(EMAIL);

        mockMvc.perform(get("/info").with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void httpBasicFailuresAlsoCount() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(get("/info").with(httpBasic(EMAIL, "wrong")))
                    .andExpect(status().isUnauthorized());
        }

        login(EMAIL, PASSWORD).andExpect(redirectedUrl("/login?locked"));
    }

    @Test
    void blockIsLiftedAfterFiveMinutes() throws Exception {
        failThreeTimes(EMAIL);

        clock.advance(Duration.ofMinutes(4).plusSeconds(59));
        login(EMAIL, PASSWORD).andExpect(redirectedUrl("/login?locked"));

        clock.advance(Duration.ofSeconds(1));
        login(EMAIL, PASSWORD)
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated().withUsername(EMAIL));
    }

    @Test
    void successfulLoginResetsTheCounter() throws Exception {
        login(EMAIL, "wrong");
        login(EMAIL, "wrong");
        login(EMAIL, PASSWORD).andExpect(authenticated());

        login(EMAIL, "wrong");
        login(EMAIL, "wrong");
        login(EMAIL, PASSWORD).andExpect(authenticated());
    }

    @Test
    void emailCaseDoesNotBypassTheBlock() throws Exception {
        login("BruteForce@Example.com", "wrong");
        login("BRUTEFORCE@EXAMPLE.COM", "wrong");
        login(EMAIL, "wrong");

        login(EMAIL, PASSWORD).andExpect(redirectedUrl("/login?locked"));
    }

    @Test
    void otherUsersAreNotAffected() throws Exception {
        failThreeTimes(EMAIL);

        mockMvc.perform(get("/info").with(httpBasic("user@example.com", "password")))
                .andExpect(status().isOk());
    }

    @Test
    void unknownEmailIsBlockedTheSameWay() throws Exception {
        failThreeTimes(UNKNOWN);

        login(UNKNOWN, "anything").andExpect(redirectedUrl("/login?locked"));
    }

    @Test
    void blockedEmailAppearsInAdminListUntilBlockExpires() throws Exception {
        failThreeTimes(EMAIL);

        mockMvc.perform(get("/admin/blocked").with(httpBasic("superadmin@example.com", "superadmin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blocked[?(@.email == '" + EMAIL + "')].existingUser").value(true))
                .andExpect(jsonPath("$.blocked[?(@.email == '" + EMAIL + "')].remainingSeconds").value(300));

        clock.advance(Duration.ofMinutes(5));
        mockMvc.perform(get("/admin/blocked").with(httpBasic("superadmin@example.com", "superadmin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blocked[?(@.email == '" + EMAIL + "')]").isEmpty());
    }

    private void failThreeTimes(String email) throws Exception {
        for (int i = 0; i < 3; i++) {
            login(email, "wrong").andExpect(redirectedUrl("/login?error"));
        }
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(formLogin("/login").userParameter("email").user(email).password(password));
    }
}
