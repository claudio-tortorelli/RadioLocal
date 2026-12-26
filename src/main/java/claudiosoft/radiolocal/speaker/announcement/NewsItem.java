package claudiosoft.radiolocal.speaker.announcement;

import java.time.Instant;

/**
 * Notizia letta da un feed. published e publisher possono essere null.
 */
record NewsItem(String title, String description, String publisher, Instant published) {
}
