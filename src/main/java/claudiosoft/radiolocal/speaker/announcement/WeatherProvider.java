package claudiosoft.radiolocal.speaker.announcement;

import claudiosoft.commons.BasicLogger;
import claudiosoft.radiolocal.RadioLocal;
import claudiosoft.radiolocal.model.Track;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Condizioni attuali e previsioni da OpenWeatherMap (piano gratuito: endpoint
 * "weather" e "forecast" a passi di 3 ore).
 */
public class WeatherProvider implements AnnouncementProvider {

    /**
     * I dati di OpenWeatherMap cambiano circa ogni 10 minuti: richieste più
     * frequenti consumano solo la quota della chiave.
     */
    private static final long MIN_REFRESH_SEC = 600;

    private static final String BASE_URL = "https://api.openweathermap.org/data/2.5/";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final BasicLogger LOG = RadioLocal.logger;

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String apiKey;
    private final String location;          // es. "Milano,IT"
    private final long refreshSec;
    private long lastFetch = 0;
    private String cachedAnnouncement = null;

    public WeatherProvider(String apiKey, String location, long refreshSec) {
        this.apiKey = apiKey.trim();
        this.location = location.trim();
        this.refreshSec = Math.max(MIN_REFRESH_SEC, refreshSec);
    }

    @Override
    public synchronized Optional<String> getAnnouncement(Track currentTrack) {
        long now = Instant.now().getEpochSecond();
        if (cachedAnnouncement == null || now - lastFetch > refreshSec) {
            cachedAnnouncement = fetchWeather(now);
            lastFetch = now;
        }
        return Optional.ofNullable(cachedAnnouncement);
    }

    private String fetchWeather(long now) {
        if (apiKey.isEmpty()) {
            LOG.warn("Meteo: apiKey mancante nella sezione [weather]");
            return null;
        }
        try {
            String current = download("weather");
            if (current == null) {
                return null;
            }
            // se la previsione non arriva si annunciano solo le condizioni attuali
            String forecast = download("forecast");
            return buildText(location.split(",")[0].trim(), current, forecast, now);
        } catch (IOException | RuntimeException ex) {
            // il messaggio dell'eccezione può contenere l'URL con la chiave
            LOG.warn("Meteo non disponibile: " + ex.getClass().getSimpleName());
            return null;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    private String download(String endpoint) throws IOException, InterruptedException {
        String url = BASE_URL + endpoint
                + "?q=" + URLEncoder.encode(location, StandardCharsets.UTF_8)
                + "&units=metric&lang=it&appid=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        int status = response.statusCode();
        if (status == 200) {
            return response.body();
        }
        String reason = switch (status) {
            case 401 ->
                "chiave non valida o non ancora attiva";
            case 404 ->
                "località non trovata: " + location;
            case 429 ->
                "troppe richieste";
            default ->
                "errore del servizio";
        };
        LOG.warn("Meteo: risposta HTTP %d (%s)".formatted(status, reason));
        return null;
    }

    /**
     * @param forecastJson può essere null
     * @param now istante attuale in secondi
     * @return il testo da leggere, oppure null se mancano i dati attuali
     */
    static String buildText(String city, String currentJson, String forecastJson, long now) {
        JsonNode current = MAPPER.readTree(currentJson);
        if (!current.path("main").has("temp")) {
            return null;
        }
        StringBuilder text = new StringBuilder("Il meteo di ").append(city).append(". Adesso ")
                .append(degrees(current.path("main").path("temp").asDouble()));
        String description = description(current);
        if (!description.isEmpty()) {
            text.append(", ").append(description);
        }
        text.append('.');
        if (forecastJson != null) {
            appendForecast(text, MAPPER.readTree(forecastJson), now);
        }
        return text.toString();
    }

    private static void appendForecast(StringBuilder text, JsonNode forecast, long now) {
        ZoneOffset zone = ZoneOffset.ofTotalSeconds(forecast.path("city").path("timezone").asInt(0));
        LocalDate tomorrow = LocalDateTime.ofEpochSecond(now, 0, zone).toLocalDate().plusDays(1);

        List<JsonNode> nextHours = new ArrayList<>();
        List<JsonNode> nextDay = new ArrayList<>();
        for (JsonNode slot : forecast.path("list")) {
            long time = slot.path("dt").asLong();
            if (time > now && time <= now + 12 * 3600) {
                nextHours.add(slot);
            }
            if (LocalDateTime.ofEpochSecond(time, 0, zone).toLocalDate().equals(tomorrow)) {
                nextDay.add(slot);
            }
        }

        if (!nextHours.isEmpty()) {
            text.append(" Nelle prossime ore ").append(mostFrequentDescription(nextHours))
                    .append(temperatureRange(nextHours)).append(rain(nextHours)).append('.');
        }
        if (!nextDay.isEmpty()) {
            text.append(" Domani ").append(mostFrequentDescription(nextDay))
                    .append(temperatureRange(nextDay)).append(rain(nextDay)).append('.');
        }
    }

    private static String mostFrequentDescription(List<JsonNode> slots) {
        Map<String, Integer> counts = new HashMap<>();
        String best = "tempo variabile";
        int bestCount = 0;
        for (JsonNode slot : slots) {
            String description = description(slot);
            if (description.isEmpty()) {
                continue;
            }
            Integer previous = counts.get(description);
            int count = previous == null ? 1 : previous + 1;
            counts.put(description, count);
            if (count > bestCount) {
                best = description;
                bestCount = count;
            }
        }
        return best;
    }

    private static String temperatureRange(List<JsonNode> slots) {
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (JsonNode slot : slots) {
            double temp = slot.path("main").path("temp").asDouble();
            min = Math.min(min, temp);
            max = Math.max(max, temp);
        }
        if (Math.round(min) == Math.round(max)) {
            return ", temperatura intorno a " + degrees(min);
        }
        return ", temperature tra " + Math.round(min) + " e " + degrees(max);
    }

    /**
     * Probabilità di precipitazioni, citata solo se almeno del 30 per cento.
     */
    private static String rain(List<JsonNode> slots) {
        double probability = 0;
        for (JsonNode slot : slots) {
            probability = Math.max(probability, slot.path("pop").asDouble(0));
        }
        if (probability < 0.3) {
            return "";
        }
        return ", probabilità di precipitazioni " + Math.round(probability * 10) * 10 + " per cento";
    }

    private static String description(JsonNode node) {
        JsonNode weather = node.path("weather");
        if (!weather.isArray() || weather.isEmpty()) {
            return "";
        }
        return weather.get(0).path("description").asString("");
    }

    // valori interi: la sintesi vocale legge male i decimali
    private static String degrees(double value) {
        long rounded = Math.round(value);
        return rounded + (Math.abs(rounded) == 1 ? " grado" : " gradi");
    }
}
