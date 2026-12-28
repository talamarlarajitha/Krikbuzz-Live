package com.Krikbuzz.main.auth;

import com.Krikbuzz.main.user.User;
import com.Krikbuzz.main.user.UserRepository;
import com.Krikbuzz.main.dto.SignupRequest;
import com.Krikbuzz.main.dto.LoginRequest;
import com.Krikbuzz.main.dto.AuthResponse;
import com.Krikbuzz.main.security.JwtService;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public AuthResponse signup(SignupRequest request) {

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already registered"
            );
        }

        User user = new User();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("FAN");

        User savedUser = userRepository.save(user);

        String token = jwtService.generateToken(savedUser.getEmail());

        return new AuthResponse(
                token,
                new AuthResponse.UserInfo(
                        savedUser.getId(),
                        savedUser.getName(),
                        savedUser.getEmail(),
                        savedUser.getRole()
                )
        );
    }

    public AuthResponse login(LoginRequest request) {

        String email = request.email().trim().toLowerCase();

        User user = userRepository.findFirstByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid email or password"
                ));

        if (!passwordMatches(user, request.password())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password"
            );
        }

        String token = jwtService.generateToken(user.getEmail());

        return new AuthResponse(
                token,
                new AuthResponse.UserInfo(
                        user.getId(),
                        user.getName(),
                        user.getEmail(),
                        user.getRole()
                )
        );
    }

    /**
     * Verifies a password for both current and older accounts.
     * Older accounts may have been saved before BCrypt hashing was added
     * (plain text) or with a trailing space in the password field. When an
     * older account logs in successfully, its password is upgraded to BCrypt
     * so the account and its data are kept.
     */
    private boolean passwordMatches(User user, String rawPassword) {

        String stored = user.getPassword();

        if (stored == null || rawPassword == null) {
            return false;
        }

        boolean looksHashed = stored.startsWith("$2a$")
                || stored.startsWith("$2b$")
                || stored.startsWith("$2y$")
                || stored.startsWith("{bcrypt}");

        if (looksHashed) {
            String hash = stored.startsWith("{bcrypt}")
                    ? stored.substring("{bcrypt}".length())
                    : stored;
            try {
                if (passwordEncoder.matches(rawPassword, hash)) {
                    return true;
                }
                String trimmed = rawPassword.trim();
                if (!trimmed.equals(rawPassword)
                        && passwordEncoder.matches(trimmed, hash)) {
                    return true;
                }
            } catch (IllegalArgumentException ignored) {
                // fall through to legacy check
            }
            return false;
        }

        // Legacy plain-text password: compare, then upgrade to BCrypt.
        if (stored.equals(rawPassword) || stored.equals(rawPassword.trim())) {
            user.setPassword(passwordEncoder.encode(rawPassword.trim()));
            userRepository.save(user);
            return true;
        }

        return false;
    }
}
