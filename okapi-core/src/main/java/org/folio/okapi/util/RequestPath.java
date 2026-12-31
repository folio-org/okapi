package org.folio.okapi.util;

import java.util.Arrays;
import org.apache.logging.log4j.Logger;
import org.folio.okapi.common.OkapiLogger;
import org.folio.okapi.common.UrlDecoder;

/**
 * Checks that a request target has exactly one interpretation.
 *
 * <p>Okapi selects routing entries and required permissions from the request
 * target as received, while the internal module dispatches on the normalized
 * path. These must agree, so request targets that normalize to something else
 * are rejected.
 */
public final class RequestPath {

  private static final Logger logger = OkapiLogger.get();

  private RequestPath() {
    throw new IllegalStateException("Utility class");
  }

  /**
   * Return path part of request target: everything before the first ? or #.
   * @param uri request target as received
   * @return path part
   */
  static String rawPath(String uri) {
    int len = uri.length();
    int q = uri.indexOf('?');
    if (q != -1) {
      len = q;
    }
    int f = uri.indexOf('#');
    if (f != -1 && f < len) {
      len = f;
    }
    return uri.substring(0, len);
  }

  private static String[] decodedSegments(String path) {
    var segments = path.split("/", -1);
    for (int i = 0; i < segments.length; i++) {
      segments[i] = UrlDecoder.decode(segments[i], false);
    }
    return segments;
  }

  /**
   * Check whether request target is ambiguous.
   *
   * <p>A request target is ambiguous if it has a fragment, which is not allowed in
   * a request target, or if its path has a segment that is, or decodes to,
   * "." or "..". Such targets are interpreted differently before and after path
   * normalization.
   *
   * @param uri request target as received
   * @return true if ambiguous; false otherwise
   */
  public static boolean isAmbiguous(String uri) {
    if (uri.indexOf('#') != -1) {
      return true;
    }
    try {
      for (String segment : decodedSegments(rawPath(uri))) {
        if (".".equals(segment) || "..".equals(segment)) {
          return true;
        }
      }
    } catch (IllegalArgumentException e) {
      logger.debug("Malformed percent-encoding in request path", e);
      return true;
    }
    return false;
  }

  /**
   * Check whether normalized path designates the same resource as request target.
   *
   * <p>Paths are compared segment by segment after percent-decoding, so that
   * differences in percent-encoding alone are accepted.
   *
   * @param uri request target as received
   * @param normalizedPath normalized path
   * @return true if same; false otherwise
   */
  public static boolean sameDecodedPath(String uri, String normalizedPath) {
    try {
      return Arrays.equals(decodedSegments(rawPath(uri)), decodedSegments(normalizedPath));
    } catch (IllegalArgumentException e) {
      logger.debug("Malformed percent-encoding in request path", e);
      return false;
    }
  }
}
