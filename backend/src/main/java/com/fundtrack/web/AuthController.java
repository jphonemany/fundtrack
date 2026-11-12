package com.fundtrack.web;

import com.fundtrack.security.CurrentUser;
import com.fundtrack.service.AuthService;
import com.fundtrack.web.Dtos.LoginRequest;
import com.fundtrack.web.Dtos.LoginResponse;
import com.fundtrack.web.Dtos.UserDto;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final CurrentUser currentUser;

    public AuthController(AuthService auth, CurrentUser currentUser) {
        this.auth = auth;
        this.currentUser = currentUser;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest body) {
        return auth.login(body.username(), body.password());
    }

    @GetMapping("/me")
    public UserDto me() {
        return UserDto.of(currentUser.get());
    }
}
