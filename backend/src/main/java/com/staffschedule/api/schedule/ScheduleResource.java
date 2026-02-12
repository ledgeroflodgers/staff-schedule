package com.staffschedule.api.schedule;

import com.staffschedule.schedule.DefaultCompanyTimeZoneResolver;
import com.staffschedule.schedule.PersistentScheduleRepository;
import com.staffschedule.schedule.ScheduleAccessDeniedException;
import com.staffschedule.schedule.ScheduleEntry;
import com.staffschedule.schedule.ScheduleService;
import com.staffschedule.schedule.WeekLockedException;
import com.staffschedule.security.AuthContext;
import com.staffschedule.security.AuthContextExtractor;
import com.staffschedule.security.RequiresAuth;
import com.staffschedule.security.TenantScoped;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;

@Path("/api/companies/{companyId}/schedules")
@Produces(MediaType.APPLICATION_JSON)
public class ScheduleResource {

  private final ScheduleService scheduleService;

  @Inject
  public ScheduleResource(ScheduleService scheduleService) {
    this.scheduleService = scheduleService;
  }

  @GET
  @RequiresAuth
  @TenantScoped
  public Response viewSchedule(
      @PathParam("companyId") String companyId,
      @QueryParam("weekStartDate") String weekStartDate) {
    try {
      LocalDate weekStart = parseWeekStartDate(weekStartDate);
      boolean weekLocked = scheduleService.isLockedForCompany(companyId, weekStart);
      return Response.ok(
              new ScheduleWeekResponse(
                  companyId,
                  weekStart.toString(),
                  scheduleService.viewCompanySchedule(companyId, weekStart),
                  weekLocked))
          .build();
    } catch (IllegalArgumentException ex) {
      return badRequest(ex.getMessage());
    }
  }

  @PUT
  @Path("/{userId}")
  @Consumes(MediaType.APPLICATION_JSON)
  @RequiresAuth
  @TenantScoped
  public Response updateSchedule(
      @PathParam("companyId") String companyId,
      @PathParam("userId") String userId,
      ScheduleUpdateRequest request,
      @jakarta.ws.rs.core.Context HttpHeaders headers) {
    if (request == null || request.weekStartDate() == null || request.hours() == null) {
      return badRequest("weekStartDate and hours are required");
    }

    try {
      AuthContext authContext =
          AuthContextExtractor.fromHeaders(headers.getRequestHeaders())
              .orElseThrow(() -> new IllegalArgumentException("Missing or invalid auth context"));
      LocalDate weekStart = parseWeekStartDate(request.weekStartDate());
      ScheduleEntry updated =
          scheduleService.updateOwnSchedule(companyId, userId, weekStart, request.hours(), authContext);
      return Response.ok(updated).build();
    } catch (ScheduleAccessDeniedException | WeekLockedException ex) {
      return Response.status(Response.Status.FORBIDDEN).entity(Map.of("error", ex.getMessage())).build();
    } catch (IllegalArgumentException ex) {
      return badRequest(ex.getMessage());
    }
  }

  private static Response badRequest(String message) {
    return Response.status(Response.Status.BAD_REQUEST).entity(Map.of("error", message)).build();
  }

  private static LocalDate parseWeekStartDate(String weekStartDate) {
    if (weekStartDate == null || weekStartDate.isBlank()) {
      throw new IllegalArgumentException("weekStartDate query parameter is required");
    }
    return LocalDate.parse(weekStartDate);
  }
}
