package com.budgettracker.api.repository;

import com.budgettracker.api.entity.Category;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Provides database access for categories.
 */
public interface CategoryRepository extends JpaRepository<Category, Long> {

    /**
     * Finds only active categories.
     *
     * @param pageable pagination and sorting information
     * @return page of active categories
     */
    Page<Category> findByIsActiveTrue(Pageable pageable);

    /**
     * Finds all categories created by a specific user.
     *
     * @param userId the user's ID
     * @return list of categories created by the user
     */
    List<Category> findAllByCreatedByUser_Id(Long userId);
}