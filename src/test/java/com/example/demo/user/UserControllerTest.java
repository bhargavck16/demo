package com.example.demo.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Autowired
    private CacheManager cacheManager;

    private static MockHttpServletRequestBuilder registration(String username, String email,
                                                              String password, String confirm) {
        return post("/register")
                .param("username", username)
                .param("email", email)
                .param("password", password)
                .param("confirmPassword", confirm);
    }

    @Test
    void formIsShown() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"));
    }

    @Test
    void validRegistrationStoresHashedPasswordAndRedirects() throws Exception {
        mockMvc.perform(registration("alice_1", "alice@example.com", "Secret123", "Secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/users"));

        assertTrue(userService.exists("alice_1"));
        assertTrue(userService.passwordMatches("alice_1", "Secret123"));
        assertFalse(userService.passwordMatches("alice_1", "wrong"));
        assertEquals(1, userService.findAll().size());
    }

    @Test
    void userListShowsUsernameAndEmailButNeverHash() throws Exception {
        userService.register("bob", "bob@example.com", "Secret123");

        String body = mockMvc.perform(get("/users"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("bob@example.com")))
                .andReturn().getResponse().getContentAsString();

        assertFalse(body.contains("$2a$"), "password hash must not be rendered");
    }

    @Test
    void duplicateUsernameIsRejectedCaseInsensitively() throws Exception {
        userService.register("Carol", "carol@example.com", "Secret123");

        mockMvc.perform(registration("carol", "other@example.com", "Secret123", "Secret123"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrorCode("form", "username", "duplicate"));

        assertEquals(1, userService.findAll().size());
    }

    @Test
    void mismatchedPasswordsAreRejected() throws Exception {
        mockMvc.perform(registration("dave", "dave@example.com", "Secret123", "Different123"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrorCode("form", "confirmPassword", "mismatch"));

        assertFalse(userService.exists("dave"));
    }

    @Test
    void invalidInputIsRejected() throws Exception {
        mockMvc.perform(registration("x!", "not-an-email", "short", "short"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(model().attributeHasFieldErrors("form", "username", "email", "password"));

        assertTrue(userService.findAll().isEmpty());
    }

    @Test
    void passwordIsNeverEchoedBack() throws Exception {
        String body = mockMvc.perform(registration("erin", "bad", "Secret123", "Secret123"))
                .andReturn().getResponse().getContentAsString();

        assertFalse(body.contains("Secret123"));
    }

    @Test
    void registeredUsersAreStoredInUsersCache() throws Exception {
        mockMvc.perform(registration("Frank", "frank@example.com", "Secret123", "Secret123"))
                .andExpect(status().is3xxRedirection());

        Cache cache = cacheManager.getCache(CacheConfig.USERS_CACHE);
        assertNotNull(cache);
        User cached = cache.get("frank", User.class);
        assertNotNull(cached);
        assertEquals("Frank", cached.username());
        assertEquals("frank@example.com", cached.email());
    }
}
