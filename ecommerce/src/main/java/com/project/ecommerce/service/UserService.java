package com.project.ecommerce.service;

import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.project.ecommerce.dto.LoginRequest;
import com.project.ecommerce.dto.LoginResponse;
import com.project.ecommerce.dto.RegisterRequest;
import com.project.ecommerce.dto.UserResponse;
import com.project.ecommerce.entity.User;
import com.project.ecommerce.exception.DuplicateEmailException;
import com.project.ecommerce.exception.UnauthorizedException;
import com.project.ecommerce.repository.UserRepository;
import com.project.ecommerce.security.JwtUtil;

@Service
public class UserService {

    private final UserRepository repository;
    private final BCryptPasswordEncoder encoder;
    private final JwtUtil jwtUtil;

    public UserService(UserRepository repository,
                       BCryptPasswordEncoder encoder,
                       JwtUtil jwtUtil) {
        this.repository = repository;
        this.encoder = encoder;
        this.jwtUtil = jwtUtil;
    }

    public UserResponse register(RegisterRequest request) {

        String email = normalize(request.getEmail());

        if (repository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateEmailException();
        }

        User user = new User();
        user.setName(request.getName().trim());
        user.setEmail(email);
        user.setPassword(encoder.encode(request.getPassword()));
        // Self-registration can only ever create a normal user.
        user.setRole("USER");

        try {
            // Flush now so a concurrent duplicate hits the unique index here, not later.
            return UserResponse.from(repository.saveAndFlush(user));
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateEmailException();
        }
    }

    public LoginResponse login(LoginRequest request) {

        User user = repository.findByEmailIgnoreCase(normalize(request.getEmail())).orElse(null);

        // Same message for "no such user" and "wrong password" so attackers cannot probe for accounts.
        if (user == null || !encoder.matches(request.getPassword(), user.getPassword())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        String token = jwtUtil.generateToken(user.getEmail(), user.getRole());

        return new LoginResponse(token, user.getName(), user.getEmail(), user.getRole());
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
