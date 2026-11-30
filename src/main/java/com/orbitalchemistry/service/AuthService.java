package com.orbitalchemistry.service;

import com.orbitalchemistry.dto.*;
import com.orbitalchemistry.exception.EmailAlreadyUsedException;
import com.orbitalchemistry.exception.BadRequestException;
import com.orbitalchemistry.exception.InvalidCredentialsException;
import com.orbitalchemistry.model.User;
import com.orbitalchemistry.repository.UserRepository;
import com.orbitalchemistry.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    public UserResponse signup(SignupRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyUsedException(email);
        }
        User u = new User();
        u.setFullName(req.fullName().trim());
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(req.password()));
        return UserResponse.from(users.save(u));
    }

    public AuthResponse login(LoginRequest req) {
        User u = users.findByEmail(req.email().trim().toLowerCase())
                .orElseThrow(InvalidCredentialsException::new);
        if (!encoder.matches(req.password(), u.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        if (u.isBlocked()) {
            throw new BadRequestException("This account has been blocked. Please contact support.");
        }
        return new AuthResponse(jwt.generate(u), UserResponse.from(u));
    }

    public UserResponse me(String email) {
        return users.findByEmail(email)
                .map(UserResponse::from)
                .orElseThrow(InvalidCredentialsException::new);
    }
}
