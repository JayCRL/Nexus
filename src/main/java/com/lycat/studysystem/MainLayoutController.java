package com.lycat.studysystem;

import com.lycat.studysystem.model.InboxItem;
import com.lycat.studysystem.model.KnowledgeNode;
import com.lycat.studysystem.service.FileManager;
import com.lycat.studysystem.service.ReviewService;
import com.lycat.studysystem.ui.DragDropManager;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.scene.web.WebView;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.SnapshotParameters;
import javafx.scene.paint.Color;
import javafx.scene.input.Clipboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.scene.control.*;
import javafx.stage.Stage;
import javafx.scene.Scene;
import javafx.stage.FileChooser;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.stream.Collectors;

public class MainLayoutController implements Initializable {

    @FXML
    private TreeView<KnowledgeNode> knowledgeTreeView;
    @FXML
    private TextField searchField;
    @FXML
    private ListView<InboxItem> inboxListView;
    @FXML
    private TextArea inboxInputArea;
    @FXML
    private TextArea markdownEditor;
    @FXML
    private WebView markdownWebView;
    @FXML
    private SplitPane editorSplitPane;
    @FXML
    private ToggleButton previewToggle;
    @FXML
    private Label currentNodeTitleLabel;

    private ObservableList<InboxItem> inboxItems;
    private FileManager fileManager;
    private ReviewService reviewService;
    private DragDropManager dragDropManager;

    private final Parser markdownParser = Parser.builder().build();
    private final HtmlRenderer htmlRenderer = HtmlRenderer.builder().build();

    // Root node for the TreeView
    private TreeItem<KnowledgeNode> rootNode;
    private List<KnowledgeNode> allKnowledgeNodes;

    @Override
    public void initialize(URL url, ResourceBundle resourceBundle) {
        fileManager = new FileManager();
        reviewService = new ReviewService();
        inboxItems = FXCollections.observableArrayList();
        inboxListView.setItems(inboxItems);

        dragDropManager = new DragDropManager(knowledgeTreeView, inboxListView, fileManager, allKnowledgeNodes, this::removeInboxItem);
        dragDropManager.setTextArea(inboxInputArea);
        dragDropManager.enableDragAndDrop();

        allKnowledgeNodes = fileManager.loadAllNodes();
        initializeKnowledgeTree();
        initializeInboxList();
        initializeMarkdownEditor();
        initializeMarkdownWebView();
        initializeSearch();
    }

    private void initializeSearch() {
        searchField.textProperty().addListener((obs, oldVal, newVal) -> {
            filterTree(newVal);
        });
    }

    private void filterTree(String query) {
        if (query == null || query.trim().isEmpty()) {
            buildTree(allKnowledgeNodes);
            return;
        }

        String lowerQuery = query.toLowerCase();
        List<KnowledgeNode> filteredNodes = allKnowledgeNodes.stream()
                .filter(node -> "root".equals(node.getId()) || node.getTitle().toLowerCase().contains(lowerQuery))
                .collect(Collectors.toList());
        
        // Re-build tree but only with matching nodes and their ancestors
        // For simplicity in this version, let's just show matching nodes directly under root if their parents are missing.
        buildTree(filteredNodes);
    }

    private void initializeMarkdownEditor() {
        markdownEditor.textProperty().addListener((obs, oldVal, newVal) -> {
            renderMarkdown(newVal);
        });

        // Set a custom context menu for the TextArea and suppress the default one
        markdownEditor.setContextMenu(createEditorContextMenu());

        markdownEditor.setOnKeyPressed(event -> {
            if (event.isControlDown()) {
                switch (event.getCode()) {
                    case S -> {
                        handleSaveContent();
                        event.consume();
                    }
                    case B -> {
                        insertMarkdownSnippet("**", "**");
                        event.consume();
                    }
                    case I -> {
                        insertMarkdownSnippet("*", "*");
                        event.consume();
                    }
                    case K -> {
                        insertMarkdownSnippet("[", "](url)");
                        event.consume();
                    }
                    case V -> {
                        // Check for image in clipboard
                        Clipboard clipboard = Clipboard.getSystemClipboard();
                        if (clipboard.hasImage()) {
                            handleImagePaste(clipboard.getImage());
                            event.consume();
                        }
                    }
                }
            }
        });

        previewToggle.selectedProperty().addListener((obs, oldVal, isShowing) -> {
            if (isShowing) {
                if (!editorSplitPane.getItems().contains(markdownWebView)) {
                    editorSplitPane.getItems().add(markdownWebView);
                    editorSplitPane.setDividerPositions(0.5);
                }
            } else {
                editorSplitPane.getItems().remove(markdownWebView);
            }
        });
    }

    private ContextMenu createEditorContextMenu() {
        ContextMenu contextMenu = new ContextMenu();

        MenuItem undo = new MenuItem("撤销 (Undo)");
        undo.setOnAction(e -> markdownEditor.undo());
        MenuItem redo = new MenuItem("重做 (Redo)");
        redo.setOnAction(e -> markdownEditor.redo());
        
        Menu typeMenu = new Menu("文本类型");
        MenuItem h1 = new MenuItem("一级标题 (H1)");
        h1.setOnAction(e -> insertMarkdownSnippet("# "));
        MenuItem h2 = new MenuItem("二级标题 (H2)");
        h2.setOnAction(e -> insertMarkdownSnippet("## "));
        MenuItem h3 = new MenuItem("三级标题 (H3)");
        h3.setOnAction(e -> insertMarkdownSnippet("### "));
        MenuItem bold = new MenuItem("加粗 (Bold)");
        bold.setOnAction(e -> insertMarkdownSnippet("**", "**"));
        MenuItem italic = new MenuItem("斜体 (Italic)");
        italic.setOnAction(e -> insertMarkdownSnippet("*", "*"));
        typeMenu.getItems().addAll(h1, h2, h3, new SeparatorMenuItem(), bold, italic);

        MenuItem codeBlock = new MenuItem("插入代码块");
        codeBlock.setOnAction(e -> insertMarkdownSnippet("```java\n", "\n```"));

        MenuItem image = new MenuItem("插入图片");
        image.setOnAction(e -> handleInsertImageInEditor());

        contextMenu.getItems().addAll(undo, redo, new SeparatorMenuItem(), typeMenu, new SeparatorMenuItem(), codeBlock, image);
        return contextMenu;
    }

    private void renderMarkdown(String markdown) {
        if (markdown == null || markdown.isEmpty()) {
            markdownWebView.getEngine().loadContent("");
            return;
        }

        Node document = markdownParser.parse(markdown);
        String htmlContent = htmlRenderer.render(document);

        // Calculate base URL for local images
        File dataDir = new File(fileManager.getDataDir());
        String baseUrl = dataDir.getAbsoluteFile().toURI().toString();

        String styledHtml = "<html><head><meta charset='UTF-8'>" +
                "<base href='" + baseUrl + "'>" +
                "<link href='https://cdnjs.cloudflare.com/ajax/libs/prism/1.29.0/themes/prism-okaidia.min.css' rel='stylesheet' />" +
                "<style>" +
                "body { font-family: 'Georgia', serif; padding: 50px; line-height: 1.8; color: #E0E0E0; background-color: #212121; max-width: 800px; margin: 0 auto; }" +
                "h1 { font-size: 2.2em; color: #8D6E63; border-bottom: 2px solid #3E2723; padding-bottom: 10px; margin-top: 40px; }" +
                "h2 { font-size: 1.8em; color: #A1887F; border-bottom: 1px solid #3E2723; padding-bottom: 5px; margin-top: 30px; }" +
                "h3 { font-size: 1.4em; color: #BCAAA4; margin-top: 25px; }" +
                "p { margin: 1.2em 0; }" +
                "pre { background: #1A1A1A; padding: 16px; border-radius: 6px; border: 1px solid #3E2723; overflow: auto; color: #f8f8f2; font-family: 'Consolas', monospace; }" +
                "code { font-family: 'Consolas', monospace; background: #2C2C2C; padding: 0.2em 0.4em; border-radius: 3px; color: #D4E157; }" +
                "pre code { background: transparent; padding: 0; color: inherit; }" +
                "img { max-width: 100%; border-radius: 4px; box-shadow: 0 10px 30px rgba(0,0,0,0.5); margin: 20px 0; display: block; }" +
                "blockquote { border-left: 5px solid #5D4037; color: #9E9E9E; padding-left: 20px; margin: 20px 0; font-style: italic; background: #262626; padding-top: 10px; padding-bottom: 10px; }" +
                "table { border-collapse: collapse; width: 100%; margin: 30px 0; border: 1px solid #3E2723; }" +
                "th, td { border: 1px solid #3E2723; padding: 12px; text-align: left; }" +
                "th { background-color: #3E2723; color: #E0E0E0; }" +
                "hr { border: 0; border-top: 1px solid #3E2723; margin: 40px 0; }" +
                "ul, ol { padding-left: 30px; }" +
                "li { margin-bottom: 8px; }" +
                "</style></head><body>" +
                htmlContent +
                "<script src='https://cdnjs.cloudflare.com/ajax/libs/prism/1.29.0/prism.min.js'></script>" +
                "<script src='https://cdnjs.cloudflare.com/ajax/libs/prism/1.29.0/components/prism-java.min.js'></script>" +
                "</body></html>";

        markdownWebView.getEngine().loadContent(styledHtml);
    }

    private void initializeKnowledgeTree() {
        KnowledgeNode rootKnowledge = new KnowledgeNode("知识树根节点");
        rootKnowledge.setId("root");
        rootNode = new TreeItem<>(rootKnowledge);
        knowledgeTreeView.setRoot(rootNode);
        rootNode.setExpanded(true);

        List<KnowledgeNode> allNodes = fileManager.loadAllNodes();
        if (allNodes.isEmpty()) {
            allNodes.add(rootKnowledge);
            fileManager.saveAllNodes(allNodes);
        } else {
            Optional<KnowledgeNode> loadedRoot = allNodes.stream()
                    .filter(node -> "root".equals(node.getId()))
                    .findFirst();
            if (loadedRoot.isPresent()) {
                rootNode.setValue(loadedRoot.get());
                buildTree(allNodes);
            } else {
                allNodes.add(0, rootKnowledge);
                buildTree(allNodes);
                fileManager.saveAllNodes(allNodes);
            }
        }

        knowledgeTreeView.setContextMenu(createTreeViewContextMenu());
        knowledgeTreeView.setCellFactory(tv -> {
            TreeCell<KnowledgeNode> cell = new TreeCell<>() {
                @Override
                protected void updateItem(KnowledgeNode node, boolean empty) {
                    super.updateItem(node, empty);
                    if (empty || node == null) {
                        setText(null);
                        setGraphic(null);
                    } else {
                        setText(node.getTitle());
                    }
                }
            };
            if (dragDropManager != null) dragDropManager.setupTreeCell(cell);
            cell.emptyProperty().addListener((obs, wasEmpty, isNowEmpty) -> {
                if (isNowEmpty) cell.setContextMenu(null);
                else cell.setContextMenu(createTreeViewContextMenu());
            });
            return cell;
        });

        knowledgeTreeView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && newVal.getValue() != null) {
                updateMarkdownView(newVal.getValue());
            } else {
                updateMarkdownView(null);
            }
        });
    }

    private void initializeMarkdownWebView() {
        // WebView is now for preview only, so we don't need the JS bridge for editing.
        markdownWebView.setContextMenuEnabled(false);
    }

    private void showEditorContextMenu(double x, double y) {
        ContextMenu contextMenu = new ContextMenu();

        Menu typeMenu = new Menu("文本类型");
        MenuItem h1 = new MenuItem("一级标题 (H1)");
        h1.setOnAction(e -> insertMarkdownSnippet("# "));
        MenuItem h2 = new MenuItem("二级标题 (H2)");
        h2.setOnAction(e -> insertMarkdownSnippet("## "));
        MenuItem h3 = new MenuItem("三级标题 (H3)");
        h3.setOnAction(e -> insertMarkdownSnippet("### "));
        MenuItem bold = new MenuItem("加粗 (Bold)");
        bold.setOnAction(e -> insertMarkdownSnippet("**", "**"));
        MenuItem italic = new MenuItem("斜体 (Italic)");
        italic.setOnAction(e -> insertMarkdownSnippet("*", "*"));
        typeMenu.getItems().addAll(h1, h2, h3, new SeparatorMenuItem(), bold, italic);

        MenuItem codeBlock = new MenuItem("插入代码块");
        codeBlock.setOnAction(e -> insertMarkdownSnippet("```java\n", "\n```"));

        MenuItem image = new MenuItem("插入图片");
        image.setOnAction(e -> handleInsertImageInEditor());

        contextMenu.getItems().addAll(typeMenu, new SeparatorMenuItem(), codeBlock, image);
        contextMenu.show(markdownEditor, x, y);
    }

    private void insertMarkdownSnippet(String prefix) {
        insertMarkdownSnippet(prefix, "");
    }

    private void insertMarkdownSnippet(String prefix, String suffix) {
        int caretPos = markdownEditor.getCaretPosition();
        String selectedText = markdownEditor.getSelectedText();
        String replacement = prefix + selectedText + suffix;
        markdownEditor.replaceSelection(replacement);
        markdownEditor.requestFocus();
    }

    private void handleImagePaste(Image image) {
        if (image != null) {
            try {
                String relativePath = fileManager.saveImageToDataDir(image);
                String imageMd = "![ClipboardImage](" + relativePath + ")";
                insertMarkdownSnippet(imageMd);
            } catch (IOException e) {
                showAlert(Alert.AlertType.ERROR, "粘贴失败", "无法保存图片: " + e.getMessage());
            }
        }
    }

    private void handleInsertImageInEditor() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("选择图片");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("图片文件", "*.png", "*.jpg", "*.jpeg", "*.gif"));
        File selectedFile = fileChooser.showOpenDialog(markdownEditor.getScene().getWindow());
        if (selectedFile != null) {
            try {
                String relativePath = fileManager.saveImageToDataDir(selectedFile);
                String imageMd = "![" + selectedFile.getName() + "](" + relativePath + ")";
                insertMarkdownSnippet(imageMd);
            } catch (IOException e) {
                showAlert(Alert.AlertType.ERROR, "上传失败", "无法保存图片: " + e.getMessage());
            }
        }
    }

    private void updateMarkdownView(KnowledgeNode node) {
        if (node == null || "root".equals(node.getId())) {
            currentNodeTitleLabel.setText("未选择节点");
            markdownEditor.clear();
            markdownEditor.setDisable(true);
            renderMarkdown("<p style='color:gray;text-align:center;margin-top:100px;'>选择节点以编辑</p>");
            return;
        }

        markdownEditor.setDisable(false);
        currentNodeTitleLabel.setText(node.getTitle());
        try {
            String markdown = fileManager.readMarkdownFileContent(node);
            markdownEditor.setText(markdown);
            renderMarkdown(markdown);
        } catch (IOException e) {
            markdownEditor.setText("错误: " + e.getMessage());
        }
    }

    @FXML
    private void handleSaveContent() {
        TreeItem<KnowledgeNode> selectedItem = knowledgeTreeView.getSelectionModel().getSelectedItem();
        if (selectedItem != null && selectedItem.getValue() != null && !"root".equals(selectedItem.getValue().getId())) {
            try {
                String content = markdownEditor.getText();
                fileManager.writeContentToMarkdownFile(selectedItem.getValue(), content);
                showAlert(Alert.AlertType.INFORMATION, "成功", "节点 '" + selectedItem.getValue().getTitle() + "' 内容已保存。");
            } catch (Exception e) {
                showAlert(Alert.AlertType.ERROR, "保存失败", e.getMessage());
            }
        }
    }

    private void buildTree(List<KnowledgeNode> allNodes) {
        rootNode.getChildren().clear();
        java.util.Map<String, TreeItem<KnowledgeNode>> treeItemMap = new java.util.HashMap<>();
        treeItemMap.put(rootNode.getValue().getId(), rootNode);
        for (KnowledgeNode node : allNodes) {
            if (!node.getId().equals("root")) {
                treeItemMap.put(node.getId(), new TreeItem<>(node));
            }
        }
        for (KnowledgeNode node : allNodes) {
            if (!node.getId().equals("root")) {
                TreeItem<KnowledgeNode> item = treeItemMap.get(node.getId());
                TreeItem<KnowledgeNode> parentItem = treeItemMap.get(node.getParentId());
                if (parentItem != null) {
                    parentItem.getChildren().add(item);
                    parentItem.getChildren().sort(Comparator.comparing(ti -> ti.getValue().getTitle()));
                } else if (node.getParentId() == null || node.getParentId().isEmpty()) {
                    rootNode.getChildren().add(item);
                }
            }
        }
        rootNode.getChildren().sort(Comparator.comparing(ti -> ti.getValue().getTitle()));
    }

    private ContextMenu createTreeViewContextMenu() {
        ContextMenu contextMenu = new ContextMenu();
        
        MenuItem mindMapItem = new MenuItem("打开思维导图");
        mindMapItem.setOnAction(event -> handleOpenMindMap());
        
        MenuItem newChildItem = new MenuItem("新建子节点");
        newChildItem.setOnAction(event -> handleNewChildNode());
        MenuItem renameItem = new MenuItem("重命名");
        renameItem.setOnAction(event -> handleRenameNode());
        MenuItem deleteItem = new MenuItem("删除");
        deleteItem.setOnAction(event -> handleDeleteNode());
        
        contextMenu.getItems().addAll(mindMapItem, new SeparatorMenuItem(), newChildItem, renameItem, deleteItem);
        return contextMenu;
    }

    private void handleNewChildNode() {
        TreeItem<KnowledgeNode> selectedItem = knowledgeTreeView.getSelectionModel().getSelectedItem();
        if (selectedItem == null) selectedItem = rootNode;
        TextInputDialog dialog = new TextInputDialog("新节点");
        dialog.setTitle("新建知识节点");
        dialog.setHeaderText("请输入名称：");
        Optional<String> result = dialog.showAndWait();
        TreeItem<KnowledgeNode> finalSelectedItem = selectedItem;
        result.ifPresent(title -> {
            KnowledgeNode newNode = new KnowledgeNode(title);
            newNode.setParentId(finalSelectedItem.getValue().getId());
            finalSelectedItem.getChildren().add(new TreeItem<>(newNode));
            finalSelectedItem.setExpanded(true);
            allKnowledgeNodes.add(newNode);
            fileManager.saveAllNodes(allKnowledgeNodes);
        });
    }

    private void handleRenameNode() {
        TreeItem<KnowledgeNode> selectedItem = knowledgeTreeView.getSelectionModel().getSelectedItem();
        if (selectedItem != null && !"root".equals(selectedItem.getValue().getId())) {
            TextInputDialog dialog = new TextInputDialog(selectedItem.getValue().getTitle());
            dialog.setTitle("重命名");
            Optional<String> result = dialog.showAndWait();
            result.ifPresent(newTitle -> {
                selectedItem.getValue().setTitle(newTitle);
                knowledgeTreeView.refresh();
                allKnowledgeNodes.stream().filter(n -> n.getId().equals(selectedItem.getValue().getId())).findFirst().ifPresent(n -> n.setTitle(newTitle));
                fileManager.saveAllNodes(allKnowledgeNodes);
            });
        }
    }

    private void handleDeleteNode() {
        TreeItem<KnowledgeNode> selectedItem = knowledgeTreeView.getSelectionModel().getSelectedItem();
        if (selectedItem != null && !"root".equals(selectedItem.getValue().getId())) {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION, "确认删除 '" + selectedItem.getValue().getTitle() + "' 及其所有内容？", ButtonType.YES, ButtonType.NO);
            alert.showAndWait().ifPresent(response -> {
                if (response == ButtonType.YES) {
                    selectedItem.getParent().getChildren().remove(selectedItem);
                    removeNodeAndChildrenFromList(allKnowledgeNodes, selectedItem.getValue().getId());
                    fileManager.saveAllNodes(allKnowledgeNodes);
                }
            });
        }
    }

    private void removeNodeAndChildrenFromList(List<KnowledgeNode> allNodes, String nodeIdToRemove) {
        allNodes.removeIf(node -> node.getId().equals(nodeIdToRemove));
        allNodes.stream().filter(node -> nodeIdToRemove.equals(node.getParentId())).map(KnowledgeNode::getId).collect(Collectors.toList()).forEach(childId -> removeNodeAndChildrenFromList(allNodes, childId));
    }

    private void initializeInboxList() {
        inboxListView.setCellFactory(lv -> new ListCell<InboxItem>() {
            @Override
            protected void updateItem(InboxItem item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getContent());
            }
        });
    }

    @FXML
    private void handleAddToInbox() {
        String content = inboxInputArea.getText().trim();
        if (!content.isEmpty()) {
            inboxItems.add(0, new InboxItem(content));
            inboxInputArea.clear();
        }
    }

    @FXML
    private void handleUploadImage() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("上传图片");
        File selectedFile = fileChooser.showOpenDialog(inboxInputArea.getScene().getWindow());
        if (selectedFile != null) {
            try {
                String relativePath = fileManager.saveImageToDataDir(selectedFile);
                inboxInputArea.insertText(inboxInputArea.getCaretPosition(), "![" + selectedFile.getName() + "](" + relativePath + ")");
            } catch (IOException e) {
                showAlert(Alert.AlertType.ERROR, "上传失败", e.getMessage());
            }
        }
    }

    private void removeInboxItem(InboxItem item) {
        inboxItems.remove(item);
    }

    @FXML
    private void handleStartDailyReview() {
        List<KnowledgeNode> reviewNodes = reviewService.getNodesForReview(allKnowledgeNodes);
        if (reviewNodes.isEmpty()) {
            showAlert(Alert.AlertType.INFORMATION, "无提醒", "今日无待复习内容。");
            return;
        }
        startSequentialReview(reviewNodes, 0);
    }

    private void startSequentialReview(List<KnowledgeNode> nodes, int index) {
        if (index >= nodes.size()) {
            showAlert(Alert.AlertType.INFORMATION, "完成", "今日复习已完成！");
            return;
        }

        KnowledgeNode node = nodes.get(index);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("每日回顾 (" + (index + 1) + "/" + nodes.size() + ")");
        dialog.setHeaderText(null);

        ButtonType remembered = new ButtonType("记得", ButtonBar.ButtonData.OK_DONE);
        ButtonType forgot = new ButtonType("忘记", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(remembered, forgot);

        dialog.getDialogPane().setStyle("-fx-background-color: #1f1f1f;");
        Button rememberButton = (Button) dialog.getDialogPane().lookupButton(remembered);
        rememberButton.setStyle("-fx-background-color: #2e7d32; -fx-text-fill: white; -fx-font-weight: bold;");
        Button forgotButton = (Button) dialog.getDialogPane().lookupButton(forgot);
        forgotButton.setStyle("-fx-background-color: #8d6e63; -fx-text-fill: white; -fx-font-weight: bold;");

        WebView reviewView = new WebView();
        reviewView.setPrefSize(900, 560);

        try {
            String markdown = fileManager.readMarkdownFileContent(node);
            reviewView.getEngine().loadContent(buildReviewHtml(node.getTitle(), index + 1, nodes.size(), markdown));
        } catch (IOException e) {
            reviewView.getEngine().loadContent("<html><body style='font-family:sans-serif;color:#ddd;background:#1f1f1f;padding:24px;'>加载出错: " + e.getMessage() + "</body></html>");
        }

        dialog.getDialogPane().setContent(reviewView);

        dialog.showAndWait().ifPresent(result -> {
            if (result == remembered) reviewService.markAsRemembered(node);
            else reviewService.markAsForgot(node);
            fileManager.saveAllNodes(allKnowledgeNodes);
            startSequentialReview(nodes, index + 1);
        });
    }

    private String buildReviewHtml(String title, int current, int total, String markdown) {
        String safeMarkdown = markdown == null ? "" : markdown;
        String summary = createReviewSummary(safeMarkdown);

        Node document = markdownParser.parse(safeMarkdown);
        String htmlContent = htmlRenderer.render(document);

        return "<html><head><meta charset='UTF-8'><style>" +
                "body { margin: 0; font-family: 'Segoe UI', 'PingFang SC', sans-serif; background: #161616; color: #ECECEC; }" +
                " .wrap { padding: 22px; }" +
                " .card { background: linear-gradient(160deg, #1f1f1f 0%, #262626 100%); border: 1px solid #333; border-radius: 14px; box-shadow: 0 10px 35px rgba(0,0,0,.35); overflow: hidden; }" +
                " .head { padding: 16px 20px; border-bottom: 1px solid #333; display:flex; align-items:center; justify-content:space-between; }" +
                " .title { font-size: 20px; font-weight: 700; color: #FFD180; }" +
                " .badge { font-size: 12px; color: #BDBDBD; background: #2e2e2e; padding: 4px 10px; border-radius: 999px; }" +
                " .summary { padding: 18px 20px; line-height: 1.9; color: #E0E0E0; font-size: 15px; max-height: 360px; overflow: auto; }" +
                " .actions { padding: 0 20px 18px; }" +
                " .btn { background: #37474F; border: 0; color: #fff; padding: 8px 14px; border-radius: 8px; cursor: pointer; font-weight: 600; }" +
                " .btn:hover { background: #455A64; }" +
                " .full { display: none; margin-top: 12px; padding: 14px; border-radius: 10px; border: 1px solid #3a3a3a; background: #151515; max-height: 360px; overflow: auto; }" +
                " .full img { max-width: 100%; border-radius: 6px; }" +
                " .full pre { background: #0f0f0f; padding: 12px; border-radius: 6px; border: 1px solid #2b2b2b; overflow: auto; }" +
                " .full code { font-family: Consolas, monospace; }" +
                " .tip { margin-top: 12px; color: #9E9E9E; font-size: 12px; }" +
                "</style></head><body><div class='wrap'><div class='card'>" +
                "<div class='head'><div class='title'>" + escapeHtml(title) + "</div><div class='badge'>" + current + " / " + total + "</div></div>" +
                "<div class='summary'>" + escapeHtml(summary).replace("\n", "<br>") + "</div>" +
                "<div class='actions'><button class='btn' onclick=\"toggleFull()\" id='toggleBtn'>查看完整内容</button>" +
                "<div class='full' id='fullContent'>" + htmlContent + "</div>" +
                "<div class='tip'>建议先回忆要点，再展开完整内容核对。</div></div>" +
                "</div></div><script>function toggleFull(){var el=document.getElementById('fullContent');var btn=document.getElementById('toggleBtn');if(el.style.display==='block'){el.style.display='none';btn.textContent='查看完整内容';}else{el.style.display='block';btn.textContent='收起完整内容';}}</script></body></html>";
    }

    private String createReviewSummary(String markdown) {
        String plain = markdown
                .replaceAll("```[\\s\\S]*?```", "")
                .replaceAll("`([^`]+)`", "$1")
                .replaceAll("!\\[[^\\]]*\\]\\([^)]*\\)", "[图片]")
                .replaceAll("\\[[^\\]]*\\]\\([^)]*\\)", "$0")
                .replaceAll("^[#>*-]+\\s*", "")
                .replaceAll("\\r", "")
                .trim();

        if (plain.isEmpty()) {
            return "该节点暂无可复习内容。";
        }

        String[] lines = plain.split("\\n");
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (String line : lines) {
            String l = line.trim();
            if (l.isEmpty()) continue;
            sb.append("• ").append(l).append("\n");
            count++;
            if (count >= 8) break;
        }
        if (count == 0) {
            return plain.length() > 220 ? plain.substring(0, 220) + "..." : plain;
        }
        return sb.toString().trim();
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private void handleOpenMindMap() {
        TreeItem<KnowledgeNode> selectedItem = knowledgeTreeView.getSelectionModel().getSelectedItem();
        if (selectedItem == null) selectedItem = rootNode;
        
        KnowledgeNode rootForMap = selectedItem.getValue();
        showMindMapWindow(rootForMap);
    }

    private void showMindMapWindow(KnowledgeNode rootNode) {
        Stage stage = new Stage();
        stage.setTitle("思维导图 - " + rootNode.getTitle());
        
        WebView webView = new WebView();
        webView.setContextMenuEnabled(false);
        webView.getEngine().getLoadWorker().stateProperty().addListener((obs, oldState, newState) -> {
            if (newState == javafx.concurrent.Worker.State.SUCCEEDED) {
                netscape.javascript.JSObject window = (netscape.javascript.JSObject) webView.getEngine().executeScript("window");
                window.setMember("javaApp", this);
            }
        });

        VBox layout = new VBox();
        HBox toolbar = new HBox(15);
        toolbar.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        toolbar.setStyle("-fx-padding: 10; -fx-background-color: #2b2b2b; -fx-border-color: #3A3A3A; -fx-border-width: 0 0 1 0;");
        
        ComboBox<String> layoutBox = new ComboBox<>();
        layoutBox.getItems().addAll("思维导图 (Default)", "树状结构 (Tree)", "鱼骨图 (Fishbone)", "天盘图 (Tianpan)");
        layoutBox.setValue("思维导图 (Default)");
        layoutBox.setStyle("-fx-background-color: #ECEFF1; -fx-mark-color: #212121;");
        layoutBox.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item);
                setStyle("-fx-text-fill: #212121; -fx-background-color: #ECEFF1;");
            }
        });
        layoutBox.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item);
                setStyle("-fx-text-fill: #212121;");
            }
        });
        layoutBox.setOnAction(e -> {
            String val = layoutBox.getValue();
            String template = "default";
            if (val.contains("Tree")) template = "structure";
            else if (val.contains("Fishbone")) template = "fish-bone";
            else if (val.contains("Tianpan")) template = "tianpan";
            webView.getEngine().executeScript("if (typeof applyLayout === 'function') { applyLayout('" + template + "'); }");
        });

        Button renameBtn = new Button("编辑节点");
        renameBtn.setStyle("-fx-background-color: #795548; -fx-text-fill: white;");
        renameBtn.setOnAction(e -> webView.getEngine().executeScript("if (typeof openNodeEditor === 'function') { openNodeEditor(); }"));

        Button deleteBtn = new Button("删除节点");
        deleteBtn.setStyle("-fx-background-color: #d32f2f; -fx-text-fill: white;");
        deleteBtn.setOnAction(e -> webView.getEngine().executeScript("if (typeof removeSelectedNode === 'function') { removeSelectedNode(); }"));

        Button syncBtn = new Button("保存同步");
        syncBtn.setStyle("-fx-background-color: #5D4037; -fx-text-fill: white; -fx-font-weight: bold;");
        syncBtn.setOnAction(e -> webView.getEngine().executeScript("if (typeof saveMindMap === 'function') { saveMindMap(); }"));

        Button exportPngBtn = new Button("导出 PNG");
        exportPngBtn.setStyle("-fx-background-color: #1976d2; -fx-text-fill: white;");
        exportPngBtn.setOnAction(e -> exportMindMapPng(webView, stage));

        Button exportSvgBtn = new Button("导出 SVG");
        exportSvgBtn.setStyle("-fx-background-color: #00796b; -fx-text-fill: white;");
        exportSvgBtn.setOnAction(e -> webView.getEngine().executeScript("if (typeof exportSvg === 'function') { exportSvg(); }"));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label shortcutTips = new Label("空格/双击:编辑 | Tab:子节点 | Enter:兄弟 | Del:删除");
        shortcutTips.setStyle("-fx-text-fill: #9E9E9E; -fx-font-size: 11px;");

        toolbar.getChildren().addAll(new Label("布局:"), layoutBox, renameBtn, deleteBtn, syncBtn, exportPngBtn, exportSvgBtn, spacer, shortcutTips);

        layout.getChildren().addAll(toolbar, webView);
        VBox.setVgrow(webView, Priority.ALWAYS);
        
        Scene scene = new Scene(layout, 1100, 750);
        stage.setScene(scene);
        
        String jsonData = generateMindMapJson(rootNode);
        String html = "<html><head>" +
                "<link rel='stylesheet' href='https://unpkg.com/kityminder-core/dist/kityminder.core.css'>" +
                "<script src='https://unpkg.com/kity/dist/kity.min.js'></script>" +
                "<script src='https://unpkg.com/kityminder-core/dist/kityminder.core.min.js'></script>" +
                "<style>" +
                "  body, html { margin: 0; padding: 0; height: 100%; overflow: hidden; background: #f8f8f8; font-family: sans-serif; }" +
                "  #minder-container { position: absolute; top: 0; bottom: 0; left: 0; right: 0; cursor: move; }" +
                "  #editor-overlay { position: absolute; display: none; background: rgba(0,0,0,0.4); top:0; left:0; width:100%; height:100%; z-index: 9999; }" +
                "  #editor-box { position: absolute; background: white; border: 3px solid #5D4037; padding: 20px; border-radius: 8px; box-shadow: 0 10px 30px rgba(0,0,0,0.4); }" +
                "  #editor-box input { border: 1px solid #ccc; padding: 10px; font-size: 16px; width: 350px; outline: none; border-radius: 4px; }" +
                "  #editor-box .btns { margin-top: 15px; text-align: right; }" +
                "  #editor-box button { background: #5D4037; color: white; border: none; padding: 7px 20px; border-radius: 4px; cursor: pointer; font-weight: bold; }" +
                "  #status-tip { position: absolute; right: 12px; bottom: 10px; background: rgba(0,0,0,0.55); color: #fff; font-size: 12px; padding: 4px 8px; border-radius: 4px; z-index: 9998; }" +
                "  #status-tip.err { background: rgba(180,40,40,0.8); }" +
                "</style></head><body>" +
                "<div id='minder-container' tabindex='0' ondblclick='if(typeof openNodeEditor===\"function\") openNodeEditor();'></div>" +
                "<div id='editor-overlay' onclick='if(event.target==this) finishEdit()'>" +
                "  <div id='editor-box'>" +
                "    <div style='margin-bottom:8px; font-weight:bold; color:#5D4037; font-size:14px;'>编辑节点内容:</div>" +
                "    <input type='text' id='node-input' onkeydown='if(event.keyCode==13) finishEdit()'>" +
                "    <div class='btns'><button onclick='finishEdit()'>确定 (Enter)</button></div>" +
                "  </div>" +
                "</div>" +
                "<div id='status-tip'>思维导图初始化中...</div>" +
                "<script>" +
                "  var km = null;" +
                "  var minderContainer = document.getElementById('minder-container');" +
                "  var statusTip = document.getElementById('status-tip');" +
                "  var overlay = document.getElementById('editor-overlay');" +
                "  var box = document.getElementById('editor-box');" +
                "  var input = document.getElementById('node-input');" +
                "  var editingNode = null;" +
                "  var mindMapReady = false;" +
                "  function setStatus(msg, isErr) { if(!statusTip) return; statusTip.textContent = msg; statusTip.className = isErr ? 'err' : ''; }" +
                "  function ensureReady() { if (!mindMapReady || !km) { setStatus('初始化未完成，请稍后重试', true); return false; } return true; }" +
                "  function applyLayout(template) { if (!ensureReady()) return; try { km.execCommand('template', template); } catch(e) { setStatus('布局切换失败: ' + e, true); } }" +
                "  function initMindMap() {" +
                "    try {" +
                "      if (!window.kityminder || !window.kity) { setStatus('脚本加载失败（kityminder不可用）', true); return; }" +
                "      km = window.km = new kityminder.Minder({ renderTo: '#minder-container' });" +
                "      var initialData = " + jsonData + ";" +
                "      km.importData('json', JSON.stringify(initialData));" +
                "      km.select(km.getRoot());" +
                "      mindMapReady = !!(overlay && box && input);" +
                "      if (!mindMapReady) { setStatus('初始化不完整，请重开窗口', true); return; }" +
                "      setStatus('思维导图已就绪');" +
                "      setTimeout(function() { minderContainer.focus(); }, 60);" +
                "    } catch (e) { setStatus('初始化异常: ' + e, true); }" +
                "  }" +
                "  function startEdit(node) { if (!ensureReady() || !node) return; editingNode = node; overlay.style.display='block'; box.style.left=(window.innerWidth/2-200)+'px'; box.style.top=(window.innerHeight/2-80)+'px'; input.value=node.getText(); setTimeout(function(){ input.focus(); input.select(); }, 30); }" +
                "  function openNodeEditor() { if (!ensureReady()) return; var node = km.getSelectedNode(); if (node) startEdit(node); }" +
                "  function finishEdit() { if (!ensureReady()) return; if (editingNode) { editingNode.setText(input.value); km.refresh(); overlay.style.display='none'; editingNode=null; minderContainer.focus(); } }" +
                "  function removeSelectedNode() { if (!ensureReady()) return; var node=km.getSelectedNode(); if (!node || node===km.getRoot()) return; try { km.removeNode(node); } catch(e){ try { km.execCommand('RemoveNode'); } catch(_e){} } minderContainer.focus(); }" +
                "  function appendChildNode() { if (!ensureReady()) return; var node=km.getSelectedNode(); if(!node) return; try { var child=km.createNode('新子节点'); km.appendChildNode(node, child); km.select(child, true); setTimeout(function(){ startEdit(child); }, 60); } catch(e){ try { km.execCommand('AppendChildNode', '新子节点'); setTimeout(function(){ openNodeEditor(); }, 60); } catch(_e){} } }" +
                "  function appendSiblingNode() { if (!ensureReady()) return; var node=km.getSelectedNode(); if(!node || node===km.getRoot()) return; try { var sibling=km.createNode('新节点'); km.appendSiblingNode(node, sibling); km.select(sibling, true); setTimeout(function(){ startEdit(sibling); }, 60); } catch(e){ try { km.execCommand('AppendSiblingNode', '新节点'); setTimeout(function(){ openNodeEditor(); }, 60); } catch(_e){} } }" +
                "  function saveMindMap() { if (!ensureReady()) return; try { var data = km.exportData('json'); if (typeof data !== 'string') { data = JSON.stringify(data); } javaApp.syncMindMap(data); } catch (e) { setStatus('保存失败: ' + e, true); } }" +
                "  function exportSvg() { if (!ensureReady()) return; try { var svgEl = document.querySelector('#minder-container svg'); if (!svgEl) { setStatus('导出 SVG 失败: 未找到图形', true); return; } var xml = new XMLSerializer().serializeToString(svgEl); javaApp.exportMindMapFile('svg', xml); setStatus('SVG 导出完成'); } catch(e) { setStatus('导出 SVG 失败: ' + e, true); } }" +
                "  window.addEventListener('keydown', function(e){ if(!ensureReady()) return; if(overlay.style.display==='block') return; var node=km.getSelectedNode(); if(!node) return; if(e.keyCode===9){ appendChildNode(); e.preventDefault(); } else if(e.keyCode===13){ appendSiblingNode(); e.preventDefault(); } else if(e.keyCode===32){ startEdit(node); e.preventDefault(); } else if(e.keyCode===46 || e.keyCode===8){ removeSelectedNode(); } });" +
                "  initMindMap();" +
                "</script></body></html>";
        
        webView.getEngine().loadContent(html);
        stage.show();
        javafx.application.Platform.runLater(() -> webView.requestFocus());
    }

    /**
     * Called from JS to sync the mind map data back to Java.
     */
    public void syncMindMap(String json) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.databind.JsonNode parsed = mapper.readTree(json);
            com.fasterxml.jackson.databind.JsonNode rootJson = parsed != null && parsed.has("root") ? parsed.get("root") : parsed;
            if (rootJson == null || rootJson.isNull()) {
                throw new IllegalArgumentException("思维导图数据为空");
            }

            Set<String> existingIds = allKnowledgeNodes.stream()
                    .map(KnowledgeNode::getId)
                    .collect(Collectors.toSet());
            Set<String> visitedIds = new HashSet<>();
            updateNodesFromJson(rootJson, "root", visitedIds);
            allKnowledgeNodes.removeIf(node -> !"root".equals(node.getId()) && existingIds.contains(node.getId()) && !visitedIds.contains(node.getId()));
            fileManager.saveAllNodes(allKnowledgeNodes);
            Platform.runLater(() -> {
                buildTree(allKnowledgeNodes);
                showAlert(Alert.AlertType.INFORMATION, "同步成功", "思维导图修改已同步至知识树。");
            });
        } catch (Exception e) {
            Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "同步失败", e.getMessage()));
        }
    }

    private void updateNodesFromJson(com.fasterxml.jackson.databind.JsonNode jsonNode, String parentId, Set<String> visitedIds) {
        if (jsonNode == null || jsonNode.isNull() || !jsonNode.has("data") || jsonNode.get("data").isNull()) {
            return;
        }
        com.fasterxml.jackson.databind.JsonNode dataNode = jsonNode.get("data");
        String text = dataNode.has("text") ? dataNode.get("text").asText() : "未命名节点";
        String id = dataNode.has("id") ? dataNode.get("id").asText() : null;

        KnowledgeNode node;
        if (id != null) {
            node = allKnowledgeNodes.stream().filter(n -> n.getId().equals(id)).findFirst().orElse(null);
            if (node != null) {
                node.setTitle(text);
                node.setParentId(parentId);
            } else {
                node = new KnowledgeNode(text);
                node.setId(id);
                node.setParentId(parentId);
                allKnowledgeNodes.add(node);
            }
        } else {
            node = new KnowledgeNode(text);
            node.setParentId(parentId);
            allKnowledgeNodes.add(node);
        }

        if (!"root".equals(node.getId())) {
            visitedIds.add(node.getId());
        }

        if (jsonNode.has("children")) {
            for (com.fasterxml.jackson.databind.JsonNode child : jsonNode.get("children")) {
                updateNodesFromJson(child, node.getId(), visitedIds);
            }
        }
    }

    private void exportMindMapPng(WebView webView, Stage owner) {
        try {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("导出思维导图 PNG");
            chooser.setInitialFileName("mindmap_" + System.currentTimeMillis() + ".png");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG 图片", "*.png"));
            File target = chooser.showSaveDialog(owner);
            if (target == null) {
                return;
            }

            SnapshotParameters params = new SnapshotParameters();
            params.setFill(Color.WHITE);
            WritableImage image = webView.snapshot(params, null);
            ImageIO.write(SwingFXUtils.fromFXImage(image, null), "png", target);
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "导出失败", e.getMessage());
        }
    }

    public void exportMindMapFile(String format, String content) {
        try {
            FileChooser chooser = new FileChooser();
            chooser.setTitle("导出思维导图");

            String safeName = "mindmap_" + System.currentTimeMillis();
            if ("png".equalsIgnoreCase(format)) {
                chooser.setInitialFileName(safeName + ".png");
                chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG 图片", "*.png"));
            } else {
                chooser.setInitialFileName(safeName + ".svg");
                chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("SVG 矢量图", "*.svg"));
            }

            File target = chooser.showSaveDialog(null);
            if (target == null) {
                return;
            }

            if ("png".equalsIgnoreCase(format)) {
                int commaIndex = content.indexOf(',');
                if (commaIndex < 0) {
                    throw new IllegalArgumentException("PNG 数据格式错误");
                }
                String base64 = content.substring(commaIndex + 1);
                byte[] bytes = Base64.getDecoder().decode(base64);
                Files.write(target.toPath(), bytes);
            } else if ("svg".equalsIgnoreCase(format)) {
                Files.writeString(target.toPath(), content, StandardCharsets.UTF_8);
            } else {
                throw new IllegalArgumentException("不支持的导出格式: " + format);
            }
        } catch (Exception e) {
            Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "导出失败", e.getMessage()));
        }
    }

    private String generateMindMapJson(KnowledgeNode root) {
        try {
            java.util.Map<String, Object> payload = new java.util.HashMap<>();
            payload.put("root", toMindMapNode(root));
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(payload);
        } catch (Exception e) {
            throw new RuntimeException("生成思维导图数据失败", e);
        }
    }

    private java.util.Map<String, Object> toMindMapNode(KnowledgeNode node) {
        java.util.Map<String, Object> nodeMap = new java.util.HashMap<>();
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("id", node.getId());
        data.put("text", node.getTitle() == null ? "" : node.getTitle());
        nodeMap.put("data", data);

        List<java.util.Map<String, Object>> children = allKnowledgeNodes.stream()
                .filter(n -> node.getId().equals(n.getParentId()))
                .map(this::toMindMapNode)
                .collect(Collectors.toList());
        nodeMap.put("children", children);

        return nodeMap;
    }

    @FXML
    private void handleExit() { Platform.exit(); }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
