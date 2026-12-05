package com.shotboard.commands;

import com.shotboard.dto.TreeNode;
import com.shotboard.models.Movie;
import com.shotboard.visitor.TreeBuilderVisitor;

/**
 * Command pattern - ConcreteCommand participant: returns the full Movie -> Scene -> Shot tree of a movie.
 * The tree is built by a {@link TreeBuilderVisitor} accepted by the movie (Composite + Visitor).
 */
public class GetMovieTreeCommand implements Command<TreeNode> {

    private final CommandContext context;
    private final Long movieId;

    public GetMovieTreeCommand(CommandContext context, Long movieId) {
        this.context = context;
        this.movieId = movieId;
    }

    @Override
    public TreeNode execute() {
        Movie movie = context.requireMovie(movieId);
        TreeBuilderVisitor visitor = new TreeBuilderVisitor();
        movie.accept(visitor);
        return visitor.getTree();
    }
}
