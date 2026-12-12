package claudiosoft.radiolocal.ui;

import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.net.URI;

public final class LinkInputDialog {

    public LinkInputDialog() {
    }

    /**
     * Mostra il dialogo e restituisce il link valido inserito, oppure una
     * stringa vuota se l'utente annulla. Da chiamare sul JavaFX Application
     * Thread.
     */
    public String showDialog(Window owner, String title, String label) {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle(title);

        if (owner != null) {
            dialog.initOwner(owner);
        }

        ButtonType okType = new ButtonType("OK", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelType = new ButtonType("Annulla", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(okType, cancelType);

        TextField field = new TextField();
        field.setPromptText("https://esempio.com");
        field.setPrefColumnCount(30);

        Label error = new Label("Inserisci un link web valido (http:// o https://).");
        error.setStyle("-fx-text-fill: #b00020;");
        error.setVisible(false);
        error.setManaged(false);

        installContextMenu(field);

        VBox content = new VBox(8, new Label(label), field, error);
        content.setPadding(new Insets(12));
        dialog.getDialogPane().setContent(content);

        var okButton = dialog.getDialogPane().lookupButton(okType);
        okButton.setDisable(true);

        field.textProperty().addListener((observable, oldText, newText) -> {
            boolean valid = isWebUrl(newText);
            okButton.setDisable(!valid);
            error.setVisible(!newText.isBlank() && !valid);
            error.setManaged(!newText.isBlank() && !valid);
        });

        dialog.setResultConverter(button -> {
            if (button == okType) {
                return field.getText().trim();
            }
            return "";
        });

        dialog.setOnShown(event -> field.requestFocus());

        return dialog.showAndWait().orElse("");
    }

    private boolean isWebUrl(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }

        try {
            URI uri = URI.create(text.trim());
            String scheme = uri.getScheme();

            return ("http".equalsIgnoreCase(scheme)
                    || "https".equalsIgnoreCase(scheme))
                    && uri.getHost() != null
                    && !uri.getHost().isBlank();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private void installContextMenu(TextField field) {
        MenuItem cut = new MenuItem("Taglia");
        cut.setOnAction(event -> field.cut());
        cut.disableProperty().bind(field.selectedTextProperty().isEmpty());

        MenuItem copy = new MenuItem("Copia");
        copy.setOnAction(event -> field.copy());
        copy.disableProperty().bind(field.selectedTextProperty().isEmpty());

        MenuItem paste = new MenuItem("Incolla");
        paste.setOnAction(event -> {
            Clipboard clipboard = Clipboard.getSystemClipboard();
            if (clipboard.hasString()) {
                field.replaceSelection(clipboard.getString());
            }
        });
        paste.setDisable(!Clipboard.getSystemClipboard().hasString());

        // Aggiorna lo stato di "Incolla" quando si apre il menu contestuale.
        ContextMenu menu = new ContextMenu(cut, copy, paste,
                new MenuItem("Seleziona tutto"));
        MenuItem selectAll = menu.getItems().get(3);
        selectAll.setOnAction(event -> field.selectAll());

        menu.setOnShowing(event
                -> paste.setDisable(!Clipboard.getSystemClipboard().hasString()));

        field.setContextMenu(menu);
    }
}
