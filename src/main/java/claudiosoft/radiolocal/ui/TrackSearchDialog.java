package claudiosoft.radiolocal.ui;

import claudiosoft.radiolocal.model.Track;
import javafx.animation.PauseTransition;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javafx.beans.binding.Bindings;

// Cambiato il tipo di ritorno da Track a List<Track>
public class TrackSearchDialog extends Dialog<List<Track>> {

    public record SearchResult(Track track, boolean albumMatch, boolean artistMatch, boolean titleMatch) {}

    private static final String SYMBOL_ALBUM = "💿";
    private static final String SYMBOL_ARTIST = "👤";
    private static final String SYMBOL_TITLE = "🎵";

    private final List<Track> library;
    private final TextField searchField = new TextField();
    private final ProgressIndicator progress = new ProgressIndicator();
    private final TableView<SearchResult> table = new TableView<>();
    private final PauseTransition debounce = new PauseTransition(Duration.millis(300));
    private Task<List<SearchResult>> currentTask;

    public TrackSearchDialog(List<Track> library) {
        this.library = List.copyOf(library);

        setTitle("Cerca tracce");
        setHeaderText("Seleziona una o più tracce");
        getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        searchField.setPromptText("Artista, album o titolo...");
        progress.setPrefSize(24, 24);
        progress.setVisible(false);
        progress.managedProperty().bind(progress.visibleProperty());

        HBox top = new HBox(10, searchField, progress);
        top.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(searchField, Priority.ALWAYS);

        buildTable();

        VBox root = new VBox(10, top, table);
        VBox.setVgrow(table, Priority.ALWAYS);
        root.setPadding(new Insets(12));
        root.setPrefSize(720, 480);
        getDialogPane().setContent(root);

        Button okButton = (Button) getDialogPane().lookupButton(ButtonType.OK);
        // Il pulsante OK è disabilitato se non c'è almeno un elemento selezionato

        okButton.disableProperty().bind(Bindings.isEmpty(table.getSelectionModel().getSelectedItems()));

        setResultConverter(buttonType -> {
            if (buttonType != ButtonType.OK) {
                return null;
            }
            // Ritorna la lista di Track estratta dai SearchResult selezionati
            return table.getSelectionModel().getSelectedItems()
                    .stream()
                    .map(SearchResult::track)
                    .collect(Collectors.toList());
        });

        debounce.setOnFinished(e -> startSearch(searchField.getText()));
        searchField.textProperty().addListener((obs, oldText, newText) -> debounce.playFromStart());

        setOnShown(e -> searchField.requestFocus());
    }

    private void buildTable() {
        // Abilita la selezione multipla
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);

        TableColumn<SearchResult, String> colAlbum
                = symbolColumn("Album", SYMBOL_ALBUM, SearchResult::albumMatch);
        TableColumn<SearchResult, String> colArtist
                = symbolColumn("Artista", SYMBOL_ARTIST, SearchResult::artistMatch);
        TableColumn<SearchResult, String> colTitle
                = symbolColumn("Titolo", SYMBOL_TITLE, SearchResult::titleMatch);

        TableColumn<SearchResult, String> colTrack = new TableColumn<>("Traccia");
        colTrack.setCellValueFactory(cd -> new SimpleStringProperty(cd.getValue().track().getArtist() + " — " + cd.getValue().track().getTitle() + "  (" + cd.getValue().track().getAlbum() + ")"));

        table.getColumns().addAll(colAlbum, colArtist, colTitle, colTrack);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label("Nessun risultato"));

        table.setRowFactory(tv -> {
            TableRow<SearchResult> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                // Rimosso il double-click per confermare, poiché in multiselection
                // l'utente solitamente seleziona più elementi prima di premere OK.
            });
            return row;
        });
    }

    private TableColumn<SearchResult, String> symbolColumn(String header, String symbol,
            Predicate<SearchResult> matcher) {
        TableColumn<SearchResult, String> col = new TableColumn<>(header);
        col.setMinWidth(70);
        col.setPrefWidth(70);
        col.setMaxWidth(70);
        col.setSortable(false);
        col.setStyle("-fx-alignment: CENTER;");
        col.setCellValueFactory(cd -> new SimpleStringProperty(
                matcher.test(cd.getValue()) ? symbol : ""));
        return col;
    }

    private void startSearch(String text) {
        if (currentTask != null) {
            currentTask.cancel();
        }
        progress.setVisible(true);

        Task<List<SearchResult>> task = new Task<>() {
            @Override
            protected List<SearchResult> call() {
                return search(library, text, this::isCancelled);
            }
        };
        currentTask = task;

        task.setOnSucceeded(e -> {
            if (task == currentTask) {
                table.getItems().setAll(task.getValue());
                progress.setVisible(false);
            }
        });
        task.setOnFailed(e -> {
            if (task == currentTask) {
                progress.setVisible(false);
            }
        });

        Thread thread = new Thread(task, "track-search");
        thread.setDaemon(true);
        thread.start();
    }

    static List<SearchResult> search(List<Track> library, String text, BooleanSupplier cancelled) {
        String query = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return List.of();
        }

        List<SearchResult> results = new ArrayList<>();
        for (Track track : library) {
            if (cancelled.getAsBoolean()) {
                return List.of();
            }
            boolean album = matchesAlbum(track, query);
            boolean artist = matchesArtist(track, query);
            boolean title = matchesTitle(track, query);
            if (album || artist || title) {
                results.add(new SearchResult(track, album, artist, title));
            }
        }
        return results;
    }

    private static boolean matchesArtist(Track track, String query) {
        String featuring = track.getFeaturing();
        return track.getArtist().toLowerCase(Locale.ROOT).contains(query)
                || (featuring != null && featuring.toLowerCase(Locale.ROOT).contains(query));
    }

    private static boolean matchesAlbum(Track track, String query) {
        return track.getAlbum().toLowerCase(Locale.ROOT).contains(query);
    }

    private static boolean matchesTitle(Track track, String query) {
        return track.getTitle().toLowerCase(Locale.ROOT).contains(query);
    }
}
