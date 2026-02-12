package com.staffschedule.security;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.ext.Provider;

@Provider
@TenantScoped
@Priority(Priorities.AUTHORIZATION)
public class TenantIsolationFilter implements ContainerRequestFilter {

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

    String companyId = requestContext.getUriInfo().getPathParameters().getFirst("companyId");
    if (companyId == null || companyId.isBlank()) {
      return;
    }

    if (!companyId.equals(authContext.companyId())) {
      AuthenticatedFilter.abort(
          requestContext,
          jakarta.ws.rs.core.Response.Status.FORBIDDEN,
          "Cross-company access is not allowed");
    }
  }
}
