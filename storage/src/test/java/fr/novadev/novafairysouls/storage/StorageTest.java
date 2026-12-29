package fr.novadev.novafairysouls.storage;

import fr.novadev.novafairysouls.api.FairySoulsAPI.HistoryEntry;
import fr.novadev.novafairysouls.api.Params;
import fr.novadev.novafairysouls.storage.PlayerData.Change;
import fr.novadev.novafairysouls.storage.PlayerData.Claim;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class StorageTest {

    @TempDir
    File folder;

    private Storage open(String type) throws Exception {
        return Storage.open(new Params(Collections.<String, Object>singletonMap("type", type), null), folder);
    }

    @ParameterizedTest
    @ValueSource(strings = {"YAML", "SQLITE"})
    void survivesRestartAndNeverClaimsTwice(String type) throws Exception {
        try (Storage storage = open(type)) {
            storage.name("a", "Alice");
            storage.name("b", "Bob");
            assertTrue(storage.claim("a", "s.1", new Claim(5, 2, 900, 80, 0)));
            assertFalse(storage.claim("a", "s.1", new Claim(6, 3, 1, 1, 0)));
            storage.claim("a", "s2", new Claim(7, 1, 1, 100, 1));
            storage.claim("b", "s2", new Claim(7, 1, 1, 100, 1));
            storage.record("a", Arrays.asList(new Change(Change.Kind.ADD, "wins", 2), new Change(Change.Kind.MIN, "best", 900)),
                    new HistoryEntry("s.1", "SUCCESS", 900, 80, 5));
            storage.record("a", Arrays.asList(new Change(Change.Kind.ADD, "wins", 1), new Change(Change.Kind.MIN, "best", 1500)), null);
        }
        try (Storage storage = open(type)) {
            PlayerData data = storage.load("a");
            assertEquals(3, data.value("wins"));
            assertEquals(900, data.value("best"));
            assertEquals(2, data.value("collected"));
            assertEquals("SUCCESS", data.history.get(0).result);
            assertEquals(Claim.PENDING, data.claims.get("s.1").state);
            assertTrue(storage.state("a", "s.1", Claim.PENDING, Claim.GIVING));
            assertFalse(storage.state("a", "s.1", Claim.PENDING, Claim.GIVING));
            assertEquals(Claim.GIVING, storage.load("a").claims.get("s.1").state);
            assertEquals("Alice", storage.top("collected", false, 10).get(0).name);
            assertEquals("Bob", storage.top("collected", true, 10).get(0).name);
            storage.reset("a", "s.1");
            assertEquals(1, storage.load("a").value("collected"));
            assertTrue(storage.load("a").history.isEmpty());
            storage.reset("a", null);
            assertTrue(storage.load("a").claims.isEmpty());
            assertEquals(1, storage.load("b").claims.size());
        }
    }
}
