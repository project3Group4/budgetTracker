package com.budgettracker.api.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

/**
 * Patch request class for paycheck entity
 * @param paycheckAmount BigDecimal
 * @param savingsPercent BigDecimal
 */
public record PaycheckPatchRequest(
        @DecimalMin(value = "0.00")
        @Digits(integer = 10, fraction = 2)
        BigDecimal paycheckAmount,
        @DecimalMin("0.00")
        @DecimalMax("100.00")
        BigDecimal savingsPercent
) {
}
