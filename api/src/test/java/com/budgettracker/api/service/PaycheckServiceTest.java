package com.budgettracker.api.service;

import com.budgettracker.api.dto.PaycheckPatchRequest;
import com.budgettracker.api.dto.PaycheckRequest;
import com.budgettracker.api.dto.PaycheckResponse;
import com.budgettracker.api.entity.Financials;
import com.budgettracker.api.entity.Paycheck;
import com.budgettracker.api.entity.User;
import com.budgettracker.api.entity.Role;
import com.budgettracker.api.repository.PaycheckRepository;
import com.budgettracker.api.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaycheckServiceTest {

    @Mock
    private PaycheckRepository paycheckRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private PaycheckService paycheckService;

    @Test
    void getPaycheckReturnsExistingPaycheck() {

        // Arrange
        Paycheck paycheck = mock(Paycheck.class);

        when(paycheck.getId()).thenReturn(1L);

        when(paycheck.getPaycheckAmount())
                .thenReturn(new BigDecimal("2500.00"));

        when(paycheck.getSavingsPercent())
                .thenReturn(new BigDecimal("10.00"));

        when(paycheckRepository.findByUserId(1L))
                .thenReturn(Optional.of(paycheck));

        // Act
        PaycheckResponse result = paycheckService.getPaycheck(1L);

        // Assert
        assertEquals(1L, result.id());
        assertEquals(new BigDecimal("2500.00"), result.paycheckAmount());
        assertEquals(new BigDecimal("10.00"), result.savingsPercent());

        verify(paycheckRepository).findByUserId(1L);
    }

    @Test
    void savePaycheckWithResultCreatesNewPaycheck() {

        // Arrange
        User user = new User(
                "test@example.com",
                "Test User",
                Role.USER
        );

        PaycheckRequest request = new PaycheckRequest(
                new BigDecimal("2500.00"),
                new BigDecimal("10.00")
        );

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(paycheckRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        when(paycheckRepository.save(any(Paycheck.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        PaycheckService.PaycheckSaveResult result =
                paycheckService.savePaycheckWithResult(1L, request);

        // Assert
        assertTrue(result.created());
        assertSame(user, result.paycheck().getUser());

        assertEquals(
                new BigDecimal("2500.00"),
                result.paycheck().getPaycheckAmount()
        );

        assertEquals(
                new BigDecimal("10.00"),
                result.paycheck().getSavingsPercent()
        );

        verify(userRepository).findById(1L);
        verify(paycheckRepository).findByUserId(1L);
        verify(paycheckRepository).save(any(Paycheck.class));
    }

    @Test
    void savePaycheckWithResultUpdatesExistingPaycheck() {

        // Arrange
        User user = new User(
                "test@example.com",
                "Test User",
                Role.USER
        );

        Paycheck existingPaycheck = new Paycheck(
                user,
                new BigDecimal("2500.00"),
                new BigDecimal("10.00")
        );

        PaycheckRequest request = new PaycheckRequest(
                new BigDecimal("3000.00"),
                new BigDecimal("20.00")
        );

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(paycheckRepository.findByUserId(1L))
                .thenReturn(Optional.of(existingPaycheck));

        when(paycheckRepository.save(existingPaycheck))
                .thenReturn(existingPaycheck);

        // Act
        PaycheckService.PaycheckSaveResult result =
                paycheckService.savePaycheckWithResult(1L, request);

        // Assert
        assertFalse(result.created());
        assertSame(existingPaycheck, result.paycheck());
        assertSame(user, result.paycheck().getUser());

        assertEquals(
                new BigDecimal("3000.00"),
                result.paycheck().getPaycheckAmount()
        );

        assertEquals(
                new BigDecimal("20.00"),
                result.paycheck().getSavingsPercent()
        );

        verify(userRepository).findById(1L);
        verify(paycheckRepository).findByUserId(1L);
        verify(paycheckRepository).save(existingPaycheck);
    }

    @Test
    void savePaycheckRejectsMissingUser() {

        // Arrange
        PaycheckRequest request = new PaycheckRequest(
                new BigDecimal("2500.00"),
                new BigDecimal("10.00")
        );

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paycheckService.savePaycheckWithResult(99L, request)
        );

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("User not found", exception.getReason());

        verify(userRepository).findById(99L);
        verifyNoInteractions(paycheckRepository);
    }

    @Test
    void getPaycheckRejectsMissingPaycheck() {

        // Arrange
        when(paycheckRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paycheckService.getPaycheck(1L)
        );

        // Assert
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Paycheck not found", exception.getReason());

        verify(paycheckRepository).findByUserId(1L);
    }


    @Test
    void savePaycheckReturnsSavedPaycheck() {

        // Arrange
        User user = new User(
                "test@example.com",
                "Test User",
                Role.USER
        );

        PaycheckRequest request = new PaycheckRequest(
                new BigDecimal("2500.00"),
                new BigDecimal("10.00")
        );

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(paycheckRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        when(paycheckRepository.save(any(Paycheck.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        Paycheck result = paycheckService.savePaycheck(1L, request);

        // Assert
        assertNotNull(result);
        assertSame(user, result.getUser());

        assertEquals(
                new BigDecimal("2500.00"),
                result.getPaycheckAmount()
        );

        assertEquals(
                new BigDecimal("10.00"),
                result.getSavingsPercent()
        );

        verify(paycheckRepository).save(result);
    }

    // Real paycheck whose financials list is controlled by the test (for testing patch paycheck)
    private Paycheck paycheckWith(String amount, String savingsPercent, Financials... allocations) {
        User user = new User("test@example.com", "Test User", Role.USER);
        Paycheck paycheck = spy(new Paycheck(
                user, new BigDecimal(amount), new BigDecimal(savingsPercent)));
        doReturn(List.of(allocations)).when(paycheck).getFinancials();
        return paycheck;
    }

    // helper for testing patch paycheck
    private Financials allocation(String amount) {
        Financials financial = mock(Financials.class);
        when(financial.getSetAmount()).thenReturn(new BigDecimal(amount));
        return financial;
    }

    @Test
    void patchPaycheckUpdatesBothFields() {
        Paycheck existingPaycheck = paycheckWith("2500.00", "10.00");

        PaycheckPatchRequest request = new PaycheckPatchRequest(
                new BigDecimal("3000.00"),
                new BigDecimal("20.00")
        );

        when(paycheckRepository.findByUserId(1L))
                .thenReturn(Optional.of(existingPaycheck));

        PaycheckResponse result = paycheckService.patchPaycheck(1L, request);

        assertEquals(new BigDecimal("3000.00"), result.paycheckAmount());
        assertEquals(new BigDecimal("20.00"), result.savingsPercent());

        verify(paycheckRepository).findByUserId(1L);
    }

    @Test
    void patchPaycheckUpdatesWhenOnlyOneUpdate() {
        Paycheck existingPaycheck = paycheckWith("2500.00", "10.00");

        PaycheckPatchRequest request = new PaycheckPatchRequest(
                new BigDecimal("3000.00"),
                null
        );

        when(paycheckRepository.findByUserId(1L))
                .thenReturn(Optional.of(existingPaycheck));

        PaycheckResponse result = paycheckService.patchPaycheck(1L, request);

        assertEquals(new BigDecimal("3000.00"), result.paycheckAmount());
        assertEquals(new BigDecimal("10.00"), result.savingsPercent());
    }

    @Test
    void patchPaycheckRejectsEmptyRequest() {
        PaycheckPatchRequest request = new PaycheckPatchRequest(null, null);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paycheckService.patchPaycheck(1L, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verifyNoInteractions(paycheckRepository);
    }

    @Test
    void patchPaycheckRejectsMissingPaycheck() {
        PaycheckPatchRequest request = new PaycheckPatchRequest(
                new BigDecimal("3000.00"),
                null
        );

        when(paycheckRepository.findByUserId(1L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paycheckService.patchPaycheck(1L, request)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Paycheck not found", exception.getReason());

        verify(paycheckRepository).findByUserId(1L);
    }

    @Test
    void patchPaycheckFailsWhenLoweredAmountDropsBelowAllocations() {
        Financials allocation = allocation("1000.00");
        Paycheck existingPaycheck = paycheckWith("2000.00", "10.00", allocation);

        PaycheckPatchRequest request = new PaycheckPatchRequest(new BigDecimal("1000.00"), null);

        when(paycheckRepository.findByUserId(1L))
                .thenReturn(Optional.of(existingPaycheck));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paycheckService.patchPaycheck(1L, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verify(existingPaycheck, never())
                .updatePaycheck(any(BigDecimal.class), any(BigDecimal.class));
        assertEquals(new BigDecimal("2000.00"), existingPaycheck.getPaycheckAmount());
        assertEquals(new BigDecimal("10.00"), existingPaycheck.getSavingsPercent());
    }

    @Test
    void patchPaycheckFailsWhenRaisedSavingsPercentDropsBelowAllocations() {
        Financials allocation = allocation("1500.00");
        Paycheck existingPaycheck = paycheckWith("2000.00", "10.00", allocation);

        PaycheckPatchRequest request = new PaycheckPatchRequest(null, new BigDecimal("30.00"));

        when(paycheckRepository.findByUserId(1L))
                .thenReturn(Optional.of(existingPaycheck));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paycheckService.patchPaycheck(1L, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verify(existingPaycheck, never())
                .updatePaycheck(any(BigDecimal.class), any(BigDecimal.class));
        assertEquals(new BigDecimal("10.00"), existingPaycheck.getSavingsPercent());
    }

}