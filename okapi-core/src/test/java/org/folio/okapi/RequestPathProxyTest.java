package org.folio.okapi;

import io.vertx.core.DeploymentOptions;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpClient;
import io.vertx.core.http.HttpClientResponse;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.unit.TestContext;
import io.vertx.ext.unit.junit.VertxUnitRunner;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Request targets that are interpreted differently before and after path
 * normalization must be rejected before routing and authorization.
 */
@RunWith(VertxUnitRunner.class)
public class RequestPathProxyTest {

  private final int port = 9231;
  private Vertx vertx;
  private HttpClient client;

  @Before
  public void setUp(TestContext context) {
    vertx = Vertx.vertx();
    client = vertx.createHttpClient();
    DeploymentOptions opt = new DeploymentOptions()
        .setConfig(new JsonObject().put("port", Integer.toString(port)));
    vertx.deployVerticle(MainVerticle.class.getName(), opt)
        .onComplete(context.asyncAssertSuccess());
  }

  @After
  public void tearDown(TestContext context) {
    vertx.close().onComplete(context.asyncAssertSuccess());
  }

  // the request target is sent as given; the client does not normalize it
  private Future<Integer> status(HttpMethod method, String requestTarget) {
    return status(method, requestTarget, null);
  }

  private Future<Integer> status(HttpMethod method, String requestTarget, JsonObject body) {
    return client.request(method, port, "localhost", requestTarget)
        .compose(req -> {
          if (body == null) {
            return req.send();
          }
          req.putHeader("Content-Type", "application/json");
          return req.send(body.encode());
        })
        .compose(res -> res.body().map(b -> res.statusCode()));
  }

  private Future<Void> expect(HttpMethod method, String requestTarget, JsonObject body,
      int expected) {
    return status(method, requestTarget, body).map(code -> {
      if (code != expected) {
        throw new AssertionError(method + " " + requestTarget + ": expected "
            + expected + " but got " + code);
      }
      return null;
    });
  }

  private void assertStatus(TestContext context, HttpMethod method, String requestTarget,
      int expected) {
    status(method, requestTarget).onComplete(context.asyncAssertSuccess(code ->
        context.assertEquals(expected, code, method + " " + requestTarget)));
  }

  @Test
  public void validTargetsAccepted(TestContext context) {
    assertStatus(context, HttpMethod.GET, "/_/proxy/health", 200);
    assertStatus(context, HttpMethod.GET, "/_/proxy/tenants/supertenant", 200);
    assertStatus(context, HttpMethod.GET, "/_/proxy/tenants/supertenant/modules", 200);
    assertStatus(context, HttpMethod.GET, "/_/proxy/tenants/supertenant/modules?full=true", 200);
  }

  @Test
  public void fragmentRejected(TestContext context) {
    assertStatus(context, HttpMethod.GET, "/_/proxy/health#x", 400);
  }

  @Test
  public void dotSegmentsRejected(TestContext context) {
    assertStatus(context, HttpMethod.GET, "/_/proxy/tenants/supertenant/modules/..", 400);
    assertStatus(context, HttpMethod.GET, "/_/proxy/tenants/supertenant/modules/%2e%2e", 400);
    assertStatus(context, HttpMethod.GET, "/_/proxy/tenants/supertenant/./modules", 400);
  }

  @Test
  public void dotSegmentsRejectedForDelete(TestContext context) {
    JsonObject tenant = new JsonObject().put("id", "testlib");
    expect(HttpMethod.POST, "/_/proxy/tenants", tenant, 201)
        .compose(x -> expect(HttpMethod.DELETE, "/_/proxy/tenants/testlib/modules/..", null, 400))
        .compose(x -> expect(HttpMethod.DELETE, "/_/proxy/tenants/testlib/install/..", null, 400))
        // the tenant must not have been deleted
        .compose(x -> expect(HttpMethod.GET, "/_/proxy/tenants/testlib", null, 200))
        .onComplete(context.asyncAssertSuccess());
  }

  @Test
  public void dotSegmentsRejectedForPost(TestContext context) {
    JsonObject md = new JsonObject().put("id", "test-module-1.0.0");
    expect(HttpMethod.POST, "/_/proxy/tenants/../modules", md, 400)
        // the module descriptor must not have been created
        .compose(x -> expect(HttpMethod.GET, "/_/proxy/modules/test-module-1.0.0", null, 404))
        .onComplete(context.asyncAssertSuccess());
  }

  @Test
  public void dispatchedPathMustMatchRoutedPath(TestContext context) {
    // no dot-segments, but the normalized path still differs from the target
    assertStatus(context, HttpMethod.GET, "/_/proxy//tenants/supertenant", 400);
  }
}
