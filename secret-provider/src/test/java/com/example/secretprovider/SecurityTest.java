package com.example.secretprovider;

import com.example.secretprovider.secret.SecretService;
import com.example.secretprovider.user.Permission;
import com.example.secretprovider.user.UserAccount;
import com.example.secretprovider.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Sender and recipient must be logged in and have the STANDARD permission. */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityTest extends PostgresTestContainer {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SecretService secretService;

    @Autowired
    private UserRepository userRepository;

    // --- demo users in the database ---

    @Test
    void demoUsersHaveExpectedPermissionsAndHashedPasswords() {
        UserAccount alice = userRepository.findByEmailIgnoreCase("alice@example.com").orElseThrow();
        UserAccount bob = userRepository.findByEmailIgnoreCase("bob@example.com").orElseThrow();
        UserAccount guest = userRepository.findByEmailIgnoreCase("guest@example.com").orElseThrow();

        assertThat(alice.getPermissions()).containsExactly(Permission.STANDARD);
        assertThat(bob.getPermissions()).containsExactly(Permission.STANDARD);
        assertThat(guest.getPermissions()).isEmpty();
        assertThat(alice.getPassword()).startsWith("$2a$10$");
    }

    // --- anonymous users ---

    @Test
    void anonymousCannotOpenTheForm() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void anonymousCannotCreateSecrets() throws Exception {
        int before = secretService.count();

        mockMvc.perform(post("/secrets").with(csrf()).param("secret", "x"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        assertThat(secretService.count()).isEqualTo(before);
    }

    @Test
    void anonymousCannotOpenOrRevealALink() throws Exception {
        String id = secretService.store("for authorized eyes only");

        mockMvc.perform(get("/s/" + id))
                .andExpect(redirectedUrlPattern("**/login"));
        mockMvc.perform(post("/s/" + id).with(csrf()))
                .andExpect(redirectedUrlPattern("**/login"));

        assertThat(secretService.exists(id)).isTrue(); // not consumed
    }

    @Test
    void loginPageAndCssArePublic() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"email\"")))
                .andExpect(content().string(containsString("name=\"password\"")));
        mockMvc.perform(get("/css/style.css")).andExpect(status().isOk());
    }

    // --- logged in, but without STANDARD ---

    @Test
    void userWithoutStandardCannotCreateSecrets() throws Exception {
        mockMvc.perform(get("/").with(user("guest@example.com")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/secrets").with(user("guest@example.com")).with(csrf()).param("secret", "x"))
                .andExpect(status().isForbidden());
    }

    @Test
    void userWithoutStandardCannotRevealASecret() throws Exception {
        String id = secretService.store("not for guests");

        mockMvc.perform(get("/s/" + id).with(user("guest@example.com")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/s/" + id).with(user("guest@example.com")).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(secretService.exists(id)).isTrue(); // not consumed
    }

    @Test
    void forbiddenErrorPageIsRenderedAndExplainsTheMissingPermission() throws Exception {
        // what the servlet container does after a 403: an internal dispatch to /error
        mockMvc.perform(get("/error").with(user("guest@example.com")).accept(MediaType.TEXT_HTML)
                        .requestAttr("javax.servlet.error.status_code", 403)
                        .requestAttr("javax.servlet.error.request_uri", "/"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Access denied")))
                .andExpect(content().string(containsString("<strong>STANDARD</strong> permission")))
                .andExpect(content().string(containsString("guest@example.com")));
    }

    @Test
    void userWithoutStandardCanStillLogOut() throws Exception {
        mockMvc.perform(get("/logout").with(user("guest@example.com")))
                .andExpect(status().isOk())
                .andExpect(view().name("logout"));
    }

    @Test
    void realGuestLoginIsForbiddenFromSecrets() throws Exception {
        MockHttpSession session = loginAs("guest@example.com", "guest");

        mockMvc.perform(get("/").session(session))
                .andExpect(status().isForbidden());
    }

    // --- login / logout ---

    @Test
    void loginWithRealCredentialsGivesStandardAuthority() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email").user("alice@example.com").password("alice"))
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated().withUsername("alice@example.com")
                        .withAuthorities(AuthorityUtils.createAuthorityList("STANDARD")));
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email").user("alice@example.com").password("nope"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    @Test
    void recipientIsSentBackToTheLinkAfterLogin() throws Exception {
        String id = secretService.store("hi bob");

        // bob opens the link while logged out -> login page
        MvcResult opened = mockMvc.perform(get("/s/" + id))
                .andExpect(redirectedUrlPattern("**/login"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) opened.getRequest().getSession();

        // after logging in he lands on the link again, and can reveal the secret
        mockMvc.perform(post("/login").session(session).with(csrf())
                        .param("email", "bob@example.com").param("password", "bob"))
                .andExpect(redirectedUrl("http://localhost/s/" + id));
        mockMvc.perform(get("/s/" + id).session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("confirm"));
        mockMvc.perform(post("/s/" + id).session(session).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hi bob")));
    }

    @Test
    void endToEndAliceSendsBobReceives() throws Exception {
        MockHttpSession alice = loginAs("alice@example.com", "alice");
        MvcResult created = mockMvc.perform(post("/secrets").session(alice).with(csrf())
                        .param("secret", "the vault code is 4242"))
                .andExpect(redirectedUrl("/created"))
                .andReturn();
        String path = ((String) created.getFlashMap().get("link")).substring("http://localhost".length());

        MockHttpSession bob = loginAs("bob@example.com", "bob");
        mockMvc.perform(post(path).session(bob).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("the vault code is 4242")))
                .andExpect(content().string(containsString("bob@example.com")));

        mockMvc.perform(post(path).session(alice).with(csrf()))
                .andExpect(status().isNotFound()); // even the sender can't read it again
    }

    @Test
    void logoutRedirectsToLoginPage() throws Exception {
        MockHttpSession session = loginAs("alice@example.com", "alice");

        mockMvc.perform(post("/logout").session(session).with(csrf()))
                .andExpect(redirectedUrl("/login?logout"));
        assertThat(session.isInvalid()).isTrue();
    }

    private MockHttpSession loginAs(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(formLogin("/login").userParameter("email").user(email).password(password))
                .andExpect(authenticated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
