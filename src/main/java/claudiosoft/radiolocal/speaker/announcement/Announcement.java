package claudiosoft.radiolocal.speaker.announcement;

import java.io.File;

/**
 * Un annuncio pronto da mandare in onda.
 *
 * @param text testo da leggere
 * @param jingle stacco da suonare prima e dopo, oppure null
 */
public record Announcement(String text, File jingle) {
}
