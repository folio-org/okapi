package org.folio.okapi.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class RequestPathTest {

  @ParameterizedTest
  @ValueSource(strings = {
      "/_/proxy/health",
      "/_/proxy/tenants/diku/modules",
      "/_/proxy/tenants/diku/modules/mod-users-19.0.0",
      "/_/proxy/tenants/diku/modules?full=true",
      "/_/proxy/tenants/diku/modules?q=a/../b",
      "/users/a.b",
      "/users/..a",
      "/users/a%2eb",
      "/users/...",
      "/",
  })
  void notAmbiguous(String uri) {
    assertThat(RequestPath.isAmbiguous(uri)).isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "/_/proxy/health#x",
      "/_/proxy/health#",
      "/_/proxy/health?x=1#y",
      "/_/proxy/tenants/diku/modules/..",
      "/_/proxy/tenants/diku/modules/../",
      "/_/proxy/tenants/../modules",
      "/_/proxy/tenants/diku/./modules",
      "/_/proxy/tenants/diku/modules/.",
      "/_/proxy/tenants/diku/modules/%2e%2e",
      "/_/proxy/tenants/diku/modules/%2E%2E",
      "/_/proxy/tenants/diku/modules/.%2e",
      "/_/proxy/tenants/diku/modules/%2e",
      "/_/proxy/tenants/diku/modules/..?full=true",
      "/_/proxy/tenants/diku/modules/%zz",
  })
  void ambiguous(String uri) {
    assertThat(RequestPath.isAmbiguous(uri)).isTrue();
  }

  @ParameterizedTest
  @CsvSource({
      "/_/proxy/health, /_/proxy/health",
      "/_/proxy/tenants/diku/modules?full=true, /_/proxy/tenants/diku/modules",
      "/_/proxy/tenants/di%6bu, /_/proxy/tenants/diku",
      "/_/proxy/tenants/diku/modules/mod%2Bx, /_/proxy/tenants/diku/modules/mod%2Bx",
      "/_/proxy/tenants/diku/modules/mod%2bx, /_/proxy/tenants/diku/modules/mod%2Bx",
  })
  void sameDecodedPath(String uri, String normalizedPath) {
    assertThat(RequestPath.sameDecodedPath(uri, normalizedPath)).isTrue();
  }

  @ParameterizedTest
  @CsvSource({
      "/_/proxy/tenants/diku/modules/.., /_/proxy/tenants/diku/",
      "/_/proxy/tenants/../modules, /_/proxy/modules",
      "/_/proxy//tenants, /_/proxy/tenants",
      "/_/proxy/health#/x, /_/proxy/health#/x",
      "/_/proxy/tenants/diku, /_/proxy/tenants/other",
  })
  void differentDecodedPath(String uri, String normalizedPath) {
    assertThat(RequestPath.sameDecodedPath(uri, normalizedPath)).isFalse();
  }
}
