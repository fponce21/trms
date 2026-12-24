package com.francisco.trms.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.francisco.trms.dtos.CreateReimbursementRequest;
import com.francisco.trms.dtos.PageResponse;
import com.francisco.trms.dtos.ReimbursementResponse;
import com.francisco.trms.services.ReimbursementService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Thin on purpose: read the request, ask the service, return the answer.
 * No try/catch here: errors bubble up to GlobalExceptionHandler, which answers in one format.
 */
@RestController
@RequestMapping("/reimbursements")
public class ReimbursementController {

    private final ReimbursementService reimbursementService;

    public ReimbursementController(ReimbursementService reimbursementService) {
        this.reimbursementService = reimbursementService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ReimbursementResponse create(@Valid @RequestBody CreateReimbursementRequest input,
                                        Authentication authentication) {
        // Who is asking comes from the login, never from the request body.
        return reimbursementService.createRequest(input, authentication.getName());
    }

    /** GET /reimbursements?page=0&size=20. The sort order is fixed on the server. */
    @GetMapping
    @PreAuthorize("hasAnyRole('EMPLOYEE', 'MANAGER')")
    public PageResponse<ReimbursementResponse> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        boolean isManager = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_MANAGER".equals(a.getAuthority()));
        return reimbursementService.listRequests(authentication.getName(), isManager, page, size);
    }
}
