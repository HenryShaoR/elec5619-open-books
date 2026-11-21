# OpenBooks

**OpenBooks** is a full-stack online bookstore and literary review hub supporting physical and digital e-book commerce, book borrowing, community ratings and reviews, AI-assisted book discovery, and administrative ticket resolution.

## System Architecture

- **Backend**: Java 21, Spring Boot 4 (Gradle), combining **Spring MVC REST** endpoints and **Spring GraphQL** APIs, **PostgreSQL** with **Flyway** migrations and Hibernate/JPA, and **Redis** for distributed caching and session state.
- **Frontend**: React 19, TypeScript, Vite, `epubjs` for in-browser EPUB reading, and `html5-qrcode` for camera-based ISBN/QR scanning.
- **Integrations**: Google Gemini GenAI SDK, OpenAI Java SDK, Stripe Java SDK (with webhook checkout recovery), TOTP 2FA (`dev.samstevens.totp`), and Resend/SMTP email delivery.

## Key Features

- **E-Commerce & Borrowing**: Shopping cart, order history, physical/digital book purchasing, book borrowing, and Stripe checkout with automated webhook recovery (see [doc/stripe.md](doc/stripe.md)).
- **In-Browser EPUB Reader**: Read purchased or borrowed digital e-books directly in the browser with customizable typography and reading controls.
- **Camera ISBN & QR Scanner**: Scan physical book barcodes via webcam or mobile camera to autofill catalog metadata when listing books.
- **Dual AI Book Discovery Chatbot**: Natural-language book recommendations powered by Google Gemini and OpenAI.
- **Reviews, Publishing & Moderation**: Verified reader ratings and comments, seller book uploads with ISBN allocation, TOTP 2FA authentication, and an admin ticket system for sell approvals and return/refund disputes (see [doc/tickets.md](doc/tickets.md)).

## Setup & Running

### Development

Start the Redis + Spring Boot backend and Vite frontend:

```bash
make -j2
```

Individual targets:

- `make backend` — start Redis, Stripe webhook listener, and the Spring Boot backend container
- `make frontend` — install npm dependencies and start the Vite dev server
- `make test` — run the backend Gradle test suite (`cd backend && ./gradlew test`) with Testcontainers
- `make clean` — tear down containers, volumes, and build markers
