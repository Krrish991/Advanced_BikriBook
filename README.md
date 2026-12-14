# BikriBook

BikriBook is a React/Vite frontend and Spring Boot 4.1.3 API for tracking a small business menu, orders, and daily sales.

## Requirements

- Java 21
- PostgreSQL
- Node.js 20.19+ (or 22.12+) and npm

## Configure the backend

Create a PostgreSQL database named `bikribook_db`, then set environment variables before starting Spring:

```powershell
$env:DATABASE_URL = "jdbc:postgresql://localhost:5432/bikribook_db"
$env:DATABASE_USERNAME = "postgres"
$env:DATABASE_PASSWORD = "<your local PostgreSQL password>"
$env:JWT_SECRET = "<random secret of at least 32 characters>"
```

`application.properties` is gitignored. The default URL and username are local development defaults; there is no default database password. Hibernate updates the schema on startup.

## Business profile schema migration

Before deploying the updated backend, apply `Backend/src/main/resources/db/migration/V1__remove_business_profile_contact_columns.sql` to the configured PostgreSQL database. It drops only `business_profiles.phone_number` and `business_profiles.address`; existing profile rows and relationships are preserved. This repository does not configure an automatic migration runner, so apply the script once with `psql` (or an equivalent PostgreSQL client). The statements are safe to rerun.

## Sale payment mode migration

Before deploying payment mode tracking, apply `Backend/src/main/resources/db/migration/V2__add_sale_payment_mode.sql` to the configured PostgreSQL database. The migration preserves all existing sales and leaves their payment mode `NULL` because historical payment methods were not recorded. New sales accept only `CASH` and `ONLINE`. This repository does not configure an automatic migration runner, so apply the script with `psql` (or an equivalent PostgreSQL client); it is safe to rerun.

## Start

In one terminal:

```powershell
cd Backend
.\mvnw.cmd spring-boot:run
```

In another:

```powershell
cd frontend
$env:VITE_API_URL = "http://localhost:8081"
npm install
npm run dev
```

Open the Vite URL shown in the terminal (normally http://localhost:5173).

## API overview

- `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout`
- `GET|PUT /api/business-profile`
- `GET|POST /api/menu-items`, `PUT|DELETE /api/menu-items/{id}`
- `GET /api/sales?date=YYYY-MM-DD`, `GET /api/sales/summary?date=YYYY-MM-DD`, `POST /api/sales`
- `POST /api/password-reset/request` returns the account's recovery question when available; `POST /api/password-reset/verify` verifies its answer and issues a short-lived reset token; `POST /api/password-reset/reset` consumes that token with the new password and confirmation.
- New registrations require one security question and answer. Authenticated users can update them with `POST /api/password-reset/security-answers`.

Protected calls use `Authorization: Bearer <token>`. Password reset answers use keys such as `first_school` and `birth_city`; clients should enroll these keys and send the same keys during reset.
