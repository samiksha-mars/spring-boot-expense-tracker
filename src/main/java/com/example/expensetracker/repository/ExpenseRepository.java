package com.example.expensetracker.repository;

import com.example.expensetracker.model.Expense;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    List<Expense> findByCategoryIgnoreCase(String category, Sort sort);

    /**
     * Totals per category, matching categories case-insensitively (like {@link #findByCategoryIgnoreCase(String, Sort)}).
     * Each group is labelled with the alphabetically first spelling of its category.
     */
    @Query("""
            select new com.example.expensetracker.repository.CategoryTotal(min(e.category), sum(e.amount))
            from Expense e
            group by lower(e.category)
            """)
    List<CategoryTotal> sumAmountsByCategory();
}
