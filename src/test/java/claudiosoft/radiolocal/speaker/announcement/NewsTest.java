package claudiosoft.radiolocal.speaker.announcement;

import claudiosoft.radiolocal.TestSupport;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NewsTest {

    private static final Instant NOW = Instant.parse("2026-12-26T14:00:00Z");

    @BeforeAll
    static void setUp() throws Exception {
        TestSupport.initLogger();
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static String item(String title, String date, String extra) {
        return "<item><title>" + title + "</title><pubDate>" + date + "</pubDate>" + extra + "</item>";
    }

    private static String read(NewsProvider provider, NewsSource source, String items) throws IOException {
        StringBuilder text = new StringBuilder();
        provider.appendSource(text, source, FeedParser.parse(bytes("<rss><channel>" + items + "</channel></rss>")), NOW);
        return text.toString().trim();
    }

    @Test
    void putsPriorityTopicsFirstThenTheNewest() throws Exception {
        NewsProvider provider = new NewsProvider(new ArrayList<>(), NewsSource.parseList("oroscopo"), 24);
        NewsSource local = new NewsSource("Da Arezzo", "x", NewsSource.parseList("Saione | Giostra"), 3);
        String items = item("Saione vecchia", "Fri, 11 Dec 2026 15:18:06 +0000", "")
                + item("<![CDATA[Saione, riapre la piazza VIDEO]]>", "Sat, 26 Dec 2026 09:00:00 +0000", "")
                + item("Calcio: derby vinto", "Sat, 26 Dec 2026 13:00:00 +0000", "")
                + item("Giostra, decise le date", "Sat, 26 Dec 2026 11:00:00 +0000", "")
                + item("Oroscopo di Saione", "Sat, 26 Dec 2026 12:00:00 +0000", "")
                + item("Turisti in centro", "Sat, 26 Dec 2026 12:30:00 +0000", "");
        assertEquals("Da Arezzo. Saione, riapre la piazza. Giostra, decise le date. Calcio: derby vinto.",
                read(provider, local, items));
        // al giro successivo restano solo quelle non ancora lette
        assertEquals("Da Arezzo. Turisti in centro.", read(provider, local, items));
    }

    @Test
    void readsPublisherEntitiesAndBareAmpersands() throws Exception {
        NewsProvider provider = new NewsProvider(new ArrayList<>(), new ArrayList<>(), 24);
        NewsSource national = new NewsSource("", "x", new ArrayList<>(), 5);
        String items = item("Citt&agrave; & regioni al voto - Il Post", "Sat, 26 Dec 2026 10:00:00 GMT",
                "<source url=\"https://ilpost.it\">Il Post</source>")
                + item("Citt\u00e0 e regioni al voto", "Sat, 26 Dec 2026 09:00:00 GMT", "");
        assertEquals("Citt\u00e0 & regioni al voto, da Il Post.", read(provider, national, items));
    }

    @Test
    void readsAtomAndFindsTheFeedOfAPage() throws Exception {
        List<NewsItem> items = FeedParser.parse(bytes("<?xml version=\"1.0\"?><feed><entry><title>Uno</title>"
                + "<updated>2026-12-26T10:00:00+01:00</updated></entry></feed>"));
        assertEquals(Instant.parse("2026-12-26T09:00:00Z"), items.get(0).published());

        String page = "<html><head><link rel=\"alternate\" type=\"application/rss+xml\" href=\"/feed?a=1&amp;b=2\"></head></html>";
        assertEquals(URI.create("https://sito.it/feed?a=1&b=2"),
                FeedParser.discover(bytes(page), URI.create("https://sito.it/news/")));
        try {
            FeedParser.parse(bytes(page));
            fail("una pagina HTML non è un feed");
        } catch (IOException expected) {
            // corretto
        }
    }
}
