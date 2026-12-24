package com.francisco.trms.dtos;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * What a client may send to create a reimbursement request.
 * No userId (it comes from the logged-in user) and no status (always starts as PENDING).
 */
public record CreateReimbursementRequest(
        // Fits NUMERIC(12,2): at most 10 digits before the point and 2 after.
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @NotBlank @Size(max = 1000) String description) {
}
