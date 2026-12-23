package com.francisco.trms.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.francisco.trms.dtos.RegisterRequest;
import com.francisco.trms.dtos.UserResponse;
import com.francisco.trms.models.Users;
import com.francisco.trms.repositories.UserRepository;

class UserServiceTest {

    @Test
    void createUser_hashesPasswordForcesEmployeeAndReturnsNoPassword() {
        UserRepository repo = mock(UserRepository.class);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        when(repo.save(any(Users.class))).thenAnswer(inv -> {
            Users u = inv.getArgument(0);
            u.setId(5L);
            return u;
        });

        UserResponse response = new UserService(repo, encoder)
                .createUser(new RegisterRequest("bob", "Test-Only-123", "bob@example.test"));

        ArgumentCaptor<Users> saved = ArgumentCaptor.forClass(Users.class);
        verify(repo).save(saved.capture());
        assertNotEquals("Test-Only-123", saved.getValue().getPassword());       // never stored in plain text
        assertEquals(true, encoder.matches("Test-Only-123", saved.getValue().getPassword()));
        assertEquals("EMPLOYEE", saved.getValue().getRole());                   // server decides the role

        assertEquals(new UserResponse(5L, "bob", "bob@example.test", "EMPLOYEE"), response);
    }
}
