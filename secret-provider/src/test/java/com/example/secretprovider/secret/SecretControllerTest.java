package com.example.secretprovider.secret;

import com.example.secretprovider.PostgresTestContainer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Secret flow, as logged-in users with the STANDARD permission. */
@SpringBootTest
@AutoConfigureMockMvc
class SecretControllerTest extends PostgresTestContainer {

    private static final RequestPostProcessor SENDER = user("alice@example.com").authorities(() -> "STANDARD");
    private static final RequestPostProcessor RECIPIENT = user("bob@example.com").authorities(() -> "STANDARD");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SecretService secretService;

    @Test
    void homePageShowsTheFormAndCurrentUser() throws Exception {
        mockMvc.perform(get("/").with(SENDER))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(content().string(containsString("id=\"secret-form\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(content().string(containsString("alice@example.com")));
    }

    @Test
    void submittingASecretCreatesAUniqueOneTimeLink() throws Exception {
        String first = createSecret("first");
        String second = createSecret("second");

        assertThat(first).matches("http://localhost/s/[A-Za-z0-9_-]{43}");
        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void createdPageShowsTheLink() throws Exception {
        String link = createSecret("hello");

        mockMvc.perform(get("/created").with(SENDER).flashAttr("link", link))
                .andExpect(status().isOk())
                .andExpect(view().name("created"))
                .andExpect(content().string(containsString(link)));
    }

    @Test
    void createdPageWithoutLinkRedirectsHome() throws Exception {
        mockMvc.perform(get("/created").with(SENDER))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void fullOneTimeFlowFromSenderToRecipient() throws Exception {
        String path = pathOf(createSecret("db-password: s3cr3t!"));

        // opening the link only shows a confirmation; it can be opened repeatedly (link previews)
        mockMvc.perform(get(path).with(RECIPIENT))
                .andExpect(status().isOk())
                .andExpect(view().name("confirm"))
                .andExpect(content().string(not(containsString("s3cr3t!"))));
        mockMvc.perform(get(path).with(RECIPIENT))
                .andExpect(status().isOk())
                .andExpect(view().name("confirm"));

        // revealing shows the secret once ...
        mockMvc.perform(post(path).with(RECIPIENT).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("secret"))
                .andExpect(content().string(containsString("db-password: s3cr3t!")));

        // ... and then it's gone
        mockMvc.perform(post(path).with(RECIPIENT).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(view().name("gone"))
                .andExpect(content().string(not(containsString("s3cr3t!"))));
        mockMvc.perform(get(path).with(RECIPIENT))
                .andExpect(status().isNotFound())
                .andExpect(view().name("gone"));
    }

    @Test
    void secretIsRemovedFromTheApplicationAfterReading() throws Exception {
        String path = pathOf(createSecret("remove me"));
        String id = path.substring("/s/".length());
        assertThat(secretService.exists(id)).isTrue();

        mockMvc.perform(post(path).with(RECIPIENT).with(csrf())).andExpect(status().isOk());

        assertThat(secretService.exists(id)).isFalse();
        assertThat(secretService.reveal(id)).isEmpty();
    }

    @Test
    void unknownLinkShowsNotAvailablePage() throws Exception {
        mockMvc.perform(get("/s/does-not-exist").with(RECIPIENT))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("already been viewed")));
        mockMvc.perform(post("/s/does-not-exist").with(RECIPIENT).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(view().name("gone"));
    }

    @Test
    void emptySecretIsRejectedWithMessage() throws Exception {
        mockMvc.perform(post("/secrets").with(SENDER).with(csrf()).param("secret", "   "))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(model().attributeExists("error"))
                .andExpect(content().string(containsString("must not be empty")));
    }

    @Test
    void tooLongSecretIsRejectedWithMessage() throws Exception {
        mockMvc.perform(post("/secrets").with(SENDER).with(csrf()).param("secret", "x".repeat(10_001)))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(content().string(containsString("at most 10000 characters")));
    }

    @Test
    void secretIsHtmlEscaped() throws Exception {
        String path = pathOf(createSecret("<script>alert('x')</script>"));

        mockMvc.perform(post(path).with(RECIPIENT).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;")))
                .andExpect(content().string(not(containsString("<script>alert"))));
    }

    @Test
    void pagesAreNeverCachedAndDoNotLeakTheLink() throws Exception {
        String path = pathOf(createSecret("cache test"));

        mockMvc.perform(post(path).with(RECIPIENT).with(csrf()))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"));
    }

    @Test
    void sessionIdIsNeverPutInUrls(@Autowired Environment env) {
        assertThat(env.getProperty("server.servlet.session.tracking-modes")).isEqualTo("cookie");
    }

    private String createSecret(String text) throws Exception {
        MvcResult result = mockMvc.perform(post("/secrets").with(SENDER).with(csrf()).param("secret", text))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/created"))
                .andExpect(flash().attributeExists("link"))
                .andReturn();
        return (String) result.getFlashMap().get("link");
    }

    private static String pathOf(String link) {
        return link.substring("http://localhost".length());
    }
}
