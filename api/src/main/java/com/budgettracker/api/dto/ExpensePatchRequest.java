package com.budgettracker.api.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

/**
 * Patch request class for expense entity
 * @param amount BigDecimal
 * @param description String
 */
public record ExpensePatchRequest(
        @DecimalMin("0.00")
        @Digits(integer = 10, fraction = 2)
        BigDecimal amount,

        String description
) {}
