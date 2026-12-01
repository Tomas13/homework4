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

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InfoController.class)
@Import({SecurityConfig.class, DatabaseUserDetailsService.class, LoginAttemptService.class})
class InfoControllerTest {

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
    @WithMockUser(username = "user@example.com", authorities = "VIEW_INFO")
    void infoReturnsApplicationStats() throws Exception {
        mockMvc.perform(get("/info"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.application").value("MVC application"))
                .andExpect(jsonPath("$.name").value("homework4"))
                .andExpect(jsonPath("$.javaVersion").exists())
                .andExpect(jsonPath("$.availableProcessors").isNumber())
                .andExpect(jsonPath("$.freeMemoryMb").isNumber())
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    @WithMockUser(username = "user@example.com", authorities = "VIEW_INFO")
    void infoReturnsRandomNumberInRange() throws Exception {
        mockMvc.perform(get("/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.randomNumber",
                        allOf(greaterThanOrEqualTo(1), lessThanOrEqualTo(100))));
    }

    // --- permission checks with real credentials ---

    @Test
    void userWithViewInfoCanAccess() throws Exception {
        mockMvc.perform(get("/info").with(httpBasic("user@example.com", "password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application").value("MVC application"));
    }

    @Test
    void superadminWithBothPermissionsCanAccess() throws Exception {
        mockMvc.perform(get("/info").with(httpBasic("superadmin@example.com", "superadmin")))
                .andExpect(status().isOk());
    }

    @Test
    void adminWithoutViewInfoIsForbidden() throws Exception {
        mockMvc.perform(get("/info").with(httpBasic("admin@example.com", "admin")))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "nobody@example.com", authorities = {})
    void loggedInUserWithoutPermissionsIsForbidden() throws Exception {
        mockMvc.perform(get("/info"))
                .andExpect(status().isForbidden());
    }

    // --- authentication checks ---

    @Test
    void anonymousApiClientIsChallengedWithHttpBasic() throws Exception {
        mockMvc.perform(get("/info"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("Basic")));
    }

    @Test
    void anonymousBrowserIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/info").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void wrongPasswordIsUnauthorized() throws Exception {
        mockMvc.perform(get("/info").with(httpBasic("user@example.com", "wrong")))
                .andExpect(status().isUnauthorized());
    }
}
