package com.example.expensetracker.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.expensetracker.model.Expense;
import com.example.expensetracker.repository.ExpenseRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ExpenseControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ExpenseRepository repository;

    @BeforeEach
    void clearDatabase() {
        repository.deleteAll();
    }

    private Expense save(String description, String amount, String category) {
        return save(description, amount, category, LocalDate.of(2026, 11, 24));
    }

    private Expense save(String description, String amount, String category, LocalDate date) {
        Expense expense = new Expense();
        expense.setDescription(description);
        expense.setAmount(new BigDecimal(amount));
        expense.setCategory(category);
        expense.setDate(date);
        return repository.save(expense);
    }

    @Test
    void createReturns201WithTheSavedExpense() throws Exception {
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Groceries", "amount": 42.50, "category": "Food", "date": "2026-11-24"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.amount").value(42.50))
                .andExpect(jsonPath("$.category").value("Food"))
                .andExpect(jsonPath("$.date").value("2026-11-24"));
    }

    @Test
    void amountsThatDoNotFitTheColumnAreRejectedAsBadRequest() throws Exception {
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Max", "amount": 99999999.99, "date": "2026-11-24"}
                                """))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Too big", "amount": 123456789.00, "date": "2026-11-24"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    void amountsAreReturnedWithTwoDecimalPlaces() throws Exception {
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Groceries", "amount": 42.5, "date": "2026-11-24"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(content().string(containsString("\"amount\":42.50")));
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Rent", "amount": 1E+3, "date": "2026-11-24"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(content().string(containsString("\"amount\":1000.00")));

        Expense expense = save("Coffee", "3.20", "Food");
        mockMvc.perform(put("/api/expenses/{id}", expense.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Lunch", "amount": 12, "date": "2026-11-25"}
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"amount\":12.00")));
    }

    @Test
    void summaryOfNoExpensesHasTwoDecimalPlaces() throws Exception {
        mockMvc.perform(get("/api/expenses/summary"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"total": 0.00, "byCategory": {}}
                        """))
                .andExpect(content().string(containsString("\"total\":0.00")));
    }

    @Test
    void getReturnsExpenseById() throws Exception {
        Expense expense = save("Coffee", "3.20", "Food");

        mockMvc.perform(get("/api/expenses/{id}", expense.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Coffee"));
    }

    @Test
    void listFiltersByCategoryIgnoringCase() throws Exception {
        save("Coffee", "3.20", "Food");
        save("Bus ticket", "2.00", "Transport");

        mockMvc.perform(get("/api/expenses"))
                .andExpect(jsonPath("$", hasSize(2)));
        mockMvc.perform(get("/api/expenses").param("category", "food"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].description").value("Coffee"));
    }

    @Test
    void categoriesAreTrimmedAndBlankOnesAreStoredAsUncategorized() throws Exception {
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Coffee", "amount": 3.20, "category": "  Food ", "date": "2026-11-24"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("Food"));
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Gift", "amount": 10.00, "category": "   ", "date": "2026-11-24"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").doesNotExist());

        mockMvc.perform(get("/api/expenses/summary"))
                .andExpect(jsonPath("$.byCategory.Food").value(3.20))
                .andExpect(jsonPath("$.byCategory.uncategorized").value(10.00))
                .andExpect(jsonPath("$.byCategory.length()").value(2));
    }

    @Test
    void categoryFilterIgnoresSurroundingWhitespaceAndBlankMeansAll() throws Exception {
        save("Coffee", "3.20", "Food");
        save("Bus ticket", "2.00", "Transport");

        mockMvc.perform(get("/api/expenses").param("category", " food "))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].description").value("Coffee"));
        mockMvc.perform(get("/api/expenses").param("category", ""))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void listIsOrderedByDateThenById() throws Exception {
        save("Dinner", "30.00", "Food", LocalDate.of(2026, 11, 25));
        save("Breakfast", "8.00", "Food", LocalDate.of(2026, 11, 20));
        save("Lunch", "12.00", "Food", LocalDate.of(2026, 11, 25));
        save("Taxi", "15.00", "Transport", LocalDate.of(2026, 11, 22));

        mockMvc.perform(get("/api/expenses"))
                .andExpect(jsonPath("$[*].description").value(contains("Breakfast", "Taxi", "Dinner", "Lunch")));
        mockMvc.perform(get("/api/expenses").param("category", "Food"))
                .andExpect(jsonPath("$[*].description").value(contains("Breakfast", "Dinner", "Lunch")));
    }

    @Test
    void updateReplacesFields() throws Exception {
        Expense expense = save("Coffee", "3.20", "Food");

        mockMvc.perform(put("/api/expenses/{id}", expense.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Lunch", "amount": 12.00, "category": "Food", "date": "2026-11-25"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Lunch"))
                .andExpect(jsonPath("$.date").value("2026-11-25"));
    }

    @Test
    void updateReplacesEveryFieldSoAnOmittedCategoryIsCleared() throws Exception {
        Expense expense = save("Coffee", "3.20", "Food");

        mockMvc.perform(put("/api/expenses/{id}", expense.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Coffee", "amount": 3.20, "date": "2026-11-24"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").doesNotExist());
        assertThat(repository.findById(expense.getId())).hasValueSatisfying(
                saved -> assertThat(saved.getCategory()).isNull());
    }

    @Test
    void updateWithMissingFieldsIsRejected() throws Exception {
        Expense expense = save("Coffee", "3.20", "Food");

        mockMvc.perform(put("/api/expenses/{id}", expense.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount": 4.00}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.description").exists())
                .andExpect(jsonPath("$.errors.date").exists());
        assertThat(repository.findById(expense.getId())).hasValueSatisfying(
                saved -> assertThat(saved.getAmount()).isEqualByComparingTo("3.20"));
    }

    @Test
    void deleteReturns204() throws Exception {
        Expense expense = save("Coffee", "3.20", "Food");

        mockMvc.perform(delete("/api/expenses/{id}", expense.getId()))
                .andExpect(status().isNoContent());
        assertThat(repository.existsById(expense.getId())).isFalse();
    }

    @Test
    void unknownIdReturns404() throws Exception {
        mockMvc.perform(get("/api/expenses/{id}", 999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource not found"))
                .andExpect(jsonPath("$.detail").value("Expense 999 not found"));
        mockMvc.perform(put("/api/expenses/{id}", 999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Lunch", "amount": 12.00, "date": "2026-11-25"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Expense 999 not found"));
        mockMvc.perform(delete("/api/expenses/{id}", 999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Expense 999 not found"));
        assertThat(repository.count()).isZero();
    }

    @Test
    void summaryTotalsByCategory() throws Exception {
        save("Coffee", "3.20", "Food");
        save("Groceries", "42.50", "Food");
        save("Bus ticket", "2.00", "Transport");
        save("Gift", "10.00", null);

        mockMvc.perform(get("/api/expenses/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(57.70))
                .andExpect(jsonPath("$.byCategory.Food").value(45.70))
                .andExpect(jsonPath("$.byCategory.Transport").value(2.00))
                .andExpect(jsonPath("$.byCategory.uncategorized").value(10.00));
    }

    @Test
    void summaryMergesCategoriesThatDifferOnlyInCase() throws Exception {
        save("Coffee", "3.20", "Food");
        save("Snack", "1.80", "food");
        save("Bus ticket", "2.00", "Transport");

        mockMvc.perform(get("/api/expenses/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(7.00))
                .andExpect(jsonPath("$.byCategory.length()").value(2))
                .andExpect(jsonPath("$.byCategory.Food").value(5.00))
                .andExpect(jsonPath("$.byCategory.Transport").value(2.00));
    }

    @Test
    void summaryListsCategoriesAlphabetically() throws Exception {
        save("Bus ticket", "2.00", "Transport");
        save("Gift", "10.00", null);
        save("Electricity", "60.00", "bills");
        save("Coffee", "3.20", "Food");

        String body = mockMvc.perform(get("/api/expenses/summary"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).containsSubsequence("\"bills\"", "\"Food\"", "\"Transport\"", "\"uncategorized\"");
    }

    @Test
    void invalidExpenseIsRejected() throws Exception {
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Refund", "amount": -5, "date": "2026-11-24"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.amount").value("amount must be positive"));
        assertThat(repository.count()).isZero();
    }

    @Test
    void unparseableDateReturnsProblemDetail() throws Exception {
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description": "Coffee", "amount": 3.20, "date": "24/11/2026"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
