package com.francisco.trms.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.francisco.trms.config.GlobalExceptionHandler;
import com.francisco.trms.dtos.CreateReimbursementRequest;
import com.francisco.trms.dtos.PageResponse;
import com.francisco.trms.dtos.ReimbursementResponse;
import com.francisco.trms.models.ReimbursementStatus;
import com.francisco.trms.services.ReimbursementService;

/** HTTP layer only (no database, no security filters), with the real error handler. */
class ReimbursementControllerTest {

    private ReimbursementService service;
    private MockMvc mvc;

    private static final ReimbursementResponse SAVED = new ReimbursementResponse(
            1L, 7L, "alice", new BigDecimal("100.00"), "Book", ReimbursementStatus.PENDING,
            Instant.parse("2026-12-22T10:00:00Z"));

    @BeforeEach
    void setUp() {
        service = mock(ReimbursementService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ReimbursementController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static UsernamePasswordAuthenticationToken user(String name, String role) {
        return new UsernamePasswordAuthenticationToken(name, null, AuthorityUtils.createAuthorityList("ROLE_" + role));
    }

    @Test
    void create_usesPrincipalNotBodyUserIdOrStatus() throws Exception {
        when(service.createRequest(any(CreateReimbursementRequest.class), eq("alice"))).thenReturn(SAVED);

        mvc.perform(post("/reimbursements")
                        .principal(user("alice", "EMPLOYEE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        // A client trying to file for user 99 and pre-approve itself: both must be ignored.
                        .content("{\"amount\":100.00,\"description\":\"Book\",\"userId\":99,\"status\":\"APPROVED\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.createdAt").value("2026-12-22T10:00:00Z"));

        verify(service).createRequest(new CreateReimbursementRequest(new BigDecimal("100.00"), "Book"), "alice");
    }

    @Test
    void create_invalidAmount_returnsProblemDetailsWithFieldErrors() throws Exception {
        mvc.perform(post("/reimbursements")
                        .principal(user("alice", "EMPLOYEE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":10.999,\"description\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.amount").exists())
                .andExpect(jsonPath("$.errors.description").exists());

        verify(service, never()).createRequest(any(), anyString());
    }

    @Test
    void list_employee_asksForOwnRequestsOnly() throws Exception {
        when(service.listRequests("alice", false, 0, 20)).thenReturn(new PageResponse<>(List.of(SAVED), 0, 20, 1, 1));

        mvc.perform(get("/reimbursements").principal(user("alice", "EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].username").value("alice"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void list_manager_asksForAll() throws Exception {
        when(service.listRequests("mona", true, 1, 5)).thenReturn(new PageResponse<>(List.of(), 1, 5, 5, 1));

        mvc.perform(get("/reimbursements?page=1&size=5").principal(user("mona", "MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1));

        verify(service).listRequests("mona", true, 1, 5);
    }

    @Test
    void list_pageSizeTooBig_isRejected() throws Exception {
        mvc.perform(get("/reimbursements?size=1000").principal(user("alice", "EMPLOYEE")))
                .andExpect(status().isBadRequest());

        verify(service, never()).listRequests(anyString(), org.mockito.ArgumentMatchers.anyBoolean(), anyInt(), anyInt());
    }

    @Test
    void unexpectedError_hidesInternalMessage_andReturnsErrorId() throws Exception {
        when(service.listRequests(anyString(), org.mockito.ArgumentMatchers.anyBoolean(), anyInt(), anyInt()))
                .thenThrow(new IllegalStateException("SELECT * FROM secret_table failed"));

        mvc.perform(get("/reimbursements").principal(user("alice", "EMPLOYEE")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
                .andExpect(jsonPath("$.errorId").exists())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("secret_table"))));
    }
}
