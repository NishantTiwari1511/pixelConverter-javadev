import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSplitPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;

public class converter {
    private static final Path INPUT_DIR = Paths.get("images");
    private static final Path OUTPUT_DIR = Paths.get("output");
    private static final List<String> SUPPORTED_EXTENSIONS = Arrays.asList("png", "jpg", "jpeg");

    public static void main(String[] args) {
        if (args.length > 0 && "--batch".equalsIgnoreCase(args[0])) {
            runBatchFromCommandLine();
            return;
        }

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // Keep the default look and feel if the platform one is unavailable.
            }
            new ConversionViewer().setVisible(true);
        });
    }

    private static void runBatchFromCommandLine() {
        try {
            List<File> images = findImages();
            if (images.isEmpty()) {
                System.out.println("No PNG, JPG, or JPEG files found in " + INPUT_DIR.toAbsolutePath());
                return;
            }

            Files.createDirectories(OUTPUT_DIR);
            ConversionSettings settings = new ConversionSettings(EffectMode.DOT_PATTERN, 12, 3);
            for (File image : images) {
                BufferedImage source = ImageIO.read(image);
                if (source == null) {
                    System.out.println("Skipped unreadable image: " + image.getName());
                    continue;
                }
                BufferedImage converted = applyEffect(source, settings);
                File out = OUTPUT_DIR.resolve(image.getName()).toFile();
                writeImage(converted, out, extensionOf(image));
                System.out.println("Converted: " + image.getName() + " -> " + out.getPath());
            }
        } catch (Exception ex) {
            System.err.println("Conversion failed: " + ex.getMessage());
            ex.printStackTrace(System.err);
        }
    }

    private static List<File> findImages() throws IOException {
        Files.createDirectories(INPUT_DIR);
        Files.createDirectories(OUTPUT_DIR);

        File[] files = INPUT_DIR.toFile().listFiles(file -> {
            if (!file.isFile()) {
                return false;
            }
            return SUPPORTED_EXTENSIONS.contains(extensionOf(file));
        });

        List<File> result = new ArrayList<>();
        if (files != null) {
            Arrays.sort(files, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
            result.addAll(Arrays.asList(files));
        }
        return result;
    }

    private static BufferedImage applyEffect(BufferedImage source, ConversionSettings settings) {
        if (settings.mode == EffectMode.PIXEL_BLOCKS) {
            return pixelBlocks(source, settings.cellSize);
        }
        return dotPattern(source, settings.cellSize, settings.gap);
    }

    private static BufferedImage pixelBlocks(BufferedImage source, int cellSize) {
        BufferedImage output = canvasFor(source);
        Graphics2D g = output.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, output.getWidth(), output.getHeight());

        for (int y = 0; y < source.getHeight(); y += cellSize) {
            for (int x = 0; x < source.getWidth(); x += cellSize) {
                Color average = averageColor(source, x, y, cellSize, cellSize);
                g.setColor(average);
                g.fillRect(x, y, Math.min(cellSize, source.getWidth() - x), Math.min(cellSize, source.getHeight() - y));
            }
        }
        g.dispose();
        return output;
    }

    private static BufferedImage dotPattern(BufferedImage source, int cellSize, int gap) {
        BufferedImage output = canvasFor(source);
        Graphics2D g = output.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, output.getWidth(), output.getHeight());

        int maxDot = Math.max(2, cellSize - gap);
        for (int y = 0; y < source.getHeight(); y += cellSize) {
            for (int x = 0; x < source.getWidth(); x += cellSize) {
                Color average = averageColor(source, x, y, cellSize, cellSize);
                int brightness = (average.getRed() + average.getGreen() + average.getBlue()) / 3;
                double scale = 0.35 + (255 - brightness) / 255.0 * 0.75;
                int diameter = Math.max(2, Math.min(maxDot, (int) Math.round(maxDot * scale)));
                int cx = x + cellSize / 2;
                int cy = y + cellSize / 2;

                g.setColor(average);
                g.fillOval(cx - diameter / 2, cy - diameter / 2, diameter, diameter);
            }
        }

        g.setColor(new Color(255, 255, 255, 80));
        g.setStroke(new BasicStroke(1f));
        for (int y = 0; y < source.getHeight(); y += cellSize) {
            g.drawLine(0, y, source.getWidth(), y);
        }
        for (int x = 0; x < source.getWidth(); x += cellSize) {
            g.drawLine(x, 0, x, source.getHeight());
        }

        g.dispose();
        return output;
    }

    private static BufferedImage canvasFor(BufferedImage source) {
        BufferedImage output = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = output.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, output.getWidth(), output.getHeight());
        g.dispose();
        return output;
    }

    private static Color averageColor(BufferedImage source, int startX, int startY, int width, int height) {
        long red = 0;
        long green = 0;
        long blue = 0;
        long count = 0;

        int endX = Math.min(source.getWidth(), startX + width);
        int endY = Math.min(source.getHeight(), startY + height);
        for (int y = startY; y < endY; y++) {
            for (int x = startX; x < endX; x++) {
                int argb = source.getRGB(x, y);
                int alpha = (argb >>> 24) & 0xff;
                if (alpha == 0) {
                    red += 255;
                    green += 255;
                    blue += 255;
                } else {
                    red += (argb >>> 16) & 0xff;
                    green += (argb >>> 8) & 0xff;
                    blue += argb & 0xff;
                }
                count++;
            }
        }

        if (count == 0) {
            return Color.WHITE;
        }
        return new Color((int) (red / count), (int) (green / count), (int) (blue / count));
    }

    private static void writeImage(BufferedImage image, File output, String extension) throws IOException {
        Files.createDirectories(output.toPath().getParent());
        String format = extension.equals("jpg") ? "jpeg" : extension;

        if ("jpeg".equals(format)) {
            writeJpeg(image, output, 0.94f);
            return;
        }

        if (!ImageIO.write(image, format, output)) {
            throw new IOException("No ImageIO writer found for ." + extension);
        }
    }

    private static void writeJpeg(BufferedImage image, File output, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam params = writer.getDefaultWriteParam();
        params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        params.setCompressionQuality(quality);

        try (ImageOutputStream stream = ImageIO.createImageOutputStream(output)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(image, null, null), params);
        } finally {
            writer.dispose();
        }
    }

    private static String extensionOf(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1).toLowerCase() : "";
    }

    private enum EffectMode {
        DOT_PATTERN("Dot pattern"),
        PIXEL_BLOCKS("Pixel blocks");

        private final String label;

        EffectMode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static class ConversionSettings {
        private final EffectMode mode;
        private final int cellSize;
        private final int gap;

        private ConversionSettings(EffectMode mode, int cellSize, int gap) {
            this.mode = mode;
            this.cellSize = cellSize;
            this.gap = gap;
        }
    }

    private static class ImageItem {
        private final File file;
        private BufferedImage source;
        private BufferedImage preview;
        private String status = "Ready";

        private ImageItem(File file) {
            this.file = file;
        }

        @Override
        public String toString() {
            return file.getName() + "  -  " + status;
        }
    }

    private static class ConversionViewer extends JFrame {
        private final DefaultListModel<ImageItem> listModel = new DefaultListModel<>();
        private final JList<ImageItem> imageList = new JList<>(listModel);
        private final PreviewPanel originalPreview = new PreviewPanel("Original");
        private final PreviewPanel convertedPreview = new PreviewPanel("Converted");
        private final JComboBox<EffectMode> modeBox = new JComboBox<>(EffectMode.values());
        private final JSlider cellSlider = new JSlider(4, 40, 12);
        private final JSlider gapSlider = new JSlider(0, 16, 3);
        private final JLabel statusLabel = new JLabel("Loading images...");
        private final JButton refreshButton = new JButton("Refresh");
        private final JButton previewButton = new JButton("Preview selected");
        private final JButton convertSelectedButton = new JButton("Export selected");
        private final JButton convertAllButton = new JButton("Export all");
        private final Timer debounceTimer;

        private ConversionViewer() {
            super("Image Pixel and Dot Pattern Converter");
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            setMinimumSize(new Dimension(980, 640));
            setLocationByPlatform(true);

            debounceTimer = new Timer(300, event -> previewSelected());
            debounceTimer.setRepeats(false);

            setContentPane(buildLayout());
            attachEvents();
            loadImages();
            setSize(1160, 720);
        }

        private JPanel buildLayout() {
            JPanel root = new JPanel(new BorderLayout(12, 12));
            root.setBorder(new EmptyBorder(14, 14, 14, 14));

            JLabel title = new JLabel("PNG, JPG, JPEG Pixel / Dot Converter");
            title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));
            root.add(title, BorderLayout.NORTH);

            imageList.setCellRenderer(new DefaultListCellRenderer() {
                @Override
                public java.awt.Component getListCellRendererComponent(
                        JList<?> list, Object value, int index, boolean selected, boolean hasFocus) {
                    JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, hasFocus);
                    label.setBorder(new EmptyBorder(8, 8, 8, 8));
                    return label;
                }
            });

            JScrollPane listScroll = new JScrollPane(imageList);
            listScroll.setPreferredSize(new Dimension(260, 0));
            listScroll.setBorder(BorderFactory.createTitledBorder("images/"));

            JPanel previews = new JPanel(new GridBagLayout());
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = 0;
            gbc.weightx = 1;
            gbc.weighty = 1;
            gbc.fill = GridBagConstraints.BOTH;
            gbc.insets.set(0, 0, 0, 6);
            previews.add(originalPreview, gbc);
            gbc.gridx = 1;
            gbc.insets.set(0, 6, 0, 0);
            previews.add(convertedPreview, gbc);

            JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, listScroll, previews);
            splitPane.setResizeWeight(0.24);
            root.add(splitPane, BorderLayout.CENTER);

            root.add(buildControlBar(), BorderLayout.SOUTH);
            return root;
        }

        private JPanel buildControlBar() {
            JPanel controls = new JPanel(new BorderLayout(10, 10));

            JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            top.add(new JLabel("Effect"));
            top.add(modeBox);
            top.add(new JLabel("Cell"));
            prepareSlider(cellSlider, 8);
            top.add(cellSlider);
            top.add(new JLabel("Gap"));
            prepareSlider(gapSlider, 4);
            top.add(gapSlider);

            JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            buttons.add(refreshButton);
            buttons.add(previewButton);
            buttons.add(convertSelectedButton);
            buttons.add(convertAllButton);

            controls.add(top, BorderLayout.WEST);
            controls.add(buttons, BorderLayout.EAST);
            statusLabel.setBorder(new EmptyBorder(4, 2, 0, 2));
            controls.add(statusLabel, BorderLayout.SOUTH);
            return controls;
        }

        private void prepareSlider(JSlider slider, int majorTick) {
            slider.setPreferredSize(new Dimension(150, 42));
            slider.setPaintTicks(true);
            slider.setPaintLabels(true);
            slider.setMajorTickSpacing(majorTick);
        }

        private void attachEvents() {
            refreshButton.addActionListener(event -> loadImages());
            previewButton.addActionListener(event -> previewSelected());
            convertSelectedButton.addActionListener(event -> exportSelected());
            convertAllButton.addActionListener(event -> exportAll());
            imageList.addListSelectionListener(event -> {
                if (!event.getValueIsAdjusting()) {
                    showSelected();
                }
            });

            modeBox.addActionListener(this::settingsChanged);
            cellSlider.addChangeListener(event -> settingsChanged(null));
            gapSlider.addChangeListener(event -> settingsChanged(null));
        }

        private void settingsChanged(ActionEvent event) {
            gapSlider.setEnabled(modeBox.getSelectedItem() == EffectMode.DOT_PATTERN);
            if (!cellSlider.getValueIsAdjusting() && !gapSlider.getValueIsAdjusting()) {
                debounceTimer.restart();
            }
        }

        private ConversionSettings currentSettings() {
            int cellSize = cellSlider.getValue();
            int gap = Math.min(gapSlider.getValue(), Math.max(0, cellSize - 2));
            return new ConversionSettings((EffectMode) modeBox.getSelectedItem(), cellSize, gap);
        }

        private void loadImages() {
            setBusy(true);
            statusLabel.setText("Scanning " + INPUT_DIR.toAbsolutePath());

            new SwingWorker<List<ImageItem>, Void>() {
                @Override
                protected List<ImageItem> doInBackground() throws Exception {
                    List<File> files = findImages();
                    List<ImageItem> items = new ArrayList<>();
                    for (File file : files) {
                        items.add(new ImageItem(file));
                    }
                    return items;
                }

                @Override
                protected void done() {
                    try {
                        listModel.clear();
                        for (ImageItem item : get()) {
                            listModel.addElement(item);
                        }
                        if (!listModel.isEmpty()) {
                            imageList.setSelectedIndex(0);
                            statusLabel.setText("Found " + listModel.size() + " image(s). Output folder: "
                                    + OUTPUT_DIR.toAbsolutePath());
                        } else {
                            originalPreview.setImage(null);
                            convertedPreview.setImage(null);
                            statusLabel.setText("No PNG, JPG, or JPEG images found in " + INPUT_DIR.toAbsolutePath());
                        }
                    } catch (Exception ex) {
                        showError("Could not scan images", ex);
                    } finally {
                        setBusy(false);
                    }
                }
            }.execute();
        }

        private void showSelected() {
            ImageItem selected = imageList.getSelectedValue();
            if (selected == null) {
                return;
            }

            try {
                loadSourceIfNeeded(selected);
                originalPreview.setImage(selected.source);
                if (selected.preview == null) {
                    selected.preview = applyEffect(selected.source, currentSettings());
                }
                convertedPreview.setImage(selected.preview);
                statusLabel.setText(selected.file.getName() + " loaded. Original format will be preserved on export.");
            } catch (IOException ex) {
                selected.status = "Unreadable";
                imageList.repaint();
                showError("Could not open " + selected.file.getName(), ex);
            }
        }

        private void previewSelected() {
            ImageItem selected = imageList.getSelectedValue();
            if (selected == null) {
                return;
            }

            try {
                loadSourceIfNeeded(selected);
                selected.preview = applyEffect(selected.source, currentSettings());
                convertedPreview.setImage(selected.preview);
                selected.status = "Previewed";
                imageList.repaint();
                statusLabel.setText("Preview updated for " + selected.file.getName());
            } catch (IOException ex) {
                showError("Could not preview " + selected.file.getName(), ex);
            }
        }

        private void exportSelected() {
            ImageItem selected = imageList.getSelectedValue();
            if (selected == null) {
                JOptionPane.showMessageDialog(this, "Select an image first.", "Nothing selected",
                        JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            exportItems(List.of(selected));
        }

        private void exportAll() {
            List<ImageItem> items = new ArrayList<>();
            for (int i = 0; i < listModel.size(); i++) {
                items.add(listModel.get(i));
            }
            if (items.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Add PNG, JPG, or JPEG files to the images folder first.",
                        "No images", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            exportItems(items);
        }

        private void exportItems(List<ImageItem> items) {
            ConversionSettings settings = currentSettings();
            setBusy(true);
            statusLabel.setText("Exporting " + items.size() + " image(s)...");

            new SwingWorker<Integer, Void>() {
                @Override
                protected Integer doInBackground() throws Exception {
                    Files.createDirectories(OUTPUT_DIR);
                    int converted = 0;
                    for (ImageItem item : items) {
                        loadSourceIfNeeded(item);
                        item.preview = applyEffect(item.source, settings);
                        File output = OUTPUT_DIR.resolve(item.file.getName()).toFile();
                        writeImage(item.preview, output, extensionOf(item.file));
                        item.status = "Exported";
                        converted++;
                    }
                    return converted;
                }

                @Override
                protected void done() {
                    try {
                        int converted = get();
                        imageList.repaint();
                        showSelected();
                        statusLabel.setText("Exported " + converted + " image(s) to " + OUTPUT_DIR.toAbsolutePath());
                    } catch (Exception ex) {
                        showError("Export failed", ex);
                    } finally {
                        setBusy(false);
                    }
                }
            }.execute();
        }

        private void loadSourceIfNeeded(ImageItem item) throws IOException {
            if (item.source == null) {
                item.source = ImageIO.read(item.file);
                if (item.source == null) {
                    throw new IOException("ImageIO could not read this file.");
                }
            }
        }

        private void setBusy(boolean busy) {
            refreshButton.setEnabled(!busy);
            previewButton.setEnabled(!busy);
            convertSelectedButton.setEnabled(!busy);
            convertAllButton.setEnabled(!busy);
            modeBox.setEnabled(!busy);
            cellSlider.setEnabled(!busy);
            gapSlider.setEnabled(!busy && modeBox.getSelectedItem() == EffectMode.DOT_PATTERN);
        }

        private void showError(String title, Exception ex) {
            statusLabel.setText(title + ": " + ex.getMessage());
            JOptionPane.showMessageDialog(this, ex.getMessage(), title, JOptionPane.ERROR_MESSAGE);
        }
    }

    private static class PreviewPanel extends JPanel {
        private final String label;
        private BufferedImage image;

        private PreviewPanel(String label) {
            this.label = label;
            setPreferredSize(new Dimension(360, 360));
            setBackground(new Color(248, 249, 251));
            setBorder(BorderFactory.createTitledBorder(label));
        }

        private void setImage(BufferedImage image) {
            this.image = image;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (image == null) {
                g.setColor(new Color(118, 124, 135));
                g.setFont(g.getFont().deriveFont(Font.BOLD, 16f));
                drawCentered(g, "No " + label.toLowerCase() + " image", getWidth(), getHeight());
                g.dispose();
                return;
            }

            int availableWidth = Math.max(1, getWidth() - 28);
            int availableHeight = Math.max(1, getHeight() - 44);
            double scale = Math.min(availableWidth / (double) image.getWidth(), availableHeight / (double) image.getHeight());
            int drawWidth = Math.max(1, (int) Math.round(image.getWidth() * scale));
            int drawHeight = Math.max(1, (int) Math.round(image.getHeight() * scale));
            int x = (getWidth() - drawWidth) / 2;
            int y = 28 + (availableHeight - drawHeight) / 2;

            Image scaled = image.getScaledInstance(drawWidth, drawHeight, Image.SCALE_SMOOTH);
            g.drawImage(scaled, x, y, null);
            g.setColor(new Color(0, 0, 0, 45));
            g.drawRect(x, y, drawWidth - 1, drawHeight - 1);
            g.dispose();
        }

        private void drawCentered(Graphics2D g, String text, int width, int height) {
            int textWidth = g.getFontMetrics().stringWidth(text);
            int textHeight = g.getFontMetrics().getAscent();
            g.drawString(text, (width - textWidth) / 2, (height + textHeight) / 2);
        }
    }
}
