package com.shotboard.commands;

import com.shotboard.dto.MovieSummary;
import com.shotboard.models.Movie;
import com.shotboard.visitor.SummaryVisitor;

/**
 * Command pattern - ConcreteCommand participant: computes the production summary of a movie.
 * A {@link SummaryVisitor} walks the movie tree (Composite + Visitor) and groups the shots with the
 * grouping strategies injected in the {@link CommandContext} (Strategy).
 */
public class GetMovieSummaryCommand implements Command<MovieSummary> {

    private final CommandContext context;
    private final Long movieId;

    public GetMovieSummaryCommand(CommandContext context, Long movieId) {
        this.context = context;
        this.movieId = movieId;
    }

    @Override
    public MovieSummary execute() {
        Movie movie = context.requireMovie(movieId);
        SummaryVisitor visitor = new SummaryVisitor(context.getGroupingStrategies());
        movie.accept(visitor);
        return visitor.getSummary();
    }
}
