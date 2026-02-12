package com.staffschedule.api.auth;

import com.staffschedule.auth.AuthService;
import com.staffschedule.auth.SessionTokenService;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/auth")
public class AuthResource {

  private static final AuthErrorResponse INVALID_CREDENTIALS_RESPONSE =
      new AuthErrorResponse("INVALID_CREDENTIALS", "Company, username, or password is incorrect.");

  private final AuthService authService;
  private final SessionTokenService sessionTokenService;

  public AuthResource(AuthService authService, SessionTokenService sessionTokenService) {
    this.authService = authService;
    this.sessionTokenService = sessionTokenService;
  }

  @POST
  @Path("/login")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public Response login(LoginRequest request) {
    if (request == null) {
      return Response.status(Response.Status.UNAUTHORIZED).entity(INVALID_CREDENTIALS_RESPONSE).build();
    }

    return authService
        .authenticate(request.company(), request.username(), request.password())
        .map(user -> Response.ok(sessionTokenService.issue(user)).build())
        .orElseGet(
            () ->
                Response.status(Response.Status.UNAUTHORIZED)
                    .entity(INVALID_CREDENTIALS_RESPONSE)
                    .build());
  }
}
