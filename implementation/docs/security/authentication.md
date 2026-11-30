# Authentication and ownership

The local Keycloak realm is imported from `infrastructure/keycloak/realm-aquawise.json`. The Angular app is a public OpenID Connect client using the Authorization Code flow with PKCE S256; it does not contain a client secret. It sends its access token to the Gateway. The Gateway and each Spring service validate the JWT signature through Keycloak's JWK endpoint and validate the external issuer claim.

Compose separates the browser-visible issuer (`http://localhost:18180/realms/aquawise`) from the internal key-distribution URL (`http://keycloak:8080/.../certs`). Never replace the issuer check with signature-only validation.

Farmer ownership comes from the validated token subject; clients cannot supply or override `ownerSub`. Each service persists and queries farmer-owned records by this subject. MS1 applies the same rule to farms and plots. Feign calls from MS4 forward the current Authorization header; source services independently validate it. External APIs must not use another farmer's identifiers to reveal data.

The Compose `.env` holds local development passwords and is gitignored. `.env.example` contains placeholders, not production credentials. The local realm has registration enabled for the demonstration; no user password or production secret is committed.
