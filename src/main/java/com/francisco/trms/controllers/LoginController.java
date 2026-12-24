package com.francisco.trms.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.francisco.trms.dtos.RegisterRequest;
import com.francisco.trms.dtos.UserResponse;
import com.francisco.trms.services.UserService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/login")
public class LoginController {

    private final UserService userService;

    public LoginController(UserService userService) {
        this.userService = userService;
    }

    /** Checks the credentials (Spring Security already did) and says who you are, including your role. */
    @GetMapping
    public UserResponse me(Authentication authentication) {
        return userService.getByUsername(authentication.getName());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return userService.createUser(request);
    }
}
