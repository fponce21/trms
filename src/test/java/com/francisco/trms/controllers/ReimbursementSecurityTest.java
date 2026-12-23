package com.francisco.trms.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.francisco.trms.dtos.CreateReimbursementRequest;
import com.francisco.trms.dtos.ReimbursementRequestDTO;
import com.francisco.trms.services.ReimbursementService;

/**
 * Full Spring context with the real security rules, so @PreAuthorize is actually checked.
 * The service is mocked: these tests are only about who may call what.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReimbursementSecurityTest {

    private static final String BODY = "{\"amount\":10.0,\"description\":\"Book\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ReimbursementService service;

    @Test
    void noLogin_isRejected() throws Exception {
        mvc.perform(get("/reimbursements")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "erin", roles = "EMPLOYEE")
    void employee_canCreate() throws Exception {
        when(service.createRequest(any(CreateReimbursementRequest.class), anyString()))
                .thenReturn(new ReimbursementRequestDTO());

        mvc.perform(post("/reimbursements").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(username = "mona", roles = "MANAGER")
    void manager_cannotCreate() throws Exception {
        mvc.perform(post("/reimbursements").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "mona", roles = "MANAGER")
    void manager_canList() throws Exception {
        when(service.getAllRequests()).thenReturn(List.of());

        mvc.perform(get("/reimbursements")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "guest", roles = "GUEST")
    void unknownRole_cannotList() throws Exception {
        mvc.perform(get("/reimbursements")).andExpect(status().isForbidden());
    }
}
