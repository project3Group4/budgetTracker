package com.budgettracker.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body used to update the authenticated user's profile.
 *
 * @param displayName the user's new display name
 */
public record UpdateUserRequest(
        @NotBlank(message = "Display name cannot be blank")
        @Size(
                max = 100,
                message = "Display name cannot exceed 100 characters"
        )
        String displayName
) {
}