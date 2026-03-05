package com.lycat.studysystem.ui;

import com.lycat.studysystem.model.InboxItem;
import com.lycat.studysystem.model.KnowledgeNode;
import com.lycat.studysystem.service.FileManager;
import javafx.scene.control.ListView;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.scene.input.*;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public class DragDropManager {

    private static final DataFormat INBOX_ITEM_DATA_FORMAT = new DataFormat("com.lycat.studysystem.inboxItem");

    private final TreeView<KnowledgeNode> knowledgeTreeView;
    private final ListView<InboxItem> inboxListView;
    private final FileManager fileManager;
    private final Consumer<InboxItem> inboxItemRemovalCallback;
    private final List<KnowledgeNode> allNodes;
    private javafx.scene.control.TextArea inboxInputArea;

    public DragDropManager(TreeView<KnowledgeNode> knowledgeTreeView,
                           ListView<InboxItem> inboxListView,
                           FileManager fileManager,
                           List<KnowledgeNode> allNodes,
                           Consumer<InboxItem> inboxItemRemovalCallback) {
        this.knowledgeTreeView = knowledgeTreeView;
        this.inboxListView = inboxListView;
        this.fileManager = fileManager;
        this.allNodes = allNodes;
        this.inboxItemRemovalCallback = inboxItemRemovalCallback;
    }

    public void setTextArea(javafx.scene.control.TextArea textArea) {
        this.inboxInputArea = textArea;
        textArea.setOnDragDetected(this::handleTextAreaDragDetected);
    }

    public void enableDragAndDrop() {
        // Enable drag from Inbox ListView
        inboxListView.setOnDragDetected(this::handleInboxDragDetected);

        // Enable drop on Knowledge TreeView (fallback if not dropped on a cell)
        knowledgeTreeView.setOnDragOver(this::handleTreeDragOver);
        knowledgeTreeView.setOnDragEntered(this::handleTreeDragEntered);
        knowledgeTreeView.setOnDragExited(this::handleTreeDragExited);
        knowledgeTreeView.setOnDragDropped(this::handleTreeDragDropped);
    }

    private void handleTextAreaDragDetected(MouseEvent event) {
        String content = inboxInputArea.getSelectedText();
        if (content == null || content.isEmpty()) {
            content = inboxInputArea.getText();
        }

        if (content != null && !content.isEmpty()) {
            Dragboard dragboard = inboxInputArea.startDragAndDrop(TransferMode.COPY_OR_MOVE);
            ClipboardContent clipboardContent = new ClipboardContent();
            clipboardContent.putString(content);
            dragboard.setContent(clipboardContent);
            event.consume();
        }
    }

    public void setupTreeCell(TreeCell<KnowledgeNode> cell) {
        cell.setOnDragDetected(event -> handleTreeInternalDragDetected(event, cell));
        cell.setOnDragOver(event -> handleTreeInternalDragOver(event, cell));
        cell.setOnDragEntered(event -> handleTreeInternalDragEntered(event, cell));
        cell.setOnDragExited(event -> handleTreeInternalDragExited(event, cell));
        cell.setOnDragDropped(event -> handleTreeInternalDragDropped(event, cell));
    }

    // --- Inbox ListView Drag Source ---
    private void handleInboxDragDetected(MouseEvent event) {
        InboxItem selectedItem = inboxListView.getSelectionModel().getSelectedItem();
        if (selectedItem != null) {
            Dragboard dragboard = inboxListView.startDragAndDrop(TransferMode.MOVE);
            ClipboardContent content = new ClipboardContent();
            content.put(INBOX_ITEM_DATA_FORMAT, selectedItem.getId()); // Store ID to retrieve later
            dragboard.setContent(content);
            event.consume();
        }
    }

    // --- Knowledge TreeView Drop Target (for Inbox Items) ---
    private void handleTreeDragOver(DragEvent event) {
        Dragboard db = event.getDragboard();
        if (db.hasContent(INBOX_ITEM_DATA_FORMAT) || db.hasString()) {
            event.acceptTransferModes(TransferMode.COPY_OR_MOVE);
        }
        event.consume();
    }

    private void handleTreeDragEntered(DragEvent event) {
        Dragboard db = event.getDragboard();
        if (db.hasContent(INBOX_ITEM_DATA_FORMAT) || db.hasString()) {
            knowledgeTreeView.setStyle("-fx-background-color: lightblue;"); // Visual feedback
        }
        event.consume();
    }

    private void handleTreeDragExited(DragEvent event) {
        knowledgeTreeView.setStyle(""); // Remove visual feedback
        event.consume();
    }

    private void handleTreeDragDropped(DragEvent event) {
        Dragboard dragboard = event.getDragboard();
        boolean success = false;

        TreeItem<KnowledgeNode> targetTreeItem = knowledgeTreeView.getSelectionModel().getSelectedItem();
        if (targetTreeItem == null) {
            targetTreeItem = knowledgeTreeView.getRoot(); // Default to root
        }

        if (targetTreeItem != null) {
            KnowledgeNode targetNode = targetTreeItem.getValue();
            if (dragboard.hasContent(INBOX_ITEM_DATA_FORMAT)) {
                String inboxItemId = (String) dragboard.getContent(INBOX_ITEM_DATA_FORMAT);
                success = performInboxDrop(inboxItemId, targetNode);
            } else if (dragboard.hasString()) {
                String content = dragboard.getString();
                try {
                    fileManager.appendContentToMarkdownFile(targetNode, content);
                    saveNodesUpdate(targetNode); // Persist contentFilePath
                    success = true;
                } catch (IOException e) {
                    System.err.println("Error appending text: " + e.getMessage());
                }
            }
        }

        event.setDropCompleted(success);
        event.consume();
    }

    // --- TreeView Internal Drag and Drop (re-parenting) ---
    private static final DataFormat KNOWLEDGE_NODE_ID_DATA_FORMAT = new DataFormat("com.lycat.studysystem.knowledgeNodeId");

    private void handleTreeInternalDragDetected(MouseEvent event, TreeCell<KnowledgeNode> cell) {
        if (cell.getItem() == null || cell.getItem().getId().equals("root")) return; // Cannot drag root

        Dragboard db = cell.startDragAndDrop(TransferMode.MOVE);
        ClipboardContent content = new ClipboardContent();
        content.put(KNOWLEDGE_NODE_ID_DATA_FORMAT, cell.getItem().getId());
        db.setContent(content);
        event.consume();
    }

    private void handleTreeInternalDragOver(DragEvent event, TreeCell<KnowledgeNode> cell) {
        Dragboard db = event.getDragboard();
        if (event.getGestureSource() == cell) return;

        if (db.hasContent(KNOWLEDGE_NODE_ID_DATA_FORMAT)) {
            String draggedNodeId = (String) db.getContent(KNOWLEDGE_NODE_ID_DATA_FORMAT);
            if (cell.getItem() != null && !cell.getItem().getId().equals(draggedNodeId) && !isAncestorOf(knowledgeTreeView.getRoot(), draggedNodeId, cell.getItem().getId())) {
                event.acceptTransferModes(TransferMode.MOVE);
                cell.setStyle("-fx-background-color: lightgreen;");
            }
        } else if (db.hasContent(INBOX_ITEM_DATA_FORMAT) || db.hasString()) {
            if (cell.getItem() != null) {
                event.acceptTransferModes(TransferMode.COPY_OR_MOVE);
                cell.setStyle("-fx-background-color: lightblue;");
            }
        }
        event.consume();
    }

    private void handleTreeInternalDragEntered(DragEvent event, TreeCell<KnowledgeNode> cell) {
        // Handled in Over for simplicity or here for specific entry visual
        event.consume();
    }

    private void handleTreeInternalDragExited(DragEvent event, TreeCell<KnowledgeNode> cell) {
        cell.setStyle("");
        event.consume();
    }

    private void handleTreeInternalDragDropped(DragEvent event, TreeCell<KnowledgeNode> cell) {
        Dragboard db = event.getDragboard();
        boolean success = false;
        KnowledgeNode targetNode = cell.getItem();

        if (targetNode == null) {
            event.setDropCompleted(false);
            event.consume();
            return;
        }

        if (db.hasContent(KNOWLEDGE_NODE_ID_DATA_FORMAT)) {
            // Internal move
            String draggedNodeId = (String) db.getContent(KNOWLEDGE_NODE_ID_DATA_FORMAT);
            if (!draggedNodeId.equals(targetNode.getId()) && !isAncestorOf(knowledgeTreeView.getRoot(), targetNode.getId(), draggedNodeId)) {
                success = performInternalMove(draggedNodeId, targetNode.getId());
            }
        } else if (db.hasContent(INBOX_ITEM_DATA_FORMAT)) {
            // From Inbox
            String inboxItemId = (String) db.getContent(INBOX_ITEM_DATA_FORMAT);
            success = performInboxDrop(inboxItemId, targetNode);
        } else if (db.hasString()) {
            // Plain text (from TextArea or elsewhere)
            String content = db.getString();
            try {
                fileManager.appendContentToMarkdownFile(targetNode, content);
                saveNodesUpdate(targetNode); // Persist contentFilePath if it was newly created
                success = true;
            } catch (IOException e) {
                System.err.println("Error appending text content: " + e.getMessage());
            }
        }

        event.setDropCompleted(success);
        event.consume();
    }

    private void saveNodesUpdate(KnowledgeNode updatedNode) {
        allNodes.stream()
                .filter(n -> n.getId().equals(updatedNode.getId()))
                .findFirst()
                .ifPresent(n -> {
                    n.setContentFilePath(updatedNode.getContentFilePath());
                    fileManager.saveAllNodes(allNodes);
                });
    }

    private boolean performInternalMove(String draggedNodeId, String newParentId) {
        Optional<KnowledgeNode> draggedNodeOpt = allNodes.stream()
                .filter(node -> node.getId().equals(draggedNodeId))
                .findFirst();

        if (draggedNodeOpt.isPresent()) {
            KnowledgeNode draggedNode = draggedNodeOpt.get();
            draggedNode.setParentId(newParentId);
            fileManager.saveAllNodes(allNodes);

            // Update TreeView
            TreeItem<KnowledgeNode> draggedTreeItem = findTreeItem(knowledgeTreeView.getRoot(), draggedNodeId);
            if (draggedTreeItem != null) {
                if (draggedTreeItem.getParent() != null) {
                    draggedTreeItem.getParent().getChildren().remove(draggedTreeItem);
                }
                TreeItem<KnowledgeNode> newParentTreeItem = findTreeItem(knowledgeTreeView.getRoot(), newParentId);
                if (newParentTreeItem != null) {
                    newParentTreeItem.getChildren().add(draggedTreeItem);
                    newParentTreeItem.setExpanded(true);
                }
            }
            return true;
        }
        return false;
    }

    private boolean performInboxDrop(String inboxItemId, KnowledgeNode targetNode) {
        InboxItem droppedItem = inboxListView.getItems().stream()
                .filter(item -> item.getId().equals(inboxItemId))
                .findFirst()
                .orElse(null);

        if (droppedItem != null) {
            try {
                fileManager.appendContentToMarkdownFile(targetNode, droppedItem.getContent());
                saveNodesUpdate(targetNode); // Persist contentFilePath if it was newly created
                inboxItemRemovalCallback.accept(droppedItem);
                return true;
            } catch (IOException e) {
                System.err.println("Error appending inbox content: " + e.getMessage());
            }
        }
        return false;
    }

    private TreeItem<KnowledgeNode> findTreeItem(TreeItem<KnowledgeNode> root, String nodeId) {
        if (root == null) return null;
        if (root.getValue().getId().equals(nodeId)) return root;

        for (TreeItem<KnowledgeNode> child : root.getChildren()) {
            TreeItem<KnowledgeNode> found = findTreeItem(child, nodeId);
            if (found != null) return found;
        }
        return null;
    }

    // Helper to check if potential parent is an ancestor of the dragged node
    private boolean isAncestorOf(TreeItem<KnowledgeNode> current, String potentialParentId, String draggedNodeId) {
        if (current == null) return false;
        if (current.getValue().getId().equals(potentialParentId)) {
            return isDescendant(current, draggedNodeId);
        }
        for (TreeItem<KnowledgeNode> child : current.getChildren()) {
            if (isAncestorOf(child, potentialParentId, draggedNodeId)) {
                return true;
            }
        }
        return false;
    }

    private boolean isDescendant(TreeItem<KnowledgeNode> parent, String nodeId) {
        if (parent == null) return false;
        if (parent.getValue().getId().equals(nodeId)) return true;
        for (TreeItem<KnowledgeNode> child : parent.getChildren()) {
            if (isDescendant(child, nodeId)) {
                return true;
            }
        }
        return false;
    }
}
