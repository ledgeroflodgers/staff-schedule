package com.staffschedule.api;

import static io.restassured.RestAssured.given;

import io.quarkus.test.junit.QuarkusTest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

@QuarkusTest
class AuthorizationGuardProbeResourceTest {

  @Test
  void memberRouteRequiresAuthContext() {
    given()
        .when()
        .get("/api/companies/acme/guard-probe/member")
        .then()
        .statusCode(401)
        .body(Matchers.containsString("auth context"));
  }

  @Test
  void memberRouteAllowsSameCompanyUser() {
    given()
        .header("Authorization", bearerToken("acme", "u-1", "user"))
        .when()
        .get("/api/companies/acme/guard-probe/member")
        .then()
        .statusCode(200)
        .body(Matchers.containsString("member"));
  }

  @Test
  void memberRouteDeniesCrossCompanyAccess() {
    given()
        .header("Authorization", bearerToken("globex", "u-1", "user"))
        .when()
        .get("/api/companies/acme/guard-probe/member")
        .then()
        .statusCode(403)
        .body(Matchers.containsString("Cross-company"));
  }

  @Test
  void adminRouteDeniesUserRole() {
    given()
        .header("Authorization", bearerToken("acme", "u-1", "user"))
        .when()
        .get("/api/companies/acme/guard-probe/admin")
        .then()
        .statusCode(403)
        .body(Matchers.containsString("Admin role required"));
  }

  @Test
  void adminRouteAllowsAdminRole() {
    given()
        .header("Authorization", bearerToken("acme", "u-admin", "admin"))
        .when()
        .get("/api/companies/acme/guard-probe/admin")
        .then()
        .statusCode(200)
        .body(Matchers.containsString("admin"));
  }

  private static String bearerToken(String company, String username, String role) {
    String payload = company + "|" + username + "|" + role + "|session-1|1739290000";
    String encodedPayload =
        Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
    return "Bearer v1." + encodedPayload;
  }
}
