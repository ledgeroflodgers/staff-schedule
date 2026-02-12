package com.staffschedule.security;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.ext.Provider;

@Provider
@AdminOnly
@Priority(Priorities.AUTHORIZATION)
public class AdminOnlyFilter implements ContainerRequestFilter {

  @Override
  public void filter(ContainerRequestContext requestContext) {
    AuthContext authContext = AuthContextExtractor.fromHeaders(requestContext.getHeaders()).orElse(null);
    if (authContext == null) {
      AuthenticatedFilter.abort(
          requestContext,
          jakarta.ws.rs.core.Response.Status.UNAUTHORIZED,
          "Missing or invalid auth context");
      return;
    }

    if (authContext.role() != AuthRole.ADMIN) {
      AuthenticatedFilter.abort(
          requestContext, jakarta.ws.rs.core.Response.Status.FORBIDDEN, "Admin role required");
    }
  }
}
