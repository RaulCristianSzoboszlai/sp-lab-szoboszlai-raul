package com.shotboard.persistence;

import com.shotboard.models.Movie;
import com.shotboard.models.Scene;
import com.shotboard.persistence.mongo.DocumentMapper;
import com.shotboard.persistence.mongo.MongoMoviesRepository;
import com.shotboard.persistence.mongo.MongoScenesRepository;
import com.shotboard.persistence.mongo.MongoShotsRepository;
import com.shotboard.persistence.mongo.MovieDocument;
import com.shotboard.persistence.mongo.SceneDocument;
import com.shotboard.persistence.mongo.SequenceGenerator;
import com.shotboard.persistence.mongo.StoryboardAssembler;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Adapter pattern - Adapter participant: adapts the Spring Data MongoDB {@link MongoMoviesRepository}
 * to our {@link CrudRepository} interface.
 * <p>
 * The movies it returns come with their scenes and shots ({@link StoryboardAssembler}). It also does what the
 * JPA cascade used to do: saving a new movie saves its new scenes and shots (used by the demo data seeder),
 * and deleting a movie deletes its scenes and their shots.
 */
@Component
public class MoviesRepositoryAdapter implements CrudRepository<Movie, Long> {

    private final MongoMoviesRepository moviesRepository;
    private final MongoScenesRepository scenesRepository;
    private final MongoShotsRepository shotsRepository;
    private final SequenceGenerator sequenceGenerator;
    private final StoryboardAssembler assembler;
    private final ScenesRepositoryAdapter scenesAdapter;

    public MoviesRepositoryAdapter(MongoMoviesRepository moviesRepository, MongoScenesRepository scenesRepository,
                                   MongoShotsRepository shotsRepository, SequenceGenerator sequenceGenerator,
                                   StoryboardAssembler assembler, ScenesRepositoryAdapter scenesAdapter) {
        this.moviesRepository = moviesRepository;
        this.scenesRepository = scenesRepository;
        this.shotsRepository = shotsRepository;
        this.sequenceGenerator = sequenceGenerator;
        this.assembler = assembler;
        this.scenesAdapter = scenesAdapter;
    }

    @Override
    public List<Movie> findAll() {
        return assembler.loadAllMovies();
    }

    @Override
    public Optional<Movie> findById(Long id) {
        return assembler.loadMovie(id);
    }

    /**
     * Inserts a new movie (it gets the next id) or replaces the document of an existing one, then inserts the
     * scenes (and their shots) that are not saved yet. Scenes already saved are left as they are.
     */
    @Override
    public Movie save(Movie movie) {
        if (movie.getId() == null) {
            movie.setId(sequenceGenerator.next(MovieDocument.COLLECTION));
            moviesRepository.insert(DocumentMapper.toDocument(movie));
        } else {
            moviesRepository.save(DocumentMapper.toDocument(movie));
        }
        for (Scene scene : movie.getScenes()) {
            if (scene.getId() == null) {
                scenesAdapter.save(scene);
            }
        }
        return movie;
    }

    @Override
    public boolean existsById(Long id) {
        return moviesRepository.existsById(id);
    }

    /**
     * Deletes the movie, then the shots of its scenes, then the scenes. MongoDB has no foreign keys, so the
     * cascade is done here; the parent goes first, so a failure half-way leaves only unreachable documents.
     */
    @Override
    public void deleteById(Long id) {
        List<Long> sceneIds = scenesRepository.findByMovieId(id).stream().map(SceneDocument::getId).toList();
        moviesRepository.deleteById(id);
        if (!sceneIds.isEmpty()) {
            shotsRepository.deleteBySceneIdIn(sceneIds);
        }
        scenesRepository.deleteByMovieId(id);
    }
}
