package claudiosoft.radiolocal.speaker;

import claudiosoft.radiolocal.model.Track;
import java.util.Random;

/**
 *
 * @author claudio.tortorelli
 */
public class SpeechBuilder {

    private static final String[] templatesFull = {
        "E il prossimo brano di %s sarà la bellissima %s",
        "Tra poco, %s con %s: alziamo il volume!",
        "Ecco a voi %s in %s.",
        "Restate con noi: arriva %s con il suo %s.",
        "Si cambia atmosfera con %s e la mitica %s!",
        "Il prossimo brano di %s è %s. Buon ascolto",
        "Pronti a cantare? C’è %s con %s.",
        "Ora in onda: %s in %s.",
        "Facciamo spazio a %s e la sua %s.",
        "Per voi, %s con %s: buon ascolto!",
        "E adesso, tutta l’energia di %s e la sua %s!"
    };

    private static final String[] templatesUnknown = {
        "E ora, musica!",
        "Restate con noi: si riparte.",
        "Il prossimo brano è per voi.",
        "Alziamo il volume: arriva una hit.",
        "Pronti? Ecco la prossima canzone.",
        "Cambiamo atmosfera, restando in musica.",
        "Questo pezzo vi farà compagnia.",
        "Si continua con un grande classico.",
        "E adesso, un po’ di ritmo.",
        "Non cambiate frequenza: si riparte!"
    };

    public static String fromTrack(Track track) {
        if (track == null) {
            return "";
        }

        if (track.isUnknown()) {
            return templatesUnknown[new Random().nextInt(templatesUnknown.length)];
        }

        String speech = templatesFull[new Random().nextInt(templatesFull.length)].formatted(track.getArtist(), track.getTitle());
        return speech;
    }
}
