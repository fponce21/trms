package com.francisco.trms.dtos;

import java.math.BigDecimal;
import java.time.Instant;

import com.francisco.trms.models.ReimbursementRequest;
import com.francisco.trms.models.ReimbursementStatus;

/** What the API returns for one reimbursement request. */
public record ReimbursementResponse(
        Long id,
        Long userId,
        String username,
        BigDecimal amount,
        String description,
        ReimbursementStatus status,
        Instant createdAt) {

    /** Needs request.getUser() loaded (the repository fetches it with a join). */
    public static ReimbursementResponse from(ReimbursementRequest request) {
        return new ReimbursementResponse(
                request.getId(),
                request.getUser().getId(),
                request.getUser().getUsername(),
                request.getAmount(),
                request.getDescription(),
                request.getStatus(),
                request.getCreatedAt());
    }
}
