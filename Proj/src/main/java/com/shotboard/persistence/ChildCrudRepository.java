package com.shotboard.persistence;

import java.util.List;

/**
 * Adapter pattern - Target participant for the elements that belong to a parent in the tree
 * (scenes of a movie, shots of a scene): the usual CRUD operations plus listing the children of a parent.
 */
public interface ChildCrudRepository<T, ID> extends CrudRepository<T, ID> {

    /**
     * All the children of the given parent, ordered by their number.
     */
    List<T> findAllByParentId(ID parentId);
}
