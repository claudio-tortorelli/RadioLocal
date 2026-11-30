package claudiosoft.radiolocal.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;

public final class FolderPopup extends JDialog {

    private final Path root;
    private Path current;
    private Path result;

    private final DefaultListModel<Path> model = new DefaultListModel<>();
    private final JList<Path> list = new JList<>(model);
    private final JLabel location = new JLabel();

    private FolderPopup(Window owner, Path root) {
        super(owner, "Seleziona cartella", ModalityType.APPLICATION_MODAL);

        this.root = root.toAbsolutePath().normalize();
        this.current = this.root;

        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(
                    JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(
                        list, value, index, isSelected, cellHasFocus);
                Path path = (Path) value;
                label.setText(path.equals(current.getParent())
                        ? "⬆  .."
                        : "📁  " + path.getFileName());
                return label;
            }
        });

        JButton selectButton = new JButton("Seleziona");
        JButton cancelButton = new JButton("Annulla");

        selectButton.addActionListener(e -> selectCurrentEntry());
        cancelButton.addActionListener(e -> dispose());

        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    enterSelectedFolder();
                }
            }
        });

        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                selectButton.setEnabled(list.getSelectedValue() != null);
            }
        });

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancelButton);
        buttons.add(selectButton);

        setLayout(new BorderLayout(8, 8));
        location.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        add(location, BorderLayout.NORTH);
        add(new JScrollPane(list), BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);

        setPreferredSize(new Dimension(420, 320));
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        refreshFolders();
        pack();
        setLocationRelativeTo(owner);
    }

    /**
     * Mostra il popup e restituisce il percorso assoluto scelto, oppure
     * Optional.empty() se l'utente annulla.
     */
    public static Optional<Path> showDialog(Window owner, Path root) {
        if (!Files.isDirectory(root)) {
            throw new IllegalArgumentException("La root non è una cartella: " + root);
        }

        FolderPopup[] dialog = new FolderPopup[1];
        Runnable show = () -> {
            dialog[0] = new FolderPopup(owner, root);
            dialog[0].setVisible(true);
        };

        try {
            if (SwingUtilities.isEventDispatchThread()) {
                show.run();
            } else {
                SwingUtilities.invokeAndWait(show);
            }
        } catch (Exception e) {
            throw new RuntimeException("Impossibile mostrare il popup", e);
        }

        return Optional.ofNullable(dialog[0].result);
    }

    private void refreshFolders() {
        model.clear();
        location.setText(current.toString());

        // Aggiunge la cartella padre solo se non si è nella root.
        if (!current.equals(root)) {
            model.addElement(current.getParent());
        }

        try (var children = Files.list(current)) {
            children.filter(Files::isDirectory)
                    .sorted(Comparator.comparing(
                            p -> p.getFileName().toString(),
                            String.CASE_INSENSITIVE_ORDER))
                    .forEach(model::addElement);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Impossibile leggere la cartella:\n" + e.getMessage(),
                    "Errore",
                    JOptionPane.ERROR_MESSAGE);
        }

        list.clearSelection();
    }

    private void enterSelectedFolder() {
        Path selected = list.getSelectedValue();
        if (selected == null) {
            return;
        }

        if (selected.equals(current.getParent())) {
            current = selected;
        } else if (Files.isDirectory(selected)) {
            current = selected;
        }

        refreshFolders();
    }

    private void selectCurrentEntry() {
        Path selected = list.getSelectedValue();
        if (selected == null) {
            return;
        }

        // La voce ".." serve alla navigazione, non è selezionabile come risultato.
        if (selected.equals(current.getParent())) {
            enterSelectedFolder();
            return;
        }

        result = selected.toAbsolutePath().normalize();
        dispose();
    }
}
