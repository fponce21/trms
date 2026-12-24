package com.francisco.trms.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.francisco.trms.dtos.CreateReimbursementRequest;
import com.francisco.trms.dtos.PageResponse;
import com.francisco.trms.dtos.ReimbursementResponse;
import com.francisco.trms.exceptions.NotFoundException;
import com.francisco.trms.models.ReimbursementRequest;
import com.francisco.trms.models.ReimbursementStatus;
import com.francisco.trms.models.Users;
import com.francisco.trms.repositories.ReimbursementRepository;
import com.francisco.trms.repositories.UserRepository;

class ReimbursementServiceTest {

    private ReimbursementRepository reimbursementRepository;
    private UserRepository userRepository;
    private ReimbursementService service;
    private Users alice;

    @BeforeEach
    void setUp() {
        reimbursementRepository = mock(ReimbursementRepository.class);
        userRepository = mock(UserRepository.class);
        service = new ReimbursementService(reimbursementRepository, userRepository);
        alice = new Users();
        alice.setId(7L);
        alice.setUsername("alice");
    }

    @Test
    void createRequest_usesLoggedInUserAndForcesPending() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        when(reimbursementRepository.save(any(ReimbursementRequest.class))).thenAnswer(inv -> {
            ReimbursementRequest r = inv.getArgument(0);
            r.setId(1L);
            r.setCreatedAt(Instant.parse("2026-12-22T10:00:00Z"));
            return r;
        });

        ReimbursementResponse result = service.createRequest(
                new CreateReimbursementRequest(new BigDecimal("1000.50"), "Course"), "alice");

        ArgumentCaptor<ReimbursementRequest> saved = ArgumentCaptor.forClass(ReimbursementRequest.class);
        verify(reimbursementRepository).save(saved.capture());
        assertSame(alice, saved.getValue().getUser());
        assertEquals(ReimbursementStatus.PENDING, saved.getValue().getStatus());

        assertEquals(1L, result.id());
        assertEquals("alice", result.username());
        assertEquals(new BigDecimal("1000.50"), result.amount());
        assertEquals(ReimbursementStatus.PENDING, result.status());
    }

    @Test
    void createRequest_unknownUser_isNotFound() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.createRequest(
                new CreateReimbursementRequest(BigDecimal.TEN, "Book"), "ghost"));
        verify(reimbursementRepository, never()).save(any());
    }

    @Test
    void listRequests_employeeSeesOnlyOwn_newestFirst() {
        ReimbursementRequest own = request(1L, alice);
        when(reimbursementRepository.findByUserUsername(any(), any()))
                .thenReturn(new PageImpl<>(List.of(own), PageRequest.of(0, 20), 1));

        PageResponse<ReimbursementResponse> page = service.listRequests("alice", false, 0, 20);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(reimbursementRepository).findByUserUsername(org.mockito.ArgumentMatchers.eq("alice"), pageable.capture());
        verify(reimbursementRepository, never()).findAll(any(Pageable.class));
        assertEquals(ReimbursementService.NEWEST_FIRST, pageable.getValue().getSort());
        assertEquals(1, page.totalElements());
        assertEquals("alice", page.content().get(0).username());
    }

    @Test
    void listRequests_managerSeesAll() {
        when(reimbursementRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(request(1L, alice)), PageRequest.of(2, 5), 11));

        PageResponse<ReimbursementResponse> page = service.listRequests("mona", true, 2, 5);

        verify(reimbursementRepository, never()).findByUserUsername(any(), any());
        assertEquals(2, page.page());
        assertEquals(5, page.size());
        assertEquals(11, page.totalElements());
        assertEquals(3, page.totalPages());
    }

    private static ReimbursementRequest request(Long id, Users user) {
        ReimbursementRequest r = new ReimbursementRequest();
        r.setId(id);
        r.setUser(user);
        r.setAmount(new BigDecimal("12.34"));
        r.setDescription("Book");
        r.setStatus(ReimbursementStatus.PENDING);
        r.setCreatedAt(Instant.now());
        return r;
    }
}
