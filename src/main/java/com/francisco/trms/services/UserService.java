package com.francisco.trms.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.francisco.trms.dtos.RegisterRequest;
import com.francisco.trms.dtos.UserResponse;
import com.francisco.trms.exceptions.NotFoundException;
import com.francisco.trms.models.Users;
import com.francisco.trms.repositories.UserRepository;

@Service
public class UserService {
    private static final Logger logger = LoggerFactory.getLogger(UserService.class);

    /** Self-registration always creates employees. Managers are created by an admin, not by signing up. */
    static final String DEFAULT_ROLE = "EMPLOYEE";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** A duplicate username or email makes the database throw; the error handler turns that into 409. */
    @Transactional
    public UserResponse createUser(RegisterRequest request) {
        Users user = new Users();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(DEFAULT_ROLE);
        UserResponse created = UserResponse.from(userRepository.save(user));
        logger.info("User {} registered", created.username());
        return created;
    }

    @Transactional(readOnly = true)
    public UserResponse getByUsername(String username) {
        return userRepository.findByUsername(username)
                .map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }
}
