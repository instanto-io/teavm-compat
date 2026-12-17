package io.instanto.requestfactory.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonTest {

  @Test
  void roundTripsNestedValues() {
    Map<String, Object> value = new LinkedHashMap<>();
    value.put("F", "com.example.Factory");
    value.put("I", Arrays.asList("hello Ada", 42L, true, null));
    value.put("nested", Map.of("a", "b\\\"c"));

    String json = Json.stringify(value);
    Object parsed = Json.parse(json);

    assertEquals(value.get("F"), ((Map<?, ?>) parsed).get("F"));
    List<?> invocation = (List<?>) ((Map<?, ?>) parsed).get("I");
    assertEquals("hello Ada", invocation.get(0));
    assertEquals(42L, invocation.get(1));
    assertEquals(Boolean.TRUE, invocation.get(2));
    assertNull(invocation.get(3));
    assertEquals("b\\\"c", ((Map<?, ?>) ((Map<?, ?>) parsed).get("nested")).get("a"));
  }

  @Test
  void parsesEscapesAndNumbers() {
    Object parsed = Json.parse("{\"s\":\"a\\n\\u00e9\",\"d\":1.5,\"i\":-7}");
    Map<?, ?> object = (Map<?, ?>) parsed;
    assertEquals("a\n\u00e9", object.get("s"));
    assertEquals(1.5, object.get("d"));
    assertEquals(-7L, object.get("i"));
  }

  @Test
  void writesStringsSafely() {
    String json = Json.stringify("a\"b\\c\n");
    assertEquals("\"a\\\"b\\\\c\\n\"", json);
    assertTrue(Json.parse(json) instanceof String);
  }

  @Test
  void rejectsNonFiniteNumbersInsteadOfWritingInvalidJson() {
    assertThrows(IllegalArgumentException.class, () -> Json.stringify(Double.NaN));
    assertThrows(IllegalArgumentException.class, () -> Json.stringify(Double.POSITIVE_INFINITY));
    assertThrows(IllegalArgumentException.class, () -> Json.stringify(Float.NEGATIVE_INFINITY));
    assertEquals("1.5", Json.stringify(1.5));
  }
}
