# Token Bucket Rate Limiter API

I have build A Spring Boot project that implements API rate limiting using the Token Bucket algorithm with Redis.

It keeps track of how many requests a user can make within a minute (configured to 5 requests/minute). If a user exceeds the limit, it blocks them with a `429 Too Many Requests` error.

### High Availability (In-Memory Fallback)

If the Redis server goes offline, has connection issues, or has invalid credentials, the application **automatically falls back to a thread-safe in-memory rate limiter** so that the API remains fully functional and doesn't return 500 errors.

---

## Features

- **Rate Limiting**: Restricts users to 5 requests per minute.
- **Temporary Ban**: Allows admins to temporarily ban a user for a set amount of minutes.
- **Blacklist**: Allows admins to permanently blacklist a user.
- **Automatic Fallback**: Seamlessly switches to in-memory tracking if Redis is unreachable.

---

## API Endpoints

### 1. Test Rate Limiter (GET)

Check if a user is allowed to make a request.

- **URL**: `/api/test?userId=user123`
- **Response**:
  - Allowed: `✅Request Allowed` (HTTP 200)
  - Blocked: `Too Many Requests` (HTTP 429)

### 2. Blacklist User (POST)

Permanently block a user.

- **URL**: `/admin/blacklist?userId=user123`

### 3. Remove Blacklist (POST)

- **URL**: `/admin/remove-blacklist?userId=user123`

### 4. Temporary Ban (POST)

Ban a user for a specific number of minutes.

- **URL**: `/admin/ban?userId=user123&minutes=5`

### 5. Unban User (POST)

- **URL**: `/admin/unban?userId=user123`

---

## How It Works

1. Every request to `/api/**` goes through a `RateLimitInterceptor`.
2. The interceptor checks:
   - Is the user permanently blacklisted?
   - Is the user temporarily banned?
   - Does the user have tokens left in their bucket?
3. If all checks pass, the request goes through and consumes one token.

---

## Running Locally

1. Clone the repository and navigate to the folder:
   ```bash
   git clone https://github.com/21trishajana/rate-limiter-service.git
   cd rate-limiter-service
   ```
2. Configure your Redis credentials in `src/main/resources/application.properties` (or leave it as default to use the in-memory fallback):
   ```properties
   spring.data.redis.host=${REDIS_HOST:localhost}
   spring.data.redis.port=${REDIS_PORT:6379}
   spring.data.redis.password=${REDIS_PASSWORD:}
   ```
3. Run the application:
   ```bash
   ./mvnw spring-boot:run
   ```
4. Test it in your browser or Postman at: `http://localhost:8081/api/test?userId=test_user`

---

## Deploying to Render

1. Connect this repository to a new Web Service on **Render**.
2. Add your Redis credentials as environment variables in the Render dashboard:
   - `REDIS_HOST`
   - `REDIS_PORT`
   - `REDIS_PASSWORD`
