# common-user-service

Profiles, farm memberships, worker permissions and assignments. Keycloak owns credentials and tokens. Planned store `mysql_users`.

All routes are proposed. Apply the [shared contract rules](README.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Access |
| --- | --- | --- | --- | --- | --- | --- | --- |
| GET | /api/v1/users/me | Read signed-in profile | None | userId, displayName | 200 | 404 | Signed-in user |
| PUT | /api/v1/farms/{farmId}/members/{userId} | Set farm membership | role | farmId, userId, role | 200 | 400, 404, 503 | Farm owner |
| PUT | /api/v1/farms/{farmId}/tasks/{taskId}/assignee | Assign a worker | workerId | farmId, taskId, workerId | 200 | 400, 404, 409, 503 | Owner or manager |
| GET | /internal/v1/farms/{farmId}/access | Check membership and optional assignment | subject, permission, taskId (optional) | allowed | 200 | 400, 503 | Authorized service |

## Dependencies and failures

Common calls MS4 task scope before assignment and MS1 internal farm scope before setting membership. Only a member with the worker role on that farm can receive an assignment. A dependency outage returns 503 and leaves membership or assignment unchanged.
