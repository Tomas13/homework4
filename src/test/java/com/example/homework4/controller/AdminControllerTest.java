package com.example.homework4.controller;

import com.example.homework4.config.SecurityConfig;
import com.example.homework4.security.LoginAttemptService;
import com.example.homework4.user.DatabaseUserDetailsService;
import com.example.homework4.user.UserRepository;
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

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminController.class)
@Import({SecurityConfig.class, DatabaseUserDetailsService.class, LoginAttemptService.class})
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private UserRepository userRepository;

    @BeforeEach
    void stubUsers() {
        TestUsers.stub(userRepository, passwordEncoder);
    }

    @Test
    @WithMockUser(username = "admin@example.com", authorities = "VIEW_ADMIN")
    void adminListsUsersWithTheirPermissions() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.admin").value("admin@example.com"))
                .andExpect(jsonPath("$.userCount").value(3))
                .andExpect(jsonPath("$.users[*].email", containsInAnyOrder(
                        "user@example.com", "admin@example.com", "superadmin@example.com")))
                .andExpect(jsonPath("$.users[2].permissions", containsInAnyOrder("VIEW_INFO", "VIEW_ADMIN")));
    }

    @Test
    @WithMockUser(username = "admin@example.com", authorities = "VIEW_ADMIN")
    void adminResponseNeverContainsPasswordHashes() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users[0].password").doesNotExist())
                .andExpect(content().string(not(containsString("$2a$"))));
    }

    // --- permission checks with real credentials ---

    @Test
    void adminWithViewAdminCanAccess() throws Exception {
        mockMvc.perform(get("/admin").with(httpBasic("admin@example.com", "admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin").value("admin@example.com"));
    }

    @Test
    void superadminWithBothPermissionsCanAccess() throws Exception {
        mockMvc.perform(get("/admin").with(httpBasic("superadmin@example.com", "superadmin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.admin").value("superadmin@example.com"));
    }

    @Test
    void userWithoutViewAdminIsForbidden() throws Exception {
        mockMvc.perform(get("/admin").with(httpBasic("user@example.com", "password")))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "someone@example.com", authorities = "VIEW_INFO")
    void viewInfoAloneIsNotEnough() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isForbidden());
    }

    // --- authentication checks ---

    @Test
    void anonymousApiClientIsUnauthorized() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anonymousBrowserIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/admin").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }
}
