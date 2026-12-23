package com.francisco.trms.services;

import com.francisco.trms.dtos.CreateReimbursementRequest;
import com.francisco.trms.dtos.ReimbursementRequestDTO;
import com.francisco.trms.models.ReimbursementRequest;
import com.francisco.trms.models.Users;
import com.francisco.trms.repositories.ReimbursementRepository;
import com.francisco.trms.repositories.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ReimbursementService {
    private static final Logger logger = LoggerFactory.getLogger(ReimbursementService.class);

    /** Every new request starts here. Only a manager decision (phase 3) may change it. */
    static final String INITIAL_STATUS = "PENDING";

    private final ReimbursementRepository reimbursementRepository;
    private final UserRepository userRepository;

    public ReimbursementService(ReimbursementRepository reimbursementRepository, UserRepository userRepository) {
        this.reimbursementRepository = reimbursementRepository;
        this.userRepository = userRepository;
    }

    /**
     * @param username the logged-in user (from the security principal), never from the request body
     */
    public ReimbursementRequestDTO createRequest(CreateReimbursementRequest input, String username) {
        logger.info("Creating request for user: {}", username);
        Users user = userRepository.findByUsername(username)
                .orElseThrow(() -> {
                    logger.error("User not found: {}", username);
                    return new IllegalArgumentException("User not found");
                });

        ReimbursementRequest request = new ReimbursementRequest();
        request.setUser(user);
        request.setAmount(input.amount());
        request.setDescription(input.description());
        request.setStatus(INITIAL_STATUS);

        ReimbursementRequest savedRequest = reimbursementRepository.save(request);
        logger.debug("Request saved: {}", savedRequest.getId());
        return toDto(savedRequest);
    }

    public List<ReimbursementRequestDTO> getAllRequests() {
        logger.info("Fetching all requests");
        return reimbursementRepository.findAll().stream()
                .map(ReimbursementService::toDto)
                .toList();
    }

    private static ReimbursementRequestDTO toDto(ReimbursementRequest r) {
        ReimbursementRequestDTO dto = new ReimbursementRequestDTO();
        dto.setId(r.getId());
        dto.setUserId(r.getUser().getId());
        dto.setAmount(r.getAmount());
        dto.setDescription(r.getDescription());
        dto.setStatus(r.getStatus());
        return dto;
    }
}
