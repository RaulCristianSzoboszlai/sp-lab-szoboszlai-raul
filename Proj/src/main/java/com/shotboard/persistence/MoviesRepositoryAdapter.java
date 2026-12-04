package com.shotboard.persistence;

import com.shotboard.models.Movie;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Adapter pattern - Adapter participant: adapts the Spring Data JPA {@link MoviesRepository}
 * to our {@link CrudRepository} interface.
 */
@Component
public class MoviesRepositoryAdapter implements CrudRepository<Movie, Long> {

    private final MoviesRepository moviesRepository;

    public MoviesRepositoryAdapter(MoviesRepository moviesRepository) {
        this.moviesRepository = moviesRepository;
    }

    @Override
    public List<Movie> findAll() {
        return moviesRepository.findAll();
    }

    @Override
    public Optional<Movie> findById(Long id) {
        return moviesRepository.findById(id);
    }

    @Override
    public Movie save(Movie movie) {
        return moviesRepository.save(movie);
    }

    @Override
    public boolean existsById(Long id) {
        return moviesRepository.existsById(id);
    }

    @Override
    public void deleteById(Long id) {
        moviesRepository.deleteById(id);
    }
}
