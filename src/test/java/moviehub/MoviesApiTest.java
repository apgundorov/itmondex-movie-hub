package moviehub;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

public class MoviesApiTest {
    private static final String BASE = "http://localhost:8080";
    private static final String FILM = """
            {"title":"Солярис","year":1972}
            """;
    private static MoviesServer server;
    private static HttpClient client;

    @BeforeAll
    static void beforeAll() {
        server = new MoviesServer();
        server.start();
        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    @BeforeEach
    void reset() {
        server.getStore().clear();
    }

    @AfterAll
    static void afterAll() {
        server.stop();
    }

    private HttpResponse<String> request(String method, String path, String body) throws Exception {
        var req = HttpRequest.newBuilder(URI.create(BASE + path))
                .timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        assertTrue(body.startsWith("[") && body.endsWith("]"),
                "Ожидается JSON-массив");
        assertEquals("[]", body, "Ожидается пустой JSON-массив");
    }

    @Test
    void createdMovieAppearsInListAndCanBeRead() throws Exception {
        var created = request("POST", "/movies", FILM);
        assertEquals(201, created.statusCode());
        var expected = JsonParser.parseString("""
                {"id":1,"title":"Солярис","year":1972}
                """);
        assertEquals(expected, JsonParser.parseString(created.body()));
        var list = request("GET", "/movies", "");
        assertEquals(200, list.statusCode());
        assertEquals(JsonParser.parseString("[" + expected + "]"), JsonParser.parseString(list.body()));
        var found = request("GET", "/movies/1", "");
        assertEquals(200, found.statusCode());
        assertEquals(expected, JsonParser.parseString(found.body()));
    }

    @Test
    void deleteRemovesMovie() throws Exception {
        assertEquals(201, request("POST", "/movies", FILM).statusCode());
        var deleted = request("DELETE", "/movies/1", "");
        assertEquals(204, deleted.statusCode());
        assertEquals("", deleted.body());
        assertEquals("[]", request("GET", "/movies", "").body());
        assertError("GET", "/movies/1", "", 404);
        assertError("DELETE", "/movies/1", "", 404);
    }

    @Test
    void invalidInputDoesNotChangeStore() throws Exception {
        for (String body : new String[]{"", "{", "null", "[]", "{}", "{\"title\":\" \",\"year\":2000}",
                "{\"title\":\"Film\",\"year\":-1}", "{\"title\":42,\"year\":2000}"}) {
            assertError("POST", "/movies", body, 400);
        }
        assertEquals("[]", request("GET", "/movies", "").body());
    }

    @Test
    void routingErrorsReturnJson() throws Exception {
        assertError("GET", "/movies/abc", "", 400);
        assertError("GET", "/movies/123", "", 404);
        assertError("GET", "/movies/1/details", "", 404);
        assertError("PUT", "/movies", "", 405);
    }

    private void assertError(String method, String path, String body, int status) throws Exception {
        var response = request(method, path, body);
        assertEquals(status, response.statusCode(), method + " " + path + " " + body);
        assertEquals("application/json; charset=UTF-8",
                response.headers().firstValue("Content-Type").orElseThrow());
        assertFalse(JsonParser.parseString(response.body()).getAsJsonObject()
                .get("message").getAsString().isBlank());
    }
}
