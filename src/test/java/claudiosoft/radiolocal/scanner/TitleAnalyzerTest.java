package claudiosoft.radiolocal.scanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.Test;

class TitleAnalyzerTest {

    private static void check(String raw, String hint, Integer year, String artist, String title, String featuring) {
        TrackName name = TitleAnalyzer.analyze(raw, hint, year);
        assertEquals(artist, name.artist(), raw);
        assertEquals(title, name.title(), raw);
        assertEquals(featuring, name.featuring(), raw);
    }

    @Test
    void removesArtistAndVideoNoise() {
        check("Take That - Patience (Official Video)", "Take That", 2007, "Take That", "Patience", null);
        check("Lukas Graham - 7 Years [Official Music Video]", "Lukas Graham", 2016, "Lukas Graham", "7 Years", null);
        check("Non Sono Una Signora - Loredana Bert\u00e8", "Loredana Bert\u00e8", 1982, "Loredana Bert\u00e8", "Non Sono Una Signora", null);
        check("LE ORME - Marinai (HD)", "Le Orme", 1982, "Le Orme", "Marinai", null);
        check("Mod\u00e0 - La notte - Videoclip ufficiale", "Mod\u00e0", null, "Mod\u00e0", "La notte", null);
    }

    @Test
    void separatesGuests() {
        check("Nek - Sei solo tu feat Laura Pausini (Official Video)", "Nek feat. Laura Pausini", 2015,
                "Nek", "Sei solo tu", "Laura Pausini");
        check("Feder - Goodbye feat. Lyse (Official Video)", "Feder feat. Lyse", 2015, "Feder", "Goodbye", "Lyse");
    }

    @Test
    void handlesFullWidthCharactersAndArchivePrefix() {
        check("1953 HITS ARCHIVE\uff1a The Song From Moulin Rouge - Percy Faith & Felicia Sanders (a #1 record)",
                "Percy Faith & Felicia Sanders", 1953,
                "Percy Faith & Felicia Sanders", "The Song From Moulin Rouge", null);
    }

    @Test
    void splitsArtistWhenThereIsNoHint() {
        check("01 - Queen - Innuendo", null, null, "Queen", "Innuendo", null);
        check("America", null, 1964, null, "America", null);
    }

    @Test
    void recognizesShortOrVariantArtistNames() {
        check("Gu\u00e8 - Brivido ft. Marracash", "Gu\u00e8 Pequeno feat. Marracash", 2025, "Gu\u00e8 Pequeno", "Brivido", "Marracash");
        check("Gu\u00e8, Rose Villain, Luch\u00e8 - Chico (Visual)", "Gu\u00e8 Pequeno feat. Rose Villain & Luch\u00e8", 2020,
                "Gu\u00e8 Pequeno", "Chico", "Rose Villain & Luch\u00e8");
        check("Eurythmics, Annie Lennox, Dave Stewart - Revival", "Eurythmics", 1989, "Eurythmics", "Revival", null);
        check("Mel & Kim - Showing Out", "Mel and Kim", 1987, "Mel and Kim", "Showing Out", null);
        check("DEMIS ROUSSEOS -  DOLCE VELENO  -", "Demis Roussos", 1979, "Demis Roussos", "Dolce veleno", null);
        check("1988 Videomusic - Faccia da pirla - CHARLIE", "Charlie", 1988, "Charlie", "Faccia da pirla", null);
        check("A BOCCA CHIUSA (CLAUDIO VILLA - VIS RADIO 1953)", "Claudio Villa", 1953, "Claudio Villa", "A bocca chiusa", null);
        check("Cecilia Gayle - \uff02El Pam Pam\uff02 Official Videoclip", "Cecilia Gayle", 1997, "Cecilia Gayle", "El Pam Pam", null);
        check("Magic Moments - Perry Como (#1 UK hit)", "Perry Como", 1958, "Perry Como", "Magic Moments", null);
    }

    @Test
    void keepsMeaningfulText() {
        check("Video Killed the Radio Star", "The Buggles", null, "The Buggles", "Video Killed the Radio Star", null);
        check("Vai! (Remix)", "Alfa", null, "Alfa", "Vai! (Remix)", null);
        check("L'amore \u00e8 blu\u2026ma ci sei tu", "Maurizio", null, "Maurizio", "L'amore \u00e8 blu...ma ci sei tu", null);
        assertNull(TitleAnalyzer.analyze("Sold", null, null).artist());
    }
}
