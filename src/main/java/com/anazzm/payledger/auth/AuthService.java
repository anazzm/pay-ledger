package com.anazzm.payledger.auth;

import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import com.anazzm.payledger.common.Times;
import com.anazzm.payledger.security.SecurityProperties;
import com.anazzm.payledger.security.TokenService;
import com.anazzm.payledger.user.Role;
import com.anazzm.payledger.user.User;
import com.anazzm.payledger.user.UserRepository;
import com.anazzm.payledger.user.UserResponse;
import com.anazzm.payledger.wallet.WalletService;
import java.time.Clock;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final WalletService wallets;
    private final PasswordEncoder passwords;
    private final TokenService accessTokens;
    private final RefreshTokenService refreshTokens;
    private final SecurityProperties properties;
    private final Clock clock;
    /** Checked when the email is unknown, so both failures take equally long and reveal nothing. */
    private final String decoyHash;

    AuthService(UserRepository users, WalletService wallets, PasswordEncoder passwords, TokenService accessTokens,
            RefreshTokenService refreshTokens, SecurityProperties properties, Clock clock) {
        this.users = users;
        this.wallets = wallets;
        this.passwords = passwords;
        this.accessTokens = accessTokens;
        this.refreshTokens = refreshTokens;
        this.properties = properties;
        this.clock = clock;
        this.decoyHash = passwords.encode("decoy-password");
    }

    /** The user and their wallet are created together or not at all. */
    @Transactional
    public Session register(RegisterRequest request) {
        String email = normalise(request.email());
        if (users.existsByEmail(email)) {
            throw emailTaken();
        }
        User user;
        try {
            user = users.saveAndFlush(new User(email, passwords.encode(request.password()),
                    request.fullName().strip(), Role.USER, Times.now(clock)));
        } catch (DataIntegrityViolationException e) {
            // Two sign-ups for one email passed the check together; the unique index stopped the second.
            throw emailTaken();
        }
        wallets.open(user);
        log.info("auth.registered userId={}", user.getId());
        return startSession(user);
    }

    @Transactional
    public Session login(LoginRequest request) {
        User user = users.findByEmail(normalise(request.email())).orElse(null);
        boolean matches = passwords.matches(request.password(), user == null ? decoyHash : user.getPasswordHash());
        if (user == null || !matches) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Email or password is incorrect.");
        }
        return startSession(user);
    }

    /** Not transactional: consuming the old token must commit even if a later step fails. */
    public Session refresh(String refreshToken) {
        long userId = refreshTokens.consume(refreshToken);
        User user = users.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND, "This account no longer exists."));
        return startSession(user);
    }

    public void logout(String refreshToken) {
        refreshTokens.revoke(refreshToken);
    }

    private Session startSession(User user) {
        AuthResponse response = new AuthResponse(accessTokens.issueAccessToken(user), "Bearer",
                properties.accessTokenTtl().toSeconds(), UserResponse.of(user));
        return new Session(response, refreshTokens.issue(user.getId()));
    }

    private static String normalise(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static ApiException emailTaken() {
        return new ApiException(ErrorCode.EMAIL_ALREADY_REGISTERED, "An account with this email already exists.");
    }
}
