package com.staffschedule.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.enterprise.context.ApplicationScoped;
import java.io.IOException;
import java.io.UncheckedIOException;

@ApplicationScoped
public class JsonCodec {

  private final ObjectMapper objectMapper;

  public JsonCodec() {
    this.objectMapper =
        new ObjectMapper()
            .findAndRegisterModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
  }

  public <T> T decode(byte[] payload, Class<T> type) {
    try {
      return objectMapper.readValue(payload, type);
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
  }

  public byte[] encode(Object value) {
    try {
      return objectMapper.writeValueAsBytes(value);
    } catch (JsonProcessingException exception) {
      throw new UncheckedIOException(exception);
    }
  }
}
