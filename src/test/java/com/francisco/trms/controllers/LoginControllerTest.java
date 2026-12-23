package com.francisco.trms.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.francisco.trms.dtos.RegisterRequest;
import com.francisco.trms.dtos.UserResponse;
import com.francisco.trms.services.UserService;

/** Tests the HTTP layer only: no database, no security filters. */
class LoginControllerTest {

    private UserService userService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        mvc = MockMvcBuilders.standaloneSetup(new LoginController(userService)).build();
    }

    @Test
    void register_returns201WithoutPassword() throws Exception {
        when(userService.createUser(any(RegisterRequest.class)))
                .thenReturn(new UserResponse(1L, "bob", "bob@example.test", "EMPLOYEE"));

        mvc.perform(post("/login/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        // A client trying to make itself a manager: "role" must be ignored.
                        .content("""
                                {"username":"bob","password":"Test-Only-123",
                                 "email":"bob@example.test","role":"MANAGER"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("bob"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void register_invalidBody_returns400() throws Exception {
        mvc.perform(post("/login/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"b\",\"password\":\"short\",\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.email").exists())
                .andExpect(jsonPath("$.password").exists());
    }
}
