package com.staffschedule.api;

import com.staffschedule.security.AdminOnly;
import com.staffschedule.security.RequiresAuth;
import com.staffschedule.security.TenantScoped;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.util.Map;

@Path("/api/companies/{companyId}/guard-probe")
@Produces(MediaType.APPLICATION_JSON)
public class AuthorizationGuardProbeResource {

  @GET
  @Path("/member")
  @RequiresAuth
  @TenantScoped
  public Map<String, String> memberAccess() {
    return Map.of("access", "member");
  }

  @GET
  @Path("/admin")
  @AdminOnly
  @TenantScoped
  public Map<String, String> adminAccess() {
    return Map.of("access", "admin");
  }
}
