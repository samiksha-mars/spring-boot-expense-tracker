package com.example.expensetracker.service;

import com.example.expensetracker.dto.ExpenseRequest;
import com.example.expensetracker.dto.ExpenseResponse;
import com.example.expensetracker.dto.ExpenseSummary;
import com.example.expensetracker.exception.ExpenseNotFoundException;
import com.example.expensetracker.model.Expense;
import com.example.expensetracker.repository.CategoryTotal;
import com.example.expensetracker.repository.ExpenseRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExpenseService {

    /** Matches the scale of the amount column, so responses look the same before and after a reload. */
    private static final int AMOUNT_SCALE = 2;
    private static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO.setScale(AMOUNT_SCALE);
    private static final String UNCATEGORIZED = "uncategorized";
    /** Oldest first; the id breaks ties so expenses on the same day keep the order they were added in. */
    private static final Sort LIST_ORDER = Sort.by("date", "id");

    private final ExpenseRepository repository;

    public ExpenseService(ExpenseRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponse> findAll(String category) {
        String filter = normalizeCategory(category);
        List<Expense> expenses = filter == null
                ? repository.findAll(LIST_ORDER)
                : repository.findByCategoryIgnoreCase(filter, LIST_ORDER);
        return expenses.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ExpenseResponse findById(Long id) {
        return toResponse(findExpense(id));
    }

    @Transactional
    public ExpenseResponse create(ExpenseRequest request) {
        Expense expense = new Expense();
        apply(expense, request);
        repository.save(expense);
        return toResponse(expense);
    }

    @Transactional
    public ExpenseResponse update(Long id, ExpenseRequest request) {
        Expense expense = findExpense(id);
        apply(expense, request);
        repository.save(expense);
        return toResponse(expense);
    }

    @Transactional
    public void delete(Long id) {
        Expense expense = findExpense(id);
        repository.delete(expense);
    }

    @Transactional(readOnly = true)
    public ExpenseSummary summary() {
        // Case-insensitive keys also fold a category literally named "uncategorized" into that bucket.
        Map<String, BigDecimal> byCategory = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (CategoryTotal categoryTotal : repository.sumAmountsByCategory()) {
            String category = categoryTotal.category() == null ? UNCATEGORIZED : categoryTotal.category();
            byCategory.merge(category, categoryTotal.total().setScale(AMOUNT_SCALE), BigDecimal::add);
        }
        BigDecimal total = byCategory.values().stream().reduce(ZERO_AMOUNT, BigDecimal::add);
        return new ExpenseSummary(total, byCategory);
    }

    private Expense findExpense(Long id) {
        return repository.findById(id).orElseThrow(() -> new ExpenseNotFoundException(id));
    }

    private void apply(Expense expense, ExpenseRequest request) {
        expense.setDescription(request.description());
        // Validation rejects more than AMOUNT_SCALE decimal places, so this never rounds.
        expense.setAmount(request.amount().setScale(AMOUNT_SCALE));
        expense.setCategory(normalizeCategory(request.category()));
        expense.setDate(request.date());
    }

    /** Strips surrounding whitespace; a blank category means "no category". */
    private static String normalizeCategory(String category) {
        return category == null || category.isBlank() ? null : category.strip();
    }

    private ExpenseResponse toResponse(Expense expense) {
        return new ExpenseResponse(
                expense.getId(),
                expense.getDescription(),
                expense.getAmount(),
                expense.getCategory(),
                expense.getDate()
        );
    }
}
