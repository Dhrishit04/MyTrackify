package com.mytrackify.service;

import com.mytrackify.dto.request.LoginRequest;
import com.mytrackify.dto.request.RegisterRequest;
import com.mytrackify.dto.response.AuthResponse;
import com.mytrackify.entity.AdminUser;
import com.mytrackify.entity.Student;
import com.mytrackify.exception.UnauthorizedException;
import com.mytrackify.notify.MailService;
import com.mytrackify.repository.AdminUserRepository;
import com.mytrackify.repository.StudentRepository;
import com.mytrackify.security.JwtTokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AuthService {

    private final StudentRepository studentRepository;
    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final MailService mailService;
    private static final SecureRandom RANDOM = new SecureRandom();
    static final int RESET_TOKEN_MINUTES = 30;

    public AuthService(StudentRepository studentRepository,
                       AdminUserRepository adminUserRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider tokenProvider,
                       MailService mailService) {
        this.studentRepository = studentRepository;
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.mailService = mailService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (studentRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email already registered");
        }

        Student student = Student.builder()
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .collegeId(request.getCollegeId())
                .graduationYear(request.getGraduationYear())
                .branch(request.getBranch())
                .cgpaRange(request.getCgpaRange())
                .isActive(true)
                .role("STUDENT")
                .build();

        student = studentRepository.save(student);
        if (mailService.isEnabled()) {
            sendVerification(student);
        } else {
            student.setEmailVerifiedAt(LocalDateTime.now()); // no way to deliver a link, so nothing to wait for
        }

        String token = tokenProvider.generateToken(student);

        return AuthResponse.builder()
                .token(token)
                .refreshToken("refresh_" + System.currentTimeMillis())
                .tokenType("Bearer")
                .user(toStudentSummary(student))
                .build();
    }

    public AuthResponse login(LoginRequest request) {
        Student student = studentRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), student.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }
        if (!Boolean.TRUE.equals(student.getIsActive())) {
            throw new UnauthorizedException("Account is disabled");
        }

        String token = tokenProvider.generateToken(student);

        student.setLastLogin(java.time.LocalDateTime.now());
        studentRepository.save(student);

        return AuthResponse.builder()
                .token(token)
                .refreshToken("refresh_" + System.currentTimeMillis())
                .tokenType("Bearer")
                .user(toStudentSummary(student))
                .build();
    }

    /** Emails a new confirmation link; any earlier link stops working. */
    @Transactional
    public void resendVerification(Student student) {
        Student s = studentRepository.findById(student.getId()).orElseThrow();
        if (s.getEmailVerifiedAt() != null) {
            throw new IllegalArgumentException("Your email is already confirmed");
        }
        sendVerification(s);
    }

    @Transactional
    public void verifyEmail(String token) {
        Student s = studentRepository.findByEmailVerifyHash(sha256(token))
                .orElseThrow(() -> new IllegalArgumentException("This confirmation link is invalid or was already used"));
        s.setEmailVerifiedAt(LocalDateTime.now());
        s.setEmailVerifyHash(null);
        studentRepository.save(s);
    }

    private void sendVerification(Student s) {
        String token = newToken();
        s.setEmailVerifyHash(sha256(token));
        studentRepository.save(s);
        mailService.send(s.getEmail(), "Confirm your MyTrackify email",
                "Confirm this is your email to start sharing interview experiences:\n\n"
                        + mailService.url("/verify-email?token=" + token) + "\n\n"
                        + "If you didn't sign up for MyTrackify, ignore this email.");
    }

    private static String newToken() {
        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }

    /**
     * Emails a single-use reset link valid for 30 minutes. Says nothing about whether the
     * account exists: the caller always gets the same answer.
     */
    @Transactional
    public void requestPasswordReset(String email) {
        studentRepository.findByEmail(email).filter(s -> Boolean.TRUE.equals(s.getIsActive())).ifPresent(s -> {
            String token = newToken();
            s.setPasswordResetHash(sha256(token));
            s.setPasswordResetExpiresAt(LocalDateTime.now().plusMinutes(RESET_TOKEN_MINUTES));
            studentRepository.save(s);
            mailService.send(s.getEmail(), "Reset your MyTrackify password",
                    "Someone asked to reset the password for this account. If it was you, choose a new one here "
                            + "(the link works once, for " + RESET_TOKEN_MINUTES + " minutes):\n\n"
                            + mailService.url("/reset-password?token=" + token) + "\n\n"
                            + "If it wasn't you, ignore this email; your password stays the same.");
        });
    }

    /** Sets the new password, spends the token and signs out every existing session. */
    @Transactional
    public void resetPassword(String token, String newPassword) {
        Student s = studentRepository.findByPasswordResetHash(sha256(token))
                .filter(st -> st.getPasswordResetExpiresAt() != null
                        && st.getPasswordResetExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new IllegalArgumentException("This reset link is invalid or has expired"));
        s.setPasswordHash(passwordEncoder.encode(newPassword));
        s.setPasswordResetHash(null);
        s.setPasswordResetExpiresAt(null);
        // Rounded up to the next second: JWT issue times are whole seconds, so a token from earlier
        // in this same second must still count as "before".
        s.setPasswordChangedAt(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).plusSeconds(1));
        studentRepository.save(s);
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every JVM ships SHA-256
        }
    }

    private AuthResponse.StudentSummary toStudentSummary(Student student) {
        AuthResponse.StudentSummary.StudentSummaryBuilder builder = AuthResponse.StudentSummary.builder()
                .id(student.getId())
                .email(student.getEmail())
                .anonymizedId(student.getAnonymizedId())
                .branch(student.getBranch())
                .graduationYear(student.getGraduationYear())
                .cgpaRange(student.getCgpaRange())
                .role(student.getRole())
                .emailVerified(student.getEmailVerifiedAt() != null);

        adminUserRepository.findByStudentId(student.getId()).ifPresent(admin -> {
            if (admin.isAdmin()) {
                builder.isAdmin(true)
                        .adminLevel(admin.getAdminRole().getLevel().name())
                        .adminAccessLevel(admin.getAdminRole().getAccessLevel())
                        .scope(admin.getScope())
                        .permissions(new ArrayList<>(admin.getAdminRole().getPermissions()));
            }
        });

        return builder.build();
    }
}
