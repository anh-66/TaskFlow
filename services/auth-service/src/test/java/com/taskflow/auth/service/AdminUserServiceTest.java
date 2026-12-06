package com.taskflow.auth.service;

import com.taskflow.auth.entity.PlatformRole;
import com.taskflow.auth.entity.UserStatus;
import com.taskflow.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserServiceTest {
    @Test
    void escapesLikeWildcardsAndUsesDescendingAllowedSort() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of()));
        AdminUserService service = new AdminUserService(repository);

        service.list("a%_\\b", UserStatus.ACTIVE, PlatformRole.USER,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2), 1, 100, "email");

        assertEquals("a\\%\\_\\\\b", AdminUserService.escapeLike("a%_\\b"));
        org.mockito.ArgumentCaptor<PageRequest> pageCaptor =
                org.mockito.ArgumentCaptor.forClass(PageRequest.class);
        verify(repository).findAll(any(Specification.class), pageCaptor.capture());
        assertEquals(1, pageCaptor.getValue().getPageNumber());
        assertEquals(100, pageCaptor.getValue().getPageSize());
        assertEquals(Sort.Direction.DESC, pageCaptor.getValue().getSort().getOrderFor("email").getDirection());
    }

    @Test
    void rejectsUnsupportedSortAndExcessivePageSize() {
        AdminUserService service = new AdminUserService(mock(UserRepository.class));
        assertThrows(IllegalArgumentException.class,
                () -> service.list(null, null, null, null, null, 0, 101, "createdAt"));
        assertThrows(IllegalArgumentException.class,
                () -> service.list(null, null, null, null, null, 0, 20, "passwordHash"));
    }
}
