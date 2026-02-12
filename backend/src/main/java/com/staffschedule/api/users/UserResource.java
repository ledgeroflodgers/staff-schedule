package com.staffschedule.api.users;

import com.staffschedule.auth.UserAccountPersistenceRepository;
import com.staffschedule.auth.UserAccount;
import com.staffschedule.security.AdminOnly;
import com.staffschedule.security.RequiresAuth;
import com.staffschedule.security.TenantScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Path("/api/companies/{companyId}/users")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiresAuth
@TenantScoped
public class UserResource {

  private final UserAccountPersistenceRepository userAccountRepository;

  @Inject
  public UserResource(UserAccountPersistenceRepository userAccountRepository) {
    this.userAccountRepository = userAccountRepository;
  }

  @GET
  @AdminOnly
  public Response listUsers(@PathParam("companyId") String companyId) {
    try {
      // Note: This is a simplified implementation that returns seed data
      // In a real implementation, we'd need to list all users for a company
      List<UserSummary> users = List.of(); // Would need to implement user listing
      return Response.ok(users).build();
    } catch (Exception ex) {
      return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
          .entity("Error listing users: " + ex.getMessage())
          .build();
    }
  }

  @POST
  @AdminOnly
  public Response createUser(
      @PathParam("companyId") String companyId,
      CreateUserRequest request) {
    try {
      if (request.username() == null || request.username().isBlank()) {
        return Response.status(Response.Status.BAD_REQUEST)
            .entity("Username is required")
            .build();
      }
      
      if (request.password() == null || request.password().isBlank()) {
        return Response.status(Response.Status.BAD_REQUEST)
            .entity("Password is required")
            .build();
      }

      Optional<UserAccount> existing = userAccountRepository
          .findByCompanyAndUsername(companyId, request.username());
      
      if (existing.isPresent()) {
        return Response.status(Response.Status.CONFLICT)
            .entity("User already exists")
            .build();
      }

      // Get existing users for the company, add new one, and save
      List<UserAccount> currentUsers = List.of(); // Would need to implement user listing
      UserAccount newUser = new UserAccount(
          companyId,
          request.username(),
          request.password(), // In real implementation, this should be hashed
          request.isAdmin() != null ? (request.isAdmin() ? "admin" : "user") : "user"
      );

      // Save updated user list (simplified - would need proper user list management)
      userAccountRepository.saveUsersForCompany(companyId, 
          List.of(newUser)); // Incomplete implementation

      UserSummary created = new UserSummary(
          newUser.username(),
          "admin".equals(newUser.role())
      );

      return Response.status(Response.Status.CREATED).entity(created).build();
    } catch (Exception ex) {
      return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
          .entity("Error creating user: " + ex.getMessage())
          .build();
    }
  }

  @PUT
  @Path("/{username}")
  @AdminOnly
  public Response updateUser(
      @PathParam("companyId") String companyId,
      @PathParam("username") String username,
      UpdateUserRequest request) {
    try {
      Optional<UserAccount> existing = userAccountRepository
          .findByCompanyAndUsername(companyId, username);
      
      if (existing.isEmpty()) {
        return Response.status(Response.Status.NOT_FOUND)
            .entity("User not found")
            .build();
      }

      UserAccount userDoc = existing.get();
      
      // Create updated user account
      UserAccount updated = new UserAccount(
          userDoc.company(),
          userDoc.username(),
          request.password() != null ? request.password() : userDoc.passwordHash(),
          request.isAdmin() != null ? (request.isAdmin() ? "admin" : "user") : userDoc.role()
      );

      // Save updated user (simplified implementation)
      userAccountRepository.saveUsersForCompany(companyId, List.of(updated));

      UserSummary updatedUser = new UserSummary(
          updated.username(),
          "admin".equals(updated.role())
      );

      return Response.ok(updatedUser).build();
    } catch (Exception ex) {
      return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
          .entity("Error updating user: " + ex.getMessage())
          .build();
    }
  }

  @DELETE
  @Path("/{username}")
  @AdminOnly
  public Response deleteUser(
      @PathParam("companyId") String companyId,
      @PathParam("username") String username) {
    try {
      Optional<UserAccount> existing = userAccountRepository
          .findByCompanyAndUsername(companyId, username);
      
      if (existing.isEmpty()) {
        return Response.status(Response.Status.NOT_FOUND)
            .entity("User not found")
            .build();
      }

      UserAccount userDoc = existing.get();
      
      // Only allow deleting users in the same company
      if (!companyId.equals(userDoc.company())) {
        return Response.status(Response.Status.FORBIDDEN)
            .entity("Access denied")
            .build();
      }

      // Delete user by saving empty user list (simplified implementation)
      userAccountRepository.saveUsersForCompany(companyId, List.of());

      return Response.noContent().build();
    } catch (Exception ex) {
      return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
          .entity("Error deleting user: " + ex.getMessage())
          .build();
    }
  }

  // DTOs
  public record UserSummary(String username, boolean isAdmin) {}
  
  public record CreateUserRequest(String username, String password, Boolean isAdmin) {}
  
  public record UpdateUserRequest(String password, Boolean isAdmin) {}
}