package com.budgettracker.api.controller;

import com.budgettracker.api.dto.ExpensePatchRequest;
import com.budgettracker.api.dto.ExpenseRequest;
import com.budgettracker.api.dto.ExpenseResponse;
import com.budgettracker.api.dto.FinancialsPatchRequest;
import com.budgettracker.api.dto.FinancialsRequest;
import com.budgettracker.api.dto.FinancialsResponse;
import com.budgettracker.api.service.FinancialsService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

/**
 * The controller for the financials API routes
 */
@RestController
@RequestMapping("/api/v1/user/me/paycheck/financials")
@CrossOrigin(origins = "https://budgettracker-kd20.onrender.com")
public class FinancialsController {
    private final FinancialsService financialsService;

    /**
     * Constructor for controller
     * @param financialsService the service class
     */
    public FinancialsController(FinancialsService financialsService) {
        this.financialsService = financialsService;
    }

    /**
     * Gets the financials for authenticated user for their current paycheck
     * @param jwt user authentication principal
     * @return List of financial responses
     */
    @GetMapping
    public List<FinancialsResponse> getFinancials(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());

        return financialsService.getFinancials(userId);
    }

    /**
     * Creates a new financial, multiple can be made but there shouldn't be more than one per category
     * @param jwt user authentication principal
     * @param request post request
     * @return response entity
     */
    @PostMapping
    public ResponseEntity<FinancialsResponse> createFinancials(@AuthenticationPrincipal Jwt jwt,
                                                               @Valid @RequestBody FinancialsRequest request){
        Long userId = Long.valueOf(jwt.getSubject());
        FinancialsResponse created = financialsService.createFinancial(userId, request);

        return ResponseEntity
                .created(URI.create(
                        "/api/v1/user/me/paycheck/financials/" + created.id()
                ))
                .body(created);
    }

    /**
     * Gets a single financial information for authenticated user for their current paycheck
     * @param financialId the ID of the financial record
     * @param jwt user authentication principal
     * @return A single financial response
     */
    @GetMapping("/{financialId}")
    public FinancialsResponse getFinancialByID(@PathVariable Long financialId, @AuthenticationPrincipal Jwt jwt){
        Long userId = Long.valueOf(jwt.getSubject());

        return financialsService.findFinancialByID(financialId, userId);
    }

    /**
     * Patches the financial's set amount
     * @param financialId the ID of the financial record
     * @param jwt user authentication principal
     * @param request the set amount request
     * @return An updated financial response
     */
    @PatchMapping("/{financialId}")
    public FinancialsResponse patchFinancial(@PathVariable Long financialId,
                                             @AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody FinancialsPatchRequest request){
        Long userId = Long.valueOf(jwt.getSubject());

        return financialsService.patchFinancial(financialId, userId, request);
    }

    /**
     * Deletes a single financial information for authenticated user for current paycheck
     * @param financialId the ID of the financial record
     * @param jwt user authentication principal
     * @return No content response entity
     */
    @DeleteMapping("/{financialId}")
    public ResponseEntity<Void> deleteFinancial(@PathVariable Long financialId, @AuthenticationPrincipal Jwt jwt){
        Long userId = Long.valueOf(jwt.getSubject());

        financialsService.deleteFinancial(financialId, userId);

        return ResponseEntity.noContent().build();
    }

    /**
     * Gets a list of expenses from a single financial information for authenticated user for their current paycheck
     * @param financialId the ID of the financial record
     * @param jwt user authentication principal
     * @return List of expense responses
     */
    @GetMapping("/{financialId}/expenses")
    public List<ExpenseResponse> getExpensesFromFinancialID(@PathVariable Long financialId, @AuthenticationPrincipal Jwt jwt){
        Long userId = Long.valueOf(jwt.getSubject());

        return financialsService.findFinancialByIDReturnExpenses(financialId, userId);
    }

    /**
     * Creates a new expense
     * @param financialId the ID of the financial record it's for
     * @param jwt user authentication principal
     * @param request post request
     * @return response entity
     */
    @PostMapping("/{financialId}/expenses")
    public ResponseEntity<ExpenseResponse> createExpenses(@PathVariable Long financialId,
                                                             @AuthenticationPrincipal Jwt jwt,
                                                             @Valid @RequestBody ExpenseRequest request){
        Long userId = Long.valueOf(jwt.getSubject());
        ExpenseResponse created = financialsService.createExpense(financialId, userId, request);

        return ResponseEntity
                .created(URI.create(
                        "/api/v1/user/me/paycheck/financials/" + financialId + "/expenses/" + created.id()
                ))
                .body(created);
    }

    /**
     * Gets a single expense from a single financial information for authenticated user for their current paycheck
     * @param financialId the ID of the financial record
     * @param expenseId the ID of the expense record
     * @param jwt user authentication principal
     * @return A single expense response
     */
    @GetMapping("/{financialId}/expenses/{expenseId}")
    public ExpenseResponse getExpenseByID(@PathVariable Long financialId, @PathVariable Long expenseId, @AuthenticationPrincipal Jwt jwt){
        Long userId = Long.valueOf(jwt.getSubject());

        return financialsService.findExpenseByID(financialId, expenseId, userId);
    }

    /**
     * Patches an expense's information
     * @param financialId the ID of the financial record
     * @param expenseId the ID of the expense record
     * @param jwt user authentication principal
     * @param request patch request
     * @return An updated expense response
     */
    @PatchMapping("/{financialId}/expenses/{expenseId}")
    public ExpenseResponse patchExpense(@PathVariable Long financialId,
                                        @PathVariable Long expenseId,
                                        @AuthenticationPrincipal Jwt jwt,
                                        @Valid @RequestBody ExpensePatchRequest request){
        Long userId = Long.valueOf(jwt.getSubject());

        return financialsService.patchExpense(financialId, expenseId, userId, request);
    }

    /**
     * Deletes a single expense from a single financial information for authenticated user for current paycheck
     * @param financialId the ID of the financial record
     * @param expenseId the ID of the expense record
     * @param jwt user authentication principal
     * @return No content response entity
     */
    @DeleteMapping("/{financialId}/expenses/{expenseId}")
    public ResponseEntity<Void> deleteExpense(@PathVariable Long financialId, @PathVariable Long expenseId, @AuthenticationPrincipal Jwt jwt){
        Long userId = Long.valueOf(jwt.getSubject());

        financialsService.deleteExpense(financialId, expenseId, userId);

        return ResponseEntity.noContent().build();
    }

}