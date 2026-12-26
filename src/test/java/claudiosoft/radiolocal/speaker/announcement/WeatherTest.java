package claudiosoft.radiolocal.speaker.announcement;

import claudiosoft.radiolocal.TestSupport;
import claudiosoft.radiolocal.model.Track;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WeatherTest {

    private static final ZoneOffset ZONE = ZoneOffset.ofHours(1);
    private static final long NOW = LocalDateTime.of(2026, 12, 26, 10, 0).toEpochSecond(ZONE);
    private static final String CURRENT = "{\"main\":{\"temp\":7.6},\"weather\":[{\"description\":\"cielo coperto\"}]}";

    @BeforeAll
    static void setUp() throws Exception {
        TestSupport.initLogger();
    }

    private static String slot(int day, int hour, double temp, String description, double pop) {
        long time = LocalDateTime.of(2026, 12, day, hour, 0).toEpochSecond(ZONE);
        return "{\"dt\":" + time + ",\"main\":{\"temp\":" + temp + "},\"weather\":[{\"description\":\""
                + description + "\"}],\"pop\":" + pop + "}";
    }

    @Test
    void describesNowNextHoursAndTomorrow() {
        String forecast = "{\"city\":{\"timezone\":3600},\"list\":["
                + slot(26, 13, 9, "nubi sparse", 0.1) + ","
                + slot(26, 16, 8, "nubi sparse", 0) + ","
                + slot(27, 7, 0.8, "pioggia leggera", 0.64) + ","
                + slot(27, 13, 10, "pioggia leggera", 0.2) + "]}";
        assertEquals("Il meteo di Arezzo. Adesso 8 gradi, cielo coperto."
                + " Nelle prossime ore nubi sparse, temperature tra 8 e 9 gradi."
                + " Domani pioggia leggera, temperature tra 1 e 10 gradi, probabilità di precipitazioni 60 per cento.",
                WeatherProvider.buildText("Arezzo", CURRENT, forecast, NOW));
    }

    @Test
    void worksWithoutForecastAndRejectsEmptyData() {
        assertEquals("Il meteo di Arezzo. Adesso 8 gradi, cielo coperto.",
                WeatherProvider.buildText("Arezzo", CURRENT, null, NOW));
        assertNull(WeatherProvider.buildText("Arezzo", "{}", null, NOW));
    }

    private static final class FakeWeather extends WeatherProvider {

        FakeWeather() {
            super("x", "Arezzo,IT", 600);
        }

        @Override
        public Optional<String> getAnnouncement(Track track) {
            return Optional.of("meteo");
        }
    }

    @Test
    void scheduledWeatherFollowsItsInterval() {
        List<AnnouncementProvider> providers = new ArrayList<>();
        providers.add(new FakeWeather());
        AnnouncementEngine engine = new AnnouncementEngine(providers, 600, 3600, 0);
        long start = System.currentTimeMillis() / 1000;
        assertTrue(!engine.maybeGenerate(null, start + 60).isPresent());
        assertTrue(engine.maybeGenerate(null, start + 3700).isPresent());
        assertTrue(!engine.maybeGenerate(null, start + 3800).isPresent());
        assertTrue(engine.maybeGenerate(null, start + 7400).isPresent());
    }
}
