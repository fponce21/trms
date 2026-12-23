package com.francisco.trms.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.francisco.trms.dtos.CreateReimbursementRequest;
import com.francisco.trms.dtos.ReimbursementRequestDTO;
import com.francisco.trms.services.ReimbursementService;

class ReimbursementControllerTest {

    private ReimbursementService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(ReimbursementService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ReimbursementController(service)).build();
    }

    @Test
    void create_usesPrincipalNotBodyUserIdOrStatus() throws Exception {
        ReimbursementRequestDTO saved = new ReimbursementRequestDTO();
        saved.setId(1L);
        saved.setUserId(7L);
        saved.setAmount(100.0);
        saved.setDescription("Book");
        saved.setStatus("PENDING");
        when(service.createRequest(any(CreateReimbursementRequest.class), eq("alice"))).thenReturn(saved);

        mvc.perform(post("/reimbursements")
                        .principal(new UsernamePasswordAuthenticationToken("alice", null))
                        .contentType(MediaType.APPLICATION_JSON)
                        // A client trying to file for user 99 and pre-approve itself: both must be ignored.
                        .content("{\"amount\":100.0,\"description\":\"Book\",\"userId\":99,\"status\":\"APPROVED\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(7))
                .andExpect(jsonPath("$.status").value("PENDING"));

        verify(service).createRequest(new CreateReimbursementRequest(100.0, "Book"), "alice");
    }
}
