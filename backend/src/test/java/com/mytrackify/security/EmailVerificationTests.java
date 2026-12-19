package com.mytrackify.security;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** New accounts confirm their email before they can share experiences. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class EmailVerificationTests {

    private static final String SUBJECT = "Confirm your MyTrackify email";
    private static final String EXPERIENCE = """
            {"companyId":999999,"applicationDate":"2026-01-10","finalOutcome":"Rejected",
             "rounds":[{"roundNumber":1,"outcome":"Rejected","questionsAsked":"q"}]}""";

    @Autowired private MockMvc mockMvc;
    @Autowired private StudentRepository studentRepository;
    @Autowired private AdminUserRepository adminUserRepository;
    @MockitoBean private MailService mailService;

    @BeforeEach
    void clean() {
        adminUserRepository.deleteAll();
        studentRepository.deleteAll();
        when(mailService.isEnabled()).thenReturn(true);
        when(mailService.url(anyString())).thenAnswer(i -> "http://app" + i.getArgument(0));
        when(mailService.send(anyString(), anyString(), anyString())).thenReturn(true);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder req, String ip, String body) {
        return req.contentType(MediaType.APPLICATION_JSON).content(body)
                .with(r -> { r.setRemoteAddr(ip); return r; });
    }

    /** Registers and returns the session token. */
    private String register(String email, String ip) throws Exception {
        String res = mockMvc.perform(json(post("/api/v1/auth/register"), ip, """
                        {"email":"%s","password":"secret1","collegeId":"C","graduationYear":2026,"branch":"CSE"}
                        """.formatted(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$.data.token");
    }

    private String lastLinkSentTo(String email, int sendsSoFar) {
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(mailService, times(sendsSoFar)).send(eq(email), eq(SUBJECT), body.capture());
        Matcher m = Pattern.compile("http://app/verify-email\\?token=([A-Za-z0-9_-]+)").matcher(body.getValue());
        assertTrue(m.find(), body.getValue());
        return m.group(1);
    }

    private void verifyEmail(String token, int expectedStatus) throws Exception {
        mockMvc.perform(json(post("/api/v1/auth/verify-email"), "10.1.0.1", "{\"token\":\"" + token + "\"}"))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void newAccountMustConfirmItsEmailBeforeSharingExperiences() throws Exception {
        String session = register("new@test.com", "10.1.1.1");
        assertNull(studentRepository.findByEmail("new@test.com").orElseThrow().getEmailVerifiedAt());

        mockMvc.perform(json(post("/api/v1/experiences"), "10.1.1.1", EXPERIENCE).header("Authorization", "Bearer " + session))
                .andExpect(status().isForbidden());

        String token = lastLinkSentTo("new@test.com", 1);
        verifyEmail(token, 200);
        assertNotNull(studentRepository.findByEmail("new@test.com").orElseThrow().getEmailVerifiedAt());
        verifyEmail(token, 400); // single use

        // Same session, now allowed: 404 because company 999999 doesn't exist
        mockMvc.perform(json(post("/api/v1/experiences"), "10.1.1.1", EXPERIENCE).header("Authorization", "Bearer " + session))
                .andExpect(status().isNotFound());
    }

    @Test
    void loginTellsTheAppWhetherTheEmailIsConfirmed() throws Exception {
        register("flag@test.com", "10.1.2.1");
        String login = "{\"email\":\"flag@test.com\",\"password\":\"secret1\"}";
        mockMvc.perform(json(post("/api/v1/auth/login"), "10.1.2.1", login))
                .andExpect(jsonPath("$.data.user.emailVerified").value(false));

        verifyEmail(lastLinkSentTo("flag@test.com", 1), 200);
        mockMvc.perform(json(post("/api/v1/auth/login"), "10.1.2.1", login))
                .andExpect(jsonPath("$.data.user.emailVerified").value(true));
    }

    @Test
    void resendingReplacesTheOldLink() throws Exception {
        String session = register("again@test.com", "10.1.3.1");
        String first = lastLinkSentTo("again@test.com", 1);

        mockMvc.perform(post("/api/v1/students/me/verification-email").header("Authorization", "Bearer " + session))
                .andExpect(status().isOk());
        String second = lastLinkSentTo("again@test.com", 2);

        verifyEmail(first, 400);
        verifyEmail(second, 200);
        mockMvc.perform(post("/api/v1/students/me/verification-email").header("Authorization", "Bearer " + session))
                .andExpect(status().isBadRequest()); // already confirmed
    }

    @Test
    void withoutEmailDeliveryAccountsAreConfirmedStraightAway() throws Exception {
        when(mailService.isEnabled()).thenReturn(false); // nobody could ever receive the link
        register("offline@test.com", "10.1.4.1");

        assertNotNull(studentRepository.findByEmail("offline@test.com").orElseThrow().getEmailVerifiedAt());
        verify(mailService, never()).send(anyString(), anyString(), anyString());
    }
}
