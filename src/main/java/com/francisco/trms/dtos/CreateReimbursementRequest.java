package com.francisco.trms.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * What a client may send to create a reimbursement request.
 * No userId (it comes from the logged-in user) and no status (always starts as PENDING).
 */
public record CreateReimbursementRequest(
        @NotNull @Positive Double amount,
        @NotBlank String description) {
}
