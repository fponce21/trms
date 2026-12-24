package com.francisco.trms.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.francisco.trms.config.GlobalExceptionHandler;
import com.francisco.trms.dtos.RegisterRequest;
import com.francisco.trms.dtos.UserResponse;
import com.francisco.trms.services.UserService;

/** HTTP layer only: no database, no security filters, but the real error handler. */
class LoginControllerTest {

    private static final String VALID_BODY = """
            {"username":"bob","password":"Test-Only-123","email":"bob@example.test","role":"MANAGER"}
            """;

    private UserService userService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        mvc = MockMvcBuilders.standaloneSetup(new LoginController(userService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void register_returns201WithoutPassword() throws Exception {
        when(userService.createUser(any(RegisterRequest.class)))
                .thenReturn(new UserResponse(1L, "bob", "bob@example.test", "EMPLOYEE"));

        // The body tries to make itself a manager: "role" must be ignored.
        mvc.perform(post("/login/register").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void register_invalidBody_returnsFieldErrors() throws Exception {
        mvc.perform(post("/login/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"b\",\"password\":\"short\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void register_duplicate_returns409WithoutDatabaseDetails() throws Exception {
        when(userService.createUser(any(RegisterRequest.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint users_username_key"));

        mvc.perform(post("/login/register").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The request conflicts with existing data."))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("users_username_key"))));
    }

    @Test
    void me_returnsTheLoggedInUserWithRole() throws Exception {
        when(userService.getByUsername("bob")).thenReturn(new UserResponse(1L, "bob", "bob@example.test", "MANAGER"));

        mvc.perform(get("/login").principal(new UsernamePasswordAuthenticationToken("bob", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("bob"))
                .andExpect(jsonPath("$.role").value("MANAGER"));
    }
}
