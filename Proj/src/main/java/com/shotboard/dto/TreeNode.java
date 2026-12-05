package com.shotboard.dto;

import java.util.List;
import java.util.Map;

/**
 * One node of the JSON tree served by {@code GET /api/movies/{id}/tree}.
 *
 * @param type     "movie", "scene" or "shot"
 * @param id       id of the entity
 * @param label    display label, e.g. "Shot 1.2: Close-up on character's face"
 * @param details  the fields of the entity (insertion ordered)
 * @param children child nodes in story order; empty for a shot
 */
public record TreeNode(String type, Long id, String label, Map<String, Object> details, List<TreeNode> children) {
}
