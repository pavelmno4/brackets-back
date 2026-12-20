### Application for Creating Tournament Brackets

This app helps you to:

1. Create a competition with a brief description.
2. Allow participants to register for the competition.
3. Generate tournament brackets.

This is the backend part of the Brackets app.
To view the frontend, visit the [brackets-front](https://github.com/pavelmno4/brackets-front) repository.

To set up the environment and start the app:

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
