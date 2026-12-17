# MOVIE MAGIC — AWS-Powered Movie Ticket Booking Platform

**MOVIE MAGIC** is a full-stack cinema ticket booking platform featuring a **Black & Yellow (`#080808` / `#FFD600`)** customer storefront, a completely separate **15-Module Admin Console**, a **Java 21 + Spring Boot 3.4** REST API, **Razorpay Test Mode** verification, and **AWS Cloud Integration** (Amazon DynamoDB, Amazon SNS, Amazon CloudWatch, Amazon S3, AWS IAM, and AWS Secrets Manager).

---

## Architecture Overview

- **Customer Website (`/index.html`, `/seats.html`, `/snacks.html`, `/payment.html`)**:
  - Browse 26 verified movies across Currently Showing, Popular, Recently Released, and Upcoming sections.
  - Search with live autocomplete suggestions, filter by genre and language, save movies to Watchlist, track Recently Viewed, view trailers, and browse 11 partner theatres across 5 cities.
  - Full end-to-end booking workflow:
    `Homepage → Movie Details → City & Theatre → Date & Showtime → Interactive Seat Map (Rows A–J) → Snacks & Beverages (23 items, 5 categories) → Razorpay Test Checkout → Verified Confirmation & Downloadable E-Ticket`.
- **Separate Admin Dashboard (`/admin.html`)**:
  - Secured via JWT + BCrypt + `ROLE_ADMIN` + login rate limiting + mandatory password change on first login.
  - 15 modules: Dashboard Overview, Movie Management, Theatre Management, Showtime Management, Booking Management, Customer Management, Seat Management, Snacks Management, Payment Management, Revenue Analytics, Reports (CSV/JSON), Notifications (SNS), Admin Profile, Settings, and Logout.
- **Java 21 Spring Boot Backend (`backend/api`)**:
  - Cleanly separated **`local`** (zero-config embedded H2 + local media uploads + structured monitoring) and **`aws`** (DynamoDB 12-table schema with GSIs/TTL/transactions, SNS topics, CloudWatch metrics & logs, S3 media uploads, Secrets Manager) profiles.

---

## Quick Local Startup (Windows PowerShell)

### 1. Start the Spring Boot Backend (`http://localhost:8080`)

```powershell
$env:JAVA_HOME = "C:\Users\daggu\AppData\Local\Programs\Java\jdk-21.0.13.1+2"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn -f backend/api/pom.xml spring-boot:run
```

### 2. Start the Frontend Server (`http://localhost:5500`)

```powershell
python -m http.server 5500 --directory frontend
```

### 3. Verify Application Health

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/health
```

### 4. Open Websites

- **Customer Homepage:** `http://localhost:5500/index.html`
- **Admin Console:** `http://localhost:5500/admin.html`

### 5. Initial Admin Account Setup

- Initial setup username: `admin`
- Initial setup password: `Set during initial setup` (stored ONLY as a BCrypt hash in the backend database — never in frontend files)
- On first login, the backend enforces changing the initial password via `POST /api/v1/auth/change-password` before admin management endpoints are unlocked.

### 6. Stop Services

Press `Ctrl + C` in the backend and frontend PowerShell terminals (or stop the background processes by PID).

---

## Running Backend Tests

```powershell
mvn -f backend/api/pom.xml test
```

---

## Project Structure

```text
4Movie Magic/
├── frontend/                   # Customer Website + Separate Admin Console (HTML5/CSS3/Vanilla JS)
│   ├── index.html              # Customer Homepage
│   ├── seats.html              # Interactive Seat Selection (Rows A–J)
│   ├── snacks.html             # Snacks & Beverages Cart (23 items, 5 categories)
│   ├── payment.html            # Razorpay Test Mode Checkout & Ticket Confirmation
│   ├── admin.html              # 15-Module Admin Console
│   ├── css/                    # Black & Yellow design system stylesheets
│   ├── js/                     # Centralized API client, data catalog, page controllers
│   └── images/                 # Posters, snack images, favicon
├── backend/api/                # Java 21 Spring Boot REST API
│   └── src/main/java/com/moviemagic/api/
│       ├── config/             # Security, CORS, Seeders, Resource handlers
│       ├── controller/         # REST API controllers
│       ├── service/            # Business logic, Razorpay verification, Admin analytics
│       ├── repository/         # Persistence repositories
│       ├── entity/             # Domain entities
│       ├── dto/                # Validated request/response DTOs
│       ├── security/           # JWT, BCrypt, LoginRateLimiter
│       ├── exception/          # Global exception handler
│       ├── aws/                # DynamoDB schema & transactions, S3, Secrets Manager
│       ├── notification/       # Amazon SNS topic publisher
│       └── monitoring/         # Amazon CloudWatch metrics, logs & HTTP filter
├── infrastructure/             # CloudFormation / SAM template & least-privilege IAM policy
├── docs/                       # Architecture, API reference, DynamoDB schema, SQL DDL
├── .env.example                # Safe environment template
└── package.json                # Local helper scripts
```
