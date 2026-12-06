package claudiosoft.radiolocal.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;

public class LinkInputDialog {

    /**
     * Mostra un dialogo modale con un campo di testo.
     *
     * @return il testo inserito se si preme OK, altrimenti una stringa vuota.
     */
    public static String show(Frame owner, String titolo, String etichetta) {
        JDialog dialog = new JDialog(owner, titolo, true);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        final String[] result = {""};

        JTextField field = new JTextField(30);
        JButton btnOk = new JButton("OK");
        JButton btnAnnulla = new JButton("Annulla");

        btnOk.addActionListener(e -> {
            result[0] = field.getText().trim();
            dialog.dispose();
        });
        btnAnnulla.addActionListener(e -> {
            result[0] = "";
            dialog.dispose();
        });

        // Invio = OK, Esc = Annulla
        dialog.getRootPane().setDefaultButton(btnOk);
        dialog.getRootPane().registerKeyboardAction(
                e -> dialog.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel centro = new JPanel(new BorderLayout(5, 5));
        centro.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        centro.add(new JLabel(etichetta), BorderLayout.NORTH);
        centro.add(field, BorderLayout.CENTER);

        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(btnAnnulla);
        pulsanti.add(btnOk);

        dialog.setLayout(new BorderLayout());
        dialog.add(centro, BorderLayout.CENTER);
        dialog.add(pulsanti, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(owner);

        // setVisible(true) su un dialogo modale blocca finché il dialogo non viene chiuso
        field.requestFocusInWindow();
        dialog.setVisible(true);

        return result[0];
    }

    public static void main(String[] args) {
        if (!SystemTray.isSupported()) {
            System.err.println("System tray non supportato su questo sistema.");
            return;
        }

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // si usa il look and feel di default
            }

            // Icona semplice generata via codice (un cerchio blu 16x16)
            BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(30, 110, 220));
            g.fillOval(0, 0, 16, 16);
            g.dispose();

            PopupMenu menu = new PopupMenu();
            MenuItem voceInserisci = new MenuItem("Inserisci link...");
            MenuItem voceEsci = new MenuItem("Esci");
            menu.add(voceInserisci);
            menu.addSeparator();
            menu.add(voceEsci);

            TrayIcon trayIcon = new TrayIcon(img, "Demo inserimento link", menu);
            trayIcon.setImageAutoSize(true);

            voceInserisci.addActionListener(e -> {
                String testo = show(null, "Inserisci link", "Link o testo:");
                if (!testo.isEmpty()) {
                    JOptionPane.showMessageDialog(null, "Hai inserito:\n" + testo);
                    // qui usi la stringa restituita
                }
            });

            voceEsci.addActionListener(e -> {
                SystemTray.getSystemTray().remove(trayIcon);
                System.exit(0);
            });

            try {
                SystemTray.getSystemTray().add(trayIcon);
            } catch (AWTException ex) {
                ex.printStackTrace();
            }
        });
    }
}
