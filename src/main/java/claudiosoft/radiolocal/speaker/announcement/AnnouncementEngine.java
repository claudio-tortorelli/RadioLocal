package claudiosoft.radiolocal.speaker.announcement;

import claudiosoft.radiolocal.model.Track;
import java.util.*;
import java.util.concurrent.*;

public class AnnouncementEngine {

    private final List<AnnouncementProvider> providers;
    private final Random random = new Random();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    /**
     * intervallo minimo in secondi tra due annunci di *qualsiasi* tipo
     */
    private final long globalMinIntervalSec;
    private long lastAnnouncement = 0;

    /**
     * ogni quanti secondi annunciare il meteo (0 = nessuna programmazione)
     */
    private final long weatherEverySec;
    private volatile long lastWeather = System.currentTimeMillis() / 1000;

    /**
     * ogni quanti secondi annunciare le notizie (0 = nessuna programmazione)
     */
    private final long newsEverySec;
    private volatile long lastNews = System.currentTimeMillis() / 1000;

    public AnnouncementEngine(List<AnnouncementProvider> providers, long globalMinIntervalSec, long weatherEverySec,
            long newsEverySec) {
        this.newsEverySec = newsEverySec;
        this.providers = providers;
        this.globalMinIntervalSec = globalMinIntervalSec;
        this.weatherEverySec = weatherEverySec;
    }

    /**
     * Chiamato dal thread principale ogni volta che la radio cambia brano.
     *
     * @param currentTrack traccia che sta per essere riprodotta (può servire al
     * provider artista)
     * @return Optional con il testo da dire (vuoto → nessun annuncio)
     */
    public Optional<Announcement> maybeGenerate(Track currentTrack) {
        return maybeGenerate(currentTrack, System.currentTimeMillis() / 1000);
    }

    Optional<Announcement> maybeGenerate(Track currentTrack, long now) {
        // il meteo programmato ha la precedenza e non aspetta l'intervallo generale
        if (weatherEverySec > 0 && now - lastWeather >= weatherEverySec) {
            Optional<Announcement> weather = forceAnnouncement(WeatherProvider.class, currentTrack);
            if (weather.isPresent()) {
                lastWeather = now;
                lastAnnouncement = now;
                return weather;
            }
        }
        if (newsEverySec > 0 && now - lastNews >= newsEverySec) {
            // anche se non c'è nulla di nuovo si riprova al giro successivo
            lastNews = now;
            Optional<Announcement> news = forceAnnouncement(NewsProvider.class, currentTrack);
            if (news.isPresent()) {
                lastAnnouncement = now;
                return news;
            }
        }

        if (now - lastAnnouncement < globalMinIntervalSec) {
            return Optional.empty(); // troppo presto per un nuovo annuncio
        }

        // Decidiamo casualmente se fare un annuncio
        // (puoi rendere più sofisticato, es. pesi differenti per ogni provider)
        int roll = random.nextInt(100);
        // Esempio di probabilità:
        // 0‑15 → meteo (15 %), 16‑40 → artista (25 %), 41‑50 → news (10 %), resto nessuno
        AnnouncementProvider chosen = null;
        // ciò che è programmato non viene estratto anche a caso
        if (roll < 15) {
            if (weatherEverySec <= 0) {
                chosen = find(WeatherProvider.class);
            }
        } else if (roll < 40) {
            chosen = find(ArtistInfoProvider.class);
        } else if (roll < 50 && newsEverySec <= 0) {
            chosen = find(NewsProvider.class);
        }

        if (chosen == null) {
            return Optional.empty();
        }

        Optional<Announcement> announcement = wrap(chosen, currentTrack);
        if (announcement.isPresent()) {
            lastAnnouncement = now;
        }
        return announcement;
    }

    public Optional<Announcement> forceAnnouncement(Class<? extends AnnouncementProvider> providerClass, Track currentTrack) {
        AnnouncementProvider provider = find(providerClass);
        if (provider == null) {
            return Optional.empty();
        }
        Optional<Announcement> announcement = wrap(provider, currentTrack);
        if (announcement.isPresent() && provider instanceof NewsProvider) {
            lastNews = System.currentTimeMillis() / 1000;
        }
        return announcement;
    }

    private Optional<Announcement> wrap(AnnouncementProvider provider, Track currentTrack) {
        Optional<String> text = provider.getAnnouncement(currentTrack);
        if (!text.isPresent()) {
            return Optional.empty();
        }
        return Optional.of(new Announcement(text.get(), provider.jingle()));
    }

    private AnnouncementProvider find(Class<? extends AnnouncementProvider> providerClass) {
        for (AnnouncementProvider provider : providers) {
            if (providerClass.isInstance(provider)) {
                return provider;
            }
        }
        return null;
    }

    /**
     * Metodo di clean‑up da chiamare al shutdown della radio
     */
    public void shutdown() {
        scheduler.shutdownNow();
    }
}
