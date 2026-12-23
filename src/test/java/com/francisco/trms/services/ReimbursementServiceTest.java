package com.francisco.trms.services;

import com.francisco.trms.dtos.CreateReimbursementRequest;
import com.francisco.trms.dtos.ReimbursementRequestDTO;
import com.francisco.trms.models.ReimbursementRequest;
import com.francisco.trms.models.Users;
import com.francisco.trms.repositories.ReimbursementRepository;
import com.francisco.trms.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReimbursementServiceTest {
    @Mock
    private ReimbursementRepository reimbursementRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ReimbursementService reimbursementService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void createRequest_usesLoggedInUserAndForcesPending() {
        Users alice = new Users();
        alice.setId(7L);
        alice.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        // Return whatever was saved, with an id, like the database would.
        when(reimbursementRepository.save(any(ReimbursementRequest.class))).thenAnswer(inv -> {
            ReimbursementRequest r = inv.getArgument(0);
            r.setId(1L);
            return r;
        });

        ReimbursementRequestDTO result = reimbursementService.createRequest(
                new CreateReimbursementRequest(1000.0, "Course"), "alice");

        ArgumentCaptor<ReimbursementRequest> saved = ArgumentCaptor.forClass(ReimbursementRequest.class);
        verify(reimbursementRepository).save(saved.capture());
        assertSame(alice, saved.getValue().getUser());
        assertEquals("PENDING", saved.getValue().getStatus());

        assertEquals(1L, result.getId());
        assertEquals(7L, result.getUserId());
        assertEquals("PENDING", result.getStatus());
    }

    @Test
    void createRequest_userNotFound_throwsException() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> reimbursementService.createRequest(
                new CreateReimbursementRequest(10.0, "Book"), "ghost"));
        verify(reimbursementRepository, never()).save(any());
    }
}
