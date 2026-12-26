package claudiosoft.radiolocal.speaker.announcement;

import claudiosoft.commons.BasicLogger;
import claudiosoft.radiolocal.RadioLocal;
import claudiosoft.radiolocal.model.Track;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Notizie da feed RSS/Atom configurabili. Le parole chiave sono argomenti
 * prioritari, nell'ordine in cui sono scritte. Legge i titoli e non ripete
 * quelli già letti.
 */
public class NewsProvider implements AnnouncementProvider {

    private static final long REFRESH_SEC = 600;
    private static final int MAX_BYTES = 10 * 1024 * 1024;
    private static final int HISTORY_SIZE = 500;
    private static final double SAME_NEWS = 0.6;
    // richiami a contenuti che alla radio non si possono vedere
    private static final Pattern MEDIA_TAIL = Pattern.compile("\\s*[-–—|/(\\[]*\\s*\\b(FOTO|VIDEO)\\b\\s*[)\\]]?\\s*$");
    private static final BasicLogger LOG = RadioLocal.logger;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final List<NewsSource> sources;
    private final List<String> exclude;
    private final long maxAgeSec;
    private final Map<String, List<NewsItem>> cache = new HashMap<>();
    private final Map<String, Long> fetchedAt = new HashMap<>();
    private final LinkedList<Set<String>> alreadyRead = new LinkedList<>();

    private final File jingle;

    public NewsProvider(List<NewsSource> sources, List<String> exclude, long maxAgeHours) {
        this(sources, exclude, maxAgeHours, null);
    }

    public NewsProvider(List<NewsSource> sources, List<String> exclude, long maxAgeHours, File jingle) {
        this.jingle = jingle;
        this.sources = sources;
        this.exclude = exclude;
        this.maxAgeSec = maxAgeHours * 3600;
    }

    @Override
    public File jingle() {
        return jingle != null && jingle.isFile() ? jingle : null;
    }

    @Override
    public synchronized Optional<String> getAnnouncement(Track currentTrack) {
        Instant now = Instant.now();
        StringBuilder text = new StringBuilder();
        for (NewsSource source : sources) {
            appendSource(text, source, items(source, now.getEpochSecond()), now);
        }
        return text.length() == 0 ? Optional.empty() : Optional.of(text.toString().trim());
    }

    /**
     * Aggiunge al testo le notizie non ancora lette di una fonte.
     */
    void appendSource(StringBuilder text, NewsSource source, List<NewsItem> items, Instant now) {
        List<NewsItem> candidates = new ArrayList<>(items);
        sortNewestFirst(candidates);
        // ordinamento stabile: a parità di argomento resta prima la più recente
        sortByTopic(candidates, source.keywords());

        int count = 0;
        for (NewsItem item : candidates) {
            if (count >= source.maxItems()) {
                break;
            }
            if (item.published() != null && item.published().getEpochSecond() < now.getEpochSecond() - maxAgeSec) {
                continue;
            }
            if (containsAny(item.title() + " " + item.description(), exclude)) {
                continue;
            }
            String title = MEDIA_TAIL.matcher(item.title()).replaceFirst("").trim();
            if (title.isEmpty() || isAlreadyRead(title)) {
                continue;
            }
            if (count == 0 && !source.title().isBlank()) {
                text.append(sentence(source.title())).append(' ');
            }
            if (item.publisher() != null) {
                title = title + ", da " + item.publisher();
            }
            text.append(sentence(title)).append(' ');
            count++;
        }
    }

    private static void sortNewestFirst(List<NewsItem> items) {
        items.sort(new java.util.Comparator<NewsItem>() {
            @Override
            public int compare(NewsItem a, NewsItem b) {
                // senza data: in coda, mantenendo l'ordine del feed
                if (a.published() == null || b.published() == null) {
                    return Boolean.compare(a.published() == null, b.published() == null);
                }
                return b.published().compareTo(a.published());
            }
        });
    }

    private static void sortByTopic(List<NewsItem> items, final List<String> keywords) {
        items.sort(new java.util.Comparator<NewsItem>() {
            @Override
            public int compare(NewsItem a, NewsItem b) {
                return Integer.compare(topicRank(a, keywords), topicRank(b, keywords));
            }
        });
    }

    /**
     * Posizione della prima parola chiave presente; in coda chi non ne ha.
     */
    private static int topicRank(NewsItem item, List<String> keywords) {
        String content = item.title() + " " + item.description();
        for (int i = 0; i < keywords.size(); i++) {
            if (containsAny(content, List.of(keywords.get(i)))) {
                return i;
            }
        }
        return keywords.size();
    }

    private static String sentence(String value) {
        String text = value.trim();
        return ".!?…".indexOf(text.charAt(text.length() - 1)) < 0 ? text + "." : text;
    }

    /**
     * Vero anche per la stessa notizia scritta con parole in parte diverse.
     * Se è nuova, viene ricordata.
     */
    private boolean isAlreadyRead(String title) {
        Set<String> words = new HashSet<>();
        for (String word : fold(title).split(" ")) {
            if (word.length() > 3) {
                words.add(word);
            }
        }
        if (words.isEmpty()) {
            words.add(fold(title));
        }
        for (Set<String> other : alreadyRead) {
            Set<String> common = new HashSet<>(words);
            common.retainAll(other);
            double union = words.size() + other.size() - common.size();
            if (common.size() / union >= SAME_NEWS) {
                return true;
            }
        }
        alreadyRead.add(words);
        if (alreadyRead.size() > HISTORY_SIZE) {
            alreadyRead.removeFirst();
        }
        return false;
    }

    private static boolean containsAny(String content, List<String> keywords) {
        String folded = " " + fold(content) + " ";
        for (String keyword : keywords) {
            String searched = fold(keyword);
            if (!searched.isEmpty() && folded.contains(" " + searched + " ")) {
                return true;
            }
        }
        return false;
    }

    // minuscole, senza accenti né punteggiatura
    private static String fold(String value) {
        String text = Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return text.replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    private List<NewsItem> items(NewsSource source, long now) {
        Long last = fetchedAt.get(source.url());
        if (last != null && now - last <= REFRESH_SEC) {
            return cache.get(source.url());
        }
        List<NewsItem> items = new ArrayList<>();
        try {
            items = fetch(URI.create(source.url()));
            cache.put(source.url(), items);
            fetchedAt.put(source.url(), now);
            LOG.info("Notizie: %d elementi da %s".formatted(items.size(), source.url()));
        } catch (IOException | RuntimeException ex) {
            LOG.warn("Notizie non disponibili da %s: %s".formatted(source.url(), ex.getMessage()));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return items;
    }

    private List<NewsItem> fetch(URI url) throws IOException, InterruptedException {
        byte[] content = download(url);
        try {
            return FeedParser.parse(content);
        } catch (IOException ex) {
            // forse è la pagina di un sito: si cerca il feed che dichiara
            URI feed = FeedParser.discover(content, url);
            if (feed == null) {
                throw ex;
            }
            return FeedParser.parse(download(feed));
        }
    }

    private byte[] download(URI url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(url)
                .timeout(Duration.ofSeconds(10))
                .header("User-Agent", "RadioLocal/1.3")
                .GET()
                .build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (response.statusCode() != 200) {
                throw new IOException("risposta HTTP " + response.statusCode());
            }
            byte[] content = body.readNBytes(MAX_BYTES + 1);
            if (content.length > MAX_BYTES) {
                throw new IOException("contenuto troppo grande");
            }
            return content;
        }
    }
}
