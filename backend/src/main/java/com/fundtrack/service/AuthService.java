package com.fundtrack.service;

import com.fundtrack.domain.AppUser;
import com.fundtrack.repo.AppUserRepository;
import com.fundtrack.security.TokenService;
import com.fundtrack.web.Dtos.LoginResponse;
import com.fundtrack.web.Dtos.UserDto;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final TokenService tokens;

    public AuthService(AppUserRepository users, PasswordEncoder encoder, TokenService tokens) {
        this.users = users;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    public LoginResponse login(String username, String password) {
        AppUser user = users.findByUsername(username.trim().toLowerCase())
                .filter(u -> encoder.matches(password, u.getPasswordHash()))
                // Same message for unknown user and wrong password, so usernames cannot be probed.
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        return new LoginResponse(tokens.issue(user), UserDto.of(user));
    }
}
