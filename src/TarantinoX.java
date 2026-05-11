import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.DefaultCaret;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class TarantinoX extends JFrame {

    private JTextField entryPath;
    private JButton btnBrowse;
    private JButton btnClean;
    private JProgressBar progress;
    private JTextArea textboxLog;
    private JButton btnContact;

    private JCheckBox chkRecursive;
    private JCheckBox chkDateSort;
    private JCheckBox chkDryRun;

    private JTextArea textboxHistory;
    private JButton btnUndo;

    private JPanel cards;
    private CardLayout cardLayout;

    private final Map<String, List<String>> extensionMap;

    private static class MoveAction {
        Path source;
        Path destination;
        MoveAction(Path s, Path d) { this.source = s; this.destination = d; }
    }
    private final Stack<List<MoveAction>> undoStack = new Stack<>();

    private final String systemFont = System.getProperty("os.name").toLowerCase().contains("mac") ? ".AppleSystemUIFont" : "Segoe UI";
    private final String monoFont = System.getProperty("os.name").toLowerCase().contains("mac") ? "Menlo" : "Consolas";

    public TarantinoX() {
        super("TarantinoX v2.0");

        try {
            ImageIcon appIcon = new ImageIcon("src/qt.png");
            setIconImage(appIcon.getImage());
            
            if (Taskbar.isTaskbarSupported()) {
                Taskbar taskbar = Taskbar.getTaskbar();
                if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
                    taskbar.setIconImage(appIcon.getImage());
                }
            }
        } catch (Exception e) {
            // ignore if not found
        }

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }

        extensionMap = new HashMap<>();
        extensionMap.put("Images", Arrays.asList(".jpg", ".jpeg", ".png", ".gif", ".svg", ".webp", ".bmp"));
        extensionMap.put("Presentations", Arrays.asList(".ppt", ".pptx"));
        extensionMap.put("Words", Arrays.asList(".doc", ".docx", ".txt"));
        extensionMap.put("PDFs", Arrays.asList(".pdf"));
        extensionMap.put("ebooks", Arrays.asList(".epub", ".mobi"));
        extensionMap.put("Spreadsheets", Arrays.asList(".xls", ".xlsx", ".ods", ".csv"));
        extensionMap.put("Installers", Arrays.asList(".exe", ".msi", ".dmg", ".pkg", ".deb", ".iso"));
        extensionMap.put("Archives", Arrays.asList(".zip", ".rar", ".7z", ".tar", ".gz"));
        extensionMap.put("Video", Arrays.asList(".mp4", ".mkv", ".avi", ".mov", ".flv"));
        extensionMap.put("Audio", Arrays.asList(".mp3", ".wav", ".flac", ".m4a"));
        extensionMap.put("Code", Arrays.asList(".py", ".js", ".html", ".css", ".java", ".cpp", ".json"));
        extensionMap.put("Photoshop", Arrays.asList(".psd", ".ai"));

        setSize(750, 550);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        Color bgColor = new Color(248, 250, 252);     // Light gray background
        Color fgColor = new Color(30, 41, 59);        // Slate dark gray text
        Color panelColor = Color.WHITE;               // Pure white for text areas
        Color navColor = Color.WHITE;                 // Pure white navbar
        getContentPane().setBackground(bgColor);

        // --- TOP NAVBAR ---
        JPanel navBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 30, 15));
        navBar.setBackground(navColor);
        navBar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(226, 232, 240))); // Light border

        JButton btnNavDash = createNavButton("Dashboard");
        JButton btnNavSettings = createNavButton("Settings");
        JButton btnNavHistory = createNavButton("History / Undo");

        navBar.add(btnNavDash);
        navBar.add(btnNavSettings);
        navBar.add(btnNavHistory);

        add(navBar, BorderLayout.NORTH);

        // --- MAIN CARDS PANEL ---
        cardLayout = new CardLayout();
        cards = new JPanel(cardLayout);
        cards.setBackground(bgColor);

        // --- DASHBOARD TAB ---
        JPanel dashboardPanel = new JPanel();
        dashboardPanel.setLayout(new BoxLayout(dashboardPanel, BoxLayout.Y_AXIS));
        dashboardPanel.setBorder(new EmptyBorder(20, 30, 20, 30));
        dashboardPanel.setBackground(bgColor);

        JLabel labelTitle = new JLabel("<html>Tarantino<font color='#ef4444'>X</font></html>", SwingConstants.CENTER);
        labelTitle.setFont(new Font(systemFont, Font.BOLD, 26));
        labelTitle.setForeground(fgColor);
        labelTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        dashboardPanel.add(labelTitle);
        dashboardPanel.add(Box.createRigidArea(new Dimension(0, 25)));

        JPanel frameControls = new JPanel();
        frameControls.setLayout(new BoxLayout(frameControls, BoxLayout.X_AXIS));
        frameControls.setBackground(bgColor);

        entryPath = new JTextField();
        entryPath.setMaximumSize(new Dimension(Integer.MAX_VALUE, 35));
        entryPath.setFont(new Font(systemFont, Font.PLAIN, 14));
        entryPath.setBackground(Color.WHITE);
        entryPath.setForeground(fgColor);
        entryPath.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(203, 213, 225)),
            BorderFactory.createEmptyBorder(5, 10, 5, 10)
        ));
        String defaultPath = Paths.get(System.getProperty("user.home"), "Downloads").toString();
        entryPath.setText(defaultPath);

        btnBrowse = new JButton("Browse");
        btnBrowse.setFont(new Font(systemFont, Font.BOLD, 14));
        btnBrowse.setBackground(new Color(241, 245, 249));
        btnBrowse.setForeground(fgColor);
        btnBrowse.addActionListener(e -> browseFolder());

        frameControls.add(entryPath);
        frameControls.add(Box.createRigidArea(new Dimension(10, 0)));
        frameControls.add(btnBrowse);
        dashboardPanel.add(frameControls);
        dashboardPanel.add(Box.createRigidArea(new Dimension(0, 25)));

        btnClean = new JButton("CLEAN NOW");
        btnClean.setFont(new Font(systemFont, Font.BOLD, 18));
        btnClean.setBackground(new Color(79, 70, 229)); // Electric Indigo (Unique color)
        btnClean.setForeground(Color.WHITE);
        btnClean.setOpaque(true);
        btnClean.setBorderPainted(false);
        btnClean.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        btnClean.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnClean.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnClean.addActionListener(e -> startCleaningThread());
        dashboardPanel.add(btnClean);
        dashboardPanel.add(Box.createRigidArea(new Dimension(0, 20)));

        UIManager.put("ProgressBar.selectionBackground", Color.BLACK);
        UIManager.put("ProgressBar.selectionForeground", Color.WHITE);
        progress = new JProgressBar(0, 100);
        progress.setValue(0);
        progress.setStringPainted(true);
        progress.setFont(new Font(systemFont, Font.BOLD, 12));
        progress.setUI(new javax.swing.plaf.basic.BasicProgressBarUI());
        progress.setForeground(new Color(16, 185, 129)); // Emerald Green
        progress.setBackground(new Color(226, 232, 240)); // Slate 200
        progress.setBorderPainted(false);
        progress.setPreferredSize(new Dimension(Integer.MAX_VALUE, 25));
        progress.setMinimumSize(new Dimension(10, 25));
        progress.setMaximumSize(new Dimension(Integer.MAX_VALUE, 25));
        dashboardPanel.add(progress);
        dashboardPanel.add(Box.createRigidArea(new Dimension(0, 15)));

        textboxLog = new JTextArea();
        textboxLog.setEditable(false);
        textboxLog.setBackground(panelColor);
        textboxLog.setForeground(new Color(51, 65, 85)); // Slate 700
        textboxLog.setFont(new Font(monoFont, Font.PLAIN, 13));
        textboxLog.setMargin(new Insets(10, 10, 10, 10));
        ((DefaultCaret) textboxLog.getCaret()).setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);

        JScrollPane scrollPane = new JScrollPane(textboxLog);
        scrollPane.setBorder(BorderFactory.createLineBorder(new Color(226, 232, 240)));
        dashboardPanel.add(scrollPane);
        log("Ready to clean...");

        // --- SETTINGS TAB ---
        JPanel settingsPanel = new JPanel();
        settingsPanel.setLayout(new BoxLayout(settingsPanel, BoxLayout.Y_AXIS));
        settingsPanel.setBorder(new EmptyBorder(30, 40, 30, 40));
        settingsPanel.setBackground(bgColor);

        JLabel lblSettings = new JLabel("Advanced Settings");
        lblSettings.setFont(new Font(systemFont, Font.BOLD, 22));
        lblSettings.setForeground(fgColor);
        lblSettings.setAlignmentX(Component.LEFT_ALIGNMENT);
        settingsPanel.add(lblSettings);
        settingsPanel.add(Box.createRigidArea(new Dimension(0, 30)));

        chkRecursive = createCheckBox("Recursive Scan (Include Subfolders)", fgColor, bgColor);
        chkDateSort = createCheckBox("Sort by Date (Year/Month) instead of File Type", fgColor, bgColor);
        chkDryRun = createCheckBox("Dry Run (Preview changes without moving)", fgColor, bgColor);

        settingsPanel.add(chkRecursive);
        settingsPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        settingsPanel.add(chkDateSort);
        settingsPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        settingsPanel.add(chkDryRun);

        // --- HISTORY/UNDO TAB ---
        JPanel historyPanel = new JPanel();
        historyPanel.setLayout(new BorderLayout(10, 15));
        historyPanel.setBorder(new EmptyBorder(20, 30, 20, 30));
        historyPanel.setBackground(bgColor);

        JPanel historyHeader = new JPanel(new BorderLayout());
        historyHeader.setBackground(bgColor);
        
        JLabel lblHistory = new JLabel("Action History");
        lblHistory.setFont(new Font(systemFont, Font.BOLD, 22));
        lblHistory.setForeground(fgColor);
        historyHeader.add(lblHistory, BorderLayout.WEST);

        btnUndo = new JButton("Undo Last Clean");
        btnUndo.setFont(new Font(systemFont, Font.BOLD, 14));
        btnUndo.setBackground(new Color(245, 158, 11)); // Amber 500
        btnUndo.setForeground(Color.WHITE);
        btnUndo.setOpaque(true);
        btnUndo.setBorderPainted(false);
        btnUndo.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnUndo.setEnabled(false);
        btnUndo.addActionListener(e -> undoLastClean());
        historyHeader.add(btnUndo, BorderLayout.EAST);
        
        textboxHistory = new JTextArea();
        textboxHistory.setEditable(false);
        textboxHistory.setBackground(panelColor);
        textboxHistory.setForeground(new Color(51, 65, 85)); // Slate 700
        textboxHistory.setFont(new Font(monoFont, Font.PLAIN, 13));
        textboxHistory.setMargin(new Insets(10, 10, 10, 10));
        ((DefaultCaret) textboxHistory.getCaret()).setUpdatePolicy(DefaultCaret.ALWAYS_UPDATE);
        
        JScrollPane historyScroll = new JScrollPane(textboxHistory);
        historyScroll.setBorder(BorderFactory.createLineBorder(new Color(226, 232, 240)));

        historyPanel.add(historyHeader, BorderLayout.NORTH);
        historyPanel.add(historyScroll, BorderLayout.CENTER);

        // --- ADD CARDS ---
        cards.add(dashboardPanel, "Dashboard");
        cards.add(settingsPanel, "Settings");
        cards.add(historyPanel, "History");

        add(cards, BorderLayout.CENTER);

        // --- NAVBAR ACTIONS ---
        btnNavDash.addActionListener(e -> cardLayout.show(cards, "Dashboard"));
        btnNavSettings.addActionListener(e -> cardLayout.show(cards, "Settings"));
        btnNavHistory.addActionListener(e -> cardLayout.show(cards, "History"));

        // Footer
        JPanel frameFooter = new JPanel(new BorderLayout());
        frameFooter.setBackground(navColor);
        frameFooter.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(226, 232, 240)),
            new EmptyBorder(12, 25, 12, 25)
        ));

        JLabel labelCredits = new JLabel("Built by Quentin Tarantino | Advanced Edition");
        labelCredits.setFont(new Font(systemFont, Font.PLAIN, 12));
        labelCredits.setForeground(new Color(148, 163, 184)); // Slate 400
        frameFooter.add(labelCredits, BorderLayout.WEST);

        btnContact = new JButton("Contact Developer");
        btnContact.setFont(new Font(systemFont, Font.BOLD, 12));
        btnContact.setForeground(new Color(14, 165, 233)); // Sky 500
        btnContact.setBorderPainted(false);
        btnContact.setContentAreaFilled(false);
        btnContact.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnContact.setMargin(new Insets(0, 0, 0, 0));
        btnContact.addActionListener(e -> openEmail());
        frameFooter.add(btnContact, BorderLayout.EAST);

        add(frameFooter, BorderLayout.SOUTH);
    }

    private JButton createNavButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(new Font(systemFont, Font.BOLD, 15));
        btn.setForeground(new Color(100, 116, 139)); // Slate 500
        btn.setBackground(Color.WHITE);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setContentAreaFilled(false);
        btn.setOpaque(true);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        
        btn.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseEntered(java.awt.event.MouseEvent evt) {
                btn.setForeground(new Color(15, 23, 42)); // Slate 900
                btn.setBackground(new Color(241, 245, 249)); // Slate 100
            }
            public void mouseExited(java.awt.event.MouseEvent evt) {
                btn.setForeground(new Color(100, 116, 139));
                btn.setBackground(Color.WHITE);
            }
        });
        return btn;
    }

    private JCheckBox createCheckBox(String text, Color fg, Color bg) {
        JCheckBox chk = new JCheckBox(text);
        chk.setForeground(fg);
        chk.setBackground(bg);
        chk.setFocusPainted(false);
        chk.setFont(new Font(systemFont, Font.PLAIN, 15));
        chk.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return chk;
    }

    private void browseFolder() {
        JFileChooser chooser = new JFileChooser(entryPath.getText());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            entryPath.setText(chooser.getSelectedFile().getAbsolutePath());
        }
    }

    private void log(String message) {
        SwingUtilities.invokeLater(() -> textboxLog.append(message + "\n"));
    }
    
    private void historyLog(String message) {
        SwingUtilities.invokeLater(() -> textboxHistory.append(message + "\n"));
    }

    private void openEmail() {
        String email = "inbox.kiran123@gmail.com";
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(email), null);
        String originalText = btnContact.getText();
        btnContact.setText("Email Copied!");
        btnContact.setForeground(new Color(16, 185, 129)); // Emerald 500

        javax.swing.Timer timer = new javax.swing.Timer(10000, e -> {
            btnContact.setText(originalText);
            btnContact.setForeground(new Color(14, 165, 233));
        });
        timer.setRepeats(false);
        timer.start();

        try {
            Desktop.getDesktop().mail(new URI("mailto:" + email + "?subject=TarantinoX%20Feedback"));
        } catch (Exception ex) {}
    }

    private void startCleaningThread() {
        btnClean.setEnabled(false);
        btnClean.setText("CLEANING...");
        progress.setValue(0);
        textboxLog.setText("");
        new Thread(this::cleanFolder).start();
    }

    private void cleanFolder() {
        String targetDirStr = entryPath.getText();
        File targetDir = new File(targetDirStr);

        if (!targetDir.exists() || !targetDir.isDirectory()) {
            log("❌ Error: Folder not found!");
            resetCleanButton();
            return;
        }

        boolean isRecursive = chkRecursive.isSelected();
        boolean isDateSort = chkDateSort.isSelected();
        boolean isDryRun = chkDryRun.isSelected();

        if (isDryRun) {
            log("⚠️ DRY RUN MODE: No files will actually be moved.");
        }

        List<File> files = new ArrayList<>();
        try {
            if (isRecursive) {
                try (Stream<Path> stream = Files.walk(targetDir.toPath())) {
                    files = stream.filter(Files::isRegularFile)
                            .map(Path::toFile)
                            .collect(Collectors.toList());
                }
            } else {
                File[] filesArray = targetDir.listFiles(File::isFile);
                if (filesArray != null) {
                    files = Arrays.asList(filesArray);
                }
            }
        } catch (IOException ex) {
            log("❌ Error scanning directory: " + ex.getMessage());
            resetCleanButton();
            return;
        }

        if (files.isEmpty()) {
            log("⚠️ No files found to clean.");
            resetCleanButton();
            return;
        }

        int totalFiles = files.size();
        int movedCount = 0;
        List<MoveAction> currentRunMoves = new ArrayList<>();
        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("yyyy-MM_MMM").withZone(ZoneId.systemDefault());

        for (int i = 0; i < totalFiles; i++) {
            File file = files.get(i);
            String filename = file.getName();
            
            // Skip hidden or system files
            if(filename.startsWith(".")) continue;

            final int percent = (int) (((i + 1) / (double) totalFiles) * 100);
            SwingUtilities.invokeLater(() -> progress.setValue(percent));

            try {
                Thread.sleep(10); // Small delay for visual effect
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            String folderName = "Other";

            if (isDateSort) {
                try {
                    BasicFileAttributes attr = Files.readAttributes(file.toPath(), BasicFileAttributes.class);
                    Instant lastModified = attr.lastModifiedTime().toInstant();
                    folderName = dateFmt.format(lastModified);
                } catch (IOException e) {
                    folderName = "Unknown_Date";
                }
            } else {
                int dotIndex = filename.lastIndexOf(".");
                String extension = dotIndex > 0 ? filename.substring(dotIndex).toLowerCase() : "";
                boolean matched = false;
                for (Map.Entry<String, List<String>> entry : extensionMap.entrySet()) {
                    if (entry.getValue().contains(extension)) {
                        folderName = entry.getKey();
                        matched = true;
                        break;
                    }
                }
                if (!matched) {
                    folderName = "Others"; // Default if no extension match
                }
            }

            File destFolder = new File(targetDir, folderName);
            if (!isDryRun && !destFolder.exists()) {
                destFolder.mkdirs();
            }

            // Don't try to move a file into a folder if the file is already inside that target folder properly
            if(file.getParentFile().equals(destFolder)) {
                continue;
            }

            int dotIndex = filename.lastIndexOf(".");
            String base = dotIndex > 0 ? filename.substring(0, dotIndex) : filename;
            String ext = dotIndex > 0 ? filename.substring(dotIndex).toLowerCase() : "";
            
            File destFile = new File(destFolder, filename);
            int counter = 1;
            while (destFile.exists() && !destFile.equals(file)) {
                destFile = new File(destFolder, base + "_" + counter + ext);
                counter++;
            }

            if (isDryRun) {
                log("DRY RUN: Would move -> " + destFile.getAbsolutePath());
                movedCount++;
            } else {
                try {
                    Files.move(file.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    log("✅ Moved: " + filename + " -> " + folderName);
                    currentRunMoves.add(new MoveAction(file.toPath(), destFile.toPath()));
                    movedCount++;
                } catch (IOException e) {
                    log("❌ Error moving " + filename + ": " + e.getMessage());
                }
            }
        }

        if (!isDryRun && !currentRunMoves.isEmpty()) {
            undoStack.push(currentRunMoves);
            SwingUtilities.invokeLater(() -> btnUndo.setEnabled(true));
            historyLog("Clean operation completed: " + currentRunMoves.size() + " files moved.");
        }

        log("\n COMPLETED! " + (isDryRun ? "Would move " : "Moved ") + movedCount + " files.");
        resetCleanButton();
    }

    private void undoLastClean() {
        if (undoStack.isEmpty()) return;

        List<MoveAction> lastRunMoves = undoStack.pop();
        historyLog("Undoing last clean operation... (" + lastRunMoves.size() + " files)");

        int restored = 0;
        int failed = 0;

        for (int i = lastRunMoves.size() - 1; i >= 0; i--) {
            MoveAction action = lastRunMoves.get(i);
            try {
                // Ensure the original source folder still exists
                Files.createDirectories(action.source.getParent());
                Files.move(action.destination, action.source, StandardCopyOption.REPLACE_EXISTING);
                restored++;
            } catch (IOException e) {
                historyLog("❌ Failed to restore: " + action.destination.getFileName());
                failed++;
            }
        }

        historyLog("✅ Undo complete. Restored: " + restored + ", Failed: " + failed);
        
        if (undoStack.isEmpty()) {
            btnUndo.setEnabled(false);
        }
    }

    private void resetCleanButton() {
        SwingUtilities.invokeLater(() -> {
            btnClean.setEnabled(true);
            btnClean.setText("CLEAN NOW");
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new TarantinoX().setVisible(true);
        });
    }
}
