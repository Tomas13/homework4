package com.example.homework4.controller;

import com.example.homework4.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InfoController.class)
@Import(SecurityConfig.class)
class InfoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(username = "user@example.com")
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
    @WithMockUser(username = "user@example.com")
    void infoReturnsRandomNumberInRange() throws Exception {
        mockMvc.perform(get("/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.randomNumber",
                        allOf(greaterThanOrEqualTo(1), lessThanOrEqualTo(100))));
    }

    @Test
    void infoChallengesAnonymousApiClientWithHttpBasic() throws Exception {
        mockMvc.perform(get("/info"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", containsString("Basic")));
    }

    @Test
    void infoRedirectsAnonymousBrowserToLogin() throws Exception {
        mockMvc.perform(get("/info").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void infoAcceptsValidEmailAndPasswordViaHttpBasic() throws Exception {
        mockMvc.perform(get("/info").with(httpBasic("user@example.com", "password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.application").value("MVC application"));
    }

    @Test
    void infoRejectsWrongPasswordViaHttpBasic() throws Exception {
        mockMvc.perform(get("/info").with(httpBasic("user@example.com", "wrong")))
                .andExpect(status().isUnauthorized());
    }
}
