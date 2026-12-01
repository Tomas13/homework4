package com.example.homework4;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest extends PostgresTestContainer {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void loginPageIsPublic() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"email\"")))
                .andExpect(content().string(containsString("name=\"password\"")));
    }

    @Test
    void formLoginWithValidEmailAndPasswordSucceeds() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email")
                        .user("user@example.com").password("password"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(authenticated().withUsername("user@example.com")
                        .withAuthorities(AuthorityUtils.createAuthorityList("VIEW_INFO")));
    }

    @Test
    void formLoginAsAdminHasViewAdminPermission() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email")
                        .user("admin@example.com").password("admin"))
                .andExpect(authenticated().withUsername("admin@example.com")
                        .withAuthorities(AuthorityUtils.createAuthorityList("VIEW_ADMIN")));
    }

    @Test
    void formLoginAsSuperadminHasBothPermissions() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email")
                        .user("superadmin@example.com").password("superadmin"))
                .andExpect(authenticated().withUsername("superadmin@example.com")
                        .withAuthorities(AuthorityUtils.createAuthorityList("VIEW_ADMIN", "VIEW_INFO")));
    }

    /** End-to-end access matrix against the real database users. */
    @ParameterizedTest(name = "{0} GET {2} -> {3}")
    @CsvSource({
            "user@example.com,       password,   /info,  200",
            "user@example.com,       password,   /admin, 403",
            "admin@example.com,      admin,      /info,  403",
            "admin@example.com,      admin,      /admin, 200",
            "superadmin@example.com, superadmin, /info,  200",
            "superadmin@example.com, superadmin, /admin, 200",
            "user@example.com,       password,   /,      200",
            "admin@example.com,      admin,      /,      200",
    })
    void accessMatrix(String email, String password, String path, int expectedStatus) throws Exception {
        mockMvc.perform(get(path).with(httpBasic(email, password)))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void formLoginWithWrongPasswordFails() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email")
                        .user("user@example.com").password("wrong"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    @Test
    void formLoginWithUnknownEmailFails() throws Exception {
        mockMvc.perform(formLogin("/login").userParameter("email")
                        .user("nobody@example.com").password("password"))
                .andExpect(redirectedUrl("/login?error"))
                .andExpect(unauthenticated());
    }

    @Test
    void logoutRedirectsToLoginPage() throws Exception {
        mockMvc.perform(logout())
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));
    }
}
