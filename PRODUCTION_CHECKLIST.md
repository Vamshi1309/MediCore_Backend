## Tests

What Medicore already has:
- Unit test: AdminServiceImpl.createStaff, valid doctor request (Mockito,         ArgumentCaptor; checks password is hashed and the doctor profile is saved)
- Unit test: PharmacyServiceImpl.getDispenseHistoryByPatient, happy path
  (checks order, names, and that the access guard is called)
- Integration test: PharmacyServiceImpl concurrency, two threads dispensing the last unit
  at the same time (Testcontainers PostgreSQL, repeated 10 times; stock never goes below 0)
- contextLoads test exists but is disabled (needs a running PostgreSQL)

What is missing:
- Failure-case tests (wrong input, not found, no permission) for the services above
- Tests for other services: AuthServiceImpl (login), appointments, prescriptions, inventory
- Controller tests (@WebMvcTest + MockMvc): status codes, validation errors
- Repository tests (@DataJpaTest) for custom queries
- One end-to-end test for appointment booking
- Coverage report (JaCoCo): no idea yet how much code is tested
- Tests do not run automatically on push (no CI)

## Errors

What MediCore already has:
- One GlobalExceptionHandler (@RestControllerAdvice) for the whole app
- Same error format everywhere: ApiResponse.error(message)
- Correct status codes: 400 bad input, 401 bad login, 403 wrong role,
  404 not found, 409 already exists, 502 SMS provider failure
- DTO validation (@NotBlank, @Size, @Email) with a handler for validation errors
- Clear messages for bad JSON and wrong enum values (lists accepted values)
- Catch-all handler for unexpected errors, which logs the exception

What is missing:
- Catch-all 500 sends ex.getMessage() to the client: can leak SQL or internal details.
  Should send a generic message (and later a request id)
- No handler for OptimisticLockingFailureException: two users editing the same row
  get a 500 instead of 409 "please retry"
- Validation returns only the first field error, not all of them
- UsernameNotFoundException returns its own message: may reveal whether an account exists
- IllegalStateException returns 400, but it usually means a bug on our side (should be 500)
- Errors have no timestamp, path or error code
- Errors from the security filters (missing or expired token) may not use ApiResponse
  format: they happen before the controller, so this handler never sees them
- No tests for error responses
- Small: Fast2SmsException handler logs "Twilio Exception" (old name)
- Unknown URLs return 500 instead of 404 (NoResourceFoundException is caught
  by the catch-all handler; Spring Boot 3.4.5)

## Security

What MediCore already has:
- Passwords hashed with BCrypt
- Stateless JWT: access token 15 minutes, refresh token 7 days (refresh has a unique jti)
- Logout blacklists the access token (TokenBlacklistService)
- Role-based rules for every URL group (ADMIN, DOCTOR, PATIENT, PHARMACIST, ...)
- Custom 401 entry point and 403 access-denied handler
- Secrets read from environment variables; JWT_SECRET has no default
- CSRF disabled: fine, because the API uses Bearer tokens, not cookies
- Elastic IP attached: the server's IP stays the same after a restart

What is missing:
- JwtFilter does not check the token "type": a refresh token is accepted as an access token
- System.out.println prints phone numbers and roles on every request:
  personal data in logs (hospital app); remove or use a logger at debug level
- Swagger UI is open to everyone; should be off in production
- No CORS config (needed if a browser frontend on another domain calls the API)
- No rate limiting on login and OTP endpoints (OTP can be guessed by brute force)
- No account lockout after many wrong passwords
- Password rule is only "at least 6 characters"
- Filter errors use {"message": ...}, not the ApiResponse format
- Patient data: AccessGuard (patient sees only own data) must be used on every
  patient endpoint, not only pharmacy history; not checked yet ?
- Refresh token: is it rotated (new one each time) and revoked on logout? ?
- secretKey.getBytes() without a charset (small: use StandardCharsets.UTF_8)
- No domain name and no HTTPS: API is called by IP over plain HTTP, so passwords,
  OTPs and tokens are not encrypted. Needs a domain + HTTPS certificate on Nginx

## CI/CD (automatic build, test and deploy)

What MediCore already has:
- GitHub Actions workflow: builds the Docker image, pushes it to ECR, deploys to EC2
- AWS login with OIDC: no AWS keys stored in GitHub
- Deploy through SSM: no SSH port open, no SSH key in GitHub
- Images tagged with the commit SHA (and latest): each version can be found again
- Concurrency group: two deploys never run at the same time
- Workflow waits for the deploy result and shows the error output if it fails

What is missing:
- No CI: nothing builds or runs tests on push or pull request
- Tests are never run before deploy: the Dockerfile uses -DskipTests
- Deploy is manual only (workflow_dispatch), and can be started from any branch:
  an unmerged branch could go to production
- No health check after deploy: SSM "Success" only means the commands ran,
  not that the app started correctly
- No rollback step: going back means re-running with an old image tag by hand
- Short downtime on every deploy (one EC2, container is replaced)
- Only production: no staging environment to test first

## Monitoring (logs, errors, dashboards)

What MediCore already has:
- Logs can be read with docker logs through an SSM terminal
- Unexpected exceptions are logged (log.error in GlobalExceptionHandler)

What is missing:
- Logs are plain text, not JSON; no request id to follow one request
- Logs live only inside the container: lost when the container is replaced
  on each deploy; no central place to search them
- No error tracking (for example Sentry): exceptions are not grouped or reported
- No Actuator: no /actuator/health endpoint, no metrics
- No dashboard (error rate, response time, CPU, database connections)
- No alerts: a crash is found only when someone opens the app
- No uptime check from outside