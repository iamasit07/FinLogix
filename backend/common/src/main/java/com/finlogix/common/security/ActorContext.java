package com.finlogix.common.security;

import com.finlogix.common.enums.RoleCode;
import com.finlogix.common.exceptions.ForbiddenException;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Immutable authenticated actor context derived from a validated stateless JWT
 * and attached to the current HTTP request (no Spring Security).
 */
public final class ActorContext {

    public static final String REQUEST_ATTRIBUTE = "finlogix.actorContext";

    private final UUID actorId;
    private final String email;
    private final Set<RoleCode> roles;

    public ActorContext(UUID actorId, String email, Collection<RoleCode> roles) {
        if (actorId == null) {
            throw new IllegalArgumentException("actorId must not be null.");
        }
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("email must not be blank.");
        }
        this.actorId = actorId;
        this.email = email.trim();
        if (roles == null || roles.isEmpty()) {
            this.roles = Collections.emptySet();
        } else {
            EnumSet<RoleCode> copy = EnumSet.noneOf(RoleCode.class);
            for (RoleCode role : roles) {
                if (role != null) {
                    copy.add(role);
                }
            }
            this.roles = Collections.unmodifiableSet(copy);
        }
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getEmail() {
        return email;
    }

    public Set<RoleCode> getRoles() {
        return roles;
    }

    /**
     * Returns {@code true} if the actor holds at least one of the supplied roles.
     */
    public boolean hasRole(RoleCode... allowedRoles) {
        if (allowedRoles == null || allowedRoles.length == 0 || roles.isEmpty()) {
            return false;
        }
        for (RoleCode candidate : allowedRoles) {
            if (candidate != null && roles.contains(candidate)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Enforces that the actor holds at least one of {@code allowedRoles}, throwing
     * {@link ForbiddenException} otherwise.
     */
    public void requireAnyRole(RoleCode... allowedRoles) {
        if (!hasRole(allowedRoles)) {
            throw new ForbiddenException("Actor lacks required role permissions for this operation.");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ActorContext that)) {
            return false;
        }
        return Objects.equals(actorId, that.actorId) && Objects.equals(email, that.email)
                && Objects.equals(roles, that.roles);
    }

    @Override
    public int hashCode() {
        return Objects.hash(actorId, email, roles);
    }

    @Override
    public String toString() {
        return "ActorContext{actorId=" + actorId + ", email='" + email + "', roles=" + roles + '}';
    }
}
