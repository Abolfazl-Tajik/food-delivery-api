import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import util.HibernateUtil;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

class ApiTest {
    private static HttpServer server;
    private static final HttpClient client = HttpClient.newHttpClient();

    @BeforeAll static void start() throws Exception {
        assertEquals("jdbc:sqlite::memory:", System.getenv("FOOD_DB"));
        server = Main.start(0);
    }

    @AfterAll static void stop() {
        if (server != null) {
            server.stop(0);
            HibernateUtil.shutdown();
        }
    }

    String call(String path, String json, String token, int expected) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json");
        if (path.equals("/payment/online")) request.PUT(HttpRequest.BodyPublishers.ofString(json));
        else if (json != null) request.POST(HttpRequest.BodyPublishers.ofString(json));
        if (token != null) request.header("Authorization", "Bearer " + token);
        var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, response.statusCode(), path);
        return response.body();
    }

    @Test void health() throws Exception {
        assertEquals("ok", JsonParser.parseString(call("/health", null, null, 200)).getAsJsonObject().get("status").getAsString());
    }

    @Test void requireLogin() throws Exception {
        call("/auth/profile", null, null, 401);
    }

    @Test void buyerJourney() throws Exception {
        String signup = """
            {"full_name":"Demo Buyer","phone":"09000000000","email":"buyer@example.test",
             "password":"demo-local","role":"buyer","address":"Tehran"}
            """;
        String login = """
            {"phone":"09000000000","password":"demo-local"}
            """;
        call("/auth/register", signup.replace("\"buyer\"", "\"admin\""), null, 403);
        call("/auth/register", signup, null, 200);
        call("/auth/register", signup, null, 409);
        call("/auth/login", login.replace("demo-local","wrong"), null, 400);
        String token = JsonParser.parseString(call("/auth/login", login, null, 200)).getAsJsonObject().get("token").getAsString();
        assertTrue(call("/auth/profile", null, token, 200).contains("Demo Buyer"));
        call("/favorites", null, token, 200);
        call("/orders/history", null, token, 200);
        try (var db = HibernateUtil.getSessionFactory().openSession()) {
            var tx = db.beginTransaction();
            var shop = new entity.Restaurant();
            shop.setName("Test kitchen");
            shop.setSeller_id(2L);
            shop.setAddress("Tehran");
            shop.setPhone("000");
            shop.setTax_fee(10);
            shop.setAdditional_fee(5);
            db.persist(shop);
            for (int i = 1; i <= 2; i++) {
                var food = new entity.FoodItem();
                food.setName("Dish " + i);
                food.setPrice(100);
                food.setSupply(10);
                food.setRestaurant(shop);
                db.persist(food);
            }
            tx.commit();
        }
        String order = """
            {"vendor_id":1,"items":[{"item_id":2,"quantity":2}]}
            """;
        String payment = """
            {"order_id":1,"method":"wallet"}
            """;
        call("/vendors", "{}", token, 200);
        var receipt = JsonParser.parseString(call("/orders", order, token, 200)).getAsJsonObject();
        assertEquals(215, receipt.get("pay_price").getAsInt());
        // A dish without keywords must still appear in the buyer history.
        assertEquals(1, JsonParser.parseString(call("/orders/history", null, token, 200)).getAsJsonArray().size());
        call("/orders/1", null, token, 200);
        call("/orders/999", null, token, 404);
        call("/wallet/top-up", "{\"amount\":300}", token, 200);
        call("/payment/online", payment, token, 200);
        call("/payment/online", payment, token, 409);
        assertEquals(2, JsonParser.parseString(call("/transactions", null, token, 200)).getAsJsonArray().size());
        try (var db = HibernateUtil.getSessionFactory().openSession()) {
            assertEquals(85.0, db.get(entity.User.class, 1L).getBalance());
        }
        call("/auth/logout", "{}", token, 200);
        call("/auth/profile", null, token, 401);
    }
}


