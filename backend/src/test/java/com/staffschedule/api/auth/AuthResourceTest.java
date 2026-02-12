package com.staffschedule.api.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.staffschedule.auth.AuthService;
import com.staffschedule.auth.CredentialStore;
import com.staffschedule.auth.SeedUserAccountData;
import com.staffschedule.auth.SessionTokenService;
import com.staffschedule.auth.UserAccountPersistenceRepository;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.staffschedule.persistence.InMemoryObjectStorage;
import com.staffschedule.persistence.JsonCodec;
import com.staffschedule.persistence.PersistenceKeyLayout;

class AuthResourceTest {

  private AuthResource authResource;

  @BeforeEach
  void setUp() {
    UserAccountPersistenceRepository userAccountPersistenceRepository =
        new UserAccountPersistenceRepository(
            new InMemoryObjectStorage(),
            new JsonCodec(),
            new PersistenceKeyLayout(),
            new SeedUserAccountData());
    AuthService authService = new AuthService(new CredentialStore(userAccountPersistenceRepository));
    SessionTokenService sessionTokenService = new SessionTokenService();
    authResource = new AuthResource(authService, sessionTokenService);
  }

  @Test
  void loginSuccessReturnsTokenSessionPayload() {
    Response response = authResource.login(new LoginRequest("acme", "alice", "alice-pass"));

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    LoginResponse payload = assertInstanceOf(LoginResponse.class, response.getEntity());
    assertNotNull(payload.accessToken());
    assertTrue(payload.accessToken().startsWith("v1."));
    assertEquals("Bearer", payload.tokenType());
    assertEquals(3600L, payload.expiresInSeconds());
    assertEquals("acme", payload.company());
    assertEquals("alice", payload.username());
    assertEquals("admin", payload.role());
    assertNotNull(payload.sessionId());
    assertTrue(payload.expiresAtEpochSeconds() > payload.issuedAtEpochSeconds());
  }

  @Test
  void loginRejectsInvalidPassword() {
    Response response = authResource.login(new LoginRequest("acme", "alice", "wrong-password"));

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    AuthErrorResponse error = assertInstanceOf(AuthErrorResponse.class, response.getEntity());
    assertEquals("INVALID_CREDENTIALS", error.code());
  }

  @Test
  void loginRejectsCrossCompanyCredentialMismatch() {
    Response response = authResource.login(new LoginRequest("acme", "alice", "globex-pass"));

    assertEquals(Response.Status.UNAUTHORIZED.getStatusCode(), response.getStatus());
    AuthErrorResponse error = assertInstanceOf(AuthErrorResponse.class, response.getEntity());
    assertEquals("INVALID_CREDENTIALS", error.code());
    assertEquals("Company, username, or password is incorrect.", error.message());
  }
}
