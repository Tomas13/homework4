package com.example.homework4;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class LoginLogoutPagesTest extends PostgresTestContainer {

    @Autowired
    private MockMvc mockMvc;

    // --- login page ---

    @Test
    void customLoginPageIsRendered() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"))
                .andExpect(content().string(containsString("id=\"login-form\"")))
                .andExpect(content().string(containsString("action=\"/login\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(content().string(containsString("/css/auth.css")))
                .andExpect(content().string(not(containsString("id=\"login-error\""))))
                .andExpect(content().string(not(containsString("id=\"logout-message\""))));
    }

    @Test
    void loginPageShowsErrorAfterFailedLogin() throws Exception {
        mockMvc.perform(get("/login").param("error", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Invalid email or password.")));
    }

    @Test
    void loginPageShowsMessageAfterLogout() throws Exception {
        mockMvc.perform(get("/login").param("logout", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("You have been logged out.")));
    }

    @Test
    void stylesheetIsPublic() throws Exception {
        mockMvc.perform(get("/css/auth.css"))
                .andExpect(status().isOk());
    }

    @Test
    void loginWithoutCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/login").param("email", "user@example.com").param("password", "password"))
                .andExpect(status().isForbidden());
    }

    // --- logout page ---

    @Test
    void logoutPageRequiresLogin() throws Exception {
        mockMvc.perform(get("/logout").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void logoutPageShowsConfirmationForLoggedInUser() throws Exception {
        mockMvc.perform(get("/logout").with(user("user@example.com")))
                .andExpect(status().isOk())
                .andExpect(view().name("logout"))
                .andExpect(content().string(containsString("user@example.com")))
                .andExpect(content().string(containsString("id=\"logout-form\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void getLogoutDoesNotLogOut() throws Exception {
        mockMvc.perform(get("/logout").with(user("user@example.com")))
                .andExpect(authenticated());
    }

    @Test
    void logoutWithoutCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/logout").with(user("user@example.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void postLogoutFromBrowserLogsOutAndRedirectsToLoginPage() throws Exception {
        mockMvc.perform(post("/logout").accept(MediaType.TEXT_HTML)
                        .with(user("user@example.com")).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"))
                .andExpect(unauthenticated())
                .andExpect(cookie().maxAge("JSESSIONID", 0));
    }

    @Test
    void postLogoutFromApiClientReturnsNoContent() throws Exception {
        // Non-HTML clients (HTTP Basic / REST) get 204 instead of a redirect
        mockMvc.perform(post("/logout").accept(MediaType.APPLICATION_JSON)
                        .with(user("user@example.com")).with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(unauthenticated());
    }

    @Test
    void homePageLinksToLogoutPage() throws Exception {
        mockMvc.perform(get("/").with(user("user@example.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/logout\"")));
    }

    // --- full browser-like flow with a real session ---

    @Test
    void fullLoginLogoutFlow() throws Exception {
        MvcResult login = mockMvc.perform(formLogin("/login").userParameter("email")
                        .user("superadmin@example.com").password("superadmin"))
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated().withUsername("superadmin@example.com"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

        mockMvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("superadmin@example.com")));

        mockMvc.perform(get("/logout").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("logout"));

        mockMvc.perform(post("/logout").session(session).accept(MediaType.TEXT_HTML).with(csrf()))
                .andExpect(redirectedUrl("/login?logout"));

        assertThat(session.isInvalid()).isTrue();
        mockMvc.perform(get("/").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }
}
