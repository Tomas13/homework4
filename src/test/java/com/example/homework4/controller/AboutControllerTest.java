package com.example.homework4.controller;

import com.example.homework4.config.SecurityConfig;
import com.example.homework4.security.LoginAttemptService;
import com.example.homework4.user.DatabaseUserDetailsService;
import com.example.homework4.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AboutController.class)
@Import({SecurityConfig.class, DatabaseUserDetailsService.class, LoginAttemptService.class})
class AboutControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserRepository userRepository;

    @Test
    void aboutIsAccessibleWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/about"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.name").value("homework4"))
                .andExpect(jsonPath("$.description").exists())
                .andExpect(jsonPath("$.publicEndpoints", hasItem("GET /about")));
    }

    @Test
    void aboutIsAccessibleFromBrowserWithoutRedirectToLogin() throws Exception {
        mockMvc.perform(get("/about").accept(MediaType.TEXT_HTML, MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "user@example.com")
    void aboutIsAlsoAccessibleWhenAuthenticated() throws Exception {
        mockMvc.perform(get("/about"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("homework4"));
    }

    @Test
    void aboutWithWrongBasicCredentialsIsRejected() throws Exception {
        // Public endpoint, but bad Basic credentials are still rejected by the Basic filter
        mockMvc.perform(get("/about").with(httpBasic("user@example.com", "wrong")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void onlyGetIsPublic() throws Exception {
        mockMvc.perform(post("/about"))
                .andExpect(status().isForbidden()); // no CSRF token / not authenticated
    }

    @Test
    void otherEndpointsStillRequireAuthentication() throws Exception {
        mockMvc.perform(get("/info"))
                .andExpect(status().isUnauthorized());
    }
}
