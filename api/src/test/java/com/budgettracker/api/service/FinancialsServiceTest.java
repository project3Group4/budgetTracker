package com.budgettracker.api.service;

import com.budgettracker.api.dto.FinancialsRequest;
import com.budgettracker.api.dto.FinancialsResponse;
import com.budgettracker.api.entity.Category;
import com.budgettracker.api.entity.Financials;
import com.budgettracker.api.entity.Paycheck;
import com.budgettracker.api.repository.FinancialsRepository;
import com.budgettracker.api.dto.ExpensePatchRequest;
import com.budgettracker.api.dto.ExpenseRequest;
import com.budgettracker.api.dto.ExpenseResponse;
import com.budgettracker.api.dto.FinancialsPatchRequest;
import com.budgettracker.api.entity.Expense;
import com.budgettracker.api.repository.ExpenseRepository;
import org.mockito.ArgumentCaptor;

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
class FinancialsServiceTest {

    @Mock
    private FinancialsRepository financialsRepository;

    @Mock
    private PaycheckService paycheckService;

    @Mock
    private CategoryService categoryService;
    @Mock
    private ExpenseRepository expenseRepository;

    @InjectMocks
    private FinancialsService financialsService;

    @Test
    void getFinancialsReturnsExistingAllocations() {

        // Arrange
        Paycheck paycheck = mock(Paycheck.class);
        Category category = mock(Category.class);
        Financials financial = mock(Financials.class);

        when(paycheck.getId()).thenReturn(1L);
        when(category.getId()).thenReturn(2L);

        when(financial.getId()).thenReturn(3L);
        when(financial.getPaycheck()).thenReturn(paycheck);
        when(financial.getCategory()).thenReturn(category);
        when(financial.getSetAmount())
                .thenReturn(new BigDecimal("500.00"));

        when(paycheckService.findPaycheck(1L))
                .thenReturn(paycheck);

        when(financialsRepository.findByPaycheckId(1L))
                .thenReturn(List.of(financial));

        // Act
        List<FinancialsResponse> result =
                financialsService.getFinancials(1L);

        // Assert
        assertEquals(1, result.size());
        assertEquals(3L, result.get(0).id());
        assertEquals(1L, result.get(0).paycheckId());
        assertEquals(2L, result.get(0).categoryId());

        assertEquals(
                new BigDecimal("500.00"),
                result.get(0).setAmount()
        );

        verify(paycheckService).findPaycheck(1L);
        verify(financialsRepository).findByPaycheckId(1L);
    }

    @Test
    void getFinancialsReturnsEmptyList() {

        // Arrange
        Paycheck paycheck = mock(Paycheck.class);

        when(paycheck.getId()).thenReturn(1L);

        when(paycheckService.findPaycheck(1L))
                .thenReturn(paycheck);

        when(financialsRepository.findByPaycheckId(1L))
                .thenReturn(List.of());

        // Act
        List<FinancialsResponse> result =
                financialsService.getFinancials(1L);

        // Assert
        assertTrue(result.isEmpty());

        verify(paycheckService).findPaycheck(1L);
        verify(financialsRepository).findByPaycheckId(1L);
    }

    @Test
    void saveFinancialCreatesNewAllocation() {

        // Arrange
        Paycheck paycheck = mock(Paycheck.class);
        Category category = mock(Category.class);

        when(paycheck.getId()).thenReturn(1L);
        when(category.getId()).thenReturn(2L);

        FinancialsRequest request = new FinancialsRequest(
                2L,
                new BigDecimal("500.00")
        );

        when(categoryService.getAvailableCategory(2L))
                .thenReturn(category);

        when(financialsRepository
                .findByPaycheckIdAndCategoryId(1L, 2L))
                .thenReturn(Optional.empty());

        when(financialsRepository.save(any(Financials.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        Financials result =
                financialsService.saveFinancial(paycheck, request);

        // Assert
        assertNotNull(result);
        assertSame(paycheck, result.getPaycheck());
        assertSame(category, result.getCategory());

        assertEquals(
                new BigDecimal("500.00"),
                result.getSetAmount()
        );

        verify(categoryService).getAvailableCategory(2L);

        verify(financialsRepository)
                .findByPaycheckIdAndCategoryId(1L, 2L);

        verify(financialsRepository).save(result);
    }

    @Test
    void saveFinancialUpdatesExistingAllocation() {

        // Arrange
        Paycheck paycheck = mock(Paycheck.class);
        Category category = mock(Category.class);

        when(paycheck.getId()).thenReturn(1L);
        when(category.getId()).thenReturn(2L);

        Financials existingFinancial = new Financials(
                paycheck,
                category,
                new BigDecimal("500.00")
        );

        FinancialsRequest request = new FinancialsRequest(
                2L,
                new BigDecimal("750.00")
        );

        when(categoryService.getAvailableCategory(2L))
                .thenReturn(category);

        when(financialsRepository
                .findByPaycheckIdAndCategoryId(1L, 2L))
                .thenReturn(Optional.of(existingFinancial));

        when(financialsRepository.save(existingFinancial))
                .thenReturn(existingFinancial);

        // Act
        Financials result =
                financialsService.saveFinancial(paycheck, request);

        // Assert
        assertSame(existingFinancial, result);
        assertSame(paycheck, result.getPaycheck());
        assertSame(category, result.getCategory());

        assertEquals(
                new BigDecimal("750.00"),
                result.getSetAmount()
        );

        verify(categoryService).getAvailableCategory(2L);

        verify(financialsRepository)
                .findByPaycheckIdAndCategoryId(1L, 2L);

        verify(financialsRepository).save(existingFinancial);
    }

    @Test
    void getFinancialsRejectsMissingPaycheck() {

        // Arrange
        when(paycheckService.findPaycheck(1L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Paycheck not found"
                ));

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.getFinancials(1L)
        );

        // Assert
        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        assertEquals(
                "Paycheck not found",
                exception.getReason()
        );

        verify(paycheckService).findPaycheck(1L);
        verifyNoInteractions(financialsRepository);
    }

    @Test
    void saveFinancialRejectsMissingCategory() {

        // Arrange
        Paycheck paycheck = mock(Paycheck.class);

        FinancialsRequest request = new FinancialsRequest(
                99L,
                new BigDecimal("500.00")
        );

        when(categoryService.getAvailableCategory(99L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Category not found"
                ));

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.saveFinancial(
                        paycheck, request
                )
        );

        // Assert
        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        assertEquals(
                "Category not found",
                exception.getReason()
        );

        verify(categoryService).getAvailableCategory(99L);
        verifyNoInteractions(financialsRepository);
    }

    @Test
    void saveFinancialRejectsInactiveCategory() {

        // Arrange
        Paycheck paycheck = mock(Paycheck.class);

        FinancialsRequest request = new FinancialsRequest(
                2L,
                new BigDecimal("500.00")
        );

        when(categoryService.getAvailableCategory(2L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Category is inactive"
                ));

        // Act
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.saveFinancial(
                        paycheck, request
                )
        );

        // Assert
        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertEquals(
                "Category is inactive",
                exception.getReason()
        );

        verify(categoryService).getAvailableCategory(2L);
        verifyNoInteractions(financialsRepository);
    }

    // Helper that makes a paycheck for the following tests
    private Paycheck paycheckWithBudget(String amount, String savingsPercent) {
        Paycheck paycheck = mock(Paycheck.class);

        when(paycheck.getId()).thenReturn(1L);
        when(paycheck.getPaycheckAmount()).thenReturn(new BigDecimal(amount));
        when(paycheck.getSavingsPercent()).thenReturn(new BigDecimal(savingsPercent));
        when(paycheckService.findPaycheck(1L)).thenReturn(paycheck);

        return paycheck;
    }

    // An existing allocation with only a set amount for testing
    private Financials allocation(String amount) {
        Financials financial = mock(Financials.class);
        when(financial.getSetAmount()).thenReturn(new BigDecimal(amount));
        return financial;
    }

    @Test
    void createFinancialCreatesNewAllocation() {
        Paycheck paycheck = paycheckWithBudget("2000.00", "10.00");
        Category category = mock(Category.class);

        FinancialsRequest request = new FinancialsRequest(2L, new BigDecimal("500.00"));

        when(financialsRepository.findByPaycheckId(1L)).thenReturn(List.of());
        when(financialsRepository.findByPaycheckIdAndCategoryId(1L, 2L))
                .thenReturn(Optional.empty());
        when(categoryService.getAvailableCategory(2L)).thenReturn(category);
        when(financialsRepository.save(any(Financials.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        FinancialsResponse result = financialsService.createFinancial(1L, request);

        assertEquals(new BigDecimal("500.00"), result.setAmount());

        ArgumentCaptor<Financials> captor = ArgumentCaptor.forClass(Financials.class);
        verify(financialsRepository).save(captor.capture());
        assertSame(paycheck, captor.getValue().getPaycheck());
        assertSame(category, captor.getValue().getCategory());
        assertEquals(new BigDecimal("500.00"), captor.getValue().getSetAmount());
    }

    @Test
    void createFinancialFailsWhenDuplicateCategory() {
        Paycheck paycheck = mock(Paycheck.class);
        Financials existing = mock(Financials.class);

        when(paycheck.getId()).thenReturn(1L);
        when(paycheckService.findPaycheck(1L)).thenReturn(paycheck);
        when(financialsRepository.findByPaycheckIdAndCategoryId(1L, 2L))
                .thenReturn(Optional.of(existing));

        FinancialsRequest request = new FinancialsRequest(2L, new BigDecimal("500.00"));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.createFinancial(1L, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(
                "Cannot post a new financial allocation in a category with an existing financial allocation.",
                exception.getReason()
        );

        verify(financialsRepository, never()).findByPaycheckId(any());
        verify(financialsRepository, never()).save(any(Financials.class));
        verifyNoInteractions(categoryService);
    }

    @Test
    void createFinancialFailsWhenMissingPaycheck() {
        FinancialsRequest request = new FinancialsRequest(2L, new BigDecimal("500.00"));

        when(paycheckService.findPaycheck(1L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Paycheck not found"));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.createFinancial(1L, request)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Paycheck not found", exception.getReason());

        verifyNoInteractions(financialsRepository);
    }


    @Test
    void patchFinancialUpdatesSetAmount() {
        Paycheck paycheck = paycheckWithBudget("2000.00", "10.00"); // available 1800.00
        Category category = mock(Category.class);

        Financials financial = spy(new Financials(paycheck, category, new BigDecimal("500.00")));
        doReturn(10L).when(financial).getId();

        when(financialsRepository.findByIdAndPaycheckId(10L, 1L))
                .thenReturn(Optional.of(financial));
        when(financialsRepository.findByPaycheckId(1L)).thenReturn(List.of(financial));

        FinancialsResponse result = financialsService.patchFinancial(
                10L, 1L, new FinancialsPatchRequest(new BigDecimal("750.00")));

        assertEquals(new BigDecimal("750.00"), result.setAmount());
        assertEquals(new BigDecimal("750.00"), financial.getSetAmount());
    }

    @Test
    void patchFinancialFailsWhenEmptyRequest() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.patchFinancial(10L, 1L, new FinancialsPatchRequest(null))
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verifyNoInteractions(paycheckService);
        verifyNoInteractions(financialsRepository);
    }

    @Test
    void patchFinancialFailsWhenMissingFinancial() {
        Paycheck paycheck = mock(Paycheck.class);
        when(paycheck.getId()).thenReturn(1L);

        when(paycheckService.findPaycheck(1L)).thenReturn(paycheck);
        when(financialsRepository.findByIdAndPaycheckId(10L, 1L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.patchFinancial(
                        10L, 1L, new FinancialsPatchRequest(new BigDecimal("750.00")))
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Financial record not found", exception.getReason());
    }

    @Test
    void createExpenseSavesNewExpense() {
        Financials financial = ownedFinancialWithSetAmount("100.00");

        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExpenseResponse result = financialsService.createExpense(
                10L, 1L, new ExpenseRequest(new BigDecimal("45.00"), "Groceries"));

        assertEquals(new BigDecimal("45.00"), result.amount());
        assertEquals("Groceries", result.description());

        ArgumentCaptor<Expense> captor = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository).save(captor.capture());
        assertSame(financial, captor.getValue().getFinancial());
    }

    @Test
    void createExpenseAllowsMissingDescription() {
        ownedFinancialWithSetAmount("100.00");

        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ExpenseResponse result = financialsService.createExpense(
                10L, 1L, new ExpenseRequest(new BigDecimal("45.00"), null));

        assertEquals(new BigDecimal("45.00"), result.amount());
        assertNull(result.description());
    }

    @Test
    void createExpenseFailsWhenMissingFinancial() {
        Paycheck paycheck = mock(Paycheck.class);
        when(paycheck.getId()).thenReturn(1L);

        when(paycheckService.findPaycheck(1L)).thenReturn(paycheck);
        when(financialsRepository.findByIdAndPaycheckId(10L, 1L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.createExpense(
                        10L, 1L, new ExpenseRequest(new BigDecimal("45.00"), "Groceries"))
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Financial record not found", exception.getReason());

        verifyNoInteractions(expenseRepository);
    }

    // This sets up for patching expense tests
    private Financials ownedFinancial() {
        Paycheck paycheck = mock(Paycheck.class);
        Financials financial = mock(Financials.class);

        when(paycheck.getId()).thenReturn(1L);
        when(financial.getId()).thenReturn(10L);
        when(paycheckService.findPaycheck(1L)).thenReturn(paycheck);
        when(financialsRepository.findByIdAndPaycheckId(10L, 1L))
                .thenReturn(Optional.of(financial));

        return financial;
    }

    // Owned financial with a set amount for testing
    private Financials ownedFinancialWithSetAmount(String setAmount) {
        Paycheck paycheck = mock(Paycheck.class);
        Financials financial = mock(Financials.class);

        when(paycheck.getId()).thenReturn(1L);
        lenient().when(financial.getId()).thenReturn(10L);
        when(financial.getSetAmount()).thenReturn(new BigDecimal(setAmount));
        when(paycheckService.findPaycheck(1L)).thenReturn(paycheck);
        when(financialsRepository.findByIdAndPaycheckId(10L, 1L))
                .thenReturn(Optional.of(financial));

        return financial;
    }

    // Mock expense used only to contribute an amount to the total for testing
    private Expense expenseWithAmount(Long id, String amount) {
        Expense expense = mock(Expense.class);
        lenient().when(expense.getId()).thenReturn(id);
        when(expense.getAmount()).thenReturn(new BigDecimal(amount));
        return expense;
    }

    // Real expense that the patch will actually modify for testing
    private Expense expense(Financials financial, String amount, String description) {
        Expense expense = spy(new Expense(financial, new BigDecimal(amount), description));
        doReturn(11L).when(expense).getId();
        return expense;
    }

    // Real financial with controllable expenses for testing
    private Financials spyFinancial(Paycheck paycheck, String setAmount, Expense... expenses) {
        Financials financial = spy(new Financials(
                paycheck, mock(Category.class), new BigDecimal(setAmount)));
        lenient().doReturn(10L).when(financial).getId();
        lenient().doReturn(List.of(expenses)).when(financial).getExpenses();
        return financial;
    }

    @Test
    void patchExpenseUpdatesBothFields() {
        Financials financial = ownedFinancialWithSetAmount("100.00");
        Expense expense = expense(financial, "45.00", "Groceries");

        when(financial.getExpenses()).thenReturn(List.of(expense));
        when(expenseRepository.findByIdAndFinancialId(11L, 10L))
                .thenReturn(Optional.of(expense));

        ExpenseResponse result = financialsService.patchExpense(
                10L, 11L, 1L, new ExpensePatchRequest(new BigDecimal("60.00"), "Costco"));

        assertEquals(new BigDecimal("60.00"), result.amount());
        assertEquals("Costco", result.description());
        assertEquals(new BigDecimal("60.00"), expense.getAmount());
        assertEquals("Costco", expense.getDescription());
    }

    @Test
    void patchExpenseUpdatesOneParameter() {
        Financials financial = ownedFinancialWithSetAmount("100.00");
        Expense expense = expense(financial, "45.00", "Groceries");

        when(financial.getExpenses()).thenReturn(List.of(expense));
        when(expenseRepository.findByIdAndFinancialId(11L, 10L))
                .thenReturn(Optional.of(expense));

        ExpenseResponse result = financialsService.patchExpense(
                10L, 11L, 1L, new ExpensePatchRequest(new BigDecimal("60.00"), null));

        assertEquals(new BigDecimal("60.00"), result.amount());
        assertEquals("Groceries", result.description());
    }

    @Test
    void patchExpenseFailsWhenEmptyRequest() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.patchExpense(
                        10L, 11L, 1L, new ExpensePatchRequest(null, null))
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verifyNoInteractions(paycheckService);
        verifyNoInteractions(financialsRepository);
        verifyNoInteractions(expenseRepository);
    }

    @Test
    void patchExpenseFailsWhenMissingExpense() {
        ownedFinancial();

        when(expenseRepository.findByIdAndFinancialId(11L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.patchExpense(
                        10L, 11L, 1L, new ExpensePatchRequest(new BigDecimal("60.00"), null))
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Expense not found", exception.getReason());
    }

    @Test
    void patchExpenseFailsWhenMissingFinancial() {
        Paycheck paycheck = mock(Paycheck.class);
        when(paycheck.getId()).thenReturn(1L);

        when(paycheckService.findPaycheck(1L)).thenReturn(paycheck);
        when(financialsRepository.findByIdAndPaycheckId(10L, 1L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.patchExpense(
                        10L, 11L, 1L, new ExpensePatchRequest(new BigDecimal("60.00"), null))
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Financial record not found", exception.getReason());

        verifyNoInteractions(expenseRepository);
    }

    @Test
    void patchFinancialFailsWhenSetAmountBelowExpenses() {
        Paycheck paycheck = paycheckWithBudget("2000.00", "10.00");
        Financials financial = spyFinancial(paycheck, "500.00",
                expenseWithAmount(21L, "200.00"), expenseWithAmount(22L, "150.00")); // 350 total

        when(financialsRepository.findByIdAndPaycheckId(10L, 1L))
                .thenReturn(Optional.of(financial));
        when(financialsRepository.findByPaycheckId(1L)).thenReturn(List.of(financial));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.patchFinancial(
                        10L, 1L, new FinancialsPatchRequest(new BigDecimal("300.00")))
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("Financial allocation cannot go below existing total expenses.",
                exception.getReason());

        verify(financial, never()).updateSetAmount(any(BigDecimal.class));
        assertEquals(new BigDecimal("500.00"), financial.getSetAmount());
    }

    @Test
    void patchFinancialAllowsAnyAmountWhenNoExpenses() {
        Paycheck paycheck = paycheckWithBudget("2000.00", "10.00");
        Financials financial = spyFinancial(paycheck, "500.00");

        when(financialsRepository.findByIdAndPaycheckId(10L, 1L))
                .thenReturn(Optional.of(financial));
        when(financialsRepository.findByPaycheckId(1L)).thenReturn(List.of(financial));

        FinancialsResponse result = financialsService.patchFinancial(
                10L, 1L, new FinancialsPatchRequest(new BigDecimal("1.00")));

        assertEquals(new BigDecimal("1.00"), result.setAmount());
    }

    @Test
    void createFinancialFailsWhenTotalExceedsAvailable() {
        paycheckWithBudget("2000.00", "10.00");
        FinancialsRequest request = new FinancialsRequest(2L, new BigDecimal("801.00"));

        Financials existing = allocation("1000.00");

        when(financialsRepository.findByPaycheckId(1L))
                .thenReturn(List.of(existing));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.createFinancial(1L, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(
                "Financial allocation cannot exceed available paycheck amount after savings",
                exception.getReason()
        );

        verify(financialsRepository, never()).save(any(Financials.class));
        verifyNoInteractions(categoryService);
    }

    @Test
    void createFinancialFailsWhenSingleAllocationExceedsAvailable() {
        paycheckWithBudget("333.33", "10.00");

        FinancialsRequest request = new FinancialsRequest(2L, new BigDecimal("300.01"));

        when(financialsRepository.findByPaycheckId(1L)).thenReturn(List.of());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.createFinancial(1L, request)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verify(financialsRepository, never()).save(any(Financials.class));
    }

    @Test
    void patchFinancialFailsWhenTotalExceedsAvailable() {
        Paycheck paycheck = paycheckWithBudget("2000.00", "10.00");
        Category category = mock(Category.class);

        Financials financial = spy(new Financials(paycheck, category, new BigDecimal("500.00")));
        doReturn(10L).when(financial).getId();

        Financials other = mock(Financials.class);
        when(other.getId()).thenReturn(11L);
        when(other.getSetAmount()).thenReturn(new BigDecimal("1000.00"));

        when(financialsRepository.findByIdAndPaycheckId(10L, 1L))
                .thenReturn(Optional.of(financial));
        when(financialsRepository.findByPaycheckId(1L)).thenReturn(List.of(financial, other));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.patchFinancial(
                        10L, 1L, new FinancialsPatchRequest(new BigDecimal("801.00"))) // 1801
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(
                "Financial allocation cannot exceed available paycheck amount after savings",
                exception.getReason()
        );

        verify(financial, never()).updateSetAmount(any(BigDecimal.class));
        assertEquals(new BigDecimal("500.00"), financial.getSetAmount());
    }

    @Test
    void patchFinancialDoesNotDoubleCountOldAmount() {
        Paycheck paycheck = paycheckWithBudget("2000.00", "10.00");
        Category category = mock(Category.class);

        Financials financial = spy(new Financials(paycheck, category, new BigDecimal("1500.00")));
        doReturn(10L).when(financial).getId();

        Financials other = mock(Financials.class);
        when(other.getId()).thenReturn(11L);
        when(other.getSetAmount()).thenReturn(new BigDecimal("300.00"));

        when(financialsRepository.findByIdAndPaycheckId(10L, 1L))
                .thenReturn(Optional.of(financial));
        when(financialsRepository.findByPaycheckId(1L)).thenReturn(List.of(financial, other));

        FinancialsResponse result = financialsService.patchFinancial(
                10L, 1L, new FinancialsPatchRequest(new BigDecimal("1400.00")));

        assertEquals(new BigDecimal("1400.00"), result.setAmount());
        assertEquals(new BigDecimal("1400.00"), financial.getSetAmount());
    }

    @Test
    void createExpenseFailsWhenTotalExceedsSetAmount() {
        Financials financial = ownedFinancialWithSetAmount("100.00");
        Expense existing = expenseWithAmount(21L, "60.00");

        when(financial.getExpenses()).thenReturn(List.of(existing));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.createExpense(
                        10L, 1L, new ExpenseRequest(new BigDecimal("40.01"), "Gas")) // 100.01
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(expenseRepository, never()).save(any(Expense.class));
    }

    @Test
    void createExpenseFailsWhenSingleExpenseExceedsSetAmount() {
        ownedFinancialWithSetAmount("100.00");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.createExpense(
                        10L, 1L, new ExpenseRequest(new BigDecimal("100.01"), "Rent"))
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(expenseRepository, never()).save(any(Expense.class));
    }


    @Test
    void patchExpenseFailsWhenTotalExceedsSetAmount() {
        Financials financial = ownedFinancialWithSetAmount("100.00");
        Expense expense = expense(financial, "45.00", "Groceries");
        Expense other = expenseWithAmount(12L, "40.00");

        when(financial.getExpenses()).thenReturn(List.of(expense, other));
        when(expenseRepository.findByIdAndFinancialId(11L, 10L))
                .thenReturn(Optional.of(expense));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> financialsService.patchExpense(
                        10L, 11L, 1L, new ExpensePatchRequest(new BigDecimal("60.01"), null))
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());

        verify(expense, never()).updateExpense(any(), any());
        assertEquals(new BigDecimal("45.00"), expense.getAmount());
    }

    @Test
    void patchExpenseDoesNotDoubleCountOldAmount() {
        Financials financial = ownedFinancialWithSetAmount("100.00");
        Expense expense = expense(financial, "90.00", "Groceries");
        Expense other = expenseWithAmount(12L, "10.00");

        when(financial.getExpenses()).thenReturn(List.of(expense, other));
        when(expenseRepository.findByIdAndFinancialId(11L, 10L))
                .thenReturn(Optional.of(expense));

        ExpenseResponse result = financialsService.patchExpense(
                10L, 11L, 1L, new ExpensePatchRequest(new BigDecimal("80.00"), null)); // 80 + 10

        assertEquals(new BigDecimal("80.00"), result.amount());
    }
}