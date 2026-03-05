package com.lycat.studysystem.service;

import com.lycat.studysystem.model.KnowledgeNode;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

public class ReviewService {

    private static final int INITIAL_INTERVAL_REMEMBERED = 1; // 1 day
    private static final int INITIAL_INTERVAL_FORGOT = 0; // Today

    public List<KnowledgeNode> getNodesForReview(List<KnowledgeNode> allNodes) {
        LocalDate today = LocalDate.now();
        return allNodes.stream()
                .filter(node -> node.getLastReviewDate() != null && node.getLastReviewDate().plusDays(node.getReviewIntervalDays()).isBefore(today.plusDays(1)))
                .collect(Collectors.toList());
    }

    public void markAsRemembered(KnowledgeNode node) {
        if (node.getReviewIntervalDays() == 0) { // First time remembered or after being forgotten
            node.setReviewIntervalDays(INITIAL_INTERVAL_REMEMBERED);
        } else {
            node.setReviewIntervalDays(node.getReviewIntervalDays() * 2); // Double the interval
        }
        node.setLastReviewDate(LocalDate.now());
    }

    public void markAsForgot(KnowledgeNode node) {
        node.setReviewIntervalDays(INITIAL_INTERVAL_FORGOT); // Reset to today
        node.setLastReviewDate(LocalDate.now());
    }

    // You might add more complex Spaced Repetition algorithms here later (e.g., SM-2)
}
