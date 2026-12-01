# E-Commerce Application

A full-stack e-commerce web application built with Spring Boot, React, MySQL and JWT authentication.

## Features

### User
- Register (with validation and a friendly duplicate-email message) and log in
- Browse products with server-side search and pagination
- Per-user cart: add, change quantity (saved on the server), remove
- Checkout with shipping address and payment method (cash on delivery, or simulated card/UPI)
- View my orders (status, date, items, total, payment) and cancel an order before it ships

### Admin
- Add, edit and delete products (including stock)
- Update order status (PAID → SHIPPED → DELIVERED, or cancel)

### Behind the scenes
- Stock is checked when adding to the cart and decreased atomically at checkout (no overselling)
- Order totals are calculated on the server; prices are copied onto the order so history never changes
- Passwords are stored as BCrypt hashes and never returned by the API
- The JWT secret and database password come from environment variables, not the source code
- Consistent JSON error responses and input validation on every endpoint

## Tech stack

| Layer | Technologies |
|---|---|
| Frontend | React, React Router, Axios, Bootstrap, Vite |
| Backend | Spring Boot 4, Spring Security, JWT (jjwt), Hibernate / JPA |
| Database | MySQL |
| Testing | JUnit 5, Mockito, H2 (in-memory, tests only) |

## Project layout

```
ecommerce-webapp/
├── ecommerce/            Spring Boot backend (Maven)
└── ecommerce-frontend/   React + Vite frontend
```

## Prerequisites

- Java 21 or newer (the project is configured for Java 26 in `pom.xml`; set `<java.version>` to match your installed JDK)
- Maven (or use the included `mvnw` wrapper)
- Node.js and npm
- MySQL running locally

## Setup

### 1. Database

Create a database named `ecommerce_db` (skip this if you already have it):

```sql
CREATE DATABASE ecommerce_db;
```

Tables and columns are created and updated automatically on startup (`ddl-auto=update`).

### 2. Backend configuration

The backend **will not start** without a JWT secret and a database password.

In the `ecommerce/` folder, copy `.env.example` to `.env` (this file is git-ignored) and fill it in:

```
DB_PASSWORD=your-mysql-password
JWT_SECRET=a-long-random-string-of-at-least-32-characters
```

Generate a strong secret with:

```bash
openssl rand -base64 48
```

All available settings:

| Variable | Required | Meaning |
|---|---|---|
| `DB_PASSWORD` | yes | MySQL password |
| `JWT_SECRET` | yes | At least 32 characters |
| `DB_URL` | no | Default `jdbc:mysql://localhost:3306/ecommerce_db` |
| `DB_USERNAME` | no | Default `root` |
| `JWT_EXPIRATION_MS` | no | Default 86400000 (24 hours) |
| `CORS_ALLOWED_ORIGINS` | no | Comma-separated, default `http://localhost:5173` |
| `DDL_AUTO` | no | Default `update` |
| `SHOW_SQL` | no | Default `false` |

> **Never commit `.env` or put real secrets in `application.properties`.**

## Run

Use two terminals.

**Terminal 1: backend** (inside the `ecommerce/` folder, the one containing `pom.xml`):

```bash
mvn clean spring-boot:run
```

On Mac/Linux you can use `./mvnw spring-boot:run`. On Windows PowerShell use `.\mvnw spring-boot:run`.
Wait for `Started EcommerceApplication`. The API runs at http://localhost:8080.

**Terminal 2: frontend** (inside the `ecommerce-frontend/` folder):

```bash
npm install
npm run dev
```

Open http://localhost:5173.

If the API is not at `http://localhost:8080/api`, create `ecommerce-frontend/.env` using `.env.example` and set `VITE_API_URL`.

## First-time notes

### Set stock for products
Every product has a stock quantity, and products with stock 0 cannot be bought. Products that existed before the stock feature start at 0. Either edit each product as admin, or run:

```sql
USE ecommerce_db;
UPDATE products SET stock = 50 WHERE id > 0;
```

(`WHERE id > 0` avoids MySQL Workbench's safe-update error.)

### Creating an admin
Self-registration always creates a normal USER. Promote an account in the database:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';
```

Then log out and log in again. The role is stored in the login token.

### Upgrading an existing database
- Old orders (placed before the upgrade) have no items or date and will look empty. You can leave them or delete them with `DELETE FROM orders;`.
- Old login tokens stop working after the JWT secret changes, so users just log in again.

## API summary

| Method and path | Who | Notes |
|---|---|---|
| `POST /api/users/register` | public | Validated; returns id, name, email, role |
| `POST /api/users/login` | public | Returns `token`, `name`, `email`, `role` |
| `GET /api/products?q=&page=&size=` | public | Paginated: `content`, `page`, `size`, `totalElements`, `totalPages` |
| `GET /api/products/{id}` | public | 404 if missing |
| `POST /api/products` | ADMIN | Create product |
| `PUT /api/products/{id}` | ADMIN | Update product |
| `DELETE /api/products/{id}` | ADMIN | Delete product (also removed from carts) |
| `GET /api/cart` | user | Only the caller's cart |
| `POST /api/cart` | user | `{productId, quantity}`; merges with an existing line |
| `PUT /api/cart/{id}` | user | `{quantity}` |
| `DELETE /api/cart/{id}` | user | Remove a line |
| `POST /api/orders/place` | user | `{shippingAddress, paymentMethod: COD\|CARD\|UPI}` |
| `GET /api/orders/my-orders?page=&size=` | user | Newest first |
| `GET /api/orders/{id}` | user | Own orders only |
| `POST /api/orders/{id}/cancel` | user | Until shipped; stock is restored |
| `PUT /api/orders/{id}/status` | ADMIN | `{status}` |

Protected endpoints need the header `Authorization: Bearer <token>`.

Errors always look like:

```json
{ "status": 409, "error": "Conflict", "message": "...", "fieldErrors": { } }
```

### About payment

`MockPaymentService` simulates a payment gateway: no money moves and no card details are collected.
To take real payments, implement `PaymentService` with a provider (Razorpay, Stripe, ...) and make it the active bean. `OrderService` does not need to change.

## Tests

```bash
cd ecommerce
mvn test
```

Tests use an in-memory H2 database, so they need no MySQL, no `.env` and no secrets, and they never touch your real data. They cover:

- JWT creation and validation, including forged, expired and tampered tokens
- The security filter
- User, cart, order and product services
- Full-stack HTTP tests: per-user carts, stock, payments, permissions, pagination

## Troubleshooting

| Problem | Fix |
|---|---|
| `Could not resolve placeholder 'JWT_SECRET'` | `.env` is missing or not in the `ecommerce/` folder (next to `pom.xml`). Check it isn't named `.env.txt`. |
| `JWT secret is too short` | Use at least 32 characters. |
| `Access denied for user 'root'` | `DB_PASSWORD` in `.env` doesn't match your MySQL password. |
| `UnsupportedClassVersionError` | Your Java version differs from `<java.version>` in `pom.xml`. Match them, then run `mvn clean spring-boot:run`. |
| Every product shows "Out of stock" | Set stock (see First-time notes). |
| Frontend shows no products | Make sure the backend terminal is running on port 8080. |
| Logged out unexpectedly | The login token expired or the secret changed. Log in again. |

## Security notes

- Keep `.env` out of Git (already in `.gitignore`).
- If a secret was ever committed, treat it as compromised and generate a new one.
- Use a strong, unique database password for any real deployment.
