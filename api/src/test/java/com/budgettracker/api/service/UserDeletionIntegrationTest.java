package com.budgettracker.api.service;

import com.budgettracker.api.entity.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Import(UserService.class)
class UserDeletionIntegrationTest {

    @Autowired
    private UserService userService;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void deleteUserRemovesOwnedDataAndPreservesOtherUsers() {

        // Create administrator.
        User admin = new User(
                "admin@example.com", "Admin", Role.ADMIN);
        entityManager.persist(admin);

        // Create target user.
        User target = new User(
                "target@example.com", "Target", Role.USER);
        entityManager.persist(target);

        // Create another user.
        User other = new User(
                "other@example.com", "Other", Role.USER);
        entityManager.persist(other);

        // Create authentication identity.
        Identity identity = new Identity(
                target, IdentityProvider.GITHUB, "123");
        entityManager.persist(identity);

        // Create shared category.
        Category category = new Category(target, "Groceries");
        entityManager.persist(category);

        // Create target user's paycheck.
        Paycheck paycheck = new Paycheck(
                target,
                new BigDecimal("2000.00"),
                new BigDecimal("10.00"));
        entityManager.persist(paycheck);

        // Create target user's financial allocation.
        Financials financial = new Financials(
                paycheck,
                category,
                new BigDecimal("200.00"));
        entityManager.persist(financial);

        // Create target user's expense.
        Expense expense = new Expense(
                financial,
                new BigDecimal("50.00"),
                "Groceries");
        entityManager.persist(expense);

        // Create another user's paycheck.
        Paycheck otherPaycheck = new Paycheck(
                other,
                new BigDecimal("3000.00"),
                new BigDecimal("20.00"));
        entityManager.persist(otherPaycheck);

        // Create another user's financial allocation.
        Financials otherFinancial = new Financials(
                otherPaycheck,
                category,
                new BigDecimal("300.00"));
        entityManager.persist(otherFinancial);

        // Create another user's expense.
        Expense otherExpense = new Expense(
                otherFinancial,
                new BigDecimal("75.00"),
                "Groceries");
        entityManager.persist(otherExpense);

        entityManager.flush();
        entityManager.clear();

        // Delete target user.
        userService.deleteUser(admin.getId(), target.getId());

        entityManager.flush();
        entityManager.clear();

        // Verify target user's data was deleted.
        assertNull(entityManager.find(User.class, target.getId()));

        assertNull(entityManager.find(
                Identity.class, identity.getId()));

        assertNull(entityManager.find(
                Paycheck.class, paycheck.getId()));

        assertNull(entityManager.find(
                Financials.class, financial.getId()));

        assertNull(entityManager.find(
                Expense.class, expense.getId()));

        // Verify shared category was preserved.
        Category savedCategory = entityManager.find(
                Category.class, category.getId());

        assertNotNull(savedCategory);
        assertNull(savedCategory.getCreatedByUser());
        assertEquals("Groceries", savedCategory.getName());
        assertTrue(savedCategory.isActive());

        // Verify other users and their data were preserved.
        assertNotNull(entityManager.find(
                User.class, admin.getId()));

        assertNotNull(entityManager.find(
                User.class, other.getId()));

        assertNotNull(entityManager.find(
                Paycheck.class, otherPaycheck.getId()));

        assertNotNull(entityManager.find(
                Financials.class, otherFinancial.getId()));

        assertNotNull(entityManager.find(
                Expense.class, otherExpense.getId()));
    }
}