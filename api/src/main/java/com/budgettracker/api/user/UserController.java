package com.budgettracker.api.user;

import com.budgettracker.api.entity.User;
import com.budgettracker.api.repository.UserRepository;
import com.budgettracker.api.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.budgettracker.api.dto.UpdateUserRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;

/**
 * Controller for user API routes
 */
@RestController
@RequestMapping("/api/v1/user")
public class UserController {

    private final UserRepository userRepository;
    private final UserService userService;

    /**
     * Creates useer controller
     *
     * @param userRepository user repository class
     * @param userService user management service
     */
    public UserController(UserRepository userRepository, UserService userService) {
        this.userRepository = userRepository;
        this.userService = userService;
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

    /**
     * Retrieves users with optional email filter.
     * Only admins can access this endpoint
     *
     * @param jwt authenticated user's JWT
     * @param email optional email address
     * @param page requested page number
     * @param size number of users per page
     * @return paginated user responses
     */
    @GetMapping
    public PagedModel<UserResponse> getUsers(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @Email String email,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pagination parameters");
        }

        Long adminUserId = Long.valueOf(jwt.getSubject());

        Page<UserResponse> users = userService.getUsers(adminUserId, email, PageRequest.of(page, size,
                Sort.by("id"))).map(user -> new UserResponse(user.getId(), user.getEmail(),
                user.getDisplayName(), user.getRole().name()));

        return new PagedModel<>(users);
    }

    /**
     * Deletes a user and their associated data.
     * Only admins can access this endpoint
     *
     * @param jwt authenticated user's JWT
     * @param userId ID of user being deleted
     * @return no content response after successful deletion
     */
    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> deleteUser(@AuthenticationPrincipal Jwt jwt, @PathVariable Long userId) {
        if (userId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid user ID");
        }

        Long adminUserId = Long.valueOf(jwt.getSubject());
        userService.deleteUser(adminUserId, userId);

        return ResponseEntity.noContent().build();
    }
}