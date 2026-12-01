package com.project.ecommerce.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import com.project.ecommerce.entity.User;
import com.project.ecommerce.repository.UserRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Full-stack tests: the real application on a random port, a real (in-memory) database, real
 * JWT security and real HTTP calls. Each test creates its own users/products with unique
 * names, so tests do not depend on each other or on execution order.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiIntegrationTest {

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private UserRepository userRepository;

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper mapper = JsonMapper.builder().build();

    // ------------------------------------------------------------------ helpers

    private record Resp(int status, JsonNode body, String raw) {
    }

    private Resp call(String method, String path, Object body, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api" + path))
                .header("Content-Type", "application/json");
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        HttpRequest.BodyPublisher publisher = body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body), StandardCharsets.UTF_8);
        builder.method(method, publisher);

        HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        String raw = response.body();
        JsonNode json = raw != null && (raw.startsWith("{") || raw.startsWith("[")) ? mapper.readTree(raw) : null;
        return new Resp(response.statusCode(), json, raw);
    }

    private String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Registers a normal user and returns a login token. */
    private String newUserToken() throws Exception {
        String email = unique("user") + "@example.com";
        Resp reg = call("POST", "/users/register",
                Map.of("name", "Test User", "email", email, "password", "password123"), null);
        assertEquals(201, reg.status());
        return login(email);
    }

    private String login(String email) throws Exception {
        Resp login = call("POST", "/users/login", Map.of("email", email, "password", "password123"), null);
        assertEquals(200, login.status());
        return login.body().get("token").asString();
    }

    private String newAdminToken() throws Exception {
        String email = unique("admin") + "@example.com";
        call("POST", "/users/register", Map.of("name", "Admin", "email", email, "password", "password123"), null);
        User admin = userRepository.findByEmail(email).orElseThrow();
        admin.setRole("ADMIN");
        userRepository.save(admin);
        return login(email);
    }

    private JsonNode newProduct(String adminToken, double price, int stock) throws Exception {
        Resp created = call("POST", "/products",
                Map.of("name", unique("Product"), "description", "d", "price", price,
                        "imageUrl", "http://img/x.png", "stock", stock),
                adminToken);
        assertEquals(201, created.status());
        return created.body();
    }

    private Resp addToCart(String token, JsonNode product, int quantity) throws Exception {
        return call("POST", "/cart", Map.of("productId", product.get("id").asLong(), "quantity", quantity), token);
    }

    private static Map<String, Object> checkout(String method) {
        return Map.of("shippingAddress", "12 Beach Road, Chennai", "paymentMethod", method);
    }

    // ------------------------------------------------------------------ registration

    @Test
    void registrationNeverReturnsThePasswordAndRejectsDuplicates() throws Exception {
        String email = unique("reg") + "@example.com";
        Map<String, String> payload = Map.of("name", "Alice", "email", email, "password", "password123");

        Resp first = call("POST", "/users/register", payload, null);
        assertEquals(201, first.status());
        assertFalse(first.raw().toLowerCase().contains("password"));
        assertEquals("USER", first.body().get("role").asString());

        Resp duplicate = call("POST", "/users/register", payload, null);
        assertEquals(409, duplicate.status());
        assertTrue(duplicate.body().get("message").asString().contains("already exists"));
    }

    @Test
    void registrationValidatesInput() throws Exception {
        Resp bad = call("POST", "/users/register",
                Map.of("name", "", "email", "not-an-email", "password", "123"), null);

        assertEquals(400, bad.status());
        assertNotNull(bad.body().get("fieldErrors").get("email"));
        assertNotNull(bad.body().get("fieldErrors").get("password"));
        assertNotNull(bad.body().get("fieldErrors").get("name"));
    }

    @Test
    void loginGivesTheSameFailureForWrongPasswordAndUnknownUser() throws Exception {
        String email = unique("login") + "@example.com";
        call("POST", "/users/register", Map.of("name", "A", "email", email, "password", "password123"), null);

        Resp wrongPassword = call("POST", "/users/login", Map.of("email", email, "password", "nope-nope-nope"), null);
        Resp unknown = call("POST", "/users/login",
                Map.of("email", unique("ghost") + "@example.com", "password", "password123"), null);

        assertEquals(401, wrongPassword.status());
        assertEquals(401, unknown.status());
        assertEquals(wrongPassword.body().get("message").asString(), unknown.body().get("message").asString());
    }

    // ------------------------------------------------------------------ security

    @Test
    void protectedEndpointsRequireAValidToken() throws Exception {
        assertEquals(401, call("GET", "/cart", null, null).status());
        assertEquals(401, call("GET", "/orders/my-orders", null, null).status());
        assertEquals(401, call("GET", "/cart", null, "garbage.token.value").status());
    }

    @Test
    void tokenSignedWithTheOldPubliclyKnownSecretIsRejected() throws Exception {
        // Mints an ADMIN token exactly like an attacker who read the key in the old public repo.
        String forged = new com.project.ecommerce.security.JwtUtil(
                "mysecretkeymysecretkeymysecretkey12345", 3_600_000L)
                .generateToken("admin@example.com", "ADMIN");

        Resp resp = call("POST", "/products",
                Map.of("name", "Evil", "price", 1.0, "stock", 1), forged);

        assertEquals(401, resp.status());
    }

    @Test
    void onlyAdminsCanChangeTheCatalogue() throws Exception {
        String user = newUserToken();
        String admin = newAdminToken();
        Map<String, Object> product = Map.of("name", unique("P"), "price", 10.0, "stock", 1);

        assertEquals(401, call("POST", "/products", product, null).status());
        assertEquals(403, call("POST", "/products", product, user).status());
        assertEquals(201, call("POST", "/products", product, admin).status());
    }

    // ------------------------------------------------------------------ cart + orders (the big fixes)

    @Test
    void cartsAreSeparatePerUser() throws Exception {
        String admin = newAdminToken();
        JsonNode product = newProduct(admin, 100.0, 10);
        String alice = newUserToken();
        String bob = newUserToken();

        assertEquals(201, addToCart(alice, product, 2).status());
        assertEquals(201, addToCart(bob, product, 1).status());

        JsonNode aliceCart = call("GET", "/cart", null, alice).body();
        JsonNode bobCart = call("GET", "/cart", null, bob).body();

        assertEquals(1, aliceCart.size());
        assertEquals(2, aliceCart.get(0).get("quantity").asInt());
        assertEquals(1, bobCart.size());
        assertEquals(1, bobCart.get(0).get("quantity").asInt());
    }

    @Test
    void addingTheSameProductTwiceMergesIntoOneLine() throws Exception {
        String admin = newAdminToken();
        JsonNode product = newProduct(admin, 5.0, 10);
        String user = newUserToken();

        addToCart(user, product, 1);
        addToCart(user, product, 2);

        JsonNode cart = call("GET", "/cart", null, user).body();
        assertEquals(1, cart.size());
        assertEquals(3, cart.get(0).get("quantity").asInt());
    }

    @Test
    void changedQuantityIsSavedAndUsedByTheOrder() throws Exception {
        String admin = newAdminToken();
        JsonNode product = newProduct(admin, 100.0, 10);
        String user = newUserToken();

        long lineId = addToCart(user, product, 1).body().get("id").asLong();

        Resp updated = call("PUT", "/cart/" + lineId, Map.of("quantity", 4), user);
        assertEquals(200, updated.status());

        // Reloading shows the saved quantity (the old +/- buttons only changed the screen).
        assertEquals(4, call("GET", "/cart", null, user).body().get(0).get("quantity").asInt());

        Resp order = call("POST", "/orders/place", checkout("COD"), user);
        assertEquals(201, order.status());
        assertEquals(400.0, order.body().get("totalAmount").asDouble());
        assertEquals(4, order.body().get("items").get(0).get("quantity").asInt());
    }

    @Test
    void placingAnOrderOnlyAffectsTheCallersCart() throws Exception {
        String admin = newAdminToken();
        JsonNode product = newProduct(admin, 100.0, 10);
        String alice = newUserToken();
        String bob = newUserToken();

        addToCart(alice, product, 2);
        addToCart(bob, product, 1);

        Resp order = call("POST", "/orders/place", checkout("COD"), alice);
        assertEquals(201, order.status());
        assertEquals("PLACED", order.body().get("status").asString());
        assertNotNull(order.body().get("createdAt"));
        assertEquals(200.0, order.body().get("totalAmount").asDouble());

        assertEquals(0, call("GET", "/cart", null, alice).body().size());
        // Bob's cart must be untouched and no order may exist for Bob.
        assertEquals(1, call("GET", "/cart", null, bob).body().size());
        assertEquals(0, call("GET", "/orders/my-orders", null, bob).body().get("totalElements").asInt());
        assertEquals(1, call("GET", "/orders/my-orders", null, alice).body().get("totalElements").asInt());
    }

    @Test
    void usersCannotTouchEachOthersCartLinesOrOrders() throws Exception {
        String admin = newAdminToken();
        JsonNode product = newProduct(admin, 10.0, 10);
        String alice = newUserToken();
        String bob = newUserToken();

        long aliceLine = addToCart(alice, product, 1).body().get("id").asLong();

        assertEquals(404, call("PUT", "/cart/" + aliceLine, Map.of("quantity", 2), bob).status());
        assertEquals(404, call("DELETE", "/cart/" + aliceLine, null, bob).status());

        long orderId = call("POST", "/orders/place", checkout("COD"), alice).body().get("id").asLong();
        assertEquals(404, call("GET", "/orders/" + orderId, null, bob).status());
        assertEquals(404, call("POST", "/orders/" + orderId + "/cancel", null, bob).status());
    }

    @Test
    void checkoutRequiresAnAddressAndANonEmptyCart() throws Exception {
        String user = newUserToken();

        assertEquals(400, call("POST", "/orders/place", Map.of("paymentMethod", "COD"), user).status());
        assertEquals(400, call("POST", "/orders/place", checkout("COD"), user).status());
    }

    // ------------------------------------------------------------------ stock + payment + status

    @Test
    void stockIsReducedByOrdersAndRestoredByCancellation() throws Exception {
        String admin = newAdminToken();
        JsonNode product = newProduct(admin, 20.0, 5);
        long productId = product.get("id").asLong();
        String user = newUserToken();

        addToCart(user, product, 3);
        long orderId = call("POST", "/orders/place", checkout("COD"), user).body().get("id").asLong();
        assertEquals(2, call("GET", "/products/" + productId, null, null).body().get("stock").asInt());

        Resp cancelled = call("POST", "/orders/" + orderId + "/cancel", null, user);
        assertEquals(200, cancelled.status());
        assertEquals("CANCELLED", cancelled.body().get("status").asString());
        assertEquals(5, call("GET", "/products/" + productId, null, null).body().get("stock").asInt());

        assertEquals(409, call("POST", "/orders/" + orderId + "/cancel", null, user).status());
    }

    @Test
    void cannotAddOrOrderMoreThanIsInStock() throws Exception {
        String admin = newAdminToken();
        JsonNode product = newProduct(admin, 20.0, 2);
        String user = newUserToken();

        assertEquals(409, addToCart(user, product, 3).status());

        long lineId = addToCart(user, product, 2).body().get("id").asLong();
        assertEquals(409, call("PUT", "/cart/" + lineId, Map.of("quantity", 3), user).status());
    }

    @Test
    void onlyOneBuyerGetsTheLastUnit() throws Exception {
        String admin = newAdminToken();
        JsonNode product = newProduct(admin, 20.0, 1);
        String first = newUserToken();
        String second = newUserToken();

        // Both can put it in the cart while it is still in stock...
        assertEquals(201, addToCart(first, product, 1).status());
        assertEquals(201, addToCart(second, product, 1).status());

        // ...but only the first checkout succeeds.
        assertEquals(201, call("POST", "/orders/place", checkout("CARD"), first).status());
        assertEquals(409, call("POST", "/orders/place", checkout("CARD"), second).status());
        assertEquals(0, call("GET", "/products/" + product.get("id").asLong(), null, null)
                .body().get("stock").asInt());
        // The loser keeps their cart.
        assertEquals(1, call("GET", "/cart", null, second).body().size());
    }

    @Test
    void cardOrdersArePaidAndAdminsCanShipThem() throws Exception {
        String admin = newAdminToken();
        JsonNode product = newProduct(admin, 20.0, 5);
        String user = newUserToken();

        addToCart(user, product, 1);
        JsonNode order = call("POST", "/orders/place", checkout("CARD"), user).body();
        long orderId = order.get("id").asLong();

        assertEquals("PAID", order.get("status").asString());
        assertEquals("PAID", order.get("paymentStatus").asString());

        assertEquals(403, call("PUT", "/orders/" + orderId + "/status", Map.of("status", "SHIPPED"), user).status());

        Resp shipped = call("PUT", "/orders/" + orderId + "/status", Map.of("status", "SHIPPED"), admin);
        assertEquals(200, shipped.status());
        assertEquals("SHIPPED", shipped.body().get("status").asString());

        // Once shipped it can no longer be cancelled by the customer.
        assertEquals(409, call("POST", "/orders/" + orderId + "/cancel", null, user).status());
    }

    // ------------------------------------------------------------------ products

    @Test
    void productListIsPaginatedAndSearchable() throws Exception {
        String admin = newAdminToken();
        String marker = unique("pagetest");
        for (int i = 0; i < 7; i++) {
            call("POST", "/products",
                    Map.of("name", marker + "-" + i, "price", 1.0, "stock", 1), admin);
        }

        JsonNode page1 = call("GET", "/products?q=" + marker + "&size=3&page=0", null, null).body();
        JsonNode page3 = call("GET", "/products?q=" + marker + "&size=3&page=2", null, null).body();

        assertEquals(7, page1.get("totalElements").asInt());
        assertEquals(3, page1.get("totalPages").asInt());
        assertEquals(3, page1.get("content").size());
        assertEquals(1, page3.get("content").size());

        int cappedSize = call("GET", "/products?size=100000", null, null).body().get("size").asInt();
        assertTrue(cappedSize <= 50);
    }

    @Test
    void productValidationAndNotFound() throws Exception {
        String admin = newAdminToken();

        Resp invalid = call("POST", "/products", Map.of("name", "", "price", -1, "stock", -3), admin);
        assertEquals(400, invalid.status());
        assertTrue(invalid.body().get("fieldErrors").size() >= 3);

        assertEquals(404, call("GET", "/products/999999999", null, null).status());
    }

    @Test
    void deletingAProductThatIsInACartWorksAndKeepsOrderHistory() throws Exception {
        String admin = newAdminToken();
        JsonNode sold = newProduct(admin, 10.0, 5);
        JsonNode carted = newProduct(admin, 10.0, 5);
        String user = newUserToken();

        addToCart(user, sold, 1);
        call("POST", "/orders/place", checkout("COD"), user);
        addToCart(user, carted, 1);

        assertEquals(200, call("DELETE", "/products/" + carted.get("id").asLong(), null, admin).status());
        assertEquals(200, call("DELETE", "/products/" + sold.get("id").asLong(), null, admin).status());

        assertEquals(0, call("GET", "/cart", null, user).body().size());
        JsonNode orders = call("GET", "/orders/my-orders", null, user).body();
        assertEquals(sold.get("name").asString(),
                orders.get("content").get(0).get("items").get(0).get("productName").asString());
    }
}
