package com.example.homework4.controller;

import com.example.homework4.config.SecurityConfig;
import com.example.homework4.security.LoginAttemptService;
import com.example.homework4.user.DatabaseUserDetailsService;
import com.example.homework4.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminController.class)
@Import({SecurityConfig.class, DatabaseUserDetailsService.class, LoginAttemptService.class})
class AdminBlockedEndpointTest {

    // Emails not used by other tests: blocks live in a shared (cached) Spring context
    private static final String BLOCKED_USER = "locked.user@example.com";
    private static final String BLOCKED_UNKNOWN = "ghost@example.com";
    private static final String ALMOST = "almost@example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private LoginAttemptService loginAttemptService;

    @MockBean
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        TestUsers.stub(userRepository, passwordEncoder);
        when(userRepository.existsByEmailIgnoreCase(BLOCKED_USER)).thenReturn(true);
        clearBlocks();
    }

    @AfterEach
    void clearBlocks() {
        loginAttemptService.reset(BLOCKED_USER);
        loginAttemptService.reset(BLOCKED_UNKNOWN);
        loginAttemptService.reset(ALMOST);
    }

    @Test
    @WithMockUser(username = "admin@example.com", authorities = "VIEW_ADMIN")
    void showsEmptyListWhenNobodyIsBlocked() throws Exception {
        mockMvc.perform(get("/admin/blocked"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.maxAttempts").value(3))
                .andExpect(jsonPath("$.blockDurationMinutes").value(5))
                .andExpect(jsonPath("$.blockedCount").value(0))
                .andExpect(jsonPath("$.blocked").isEmpty());
    }

    @Test
    @WithMockUser(username = "admin@example.com", authorities = "VIEW_ADMIN")
    void showsBlockedEmailsWithDetails() throws Exception {
        failThreeTimes(BLOCKED_USER);
        failThreeTimes(BLOCKED_UNKNOWN);
        loginAttemptService.loginFailed(ALMOST); // 1 failure: not blocked

        mockMvc.perform(get("/admin/blocked"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blockedCount").value(2))
                .andExpect(jsonPath("$.blocked[0].email").value(BLOCKED_USER))
                .andExpect(jsonPath("$.blocked[0].existingUser").value(true))
                .andExpect(jsonPath("$.blocked[0].failedAttempts").value(3))
                .andExpect(jsonPath("$.blocked[0].blockedUntil").exists())
                .andExpect(jsonPath("$.blocked[0].remainingSeconds", allOf(greaterThan(0), lessThanOrEqualTo(300))))
                .andExpect(jsonPath("$.blocked[1].email").value(BLOCKED_UNKNOWN))
                .andExpect(jsonPath("$.blocked[1].existingUser").value(false));
    }

    @Test
    void realAdminCredentialsCanView() throws Exception {
        mockMvc.perform(get("/admin/blocked").with(httpBasic("superadmin@example.com", "superadmin")))
                .andExpect(status().isOk());
    }

    @Test
    void userWithoutViewAdminIsForbidden() throws Exception {
        mockMvc.perform(get("/admin/blocked").with(httpBasic("user@example.com", "password")))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        mockMvc.perform(get("/admin/blocked"))
                .andExpect(status().isUnauthorized());
    }

    private void failThreeTimes(String email) {
        for (int i = 0; i < 3; i++) {
            loginAttemptService.loginFailed(email);
        }
    }
}
