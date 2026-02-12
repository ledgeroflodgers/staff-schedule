package com.staffschedule.api;

import static io.restassured.RestAssured.given;

import io.quarkus.test.junit.QuarkusTest;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ScheduleResourceTest {

  @Test
  void scheduleViewAllowsCompanyUser() {
    given()
        .header("Authorization", bearerToken("acme", "alice", "user"))
        .queryParam("weekStartDate", "2099-01-05")
        .when()
        .get("/api/companies/acme/schedules")
        .then()
        .statusCode(200)
        .body(Matchers.containsString("\"companyId\":\"acme\""))
        .body(Matchers.containsString("\"weekLocked\":false"));
  }

  @Test
  void scheduleUpdateAllowsSelfEdit() {
    given()
        .header("Authorization", bearerToken("acme", "alice", "user"))
        .contentType("application/json")
        .body("{\"weekStartDate\":\"2099-01-05\",\"hours\":8}")
        .when()
        .put("/api/companies/acme/schedules/alice")
        .then()
        .statusCode(200)
        .body(Matchers.containsString("\"userId\":\"alice\""));
  }

  @Test
  void scheduleUpdateDeniesOtherUserEdit() {
    given()
        .header("Authorization", bearerToken("acme", "alice", "user"))
        .contentType("application/json")
        .body("{\"weekStartDate\":\"2099-01-05\",\"hours\":8}")
        .when()
        .put("/api/companies/acme/schedules/bob")
        .then()
        .statusCode(403)
        .body(Matchers.containsString("only their own schedule"));
  }

  @Test
  void scheduleUpdateDeniesLockedPriorWeek() {
    given()
        .header("Authorization", bearerToken("acme", "alice", "user"))
        .contentType("application/json")
        .body("{\"weekStartDate\":\"2000-01-03\",\"hours\":8}")
        .when()
        .put("/api/companies/acme/schedules/alice")
        .then()
        .statusCode(403)
        .body(Matchers.containsString("locked"));
  }

  @Test
  void scheduleViewShowsWeekLockedState() {
    given()
        .header("Authorization", bearerToken("acme", "alice", "user"))
        .queryParam("weekStartDate", "2000-01-03")
        .when()
        .get("/api/companies/acme/schedules")
        .then()
        .statusCode(200)
        .body(Matchers.containsString("\"weekLocked\":true"));
  }

  private static String bearerToken(String company, String username, String role) {
    String payload = company + "|" + username + "|" + role + "|session-1|1739290000";
    String encodedPayload =
        Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
    return "Bearer v1." + encodedPayload;
  }
}
