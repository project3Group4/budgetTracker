package com.budgettracker.api.user;

import com.budgettracker.api.entity.User;
import com.budgettracker.api.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.budgettracker.api.dto.UpdateUserRequest;
import jakarta.validation.Valid;

/**
 * Controller for user API routes
 */
@RestController
@RequestMapping("/api/v1/user")
public class UserController {

    private final UserRepository userRepository;

    /**
     * Default constructor
     * @param userRepository user repository class
     */
    public UserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     *
     * @param jwt authentication principal
     * @return new user response
     */
    @GetMapping("/me")
    public UserResponse getMe(
            @AuthenticationPrincipal Jwt jwt
    ) {
        Long userId = Long.valueOf(jwt.getSubject());

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole().name()
        );
    }


    /**
     * Response containing a user's profile information.
     *
     * @param id user ID
     * @param email user email address
     * @param displayName user's display name
     * @param role user's application role
     */
    public record UserResponse(
            Long id,
            String email,
            String displayName,
            String role
    ) {
    }

    /**
     * Updates the authenticated user's display name.
     *
     * @param jwt authenticated user's JWT
     * @param request updated profile information
     * @return the updated user's profile information
     */
    @PatchMapping("/me")
    public UserResponse updateMe(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateUserRequest request
    ) {
        Long userId = Long.valueOf(jwt.getSubject());

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        user.updateDisplayName(request.displayName().trim());
        userRepository.save(user);

        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole().name()
        );
    }
}