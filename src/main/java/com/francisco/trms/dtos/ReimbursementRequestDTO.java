package com.francisco.trms.dtos;

import lombok.Getter;
import lombok.Setter;

/** What the API returns for a reimbursement request (response only; input is CreateReimbursementRequest). */
@Getter
@Setter
public class ReimbursementRequestDTO {
    private Long id;
    private Long userId;
    private Double amount;
    private String description;
    private String status;
}
