# E-Commerce Application

A full-stack e-commerce web application built with Spring Boot, React, MySQL and JWT authentication.

## Features

### User
- Register (with validation and a friendly duplicate-email message) and log in
- Browse products with server-side search and pagination
- Per-user cart: add, change quantity (saved on the server), remove
- Checkout with shipping address and payment method (cash on delivery, or simulated card/UPI)
- View my orders (status, date, items, total, payment), cancel an order before it ships

### Admin
- Add / edit / delete products (including stock)
- Update order status (PAID → SHIPPED → DELIVERED, or cancel)

### Behind the scenes
- Stock is checked when adding to the cart and decreased atomically at checkout (no overselling)
- Order totals are calculated on the server; prices are copied onto the order so history never changes
- Passwords are stored as BCrypt hashes and never returned by the API
- JWT secret and database password come from environment variables, not the source code

## Project layout

```
ecommerce/            Spring Boot backend (Maven)
ecommerce-frontend/   React + Vite frontend
```

## Configuration (backend)

The backend will **not start** without a JWT secret and a database password.
Copy `ecommerce/.env.example` to `ecommerce/.env` (git-ignored) and fill it in, or set the
same names as real environment variables:

| Variable | Required | Meaning |
|---|---|---|
| `DB_PASSWORD` | yes | MySQL password |
| `JWT_SECRET` | yes | At least 32 characters. Generate: `openssl rand -base64 48` |
| `DB_URL` | no | default `jdbc:mysql://localhost:3306/ecommerce_db` |
| `DB_USERNAME` | no | default `root` |
| `JWT_EXPIRATION_MS` | no | default 24 hours |
| `CORS_ALLOWED_ORIGINS` | no | comma separated, default `http://localhost:5173` |
| `DDL_AUTO` | no | default `update` |

## Run

Backend (from `ecommerce/`):

```bash
./mvnw spring-boot:run
```

Frontend (from `ecommerce-frontend/`):

```bash
npm install
npm run dev
```

Set `VITE_API_URL` (see `ecommerce-frontend/.env.example`) if the API is not at `http://localhost:8080/api`.

### Creating an admin

Self-registration always creates a normal USER. Promote an account in the database:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';
```

Then log in again to get a token with the ADMIN role.

## API summary

| Method & path | Who | Notes |
|---|---|---|
| `POST /api/users/register` | public | validated; returns id, name, email, role |
| `POST /api/users/login` | public | returns `token`, `name`, `email`, `role` |
| `GET /api/products?q=&page=&size=` | public | paginated (`content`, `page`, `size`, `totalElements`, `totalPages`) |
| `GET /api/products/{id}` | public | 404 if missing |
| `POST/PUT/DELETE /api/products` | ADMIN | |
| `GET /api/cart` | user | only the caller's cart |
| `POST /api/cart` | user | `{productId, quantity}`; merges with an existing line |
| `PUT /api/cart/{id}` | user | `{quantity}` |
| `DELETE /api/cart/{id}` | user | |
| `POST /api/orders/place` | user | `{shippingAddress, paymentMethod: COD\|CARD\|UPI}` |
| `GET /api/orders/my-orders?page=&size=` | user | newest first |
| `GET /api/orders/{id}` | user | own orders only |
| `POST /api/orders/{id}/cancel` | user | until shipped; stock is restored |
| `PUT /api/orders/{id}/status` | ADMIN | `{status}` |

Errors always look like `{ "status": 409, "error": "Conflict", "message": "...", "fieldErrors": {...} }`.

### About payment

`MockPaymentService` simulates a gateway: no money moves and no card details are collected.
To take real payments, implement `PaymentService` with a provider (Razorpay, Stripe, ...) and
make it the active bean. `OrderService` does not need to change.

## Tests

```bash
cd ecommerce
./mvnw test
```

Tests use an in-memory H2 database (no MySQL or environment variables needed). They cover JWT
creation/validation (including forged and expired tokens), the security filter, user/cart/order/product
services, and full-stack HTTP tests (per-user carts, stock, payments, permissions, pagination).

## Tech stack

React, React Router, Axios, Bootstrap · Spring Boot, Spring Security, JWT (jjwt), Hibernate/JPA, MySQL · JUnit 5, Mockito, H2 (tests)
