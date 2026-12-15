package moviehub;

public record Movie(long id, String title, int year) {
    public Movie {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Укажите название фильма");
        }
        title = title.strip();
        if (year < 1 || year > 9999) {
            throw new IllegalArgumentException("Год должен быть от 1 до 9999");
        }
    }
}
