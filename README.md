### Application for Creating Tournament Brackets

This app helps you to:

1. Create a competition with a brief description.
2. Allow participants to register for the competition.
3. Generate tournament brackets.

This is the backend part of the Brackets app.
To view the frontend, visit the [brackets-front](https://github.com/pavelmno4/brackets-front) repository.

### Java runtime

Build and run with JDK 25 LTS, at least Temurin 25.0.5.1+2 or the equivalent
vendor patch for [CVE-2026-114938](https://adoptium.net/en-GB/news/2026/11/eclipse-temurin-8u514-110331-170211-210131-25051-27011-available).
The Gradle toolchain selects the Java major version. Use the patched JDK for
the Gradle JVM in your IDE and for local launches.

With SDKMAN, run `sdk env install` if needed, then `sdk env` in the project
directory. Otherwise set `JAVA_HOME` and update `PATH`. Verify with
`./gradlew --version` and run `./gradlew check installDist`.

Jib uses a pinned Temurin JRE image for Linux amd64 and arm64. Update the
tag and manifest digest together when applying future JRE patches.
Existing deployments need to be rebuilt and restarted with the new runtime.

### Environment

| variable           | type   | required |
|--------------------|--------|----------|
| KTOR_PORT          | number | false    |
| KTOR_AUTH_SIGN_KEY | hex    | true     |
| KTOR_LOG_LEVEL     | text   | false    |
| DB_JDBC_URL        | text   | true     |
| DB_PASSWORD        | text   | true     |
| DB_USERNAME        | text   | true     |

### Backend API contract

Competition, participant and grid creation return 201 with the created object. Batch grid
generation returns 201 with an array. Collection reads return 200 and an array, including
`[]` for an empty result. Participant deletion returns 204 with no body. Do not call
`response.json()` on that response.

Handled client errors return JSON such as `{"status":409,"message":"Expected RUNNING stage"}`.
Use the HTTP status for control flow. Messages are intended for diagnostics.

| Status | Meaning |
| --- | --- |
| 400 | Malformed request, invalid UUID or query parameter |
| 401 / 403 | Authentication required or operation forbidden |
| 404 | Resource missing or outside the specified competition |
| 409 | Competition stage or match state prevents the change |
| 422 | Invalid bracket operation, category or medal selection |

For `POST /competitions/{competitionId}/grids/single`, send `gender`, `ageCategory`
and `weightCategory`. Use `POST /competitions/{competitionId}/grids` for multiple weights.
Generation requires at least one weighed participant in the selection and supports up to
32 per category. Successful generation replaces matching grids and removes unweighed
participants in that selection in the same transaction.

Winner changes invalidate later matches on the affected branch. Changing a winner or
swapping starting positions clears the grid's medal assignments. Repeating the same
winner selection preserves the results. Only distinct starting positions in the same
tree can be swapped, before either position has a recorded match result.
