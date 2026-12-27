package tn.aquawise.environment;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** The farmer who sent the request. The owner always comes from the checked token, never from the request body. */
public final class CurrentUser {
    /** Owner used when MS2 runs alone, without Keycloak (local "dev" profile). */
    public static final String LOCAL = "local";

    private CurrentUser() { }

    public static String id() {
        var token = token();
        return token == null ? LOCAL : token.getToken().getSubject();
    }

    /** Authorization header to forward to another microservice, or null when there is no token. */
    static String bearer() {
        var token = token();
        return token == null ? null : "Bearer " + token.getToken().getTokenValue();
    }

    private static JwtAuthenticationToken token() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt ? jwt : null;
    }
}
