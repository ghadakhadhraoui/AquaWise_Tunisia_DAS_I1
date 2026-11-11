# MS1 – User & Access Management (NEW)

Project directory user-access-service. Planned Session 4 contract. See [shared rules](README.md) and [data model](../DATA-MODEL.md).

| Method | URI | Purpose | Request fields | Response fields | Success | Additional errors | Permission |
| --- | --- | --- | --- | --- | --- | --- | --- |
| GET | /api/v1/users/me | Read own UserProfile | None | Public profile fields | 200 | 404 | Signed-in user |
| PATCH | /api/v1/users/me/preferences | Change preferences | preferredLanguage, timeZone | userId, preferredLanguage, timeZone, updatedAt | 200 | 400 | Own profile |
| PUT | /api/v1/farms/{farmId}/members/{userId} | Set FarmMembership | role, status | membershipId, userId, farmId, role, status, joinedAt | 200 | 400, 404, 409, 503 | OWNER |
| POST | /api/v1/farms/{farmId}/invitations | Create FarmInvitation | invitedEmail, offeredRole, expiresAt | invitationId, invitationStatus, expiresAt, invitationToken (creation only) | 201 | 400, 404, 409, 503 | OWNER or MANAGER |
| POST | /api/v1/invitations/{invitationId}/accept | Accept invitation and ensure membership | invitationToken | invitationId, membershipId, invitationStatus | 200 | 400, 404, 409, 410, 503 | Matching verified email |
| PUT | /api/v1/farms/{farmId}/tasks/{taskId}/assignee | Assign WorkerAssignment | workerId (UserProfile ID) | assignmentId, membershipId, taskId, assignedAt | 200 | 400, 404, 409, 503 | OWNER or MANAGER |
| GET | /internal/v1/farms/{farmId}/access | Check permission and optional task assignment | subject, permission, taskId? | allowed, userId? | 200 | 400, 503 | Service audience |

## Dependencies and validation

MS1 reads MS2 farm scope before membership changes and MS5 task scope before assignment. Scope routes return structural IDs using service credentials, without recursively calling MS1. Local account status and membership gate every permission. Credentials and token revocation remain Keycloak responsibilities. UserProfile is ensured from trusted identity claims after sign-in or owner provisioning.

Named response entities use the attributes in DATA-MODEL.md. A ? marks an optional field. IDs and audit timestamps are server-generated. UUID references are checked against authoritative scope. Internal unavailability returns 503. Public APIs also apply the shared 401/403 rules. All business operations are planned.

Public profile output omits keycloakUserId. No API exposes tokenHash. Invitation creation returns a random invitationToken once. Store only its hash. Acceptance requires the matching verified email and atomically ensures membership. Expired invitations return 410. Roles derive a fixed permission matrix. Only OWNER grants/transfers OWNER; MANAGER can invite WORKER or ADVISOR. Reject self-escalation.

Owner provisioning may create a minimal UserProfile from the external subject. firstName, lastName, email and lastLoginAt may be absent until trusted identity synchronization. Invitation acceptance always uses a verified identity email.

An allowed internal access response supplies the resolved local UserProfile.userId for MS5 audit fields approvedByUserId and completedByUserId. Callers never treat an untrusted request user ID as proof of identity.
