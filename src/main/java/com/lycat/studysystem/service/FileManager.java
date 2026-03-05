package com.lycat.studysystem.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.lycat.studysystem.model.KnowledgeNode;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class FileManager {
    private static final String DATA_DIR = new File("src/main/resources/data").getAbsolutePath();
    private static final String NODES_JSON = DATA_DIR + "/nodes.json";

    private final ObjectMapper objectMapper;

    public FileManager() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
        try {
            // Ensure the main data directory exists
            Files.createDirectories(Paths.get(DATA_DIR));
        } catch (IOException e) {
            throw new RuntimeException("FATAL: Could not create data directory at " + DATA_DIR, e);
        }
    }

    public List<KnowledgeNode> loadAllNodes() {
        File file = new File(NODES_JSON);
        if (!file.exists()) {
            // If the primary data file doesn't exist, this is likely the first run.
            // Create it with an empty list to prevent errors on the first save.
            try {
                objectMapper.writeValue(file, new ArrayList<>());
                return new ArrayList<>();
            } catch (IOException e) {
                throw new RuntimeException("FATAL: Could not create initial knowledge node store at " + NODES_JSON, e);
            }
        }
        if (file.length() == 0) {
            // The file exists but is empty, which can happen. Return an empty list.
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(file, objectMapper.getTypeFactory().constructCollectionType(List.class, KnowledgeNode.class));
        } catch (IOException e) {
            // This is a critical failure. The application state cannot be determined.
            throw new RuntimeException("FATAL: Could not read knowledge nodes from " + NODES_JSON, e);
        }
    }

    public void saveAllNodes(List<KnowledgeNode> nodes) {
        try {
            // createDirectories is idempotent, so it's safe to call it here again.
            Files.createDirectories(Paths.get(DATA_DIR));
            objectMapper.writeValue(new File(NODES_JSON), nodes);
        } catch (IOException e) {
            // This is also a critical failure.
            throw new RuntimeException("FATAL: Could not save knowledge nodes to " + NODES_JSON, e);
        }
    }

    public String saveImageToDataDir(javafx.scene.image.Image fxImage) throws IOException {
        Path imagesDir = Paths.get(DATA_DIR, "images");
        Files.createDirectories(imagesDir);

        String newName = java.util.UUID.randomUUID().toString() + ".png";
        Path targetPath = imagesDir.resolve(newName);
        
        // Convert JavaFX Image to BufferedImage and save as PNG
        java.awt.image.BufferedImage bufferedImage = javafx.embed.swing.SwingFXUtils.fromFXImage(fxImage, null);
        javax.imageio.ImageIO.write(bufferedImage, "png", targetPath.toFile());

        return "images/" + newName;
    }

    public String saveImageToDataDir(File sourceImage) throws IOException {
        Path imagesDir = Paths.get(DATA_DIR, "images");
        Files.createDirectories(imagesDir);

        String extension = "";
        String name = sourceImage.getName();
        if (name.contains(".")) {
            extension = name.substring(name.lastIndexOf("."));
        }
        String newName = java.util.UUID.randomUUID().toString() + extension;
        Path targetPath = imagesDir.resolve(newName);
        Files.copy(sourceImage.toPath(), targetPath);

        // Return relative path for use in markdown
        return "images/" + newName;
    }

    public String getDataDir() {
        return DATA_DIR;
    }

    public void appendContentToMarkdownFile(KnowledgeNode node, String content) throws IOException {
        Path filePath = getOrCreateFilePath(node);
        String contentToAppend = "\n\n---\n**添加时间: " + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "**\n\n" + content;
        
        if (!Files.exists(filePath)) {
            String header = "# " + node.getTitle() + "\n";
            contentToAppend = header + contentToAppend;
        }
        Files.writeString(filePath, contentToAppend, StandardOpenOption.APPEND, StandardOpenOption.CREATE);
    }

    public void writeContentToMarkdownFile(KnowledgeNode node, String content) throws IOException {
        Path filePath = getOrCreateFilePath(node);
        Files.createDirectories(filePath.getParent());
        Files.writeString(filePath, content, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    private Path getOrCreateFilePath(KnowledgeNode node) {
        if (node.getContentFilePath() == null || node.getContentFilePath().isEmpty()) {
            String filename = node.getId() + ".md";
            Path filePath = Paths.get(DATA_DIR, filename);
            node.setContentFilePath(filePath.toString());
            return filePath;
        }
        return Paths.get(node.getContentFilePath());
    }

    public String readMarkdownFileContent(KnowledgeNode node) throws IOException {
        if (node.getContentFilePath() == null || node.getContentFilePath().isEmpty()) {
            return ""; // No content to read
        }
        Path filePath = Paths.get(node.getContentFilePath());
        if (Files.exists(filePath)) {
            return Files.readString(filePath);
        }
        return ""; // File path exists in model, but not on disk.
    }
}
