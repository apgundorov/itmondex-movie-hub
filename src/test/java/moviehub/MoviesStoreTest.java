package moviehub;

import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MoviesStoreTest {
    private final MoviesStore store = new MoviesStore();

    @Test
    void listIsAnOrderedSnapshot() {
        Movie a = store.add("Солярис", 1972);
        Movie b = store.add("Сталкер", 1979);
        var snapshot = store.findAll();
        assertTrue(store.delete(a.id()));
        assertEquals(List.of(a, b), snapshot);
        assertEquals(List.of(b), store.findAll());
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
    }

    @Test
    void deletedIdsAreNotReused() {
        Movie first = store.add("Солярис", 1972);
        store.delete(first.id());
        Movie second = store.add("Солярис", 2002);
        assertNotEquals(first.id(), second.id());
        assertTrue(store.findById(first.id()).isEmpty());
        assertEquals(second, store.findById(second.id()).orElseThrow());
    }

    @Test
    void clearResetsDataAndSequence() {
        store.add("Солярис", 1972);
        store.clear();
        assertTrue(store.findAll().isEmpty());
        assertEquals(1, store.add("Сталкер", 1979).id());
    }
}
