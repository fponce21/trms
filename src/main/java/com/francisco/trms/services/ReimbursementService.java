package com.francisco.trms.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.francisco.trms.dtos.CreateReimbursementRequest;
import com.francisco.trms.dtos.PageResponse;
import com.francisco.trms.dtos.ReimbursementResponse;
import com.francisco.trms.exceptions.NotFoundException;
import com.francisco.trms.models.ReimbursementRequest;
import com.francisco.trms.models.ReimbursementStatus;
import com.francisco.trms.models.Users;
import com.francisco.trms.repositories.ReimbursementRepository;
import com.francisco.trms.repositories.UserRepository;

@Service
public class ReimbursementService {
    private static final Logger logger = LoggerFactory.getLogger(ReimbursementService.class);

    /** Newest first; id breaks ties so paging is stable when two rows share a timestamp. */
    static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final ReimbursementRepository reimbursementRepository;
    private final UserRepository userRepository;

    public ReimbursementService(ReimbursementRepository reimbursementRepository, UserRepository userRepository) {
        this.reimbursementRepository = reimbursementRepository;
        this.userRepository = userRepository;
    }

    /**
     * @param username the logged-in user (from the security principal), never from the request body
     */
    @Transactional
    public ReimbursementResponse createRequest(CreateReimbursementRequest input, String username) {
        Users user = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found"));

        ReimbursementRequest request = new ReimbursementRequest();
        request.setUser(user);
        request.setAmount(input.amount());
        request.setDescription(input.description());
        request.setStatus(ReimbursementStatus.PENDING); // every request starts here

        ReimbursementRequest saved = reimbursementRepository.save(request);
        logger.info("Reimbursement request {} created by {}", saved.getId(), username);
        return ReimbursementResponse.from(saved);
    }

    /**
     * Managers see every request; everyone else sees only their own. The rule lives here, in
     * the query, so no client (or bug in a client) can see more than it should.
     */
    @Transactional(readOnly = true)
    public PageResponse<ReimbursementResponse> listRequests(String username, boolean canSeeAll, int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, NEWEST_FIRST);
        Page<ReimbursementRequest> result = canSeeAll
                ? reimbursementRepository.findAll(pageRequest)
                : reimbursementRepository.findByUserUsername(username, pageRequest);
        return PageResponse.from(result, ReimbursementResponse::from);
    }
}
