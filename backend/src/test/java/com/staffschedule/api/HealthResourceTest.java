package com.staffschedule.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.lang.reflect.Method;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HealthResourceTest {

  @Test
  void healthEndpointContractIsStable() throws NoSuchMethodException {
    Path resourcePath = HealthResource.class.getAnnotation(Path.class);
    assertNotNull(resourcePath);
    assertEquals("/health", resourcePath.value());

    Method healthMethod = HealthResource.class.getDeclaredMethod("health");
    assertTrue(healthMethod.isAnnotationPresent(GET.class));

    Produces produces = healthMethod.getAnnotation(Produces.class);
    assertNotNull(produces);
    assertEquals(1, produces.value().length);
    assertEquals(MediaType.APPLICATION_JSON, produces.value()[0]);

    Map<String, String> payload = new HealthResource().health();
    assertEquals("ok", payload.get("status"));
    assertEquals("staff-schedule-backend", payload.get("service"));
  }
}
