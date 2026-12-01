package com.example.secretprovider.secret;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class SecretControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SecretService secretService;

    @Test
    void homePageShowsTheForm() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(content().string(containsString("id=\"secret-form\"")))
                .andExpect(content().string(containsString("name=\"secret\"")));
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

        mockMvc.perform(get("/created").flashAttr("link", link))
                .andExpect(status().isOk())
                .andExpect(view().name("created"))
                .andExpect(content().string(containsString(link)));
    }

    @Test
    void createdPageWithoutLinkRedirectsHome() throws Exception {
        mockMvc.perform(get("/created"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void fullOneTimeFlow() throws Exception {
        String path = pathOf(createSecret("db-password: s3cr3t!"));

        // opening the link only shows a confirmation; it can be opened repeatedly (link previews)
        mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(view().name("confirm"))
                .andExpect(content().string(not(containsString("s3cr3t!"))));
        mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(view().name("confirm"));

        // revealing shows the secret once ...
        mockMvc.perform(post(path))
                .andExpect(status().isOk())
                .andExpect(view().name("secret"))
                .andExpect(content().string(containsString("db-password: s3cr3t!")));

        // ... and then it's gone
        mockMvc.perform(post(path))
                .andExpect(status().isNotFound())
                .andExpect(view().name("gone"))
                .andExpect(content().string(not(containsString("s3cr3t!"))));
        mockMvc.perform(get(path))
                .andExpect(status().isNotFound())
                .andExpect(view().name("gone"));
    }

    @Test
    void secretIsRemovedFromTheApplicationAfterReading() throws Exception {
        String path = pathOf(createSecret("remove me"));
        String id = path.substring("/s/".length());
        assertThat(secretService.exists(id)).isTrue();

        mockMvc.perform(post(path)).andExpect(status().isOk());

        assertThat(secretService.exists(id)).isFalse();
        assertThat(secretService.reveal(id)).isEmpty();
    }

    @Test
    void unknownLinkShowsNotAvailablePage() throws Exception {
        mockMvc.perform(get("/s/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("already been viewed")));
        mockMvc.perform(post("/s/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("gone"));
    }

    @Test
    void emptySecretIsRejectedWithMessage() throws Exception {
        mockMvc.perform(post("/secrets").param("secret", "   "))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(model().attributeExists("error"))
                .andExpect(content().string(containsString("must not be empty")));
    }

    @Test
    void tooLongSecretIsRejectedWithMessage() throws Exception {
        mockMvc.perform(post("/secrets").param("secret", "x".repeat(10_001)))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(content().string(containsString("at most 10000 characters")));
    }

    @Test
    void secretIsHtmlEscaped() throws Exception {
        String path = pathOf(createSecret("<script>alert('x')</script>"));

        mockMvc.perform(post(path))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt;")))
                .andExpect(content().string(not(containsString("<script>alert"))));
    }

    @Test
    void pagesAreNeverCachedAndDoNotLeakTheLink() throws Exception {
        String path = pathOf(createSecret("cache test"));

        mockMvc.perform(post(path))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow"));
    }

    @Test
    void sessionIdIsNeverPutInUrls(@Autowired org.springframework.core.env.Environment env) {
        assertThat(env.getProperty("server.servlet.session.tracking-modes")).isEqualTo("cookie");
    }

    private String createSecret(String text) throws Exception {
        MvcResult result = mockMvc.perform(post("/secrets").param("secret", text))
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
