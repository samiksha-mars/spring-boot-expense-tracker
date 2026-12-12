# Spring Boot Expense Tracker

A small REST API for tracking personal expenses, built with Spring Boot. Expenses are
persisted to an in-memory H2 database, and a summary endpoint reports totals by category.

## Features

- Create, read, update and delete expenses
- Filter expenses by category
- Summary endpoint with total spend and per-category breakdown
- Bean Validation (positive amounts, required fields)
- In-memory H2 database with console

## Tech Stack

- Java 17
- Spring Boot (Web MVC, Data JPA, Validation)
- H2 (in-memory database)

## Running

```bash
./mvnw spring-boot:run
```

App starts on http://localhost:8080. H2 console: http://localhost:8080/h2-console
(user `sa`, empty password). The database name is generated on each start, so copy the
JDBC URL from the startup log line `H2 console available at '/h2-console'. Database
available at 'jdbc:h2:mem:...'`.

## API

| Method | Path                     | Description                          |
|--------|--------------------------|--------------------------------------|
| GET    | `/api/expenses`          | List expenses (`?category=Food`)     |
| GET    | `/api/expenses/summary`  | Total and per-category breakdown     |
| GET    | `/api/expenses/{id}`     | Get a single expense                 |
| POST   | `/api/expenses`          | Create an expense                    |
| PUT    | `/api/expenses/{id}`     | Replace an expense                   |
| DELETE | `/api/expenses/{id}`     | Delete an expense                    |

### Example

```bash
curl -X POST http://localhost:8080/api/expenses \
  -H "Content-Type: application/json" \
  -d '{"description": "Groceries", "amount": 42.50, "category": "Food", "date": "2026-11-24"}'
```

`amount` must be positive with at most 8 integer digits and 2 decimal places, and is
always returned with exactly 2 decimal places (e.g. `42.5` comes back as `42.50`); `date` uses
`yyyy-MM-dd`; `category` is optional and has surrounding whitespace removed (expenses
without one, or with a blank one, are summarised as `uncategorized`).

`PUT` replaces the whole expense: send every field, as for `POST`. Omitting `category`
clears it, and omitting a required field is rejected with `400`.

`GET /api/expenses` returns expenses oldest first (by `date`, then in the order they were
added). Its `category` filter ignores case and surrounding whitespace; an empty value lists
all expenses.

The summary matches categories the same way, so `Food` and `food` are reported together
(under the alphabetically first spelling), and `byCategory` is sorted alphabetically,
ignoring case.

### Errors

Errors are returned as RFC 7807 `ProblemDetail` JSON:

- `400` for invalid input; validation failures carry an `errors` object mapping each rejected
  field to its message, while malformed JSON, unparseable values (e.g. a `date` not in
  `yyyy-MM-dd`) or a non-numeric id return a plain `ProblemDetail` without `errors`
- `404` when no expense has the given id, with a `detail` such as `Expense 42 not found`
- `500` for unexpected server errors, with a generic `detail` (the cause is logged, not
  returned)
