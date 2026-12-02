packaget com.budgettracker.api.service;

import com.budgettracker.api.entity.Category;
import com.budgettracker.api.entity.Identity;
import com.budgettracker.api.entity.Role;
import com.budgettracker.api.entity.User;
import com.budgettracker.api.repository.UserRepository;
import com.budgettracker.api.repository.IdentityRepository;
import com.budgettracker.api.repository.PaycheckRepository;
import com.budgettracker.api.repository.CategoryRepository;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.serve.ResponseStatusException;


/**
 * Provides business logic for user management.
 */
@Service
public class UserService {
    private final UserRepository userRepository;
    private final IdentityRepository identityRepository;
    private final PaycheckRepository paycheckRepository;
    private final CategoryRepository categoryRepository;

    /**
     * Creates user service.
     *
     * @param userRepository user repository
     * @param identityRepository authentication identity repository
     * @param paycheckRepository paycheck repository
     * @param categoryRepository category repository
     */
    public UserService(
            UserRepository userRepository;
            IdentityRepository identityRepository;
            PaycheckRepository paycheckRepository;
            CategoryRepository categoryRepository) {
        this.userRepository = userRepository;
        this.identityRepository = identityRepository;
        this.paycheckRepository = paycheckRepository;
        this.categoryRepository = categoryRepository;
    }

    /**
     * Verifies that the requesting user is an administrator.
     *
     * @param userId requesting user's ID
     * @return administrator user
     */
    private User requireAdmin(Long userId) {
        User user - userRepository.findById(userId).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "User not found"));

        if (user.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin access required");
        }

        return user;
    }

    /**
     * Retrieves users with an optional email filter.
     *
     * @param adminUserId requesting administrator's ID
     * @param email optional email address to search for
     * @param pageable pagination information
     * @return page of matching users
     */
    @Transactional(readOnly = true)
    public Page<User> getUsers(Long adminUserId, String email, Pageable pageable) {
        requireAdmin(adminUserId);

        if(email == null) {
            return userRepository.findAll(pageable);
        }


        if (email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email cannot be blank");
        }

        List<User> users = userRepository.findByEmailIgnoreCase(email.trim()).stream().toList();
        List<User> content = pageable.getOffset() == 0 ? users : List.of();

        //maintains paginated response structure
        return new PageImpl<>(content, pageable, users.size());
    }

    /**
     *Deletes a user and their associated data.
     * Admins can delete regular users or their own account, but cannot delete other admins.
     *
     * @param adminUserId requesting admin's ID
     * @param targetUserId ID of user being deleted
     */
    @Transactional
    public void deleteUser(Long adminUserId, Long targetUserId) {
        requireAdmin(adminUserId);

        User targetUser = userRepository.findById(targetUserId).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "User not found"));

        if (targetUser.getRole() == Role.ADMIN && !adminUserId.equals(targetUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot delete another administrator");
        }

        //Preserve categories used by other users
        //use flush tto make sure dependent database changes are executed before deleting userf
        List<Category> categories = categoryRepository.findAllByCreatedByUser_Id(targetUserId);
        for (Category category : categories) {
            category.removeCreator();
        }
        categoryRepository.saveAll(categories);
        categoryRepository.flush();

        // Delete associated authentication identities.
        List<Identity> identities = identityRepository.findAllByUser_Id(targetUserId);
        identityRepository.deleteAll(identities);
        identityRepository.flush();

        // Cascades deletion to financial allocations and expenses.
        paycheckRepository.findByUserId(targetUserId).ifPresent(paycheckRepository::delete);
        paycheckRepository.flush();

        userRepository.delete(targetUser);
    }
}