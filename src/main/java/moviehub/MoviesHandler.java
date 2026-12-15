package moviehub;

import com.google.gson.*;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class MoviesHandler extends BaseHttpHandler {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private final MoviesStore store;

    public MoviesHandler(MoviesStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();

        if (path.equals("/movies")) {
            if (method.equalsIgnoreCase("GET")) {
                sendJson(ex, 200, JSON.toJson(store.findAll()));
            } else if (method.equalsIgnoreCase("POST")) {
                createMovie(ex);
            } else {
                methodNotAllowed(ex, "GET, POST");
            }
        } else if (path.matches("/movies/[^/]+")) {
            handleMovie(ex, path.substring("/movies/".length()));
        } else {
            error(ex, 404, "Путь не найден");
        }
    }

    private void createMovie(HttpExchange ex) throws IOException {
        Movie movie;
        try {
            var reader = new InputStreamReader(ex.getRequestBody(), StandardCharsets.UTF_8);
            JsonObject data = JSON.fromJson(reader, JsonObject.class);
            if (data == null || !(data.get("title") instanceof JsonPrimitive title)
                    || !title.isString() || !(data.get("year") instanceof JsonPrimitive year)
                    || !year.isNumber() || !year.getAsString().matches("-?[0-9]+")) {
                error(ex, 400, "Нужны строка title и целое число year");
                return;
            }
            movie = store.add(title.getAsString(), Integer.parseInt(year.getAsString()));
        } catch (JsonParseException | NumberFormatException e) {
            error(ex, 400, "Некорректный JSON или год");
            return;
        } catch (IllegalArgumentException e) {
            error(ex, 400, e.getMessage());
            return;
        }
        ex.getResponseHeaders().set("Location", "/movies/" + movie.id());
        sendJson(ex, 201, JSON.toJson(movie));
    }

    private void handleMovie(HttpExchange ex, String value) throws IOException {
        long id;
        try {
            id = Long.parseLong(value);
        } catch (NumberFormatException e) {
            error(ex, 400, "Некорректный ID");
            return;
        }
        if (id <= 0) {
            error(ex, 400, "ID должен быть положительным");
            return;
        }
        String method = ex.getRequestMethod();
        if (method.equalsIgnoreCase("GET")) {
            var movie = store.findById(id);
            if (movie.isPresent()) {
                sendJson(ex, 200, JSON.toJson(movie.get()));
            } else {
                error(ex, 404, "Фильм не найден");
            }
        } else if (method.equalsIgnoreCase("DELETE")) {
            if (store.delete(id)) {
                sendNoContent(ex);
            } else {
                error(ex, 404, "Фильм не найден");
            }
        } else {
            methodNotAllowed(ex, "GET, DELETE");
        }
    }

    private void methodNotAllowed(HttpExchange ex, String allowed) throws IOException {
        ex.getResponseHeaders().set("Allow", allowed);
        error(ex, 405, "Метод не поддерживается");
    }

    private void error(HttpExchange ex, int status, String message) throws IOException {
        sendJson(ex, status, JSON.toJson(new ErrorResponse(message)));
    }
}
