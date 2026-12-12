package claudiosoft.radiolocal.ui;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.stage.Window;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

public final class FolderPopup {

    private FolderPopup() {
    }

    /**
     * Mostra il selettore e restituisce la cartella scelta, oppure
     * Optional.empty() se l'utente annulla. Da chiamare sul JavaFX Application
     * Thread.
     */
    public static Optional<Path> showDialog(Window owner, Path root) {
        Path normalizedRoot = root.toAbsolutePath().normalize();

        if (!Files.isDirectory(normalizedRoot)) {
            throw new IllegalArgumentException(
                    "La root non è una cartella: " + normalizedRoot);
        }

        Dialog<Path> dialog = new Dialog<>();
        dialog.setTitle("Seleziona cartella");

        if (owner != null) {
            dialog.initOwner(owner);
        }

        ButtonType selectType
                = new ButtonType("Seleziona", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType
                = new ButtonType("Annulla", ButtonBar.ButtonData.CANCEL_CLOSE);

        dialog.getDialogPane().getButtonTypes().addAll(selectType, cancelType);

        Label location = new Label();
        ListView<Path> list = new ListView<>();
        ObservableList<Path> entries = FXCollections.observableArrayList();
        list.setItems(entries);

        Path[] current = {normalizedRoot};

        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Path path, boolean empty) {
                super.updateItem(path, empty);

                if (empty || path == null) {
                    setText(null);
                } else if (current[0].getParent() != null
                        && path.equals(current[0].getParent())) {
                    setText("⬆  ..");
                } else {
                    setText("📁  " + path.getFileName());
                }
            }
        });

        Runnable refresh = () -> {
            location.setText(current[0].toString());
            entries.clear();

            Path parent = current[0].getParent();
            if (parent != null && !current[0].equals(normalizedRoot)) {
                entries.add(parent);
            }

            try (Stream<Path> children = Files.list(current[0])) {
                children
                        .filter(Files::isDirectory)
                        .sorted(Comparator.comparing(
                                path -> path.getFileName().toString(),
                                String.CASE_INSENSITIVE_ORDER))
                        .forEach(entries::add);
            } catch (IOException e) {
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.initOwner(dialog.getDialogPane().getScene().getWindow());
                alert.setTitle("Errore");
                alert.setHeaderText("Impossibile leggere la cartella");
                alert.setContentText(e.getMessage());
                alert.showAndWait();
            }

            list.getSelectionModel().clearSelection();
        };

        Runnable enterSelectedFolder = () -> {
            Path selected = list.getSelectionModel().getSelectedItem();
            if (selected != null && Files.isDirectory(selected)) {
                current[0] = selected;
                refresh.run();
            }
        };

        list.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY
                    && event.getClickCount() == 2) {
                enterSelectedFolder.run();
            }
        });

        BorderPane content = new BorderPane();
        content.setTop(location);
        content.setCenter(list);
        BorderPane.setMargin(location, new Insets(8, 8, 8, 8));
        content.setPadding(new Insets(4));

        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setPrefSize(420, 320);

        var selectButton = dialog.getDialogPane().lookupButton(selectType);
        selectButton.disableProperty().bind(
                list.getSelectionModel().selectedItemProperty().isNull());

        // La voce ".." naviga alla cartella padre invece di chiudere il dialogo.
        selectButton.addEventFilter(ActionEvent.ACTION, event -> {
            Path selected = list.getSelectionModel().getSelectedItem();
            if (selected != null && selected.equals(current[0].getParent())) {
                event.consume();
                enterSelectedFolder.run();
            }
        });

        dialog.setResultConverter(button -> {
            if (button == selectType) {
                Path selected = list.getSelectionModel().getSelectedItem();
                return selected == null ? null : selected.toAbsolutePath().normalize();
            }
            return null;
        });

        refresh.run();
        return dialog.showAndWait();
    }
}
