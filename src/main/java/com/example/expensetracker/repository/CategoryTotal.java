package com.example.expensetracker.repository;

import java.math.BigDecimal;

/** Sum of the amounts of all expenses in one category; {@code category} is null for uncategorized expenses. */
public record CategoryTotal(String category, BigDecimal total) {
}
