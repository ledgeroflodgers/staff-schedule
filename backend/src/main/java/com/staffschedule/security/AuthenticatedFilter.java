package com.staffschedule.security;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import java.util.Map;

@Provider
@RequiresAuth
@Priority(Priorities.AUTHENTICATION)
public class AuthenticatedFilter implements ContainerRequestFilter {

  @Override
  public void filter(ContainerRequestContext requestContext) {
    if (AuthContextExtractor.fromHeaders(requestContext.getHeaders()).isEmpty()) {
      abort(requestContext, Response.Status.UNAUTHORIZED, "Missing or invalid auth context");
    }
  }

  static void abort(ContainerRequestContext requestContext, Response.Status status, String message) {
    requestContext.abortWith(
        Response.status(status)
            .type(MediaType.APPLICATION_JSON)
            .entity(Map.of("error", message))
            .build());
  }
}
