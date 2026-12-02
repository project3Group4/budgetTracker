package com.budgettracker.api.controller;

import com.budgettracker.api.dto.ExpenseResponse;
import com.budgettracker.api.dto.FinancialsResponse;
import com.budgettracker.api.security.SecurityConfig;
import com.budgettracker.api.service.FinancialsService;
import com.budgettracker.api.dto.ExpensePatchRequest;
import com.budgettracker.api.dto.ExpenseRequest;
import com.budgettracker.api.dto.FinancialsPatchRequest;
import com.budgettracker.api.dto.FinancialsRequest;
import org.springframework.http.MediaType;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@WebMvcTest(FinancialsController.class)
@Import(SecurityConfig.class)
public class FinancialControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FinancialsService financialsService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static RequestPostProcessor asUser() {
        return jwt().jwt(j -> j.subject("5"));
    }

    @Test
    void getFinancialsReturnsIntendedResult() throws Exception{
       FinancialsResponse mockFinancial = new FinancialsResponse(1L, 2L, 3L, new BigDecimal("1200.00"));
       when(financialsService.getFinancials(5L))
               .thenReturn(List.of(mockFinancial));

       mockMvc.perform(get("/api/v1/user/me/paycheck/financials").with(asUser()))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getFinancialsWithoutAuthNotAllowed() throws Exception{
        mockMvc.perform(get("/api/v1/user/me/paycheck/financials"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(financialsService);
    }

    @Test
    void getFinancialById() throws Exception{
        FinancialsResponse mockFinancial = new FinancialsResponse(1L, 2L, 3L, new BigDecimal("1200.00"));
        when(financialsService.findFinancialByID(1L, 5L))
                .thenReturn(mockFinancial);

        mockMvc.perform(get("/api/v1/user/me/paycheck/financials/1").with(asUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1L));
    }

    @Test
    void getFinancialByIdWhenNoneExists() throws Exception{
        when(financialsService.findFinancialByID(1L, 5L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Financial record not found"));

        mockMvc.perform(get("/api/v1/user/me/paycheck/financials/1").with(asUser()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteFinancialById() throws Exception{
        mockMvc.perform(delete("/api/v1/user/me/paycheck/financials/1").with(asUser()).with(csrf()))
                .andExpect(status().isNoContent());

        verify(financialsService).deleteFinancial(1L, 5L);
    }

    @Test
    void deleteFinancialByIdWhenNoneExists() throws Exception{
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Financial record not found"))
                .when(financialsService).deleteFinancial(1L, 5L);

        mockMvc.perform(delete("/api/v1/user/me/paycheck/financials/1").with(asUser()).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void getExpensesReturnsIntendedResult() throws Exception {
        when(financialsService.findFinancialByIDReturnExpenses(1L, 5L)).thenReturn(List.of(
                new ExpenseResponse(11L, 1L, new BigDecimal("500.00"), "Groceries"),
                new ExpenseResponse(12L, 1L, new BigDecimal("200.00"), "Gas")));

        mockMvc.perform(get("/api/v1/user/me/paycheck/financials/1/expenses").with(asUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].description").value("Groceries"))
                .andExpect(jsonPath("$[1].description").value("Gas"));
    }

    @Test
    void getExpensesWhenNoFinancialsExists() throws Exception {
        when(financialsService.findFinancialByIDReturnExpenses(1L, 5L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Financial record not found"));

        mockMvc.perform(get("/api/v1/user/me/paycheck/financials/1/expenses").with(asUser()))
                .andExpect(status().isNotFound());
    }

    @Test
    void getExpenseByID() throws Exception {
        when(financialsService.findExpenseByID(1L, 11L, 5L))
                .thenReturn(new ExpenseResponse(11L, 1L, new BigDecimal("500.00"), "Groceries"));

        mockMvc.perform(get("/api/v1/user/me/paycheck/financials/1/expenses/11").with(asUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.description").value("Groceries"));
    }

    @Test
    void getExpenseByIdWhenNoneExists() throws Exception{
        when(financialsService.findExpenseByID(1L, 11L, 5L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Financial record not found"));

        mockMvc.perform(get("/api/v1/user/me/paycheck/financials/1/expenses/11").with(asUser()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteExpenseById() throws Exception{
        mockMvc.perform(delete("/api/v1/user/me/paycheck/financials/1/expenses/11").with(asUser()).with(csrf()))
                .andExpect(status().isNoContent());

        verify(financialsService).deleteExpense(1L, 11L, 5L);
    }

    @Test
    void deleteExpenseByIdWhenNoneExists() throws Exception{
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Financial record not found"))
                .when(financialsService).deleteExpense(1L, 11L, 5L);

        mockMvc.perform(delete("/api/v1/user/me/paycheck/financials/1/expenses/11").with(asUser()).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void createFinancialReturnsCreated() throws Exception {
        when(financialsService.createFinancial(eq(5L), any(FinancialsRequest.class)))
                .thenReturn(new FinancialsResponse(1L, 2L, 3L, new BigDecimal("500.00")));

        mockMvc.perform(post("/api/v1/user/me/paycheck/financials")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "categoryId": 3,
                                "setAmount": 500.00
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/user/me/paycheck/financials/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.categoryId").value(3))
                .andExpect(jsonPath("$.setAmount").value(500.00));
    }

    @Test
    void createFinancialWithDuplicateCategoryReturnsBadRequest() throws Exception {
        when(financialsService.createFinancial(eq(5L), any(FinancialsRequest.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Cannot post a new financial allocation in a category with an existing financial allocation."));

        mockMvc.perform(post("/api/v1/user/me/paycheck/financials")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "categoryId": 3,
                                "setAmount": 500.00
                            }
                            """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createFinancialWithMissingFieldsReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/user/me/paycheck/financials")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(financialsService);
    }

    @Test
    void patchFinancialReturnsUpdatedFinancial() throws Exception {
        when(financialsService.patchFinancial(eq(1L), eq(5L), any(FinancialsPatchRequest.class)))
                .thenReturn(new FinancialsResponse(1L, 2L, 3L, new BigDecimal("750.00")));

        mockMvc.perform(patch("/api/v1/user/me/paycheck/financials/1")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "setAmount": 750.00
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.setAmount").value(750.00));
    }


    @Test
    void patchFinancialWhenNoneExists() throws Exception {
        when(financialsService.patchFinancial(eq(1L), eq(5L), any(FinancialsPatchRequest.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Financial record not found"));

        mockMvc.perform(patch("/api/v1/user/me/paycheck/financials/1")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "setAmount": 750.00
                            }
                            """))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchFinancialWithEmptyBodyReturnsBadRequest() throws Exception {
        when(financialsService.patchFinancial(eq(1L), eq(5L), any(FinancialsPatchRequest.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "At least one field must be provided."));

        mockMvc.perform(patch("/api/v1/user/me/paycheck/financials/1")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createExpenseReturnsCreated() throws Exception {
        when(financialsService.createExpense(eq(1L), eq(5L), any(ExpenseRequest.class)))
                .thenReturn(new ExpenseResponse(11L, 1L, new BigDecimal("45.00"), "Groceries"));

        mockMvc.perform(post("/api/v1/user/me/paycheck/financials/1/expenses")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 45.00,
                                "description": "Groceries"
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        "/api/v1/user/me/paycheck/financials/1/expenses/11"))
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.description").value("Groceries"));
    }

    @Test
    void createExpenseWhenFinancialDoesNotExist() throws Exception {
        when(financialsService.createExpense(eq(1L), eq(5L), any(ExpenseRequest.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Financial record not found"));

        mockMvc.perform(post("/api/v1/user/me/paycheck/financials/1/expenses")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 45.00,
                                "description": "Groceries"
                            }
                            """))
                .andExpect(status().isNotFound());
    }

    @Test
    void patchExpenseReturnsUpdatedExpense() throws Exception {
        when(financialsService.patchExpense(eq(1L), eq(11L), eq(5L), any(ExpensePatchRequest.class)))
                .thenReturn(new ExpenseResponse(11L, 1L, new BigDecimal("60.00"), "Costco"));

        mockMvc.perform(patch("/api/v1/user/me/paycheck/financials/1/expenses/11")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 60.00,
                                "description": "Costco"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(60.00))
                .andExpect(jsonPath("$.description").value("Costco"));
    }

    @Test
    void patchExpenseWithSingleFieldReturnsOk() throws Exception {
        when(financialsService.patchExpense(eq(1L), eq(11L), eq(5L), any(ExpensePatchRequest.class)))
                .thenReturn(new ExpenseResponse(11L, 1L, new BigDecimal("45.00"), "Costco"));

        mockMvc.perform(patch("/api/v1/user/me/paycheck/financials/1/expenses/11")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "description": "Costco"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Costco"));

        verify(financialsService).patchExpense(eq(1L), eq(11L), eq(5L),
                argThat(request -> request.amount() == null
                        && "Costco".equals(request.description())));
    }

    @Test
    void patchExpenseWithEmptyBodyReturnsBadRequest() throws Exception {
        when(financialsService.patchExpense(eq(1L), eq(11L), eq(5L), any(ExpensePatchRequest.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "At least one field must be provided."));

        mockMvc.perform(patch("/api/v1/user/me/paycheck/financials/1/expenses/11")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patchExpenseWhenNoneExists() throws Exception {
        when(financialsService.patchExpense(eq(1L), eq(11L), eq(5L), any(ExpensePatchRequest.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));

        mockMvc.perform(patch("/api/v1/user/me/paycheck/financials/1/expenses/11")
                        .with(asUser()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 60.00
                            }
                            """))
                .andExpect(status().isNotFound());
    }
}
