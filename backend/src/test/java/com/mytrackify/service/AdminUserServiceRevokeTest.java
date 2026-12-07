package com.mytrackify.service;

import com.mytrackify.entity.AdminUser;
import com.mytrackify.entity.Student;
import com.mytrackify.exception.ForbiddenException;
import com.mytrackify.repository.AdminUserRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class AdminUserServiceRevokeTest {

    @Test
    void adminCannotRevokeOwnRole() {
        AdminUserRepository repo = mock(AdminUserRepository.class);
        AdminUserService service = new AdminUserService(repo, null, null, null, null, null, null, null, null, null);
        AdminUser self = AdminUser.builder().student(Student.builder().id(7L).build()).build();

        assertThrows(ForbiddenException.class, () -> service.revokeRole(7L, "oops", self));
        verifyNoInteractions(repo);
    }
}
