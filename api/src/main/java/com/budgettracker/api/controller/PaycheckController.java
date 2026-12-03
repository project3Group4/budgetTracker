package com.budgettracker.api.controller;

import com.budgettracker.api.dto.PaycheckPatchRequest;
import com.budgettracker.api.dto.PaycheckRequest;
import com.budgettracker.api.dto.PaycheckResponse;
import com.budgettracker.api.entity.Paycheck;
import com.budgettracker.api.service.PaycheckService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/**
 * The controller for the paycheck API routes
 */
@RestController
@RequestMapping("/api/v1/user/me/paycheck")
@CrossOrigin(origins = "https://budgettracker-kd20.onrender.com")
public class PaycheckController {
    private final PaycheckService paycheckService;

    /**
     * Constructor for controller
     * @param paycheckService the service class
     */
    public PaycheckController(PaycheckService paycheckService) {
        this.paycheckService = paycheckService;
    }

    /**
     * Gets the current paycheck for authenticated user
     * @param jwt user authentication principal
     * @return A single paycheck response
     */
    @GetMapping
    public PaycheckResponse getPaycheck(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        return paycheckService.getPaycheck(userId);
    }

    /**
     * Puts/Saves a new paycheck for authenticated user
     * @param jwt user authentication principal
     * @param request the request body for the paycheck
     * @return ok response entity
     */
    @PutMapping
    public ResponseEntity<PaycheckResponse> savePaycheck(@AuthenticationPrincipal Jwt jwt,
                                                         @Valid @RequestBody PaycheckRequest request) {
        Long userId = Long.valueOf(jwt.getSubject());

        PaycheckService.PaycheckSaveResult result = paycheckService.savePaycheckWithResult(userId, request);

        Paycheck paycheck = result.paycheck();
        PaycheckResponse response = new PaycheckResponse(paycheck.getId(), paycheck.getPaycheckAmount(),
                paycheck.getSavingsPercent());

        if (result.created()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        }
        return ResponseEntity.ok(response);
    }

    /**
     * Patches the information in the paycheck, one of the requests can be null.
     * @param jwt user authentication principal
     * @param request the patch request body
     * @return paycheck response
     */
    @PatchMapping
    public PaycheckResponse patchPaycheck(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PaycheckPatchRequest request){
        Long userId = Long.valueOf(jwt.getSubject());
        return paycheckService.patchPaycheck(userId, request);
    }

    /**
     * Deletes the paycheck for authenticated user
     * @param jwt user authentication principal
     * @return No content response entity
     */
    @DeleteMapping
    public ResponseEntity<Void> deletePaycheck(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());

        paycheckService.deletePaycheck(userId);

        return ResponseEntity.noContent().build();
    }
}