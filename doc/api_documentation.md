# OpenBook API Documentation

This document provides a comprehensive reference for all REST API endpoints provided by the OpenBook backend service.

---

## Table of Contents
1. [Overview & Standards](#1-overview--standards)
   - [Base URL](#base-url)
   - [Authentication & Session Management](#authentication--session-management)
   - [User Roles & Permissions](#user-roles--permissions)
   - [Standard Error Format](#standard-error-format)
2. [Authentication Endpoints (`/api/auth`)](#2-authentication-endpoints-apiauth)
   - [POST /api/auth/login](#post-apiauthlogin)
   - [GET /api/auth/me](#get-apiauthme)
   - [POST /api/auth/logout](#post-apiauthlogout)
   - [POST /api/auth/register/code](#post-apiauthregistercode)
   - [POST /api/auth/register](#post-apiauthregister)
   - [POST /api/auth/password/code](#post-apiauthpasswordcode)
   - [POST /api/auth/password/reset](#post-apiauthpasswordreset)
3. [Public Book Catalogue Endpoints (`/api/books`)](#3-public-book-catalogue-endpoints-apibooks)
   - [GET /api/books](#get-apibooks)
   - [GET /api/books/{id}](#get-apibooksid)
   - [GET /api/books/covers/{filename}](#get-apibookscoversfilename)
   - [GET /api/books/{id}/comments](#get-apibooksidcomments)
   - [POST /api/books/{id}/comments](#post-apibooksidcomments)
   - [DELETE /api/books/{bookId}/comments/{commentId}](#delete-apibooksbookidcommentscommentid)
4. [Admin Book Catalogue & Inventory Endpoints (`/api/admin/books`)](#4-admin-book-catalogue--inventory-endpoints-apiadminbooks)
   - [GET /api/admin/books](#get-apiadminbooks)
   - [POST /api/admin/books](#post-apiadminbooks)
   - [DELETE /api/admin/books/{id}](#delete-apiadminbooksid)
   - [GET /api/admin/books/copies](#get-apiadminbookscopies)
   - [DELETE /api/admin/books/copies/{id}](#delete-apiadminbookscopiesid)
   - [GET /api/admin/books/external/search](#get-apiadminbooksexternalsearch)
   - [GET /api/admin/books/external/isbn/{isbn}](#get-apiadminbooksexternalisbnisbn)
5. [Admin User Management Endpoints (`/api/admin/users`)](#5-admin-user-management-endpoints-apiadminusers)
   - [GET /api/admin/users](#get-apiadminusers)
   - [POST /api/admin/users/{id}/suspend](#post-apiadminusersidsuspend)
   - [POST /api/admin/users/{id}/activate](#post-apiadminusersidactivate)

---

## 1. Overview & Standards

### Base URL
By default, the backend server runs on `http://localhost:8080`.
The frontend dev proxy routes `/api/*` requests directly to `http://localhost:8080/api/*`.

### Authentication & Session Management
- **Mechanism**: Stateful sessions backed by Redis.
- **Cookie Name**: `openbook_session`
- **Cookie Properties**: `HttpOnly`, `SameSite=Lax`, `Path=/`, sliding expiration TTL.
- **Sliding Expiration**: Every valid authenticated request touches the Redis key and renews the TTL.

### User Roles & Permissions
- **`USER`**: Registered customer account. Can browse catalogue, login, and manage session.
- **`ADMIN`**: Platform administrator. Authorized to access `/api/admin/*` management endpoints.
- **Status**:
  - `ACTIVE`: Normal operating account.
  - `SUSPENDED`: Blocked from sign-in and admin operations; active sessions are immediately revoked.

### Standard Error Format
Whenever an endpoint encounters an error, it returns a standardized JSON error response:

```json
{
  "timestamp": "2026-09-22T01:45:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Please check the form.",
  "fields": {
    "email": "must be a well-formed email address",
    "password": "size must be between 8 and 100"
  }
}
```

Common HTTP status codes:
- `200 OK`: Request succeeded.
- `201 Created`: Resource successfully created.
- `202 Accepted`: Asynchronous task initiated (e.g., email dispatch).
- `204 No Content`: Action succeeded with empty response body.
- `400 Bad Request`: Validation failure or invalid input.
- `401 Unauthorized`: Authentication required (session cookie missing or expired).
- `403 Forbidden`: Account is suspended or caller lacks `ADMIN` role.
- `404 Not Found`: Resource not found.
- `409 Conflict`: Unique constraint violation (e.g., email or ISBN already registered).

---

## 2. Authentication Endpoints (`/api/auth`)

### POST `/api/auth/login`
Exchanges user credentials for an active session and sets the `openbook_session` cookie.

- **Auth Required**: No (Public)
- **Content-Type**: `application/json`

#### Request Body
| Field | Type | Required | Description |
|---|---|---|---|
| `email` | String | Yes | User email address |
| `password` | String | Yes | Plaintext password |

**Example Request:**
```json
{
  "email": "admin@bookstore.com",
  "password": "SecurePassword123!"
}
```

#### Responses
- **`200 OK`**: Login successful. Returns the authenticated user object and sets `Set-Cookie: openbook_session=...`.
  ```json
  {
    "id": 1,
    "email": "admin@bookstore.com",
    "username": "admin",
    "avatarUrl": null,
    "role": "ADMIN",
    "status": "ACTIVE",
    "createdAt": "2026-09-20T10:00:00Z",
    "lastLoginAt": "2026-09-22T01:30:00Z"
  }
  ```
- **`401 Unauthorized`**: Invalid email or password.
- **`403 Forbidden`**: Account is suspended.

---

### GET `/api/auth/me`
Retrieves the profile of the currently signed-in user based on the session cookie.

- **Auth Required**: Yes (`openbook_session` cookie)

#### Responses
- **`200 OK`**: Returns current user profile.
  ```json
  {
    "id": 1,
    "email": "admin@bookstore.com",
    "username": "admin",
    "avatarUrl": null,
    "role": "ADMIN",
    "status": "ACTIVE",
    "createdAt": "2026-09-20T10:00:00Z",
    "lastLoginAt": "2026-09-22T01:30:00Z"
  }
  ```
- **`401 Unauthorized`**: No active session cookie or session expired.

---

### POST `/api/auth/logout`
Destroys the current session in Redis and instructs the browser to clear the session cookie.

- **Auth Required**: Optional (Silently completes if unauthenticated)

#### Responses
- **`204 No Content`**: Cookie cleared via `Set-Cookie: openbook_session=; Max-Age=0`.

---

### POST `/api/auth/register/code`
Step 1 of Registration — generates and emails a 6-digit verification code to the target email.

- **Auth Required**: No (Public)
- **Content-Type**: `application/json`

#### Request Body
| Field | Type | Required | Description |
|---|---|---|---|
| `email` | String | Yes | Target email address (must be valid email format) |

**Example Request:**
```json
{
  "email": "reader@example.com"
}
```

#### Responses
- **`202 Accepted`**: Verification code sent (or ignored silently if email already exists).
- **`400 Bad Request`**: Malformed email syntax.
- **`409 Conflict`**: Account with this email already exists.

---

### POST `/api/auth/register`
Step 2 of Registration — validates the 6-digit verification code and creates the user account.

- **Auth Required**: No (Public)
- **Content-Type**: `application/json`

#### Request Body
| Field | Type | Required | Description |
|---|---|---|---|
| `email` | String | Yes | Target email address |
| `username` | String | Yes | Display username (1-100 characters) |
| `password` | String | Yes | Password (minimum 8 characters) |
| `verificationCode`| String | Yes | 6-digit verification code received by email |

**Example Request:**
```json
{
  "email": "reader@example.com",
  "username": "booklover",
  "password": "MySecretPassword123!",
  "verificationCode": "491823"
}
```

#### Responses
- **`201 Created`**: User successfully registered.
  ```json
  {
    "id": 2,
    "email": "reader@example.com",
    "username": "booklover",
    "avatarUrl": null,
    "role": "USER",
    "status": "ACTIVE",
    "createdAt": "2026-09-22T01:40:00Z",
    "lastLoginAt": null
  }
  ```
- **`400 Bad Request`**: Invalid verification code or expired code.
- **`409 Conflict`**: Email already registered.

---

### POST `/api/auth/password/code`
Step 1 of Password Reset ("Forgot Password") — emails a reset code to the given address.

- **Auth Required**: No (Public)
- **Content-Type**: `application/json`

#### Request Body
| Field | Type | Required | Description |
|---|---|---|---|
| `email` | String | Yes | Account email address |

**Example Request:**
```json
{
  "email": "reader@example.com"
}
```

#### Responses
- **`202 Accepted`**: Code dispatched (returns 202 regardless of whether email exists to prevent user enumeration).

---

### POST `/api/auth/password/reset`
Step 2 of Password Reset — verifies the code and replaces the account password. Revokes all existing active sessions.

- **Auth Required**: No (Public)
- **Content-Type**: `application/json`

#### Request Body
| Field | Type | Required | Description |
|---|---|---|---|
| `email` | String | Yes | Account email address |
| `verificationCode`| String | Yes | 6-digit verification code |
| `newPassword` | String | Yes | New password (minimum 8 characters) |

**Example Request:**
```json
{
  "email": "reader@example.com",
  "verificationCode": "837192",
  "newPassword": "NewSecurePassword456!"
}
```

#### Responses
- **`204 No Content`**: Password updated successfully.
- **`400 Bad Request`**: Invalid or expired code.

---

## 3. Public Book Catalogue Endpoints (`/api/books`)

### GET `/api/books`
Returns all books in the public storefront catalogue that have available inventory copies, optionally filtered by a search keyword.

- **Auth Required**: No (Public)
- **Query Parameters**:
  - `search` (String, optional): Search keyword matched against book titles, authors, or ISBN.

#### Responses
- **`200 OK`**: List of book editions.
  ```json
  [
    {
      "id": 1,
      "title": "Dune",
      "authors": ["Frank Herbert"],
      "isbn13": "9780441172719",
      "isbn10": "0441172717",
      "price": 24.99,
      "bookType": "PAPERBACK",
      "pageNumber": 896,
      "description": "Set on the desert planet Arrakis...",
      "coverImage": "/api/books/covers/9780441172719.jpg?v=1726900000000",
      "rating": 4.8,
      "ratingNumber": 1420,
      "createdAt": "2026-09-21T02:00:00Z",
      "availableCopies": [
        {
          "isNew": true,
          "buyPrice": 24.99,
          "rentPrice": 4.99,
          "isPlatformUpload": true,
          "amount": 5
        }
      ]
    }
  ]
  ```

---

### GET `/api/books/{id}`
Fetches full details for a single book edition by its numeric ID.

- **Auth Required**: No (Public)
- **Path Parameters**:
  - `id` (Long, required): The edition ID.

#### Responses
- **`200 OK`**: Book details found and returned.
- **`404 Not Found`**: Edition ID does not exist.

---

### GET `/api/books/covers/{filename}`
Retrieves a book cover image stored in Cloudflare R2 / AWS S3 with HTTP caching headers.

- **Auth Required**: No (Public)
- **Path Parameters**:
  - `filename` (String, required): Image file name (e.g. `9780441172719.jpg`).

#### Headers Returned
- `Content-Type`: MIME type of the image (`image/jpeg`, `image/png`, etc.)
- `Cache-Control`: `public, max-age=86400` (Cached by browser/CDN for 24 hours)

#### Responses
- **`302 Found`**: Redirects (`Location: <presigned S3 URL>`) directly to Cloudflare R2 / AWS S3, offloading server bandwidth.
- **`404 Not Found`**: Cover image not found in storage.

---

### GET `/api/books/{id}/comments`
Retrieves all customer reviews and ratings for a given book edition, ordered by newest first.

- **Auth Required**: No (Public)
- **Path Parameters**:
  - `id` (Long, required): Book edition ID.

#### Responses
- **`200 OK`**: List of customer comments.
  ```json
  [
    {
      "id": 4,
      "userId": 2,
      "userName": "Jasonforever",
      "rating": 1,
      "text": "don't trust the henry's comment",
      "createdAt": "2026-09-24T19:23:52.743520Z"
    },
    {
      "id": 3,
      "userId": 4,
      "userName": "Henry",
      "rating": 5,
      "text": "easy peasy",
      "createdAt": "2026-09-24T18:23:52.743520Z"
    }
  ]
  ```

---

### POST `/api/books/{id}/comments`
Creates or updates a review and rating for the specified book edition by the currently authenticated user. Each user may leave one review per book edition (subsequent posts update the existing review). Also automatically recalculates and caches the book edition's average rating and total review count.

- **Auth Required**: Yes (`openbook_session` cookie required)
- **Content-Type**: `application/json`
- **Path Parameters**:
  - `id` (Long, required): Book edition ID.

#### Request Body
| Field | Type | Required | Description |
|---|---|---|---|
| `rating` | Integer | Yes | Rating value from 1 to 5 |
| `text` | String | Yes | Comment content |

**Example Request:**
```json
{
  "rating": 5,
  "text": "Brilliant explanation of core C programming concepts!"
}
```

#### Responses
- **`200 OK`**: Comment saved successfully.
  ```json
  {
    "id": 5,
    "userId": 1,
    "userName": "alice",
    "rating": 5,
    "text": "Brilliant explanation of core C programming concepts!",
    "createdAt": "2026-09-25T01:30:00Z"
  }
  ```
- **`400 Bad Request`**: Validation error (e.g. rating out of bounds or missing text).
- **`401 Unauthorized`**: Caller is not signed in.
- **`404 Not Found`**: Book edition does not exist.

---

### DELETE `/api/books/{bookId}/comments/{commentId}`
Deletes a review. Only the user who authored the review is permitted to delete it. Automatically recalculates and updates the book edition's cached average rating and total review count.

- **Auth Required**: Yes (`openbook_session` cookie required)
- **Path Parameters**:
  - `bookId` (Long, required): Book edition ID.
  - `commentId` (Long, required): Comment ID to delete.

#### Responses
- **`204 No Content`**: Comment successfully deleted.
- **`401 Unauthorized`**: Caller is not signed in.
- **`403 Forbidden`**: Caller is not the author of this comment.
- **`404 Not Found`**: Comment ID does not exist.

---

## 4. Admin Book Catalogue & Inventory Endpoints (`/api/admin/books`)

All endpoints in this section require an authenticated user with the **`ADMIN`** role.

### GET `/api/admin/books`
Lists all registered book editions in the database catalogue (ordered by newest first).

- **Auth Required**: Yes (`ADMIN` role)

#### Responses
- **`200 OK`**: List of `BookResponse` objects.
- **`401 Unauthorized`**: Unauthenticated.
- **`403 Forbidden`**: User is not an admin or account is suspended.

---

### POST `/api/admin/books`
Adds a new book edition or reuses an existing edition matching the provided ISBN-13, and adds the specified physical copies to inventory.

- **Auth Required**: Yes (`ADMIN` role)
- **Content-Type**: `application/json`

#### Request Body
| Field | Type | Required | Description |
|---|---|---|---|
| `title` | String | Yes | Title of the book (1-200 characters) |
| `authors` | Array<String> | Optional | List of author names (can be empty if unknown) |
| `isbn13` | String | Optional | 13-digit ISBN |
| `isbn10` | String | Optional | 10-digit ISBN |
| `price` | Decimal | Optional | Reference list price |
| `bookType` | String | Optional | Format (e.g. `PAPERBACK`, `HARDCOVER`) |
| `pageNumber` | Integer | Optional | Number of pages |
| `description` | String | Optional | Overview / synopsis |
| `coverImage` | String | Optional | External cover image URL or existing S3 key |
| `publishYear` | String | Optional | Year published (e.g. `"1965"`) |
| `publisher` | String | Optional | Publisher name |
| `copies` | Array<CopyRequest> | Optional | Physical copies to create |

#### `CopyRequest` Structure
| Field | Type | Required | Description |
|---|---|---|---|
| `isNew` | Boolean | Yes | `true` if new condition, `false` if used |
| `buyPrice` | Decimal | Optional | Asking purchase price |
| `rentPrice` | Decimal | Optional | Asking rental price |
| `amount` | Integer | Yes | Number of physical copies to create (>= 1) |

**Example Request:**
```json
{
  "title": "Clean Code",
  "authors": ["Robert C. Martin"],
  "isbn13": "9780132350884",
  "isbn10": "0132350882",
  "price": 45.00,
  "bookType": "PAPERBACK",
  "pageNumber": 464,
  "description": "A Handbook of Agile Software Craftsmanship",
  "coverImage": "https://covers.openlibrary.org/b/id/123-L.jpg",
  "publishYear": "2008",
  "publisher": "Prentice Hall",
  "copies": [
    {
      "isNew": true,
      "buyPrice": 42.00,
      "rentPrice": 8.00,
      "amount": 3
    }
  ]
}
```

#### Responses
- **`201 Created`**: Returns created/updated `BookResponse`.
- **`400 Bad Request`**: Validation error.
- **`401 Unauthorized`**: Unauthenticated.
- **`403 Forbidden`**: Admin access required.

---

### POST `/api/admin/books/digital/upload-url`
Generates a time-limited presigned S3 PUT URL for uploading digital media (eBook EPUB, Audiobook MP3/M4B, etc.) directly from the browser to cloud storage.

- **Auth Required**: Yes (`ADMIN` role)
- **Content-Type**: `application/json`

#### Request Body
| Field | Type | Required | Description |
|---|---|---|---|
| `assetType` | String | Yes | `EBOOK`, `AUDIOBOOK`, or `COVER` |
| `filename` | String | Optional | Source file name with extension (e.g. `book.epub`) |
| `contentType` | String | Optional | MIME type (e.g. `application/epub+zip`) |

#### Responses
- **`200 OK`**: `{ "uploadUrl": "https://...", "storageKey": "ebooks/uuid.epub", "expiresInSeconds": 900 }`
- **`400 Bad Request`**: Missing asset type or storage unavailable.
- **`403 Forbidden`**: Admin access required.

---

### POST `/api/admin/books/digital`
Creates a new digital edition referencing a file pre-uploaded to object storage via presigned PUT.

- **Auth Required**: Yes (`ADMIN` role)
- **Content-Type**: `application/json`

#### Request Body
| Field | Type | Required | Description |
|---|---|---|---|
| `title` | String | Yes | Book title |
| `authors` | Array<String> | Optional | Authors |
| `isbn13` | String | Yes | Valid ISBN-13 |
| `buyPrice` | Decimal | Yes | Purchase price |
| `storageKey` | String | Yes | S3 key (e.g. `ebooks/uuid.epub`) verified to exist in bucket |
| `pageNumber` | Integer | Optional | Pages |
| `description` | String | Optional | Synopsis |
| `coverImage` | String | Optional | Cover image URL/path |
| `publishYear` | String | Optional | Publish year |
| `publisher` | String | Optional | Publisher |

#### Responses
- **`201 Created`**: Returns `BookResponse`.
- **`400 Bad Request`**: Invalid format, storage key not found, or ISBN already exists.
- **`403 Forbidden`**: Admin access required.

---

### DELETE `/api/admin/books/{id}`
Deletes a book edition from the catalogue. Refuses deletion if active copies exist.

- **Auth Required**: Yes (`ADMIN` role)
- **Path Parameters**:
  - `id` (Long, required): Edition ID.

#### Responses
- **`204 No Content`**: Edition deleted successfully.
- **`404 Not Found`**: Edition does not exist.
- **`409 Conflict`**: Edition cannot be deleted because physical copies are still associated with it.

---

### GET `/api/admin/books/copies`
Retrieves all physical book copies in stock across all editions, ordered by newest first.

- **Auth Required**: Yes (`ADMIN` role)

#### Responses
- **`200 OK`**: Array of physical copy records.
  ```json
  [
    {
      "id": 101,
      "editionId": 1,
      "title": "Clean Code",
      "isbn13": "9780132350884",
      "isNew": true,
      "buyPrice": 42.00,
      "rentPrice": 8.00,
      "available": true,
      "uploadedByEmail": "admin@bookstore.com"
    }
  ]
  ```
- **`403 Forbidden`**: Caller is not an admin.

---

### DELETE `/api/admin/books/copies/{id}`
Deletes an individual physical copy from inventory.

- **Auth Required**: Yes (`ADMIN` role)
- **Path Parameters**:
  - `id` (Long, required): Physical copy ID (`copy_id`).

#### Responses
- **`204 No Content`**: Physical copy removed from stock.
- **`404 Not Found`**: Copy ID not found.

---

### GET `/api/admin/books/external/search`
Searches for book candidate metadata using OpenLibrary or local database matching.

- **Auth Required**: Yes (`ADMIN` role)
- **Query Parameters**:
  - `q` (String, required): Search query (ISBN, title, or author).
  - `limit` (Integer, optional, default: 10): Maximum candidates to return.

#### Responses
- **`200 OK`**: List of candidates.
  ```json
  [
    {
      "title": "Dune",
      "authors": ["Frank Herbert"],
      "isbn13": "9780441172719",
      "isbn10": "0441172717",
      "pageNumber": 896,
      "description": "Science fiction epic...",
      "coverImage": "https://covers.openlibrary.org/b/id/8234567-L.jpg",
      "publishYear": "1965",
      "publisher": "Chilton Books",
      "provider": "OpenLibrary"
    }
  ]
  ```

---

### GET `/api/admin/books/external/isbn/{isbn}`
Performs a direct candidate lookup for a specific 10- or 13-digit ISBN. Checks local database first, falling back to OpenLibrary API.

- **Auth Required**: Yes (`ADMIN` role)
- **Path Parameters**:
  - `isbn` (String, required): ISBN-10 or ISBN-13.

#### Responses
- **`200 OK`**: Candidate metadata.
- **`404 Not Found`**: No metadata found for given ISBN.

---

## 5. Admin User Management Endpoints (`/api/admin/users`)

All endpoints in this section require an authenticated user with the **`ADMIN`** role.

### GET `/api/admin/users`
Lists all registered user accounts in the platform, ordered by registration date.

- **Auth Required**: Yes (`ADMIN` role)

#### Responses
- **`200 OK`**: Array of user accounts.
  ```json
  [
    {
      "id": 1,
      "email": "admin@bookstore.com",
      "username": "admin",
      "avatarUrl": null,
      "role": "ADMIN",
      "status": "ACTIVE",
      "createdAt": "2026-09-20T10:00:00Z",
      "lastLoginAt": "2026-09-22T01:30:00Z"
    },
    {
      "id": 2,
      "email": "user@example.com",
      "username": "alice",
      "avatarUrl": null,
      "role": "USER",
      "status": "SUSPENDED",
      "createdAt": "2026-09-21T04:15:00Z",
      "lastLoginAt": null
    }
  ]
  ```

---

### POST `/api/admin/users/{id}/suspend`
Suspends a user account. Immediately revokes all active sessions for this user in Redis and blocks future logins.

- **Auth Required**: Yes (`ADMIN` role)
- **Path Parameters**:
  - `id` (Long, required): Target user ID.

#### Business Rules
- Administrators cannot suspend their own account.
- Other administrators cannot be suspended.

#### Responses
- **`200 OK`**: Updated user object with `"status": "SUSPENDED"`.
- **`400 Bad Request`**: Attempted self-suspension or admin suspension.
- **`404 Not Found`**: Target user ID not found.

---

### POST `/api/admin/users/{id}/activate`
Re-activates a suspended user account, allowing them to sign in again.

- **Auth Required**: Yes (`ADMIN` role)
- **Path Parameters**:
  - `id` (Long, required): Target user ID.

#### Responses
- **`200 OK`**: Updated user object with `"status": "ACTIVE"`.
- **`404 Not Found`**: Target user ID not found.


## Stripe Checkout and payment status

See [Stripe payments](stripe.md#api) for the authenticated checkout, resume, and status APIs, and the signed webhook endpoint. Checkout now reserves inventory and returns a hosted URL; it no longer simulates a successful payment. There is no buyer order-cancellation API.

## Ticket requests

See [Tickets](tickets.md#api) for the user and admin ticket APIs. The former direct Book Return endpoints and `POST /api/sell/listings` are replaced by ticket submission and admin resolution.
