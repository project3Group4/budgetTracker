package com.budgettracker.api.service;

import com.budgettracker.api.dto.ExpensePatchRequest;
import com.budgettracker.api.dto.ExpenseRequest;
import com.budgettracker.api.dto.ExpenseResponse;
import com.budgettracker.api.dto.FinancialsPatchRequest;
import com.budgettracker.api.dto.FinancialsRequest;
import com.budgettracker.api.dto.FinancialsResponse;
import com.budgettracker.api.entity.Category;
import com.budgettracker.api.entity.Expense;
import com.budgettracker.api.entity.Financials;
import com.budgettracker.api.entity.Paycheck;
import com.budgettracker.api.repository.ExpenseRepository;
import com.budgettracker.api.repository.FinancialsRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import jakarta.validation.Valid;

/**
 * Service for financials controller
 */
@Service
public class FinancialsService{
    private final FinancialsRepository financialsRepository;
    private final ExpenseRepository expenseRepository;
    private final PaycheckService paycheckService;
    private final CategoryService categoryService;

    /**
     * Constructor for class
     * @param financialsRepository financials repository class
     * @param expenseRepository expense repository class
     * @param paycheckService paycheck service class
     * @param categoryService category service class
     */
    public FinancialsService(FinancialsRepository financialsRepository, ExpenseRepository expenseRepository, PaycheckService paycheckService,
                             CategoryService categoryService){
        this.financialsRepository = financialsRepository;
        this.expenseRepository = expenseRepository;
        this.paycheckService = paycheckService;
        this.categoryService = categoryService;
    }

    /**
     * retrieves all financial allocations saved w/ authenticated user's paycheck
     * @param userId Long
     * @return List of financial responses
     */
    @Transactional(readOnly = true)
    public List<FinancialsResponse> getFinancials(Long userId) {
        Paycheck paycheck = paycheckService.findPaycheck(userId);

        List<Financials> financials = financialsRepository.findByPaycheckId(paycheck.getId());

        List<FinancialsResponse> responses = new ArrayList<>();

        for (Financials financial : financials) {
            responses.add(new FinancialsResponse(financial.getId(), financial.getPaycheck().getId(),
                    financial.getCategory().getId(), financial.getSetAmount()));
        }

        return responses;
    }

    /**
     * Creates a new financial allocation
     * @param userId Long
     * @param request request
     * @return New financials response
     */
    @Transactional
    public FinancialsResponse createFinancial(Long userId, @Valid @RequestBody FinancialsRequest request){
        Paycheck paycheck = paycheckService.findPaycheck(userId);

        if(financialsRepository.findByPaycheckIdAndCategoryId(paycheck.getId(), request.categoryId()).isPresent()){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot post a new financial allocation in a category with an existing financial allocation.");
        }

        BigDecimal paycheckAmount = paycheck.getPaycheckAmount();
        BigDecimal savingsPercent = paycheck.getSavingsPercent();
        BigDecimal savingsAmount = paycheckAmount.multiply(savingsPercent).divide(new BigDecimal("100"),
                2, RoundingMode.HALF_UP);

        BigDecimal availableAmount = paycheckAmount.subtract(savingsAmount);
        BigDecimal totalAllocations = BigDecimal.ZERO;

        List<Financials> financials = financialsRepository.findByPaycheckId(paycheck.getId());

        for (Financials financial : financials) {
            totalAllocations = totalAllocations.add(financial.getSetAmount());
        }

        totalAllocations = totalAllocations.add(request.setAmount());

        if (totalAllocations.compareTo(availableAmount) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Financial allocation cannot " +
                    "exceed available paycheck amount after savings");
        }

        Financials financial = new Financials(
                paycheck,
                categoryService.getAvailableCategory(request.categoryId()),
                request.setAmount()
        );

        return FinancialsResponse.from(financialsRepository.save(financial));
    }

    /**
     * Finds a specific financial allocation saved with the authenticated user's paycheck and financial ID
     * @param financialId Long the ID of the financial item we're looking for
     * @param userId Long the authenticated user's ID
     * @return response with financial information
     */
    @Transactional(readOnly = true)
    public FinancialsResponse findFinancialByID(Long financialId, Long userId) {
        return FinancialsResponse.from(findOwned(financialId, userId));
    }

    /**
     * Updates the set amount in a financial allocation
     * @param financialId Long the ID of the financial item we're looking for
     * @param userId Long the authenticated user's ID
     * @param request Patch request
     * @return update and response with financial information
     */
    @Transactional
    public FinancialsResponse patchFinancial(Long financialId, Long userId, @Valid @RequestBody FinancialsPatchRequest request){
        if(request.setAmount() == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "At least one field must be provided.");
        }

        Financials updatedFinancial = findOwned(financialId, userId);

        BigDecimal setAmount = request.setAmount();

        Paycheck paycheck = updatedFinancial.getPaycheck();

        // Checking to make sure financial allocation doesn't go above paycheck amount
        BigDecimal paycheckAmount = paycheck.getPaycheckAmount();
        BigDecimal savingsPercent = paycheck.getSavingsPercent();
        BigDecimal savingsAmount = paycheckAmount.multiply(savingsPercent).divide(new BigDecimal("100"),
                2, RoundingMode.HALF_UP);

        BigDecimal availableAmount = paycheckAmount.subtract(savingsAmount);
        BigDecimal totalAllocations = BigDecimal.ZERO;

        List<Financials> financials = financialsRepository.findByPaycheckId(paycheck.getId());

        for (Financials financial : financials) {
            if(financial.getId().equals(updatedFinancial.getId())){
                totalAllocations = totalAllocations.add(setAmount);
            } else{
                totalAllocations = totalAllocations.add(financial.getSetAmount());
            }
        }

        if (totalAllocations.compareTo(availableAmount) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Financial allocation cannot " +
                    "exceed available paycheck amount after savings");
        }

        // Checking to make sure financial allocation doesn't go below it's expense amount
        BigDecimal totalExpenses = BigDecimal.ZERO;
        List<Expense> expenses = updatedFinancial.getExpenses();

        for(Expense expense : expenses){
            totalExpenses = totalExpenses.add(expense.getAmount());
        }

        if (totalExpenses.compareTo(setAmount) > 0){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Financial allocation cannot " +
                    "go below existing total expenses.");
        }

        updatedFinancial.updateSetAmount(setAmount);

        return FinancialsResponse.from(updatedFinancial);
    }

    /**
     * Deletes a specific financial allocation
     * @param financialId Long
     * @param userId Long
     */
    @Transactional
    public void deleteFinancial(Long financialId, Long userId) {
        Financials financial = findOwned(financialId, userId);

        financialsRepository.delete(financial);
    }

    /**
     * Finds a specific financial allocation saved with the authenticated user's paycheck and financial ID and then returns the expenses
     * @param financialId Long the ID of the financial item we're looking for
     * @param userId Long the authenticated user's ID
     * @return response with list of expense information
     */
    @Transactional(readOnly = true)
    public List<ExpenseResponse> findFinancialByIDReturnExpenses(Long financialId, Long userId) {
        Financials financial = findOwned(financialId, userId);

        List<Expense> expenses = expenseRepository.findByFinancialId(financial.getId());

        List<ExpenseResponse> responses = new ArrayList<>();

        for (Expense expense : expenses) {
            responses.add(new ExpenseResponse(expense.getId(), expense.getFinancial().getId(), expense.getAmount(),
                    expense.getDescription()));
        }

        return responses;
    }

    /**
     * Creates new expense
     * @param financialId Long the ID of the financial item we're looking for
     * @param userId Long the authenticated user's ID
     * @param request request
     * @return response with new expense
     */
    @Transactional
    public ExpenseResponse createExpense(Long financialId, Long userId, @Valid @RequestBody ExpenseRequest request){
        Financials financial = findOwned(financialId, userId);

        BigDecimal totalExpenses = BigDecimal.ZERO;
        List<Expense> expenses = financial.getExpenses();

        for(Expense expense : expenses){
            totalExpenses = totalExpenses.add(expense.getAmount());
        }
        totalExpenses = totalExpenses.add(request.amount());

        if (totalExpenses.compareTo(financial.getSetAmount()) > 0){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Total expenses cannot exceed the financial allocation");
        }

        Expense newExpense = new Expense(
                financial,
                request.amount(),
                request.description()
        );

        return ExpenseResponse.from(expenseRepository.save(newExpense));
    }

    /**
     * Finds a specific financial allocation saved with the authenticated user's paycheck and financial ID and then returns a single expense from ID
     * @param financialId Long the ID of the financial item we're looking for
     * @param expenseId Long the ID of the expense item we're looking for
     * @param userId Long the authenticated user's ID
     * @return expense response
     */
    @Transactional(readOnly = true)
    public ExpenseResponse findExpenseByID(Long financialId, Long expenseId, Long userId) {
        Financials financial = findOwned(financialId, userId);
        Expense expense = expenseRepository
                .findByIdAndFinancialId(expenseId, financial.getId())
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));
        return ExpenseResponse.from(expense);
    }

    /**
     * Updates the amount in an expense
     * @param financialId Long the ID of the financial item we're looking for
     * @param expenseId Long the ID of the expense item we're looking for
     * @param userId Long the authenticated user's ID
     * @param request Patch request
     * @return update and response with new information
     */
    @Transactional
    public ExpenseResponse patchExpense(Long financialId, Long expenseId, Long userId, @Valid @RequestBody ExpensePatchRequest request){
        if(request.amount() == null && request.description() == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "At least one field must be provided.");
        }

        Financials financial = findOwned(financialId, userId);
        Expense updatedExpense = expenseRepository
                .findByIdAndFinancialId(expenseId, financial.getId())
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));

        BigDecimal amount = request.amount() != null
                ? request.amount() : updatedExpense.getAmount();
        String description = request.description() != null
                ? request.description() : updatedExpense.getDescription();

        if(request.amount() != null){
            BigDecimal totalExpenses = BigDecimal.ZERO;
            List<Expense> expenses = financial.getExpenses();

            for(Expense expense : expenses){
                if(expense.getId().equals(updatedExpense.getId())){
                    totalExpenses = totalExpenses.add(amount);
                } else{
                    totalExpenses = totalExpenses.add(expense.getAmount());
                }
            }

            if (totalExpenses.compareTo(financial.getSetAmount()) > 0){
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Total expenses cannot exceed the financial allocation");
            }
        }

        updatedExpense.updateExpense(amount, description);

        return ExpenseResponse.from(updatedExpense);
    }

    /**
     * Deletes a specific expense
     * @param financialId Long
     * @param expenseId Long
     * @param userId Long
     */
    @Transactional
    public void deleteExpense(Long financialId, Long expenseId, Long userId){
        Financials financial = findOwned(financialId, userId);
        Expense expense = expenseRepository
                .findByIdAndFinancialId(expenseId, financial.getId())
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));

        expenseRepository.delete(expense);
    }

    /**
     * saves or updates an individual category's budget allocation
     * @param paycheck Paycheck object
     * @param request Financials request object
     * @return saved financial entity object
     */
    @Transactional
    public Financials saveFinancial(Paycheck paycheck, FinancialsRequest request){
        Category category = categoryService.getAvailableCategory(request.categoryId());

        Financials financial = financialsRepository.findByPaycheckIdAndCategoryId(paycheck.getId(),
                category.getId()).orElse(null);

        if(financial == null){
            financial = new Financials(paycheck, category, request.setAmount());
        }else{
            financial.updateSetAmount(request.setAmount());
        }

        return financialsRepository.save(financial);
    }

    /**
     * Checks if the user owns the financial record we're looking for
     * @param financialId Long
     * @param userId Long
     * @return financials repository object or a NOT FOUND
     */
    private Financials findOwned(Long financialId, Long userId){
        Paycheck paycheck = paycheckService.findPaycheck(userId);

        return financialsRepository
                .findByIdAndPaycheckId(financialId, paycheck.getId())
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Financial record not found"));
    }
}
