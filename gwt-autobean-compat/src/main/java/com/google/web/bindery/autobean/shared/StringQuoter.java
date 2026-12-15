package com.google.web.bindery.autobean.shared;

import io.instanto.wire.json.Json;
import io.instanto.wire.runtime.JsonSplittable;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Creates and parses {@link Splittable} values. */
public final class StringQuoter {

  private static final String ISO8601_PATTERN = "yyyy-MM-dd'T'HH:mm:ss.SSSz";
  private static final DateFormat ISO8601 =
      new SimpleDateFormat(ISO8601_PATTERN, Locale.getDefault());
  private static final String RFC2822_PATTERN = "EEE, d MMM yyyy HH:mm:ss Z";
  private static final DateFormat RFC2822 =
      new SimpleDateFormat(RFC2822_PATTERN, Locale.getDefault());

  private StringQuoter() {}

  public static Splittable create(boolean value) {
    return new JsonSplittable(value);
  }

  public static Splittable create(double value) {
    return new JsonSplittable(value);
  }

  public static Splittable create(String value) {
    return value == null ? Splittable.NULL : new JsonSplittable(value);
  }

  public static Splittable createSplittable() {
    return new JsonSplittable(new java.util.LinkedHashMap<String, Object>());
  }

  public static Splittable createIndexed() {
    return new JsonSplittable(new java.util.ArrayList<Object>());
  }

  public static Splittable nullValue() {
    return new JsonSplittable((Object) null);
  }

  public static String quote(String raw) {
    return Json.quote(raw);
  }

  public static Splittable split(String payload) {
    if (payload == null) {
      return null;
    }
    return JsonSplittable.parse(payload);
  }

  public static Date tryParseDate(String date) {
    try {
      return new Date(Long.parseLong(date));
    } catch (NumberFormatException ignored) {
      // Fall through to the date formats used by GWT.
    }
    if (date.endsWith("Z")) {
      date = date.substring(0, date.length() - 1) + "+0000";
    }
    try {
      return ISO8601.parse(date);
    } catch (ParseException ignored) {
      // Try the next format.
    }
    try {
      return RFC2822.parse(date);
    } catch (ParseException ignored) {
      // Unparseable.
    }
    return null;
  }
}
