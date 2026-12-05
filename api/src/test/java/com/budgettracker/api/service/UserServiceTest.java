package com.budgettracker.api.service;

import com.budgettracker.api.repository.UserRepository;
import com.budgettracker.api.repository.IdentityRepository;
import com.budgettracker.api.repository.PaycheckRepository;
import com.budgettracker.api.repository.CategoryRepository;
import com.budgettracker.api.entity.User;
import com.budgettracker.api.entity.Role;
import com.budgettracker.api.entity.Category;
import com.budgettracker.api.entity.Identity;
import com.budgettracker.api.entity.IdentityProvider;
import com.budgettracker.api.entity.Paycheck;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock
    private UserRepository userRepository;

    @Mock
    private IdentityRepository identityRepository;

    @Mock
    private PaycheckRepository paycheckRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void getUsersByEmailReturnsMatchingUser() {

        User admin = new User("admin@example.com", "Admin", Role.ADMIN);
        User target = new User("user@example.com", "User", Role.USER);

        Pageable pageable = PageRequest.of(0, 20);

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(admin));

        when(userRepository.findByEmailIgnoreCase("USER@example.com"))
                .thenReturn(Optional.of(target));

        Page<User> result = userService.getUsers(
                1L, "USER@example.com", pageable);

        assertEquals(1, result.getTotalElements());
        assertEquals(target, result.getContent().get(0));
    }
    @Test
    void getUsersByEmailReturnsEmptyPageWhenNotFound() {

        User admin = new User("admin@example.com", "Admin", Role.ADMIN);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        Page<User> result = userService.getUsers(1L, "missing@example.com", PageRequest.of(0, 20));

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }

    @Test
    void getUsersWithoutEmailReturnsAllUsers() {

        User admin = new User("admin@example.com", "Admin", Role.ADMIN);
        User target = new User("user@example.com", "User", Role.USER);

        Pageable pageable = PageRequest.of(0, 20);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        when(userRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(admin, target)));

        Page<User> result = userService.getUsers(1L, null, pageable);

        assertEquals(2, result.getTotalElements());
    }

    @Test
    void getUsersRejectsBlankEmail() {

        User admin = new User("admin@example.com", "Admin", Role.ADMIN);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                userService.getUsers(1L, " ", PageRequest.of(0, 20)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void getUsersRejectsNonAdmin() {

        User user = new User("user@example.com", "User", Role.USER);

        when(userRepository.findById(2L)).thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                userService.getUsers(2L, "target@example.com", PageRequest.of(0, 20)));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());

        verify(userRepository, never()).findByEmailIgnoreCase(anyString());
    }

    @Test
    void getUsersRejectsMissingRequestingUser() {
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                userService.getUsers(1L, null, PageRequest.of(0, 20)));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    }

    @Test
    void adminCanDeleteRegularUser() {

        User admin = new User("admin@example.com", "Admin", Role.ADMIN);
        User target = new User("user@example.com", "User", Role.USER);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        when(userRepository.findById(2L)).thenReturn(Optional.of(target));

        userService.deleteUser(1L, 2L);
        verify(userRepository).delete(target);
    }

    @Test
    void adminCanDeleteOwnAccount() {

        User admin = new User("admin@example.com", "Admin", Role.ADMIN);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        userService.deleteUser(1L, 1L);
        verify(userRepository).delete(admin);
    }

    @Test
    void adminCannotDeleteAnotherAdmin() {

        User admin = new User("admin@example.com", "Admin", Role.ADMIN);
        User target = new User("other@example.com", "Other Admin", Role.ADMIN);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        when(userRepository.findById(2L)).thenReturn(Optional.of(target));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                userService.deleteUser(1L, 2L));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());

        verify(userRepository, never()).delete(any(User.class));
        verifyNoInteractions(identityRepository, paycheckRepository, categoryRepository);
    }

    @Test
    void regularUserCannotDeleteUser() {

        User user = new User("user@example.com", "User", Role.USER);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                userService.deleteUser(1L, 2L));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());

        verify(userRepository, never()).delete(any(User.class));
        verifyNoInteractions(identityRepository, paycheckRepository, categoryRepository);
    }

    @Test
    void deleteUserRejectsMissingTarget() {

        User admin = new User("admin@example.com", "Admin", Role.ADMIN);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        when(userRepository.findById(2L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () ->
                userService.deleteUser(1L, 2L));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(userRepository, never()).delete(any(User.class));
        verifyNoInteractions(identityRepository, paycheckRepository, categoryRepository);
    }

    @Test
    void deleteUserRemovesAssociatedDataAndPreservesCategories() {

        User admin = new User("admin@example.com", "Admin", Role.ADMIN);
        User target = new User("user@example.com", "User", Role.USER);

        Category category = new Category(target, "Groceries");

        Identity identity = new Identity(target, IdentityProvider.GITHUB, "123");

        Paycheck paycheck = new Paycheck(target, new BigDecimal("2000"), new BigDecimal("10"));

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        when(userRepository.findById(2L)).thenReturn(Optional.of(target));

        when(categoryRepository.findAllByCreatedByUser_Id(2L)).thenReturn(List.of(category));

        when(identityRepository.findAllByUser_Id(2L)).thenReturn(List.of(identity));

        when(paycheckRepository.findByUserId(2L)).thenReturn(Optional.of(paycheck));

        userService.deleteUser(1L, 2L);

        assertNull(category.getCreatedByUser());
        assertEquals("Groceries", category.getName());
        assertTrue(category.isActive());

        verify(categoryRepository).saveAll(List.of(category));
        verify(categoryRepository, never()).delete(any(Category.class));

        verify(identityRepository).deleteAll(List.of(identity));
        verify(paycheckRepository).delete(paycheck);
        verify(userRepository).delete(target);
    }


}