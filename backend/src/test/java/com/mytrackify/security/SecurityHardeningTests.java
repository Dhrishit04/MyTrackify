package com.mytrackify.security;

import com.mytrackify.entity.AdminUser;
import com.mytrackify.entity.Student;
import com.mytrackify.enums.AdminLevel;
import com.mytrackify.repository.AdminRoleRepository;
import com.mytrackify.repository.AdminUserRepository;
import com.mytrackify.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Regression tests for the security review fixes. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class SecurityHardeningTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private StudentRepository studentRepository;
    @Autowired private AdminUserRepository adminUserRepository;
    @Autowired private AdminRoleRepository adminRoleRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtTokenProvider tokenProvider;

    @BeforeEach
    void clean() {
        adminUserRepository.deleteAll();
        studentRepository.deleteAll();
    }

    private Student student(String email, boolean active) {
        return studentRepository.save(Student.builder()
                .email(email).passwordHash(passwordEncoder.encode("password1"))
                .collegeId("C").graduationYear(2025).branch("CSE")
                .anonymizedId("ID_" + email).isActive(active).role("STUDENT").build());
    }

    @Test
    void actuatorMetricsNotPublic_healthIs() throws Exception {
        mockMvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void moderatorCanReachFlagEndpoint() throws Exception {
        Student s = student("mod2@test.com", true);
        adminUserRepository.save(AdminUser.builder().student(s).scope("ALL").isActive(true)
                .adminRole(adminRoleRepository.findByLevel(AdminLevel.MODERATOR).orElseThrow()).build());
        // Passes URL gate + aspect; 404 because experience 999 doesn't exist (was 403 before the fix).
        mockMvc.perform(post("/api/v1/admin/experiences/999/flag")
                        .header("Authorization", "Bearer " + tokenProvider.generateToken(s))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"spam\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void inactiveStudentTokenAndLoginRejected() throws Exception {
        Student s = student("gone@test.com", false);
        mockMvc.perform(post("/api/v1/experiences")
                        .header("Authorization", "Bearer " + tokenProvider.generateToken(s))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"gone@test.com\",\"password\":\"password1\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginIsRateLimited() throws Exception {
        String body = "{\"email\":\"brute@test.com\",\"password\":\"wrongpass\"}";
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void errorsDontLeakInternals() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{bad json"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString("com.fasterxml"))));
    }
}
