package com.mytrackify.security;

import com.mytrackify.entity.Student;
import com.mytrackify.notify.MailService;
import com.mytrackify.repository.AdminUserRepository;
import com.mytrackify.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Rate limits on the public auth endpoints, and the forgot-password flow. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AuthAbuseTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private StudentRepository studentRepository;
    @Autowired private AdminUserRepository adminUserRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtTokenProvider tokenProvider;
    @MockitoBean private MailService mailService;

    @BeforeEach
    void clean() {
        adminUserRepository.deleteAll();
        studentRepository.deleteAll();
        when(mailService.url(anyString())).thenAnswer(i -> "http://app" + i.getArgument(0));
        when(mailService.send(anyString(), anyString(), anyString())).thenReturn(true);
    }

    private Student student(String email) {
        return studentRepository.save(Student.builder()
                .email(email).passwordHash(passwordEncoder.encode("oldpass1"))
                .collegeId("C").graduationYear(2025).branch("CSE")
                .anonymizedId("ID_" + email).isActive(true).role("STUDENT")
                .emailVerifiedAt(LocalDateTime.now()).build());
    }

    /** Each test uses its own client address so limits don't leak between tests. */
    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder req, String ip, String body) {
        return req.contentType(MediaType.APPLICATION_JSON).content(body)
                .with(r -> { r.setRemoteAddr(ip); return r; });
    }

    @Test
    void registerIsLimitedPerAddress() throws Exception {
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(json(post("/api/v1/auth/register"), "10.0.0.1", """
                    {"email":"r%d@test.com","password":"secret1","collegeId":"C","graduationYear":2026,"branch":"CSE"}
                    """.formatted(i))).andExpect(status().isCreated());
        }
        mockMvc.perform(json(post("/api/v1/auth/register"), "10.0.0.1", """
                {"email":"r10@test.com","password":"secret1","collegeId":"C","graduationYear":2026,"branch":"CSE"}
                """)).andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"));
        // Another address isn't affected
        mockMvc.perform(json(post("/api/v1/auth/register"), "10.0.0.2", """
                {"email":"r11@test.com","password":"secret1","collegeId":"C","graduationYear":2026,"branch":"CSE"}
                """)).andExpect(status().isCreated());
    }

    @Test
    void loginIsLimitedPerAddressAcrossDifferentEmails() throws Exception {
        for (int i = 0; i < 30; i++) {
            mockMvc.perform(json(post("/api/v1/auth/login"), "10.0.1.1",
                    "{\"email\":\"spray" + i + "@test.com\",\"password\":\"guess12\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(json(post("/api/v1/auth/login"), "10.0.1.1",
                "{\"email\":\"spray30@test.com\",\"password\":\"guess12\"}")).andExpect(status().isTooManyRequests());
    }

    @Test
    void loggingExperiencesIsLimitedPerStudent() throws Exception {
        String token = tokenProvider.generateToken(student("poster@test.com"));
        String body = """
                {"companyId":999999,"applicationDate":"2026-01-10","finalOutcome":"Rejected",
                 "rounds":[{"roundNumber":1,"outcome":"Rejected","questionsAsked":"q"}]}""";
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(json(post("/api/v1/experiences"), "10.0.2.1", body).header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound()); // past the limiter; company 999999 doesn't exist
        }
        mockMvc.perform(json(post("/api/v1/experiences"), "10.0.2.1", body).header("Authorization", "Bearer " + token))
                .andExpect(status().isTooManyRequests());
    }

    private String requestResetAndCaptureToken(String email, String ip) throws Exception {
        mockMvc.perform(json(post("/api/v1/auth/forgot-password"), ip, "{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk());
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(mailService).send(eq(email), eq("Reset your MyTrackify password"), body.capture());
        Matcher m = Pattern.compile("http://app/reset-password\\?token=([A-Za-z0-9_-]+)").matcher(body.getValue());
        assertTrue(m.find(), body.getValue());
        return m.group(1);
    }

    @Test
    void passwordResetChangesPasswordSignsOutOldSessionsAndWorksOnce() throws Exception {
        Student s = student("forgot@test.com");
        String oldSession = tokenProvider.generateToken(s);
        String token = requestResetAndCaptureToken("forgot@test.com", "10.0.3.1");
        assertNotEquals(token, studentRepository.findById(s.getId()).orElseThrow().getPasswordResetHash()); // only the hash is stored

        mockMvc.perform(json(post("/api/v1/auth/reset-password"), "10.0.3.1",
                "{\"token\":\"" + token + "\",\"password\":\"newpass1\"}")).andExpect(status().isOk());

        mockMvc.perform(json(post("/api/v1/auth/login"), "10.0.3.1",
                "{\"email\":\"forgot@test.com\",\"password\":\"oldpass1\"}")).andExpect(status().isUnauthorized());
        mockMvc.perform(json(post("/api/v1/auth/login"), "10.0.3.1",
                "{\"email\":\"forgot@test.com\",\"password\":\"newpass1\"}")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/experiences/mine").header("Authorization", "Bearer " + oldSession))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(json(post("/api/v1/auth/reset-password"), "10.0.3.1",
                "{\"token\":\"" + token + "\",\"password\":\"another1\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void expiredResetLinkIsRejected() throws Exception {
        Student s = student("late@test.com");
        String token = requestResetAndCaptureToken("late@test.com", "10.0.4.1");
        s = studentRepository.findById(s.getId()).orElseThrow();
        s.setPasswordResetExpiresAt(LocalDateTime.now().minusMinutes(1));
        studentRepository.save(s);

        mockMvc.perform(json(post("/api/v1/auth/reset-password"), "10.0.4.1",
                "{\"token\":\"" + token + "\",\"password\":\"newpass1\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void unknownEmailGetsTheSameAnswerAndNoEmail() throws Exception {
        mockMvc.perform(json(post("/api/v1/auth/forgot-password"), "10.0.5.1", "{\"email\":\"nobody@test.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("If that email has an account, a reset link is on its way."));
        verify(mailService, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void forgotPasswordIsLimitedPerEmail() throws Exception {
        student("spam@test.com");
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(json(post("/api/v1/auth/forgot-password"), "10.0.6." + i, "{\"email\":\"spam@test.com\"}"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(json(post("/api/v1/auth/forgot-password"), "10.0.6.9", "{\"email\":\"spam@test.com\"}"))
                .andExpect(status().isTooManyRequests());
        verify(mailService, times(3)).send(eq("spam@test.com"), anyString(), anyString());
    }
}
