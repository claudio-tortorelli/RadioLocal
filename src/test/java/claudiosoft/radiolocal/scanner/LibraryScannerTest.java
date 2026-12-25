package claudiosoft.radiolocal.scanner;

import claudiosoft.radiolocal.TestSupport;
import claudiosoft.radiolocal.model.Track;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LibraryScannerTest {

    @TempDir
    Path root;

    @BeforeAll
    static void setUp() throws Exception {
        TestSupport.initLogger();
    }

    private void createWav(String relativePath) throws IOException {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        AudioFormat format = new AudioFormat(8000, 16, 1, true, false);
        try (AudioInputStream audio = new AudioInputStream(new ByteArrayInputStream(new byte[16000]), format, 8000)) {
            AudioSystem.write(audio, AudioFileFormat.Type.WAVE, file.toFile());
        }
    }

    @Test
    void rescanDoesNotDuplicateTracks() throws Exception {
        createWav("A/Artista/Album/brano.wav");
        LibraryScanner scanner = new LibraryScanner(root);
        scanner.scan(true);
        scanner.scan(true);
        assertEquals(1, scanner.scan().getAllTracks().size());
    }

    @Test
    void rescanRemovesDeletedFiles() throws Exception {
        createWav("A/Artista/Album/uno.wav");
        createWav("A/Artista/Album/due.wav");
        LibraryScanner scanner = new LibraryScanner(root);
        scanner.scan(true);
        Files.delete(root.resolve("A/Artista/Album/due.wav"));
        scanner.scan(true);
        assertEquals(1, scanner.scan().getAllTracks().size());
    }

    @Test
    void accentedNamesArePreserved() throws Exception {
        createWav("P/Perch\u00e9/Album/Felicit\u00e0.wav");
        LibraryScanner scanner = new LibraryScanner(root);
        scanner.scan(true);
        Track track = scanner.scan().getAllTracks().get(0);
        assertEquals("Perch\u00e9", track.getArtist());
        assertEquals("Felicit\u00e0", track.getTitle());
    }

    @Test
    void unknownFlagIsStored() throws Exception {
        createWav("brano.wav");
        LibraryScanner scanner = new LibraryScanner(root);
        scanner.scan(true);
        assertTrue(scanner.scan().getAllTracks().get(0).isUnknown());
    }

    @Test
    void oldDatabaseWithWindowsPathsIsReadable() throws Exception {
        createWav("A/Artista/brano.wav");
        String url = "jdbc:sqlite:" + root.resolve("library.db");
        try (Connection conn = DriverManager.getConnection(url); Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE artist (id INTEGER PRIMARY KEY, name TEXT NOT NULL UNIQUE)");
            stmt.execute("CREATE TABLE album (id INTEGER PRIMARY KEY, name TEXT NOT NULL, artist_id INTEGER NOT NULL)");
            stmt.execute("CREATE TABLE track (id INTEGER PRIMARY KEY, path TEXT NOT NULL, title TEXT, duration INTEGER, album_id INTEGER NOT NULL)");
            stmt.execute("INSERT INTO artist VALUES (1, 'Artista')");
            stmt.execute("INSERT INTO album VALUES (1, 'Album', 1)");
            stmt.execute("INSERT INTO track VALUES (1, 'A\\Artista\\brano.wav', 'brano', 1, 1)");
        }
        List<Track> tracks = new LibraryScanner(root).scan().getAllTracks();
        assertEquals(1, tracks.size());
        assertTrue(tracks.get(0).getFile().exists());
    }
}
