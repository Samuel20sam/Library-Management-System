package com.airtribe.library.repository;

import com.airtribe.library.exception.NotFoundException;
import com.airtribe.library.model.Identifiable;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Storage for one kind of entity. The services depend on this interface, never on a concrete
 * store (Dependency Inversion), so {@link InMemoryRepository} could be swapped for a database
 * version without touching them. IDs are matched without regard to case: {@code p-001} finds
 * {@code P-001}.
 */
public interface Repository<T extends Identifiable> {

    /** Adds the entity, or replaces the one with the same ID. */
    T save(T entity);

    Optional<T> findById(String id);

    /** All entities, in the order they were first saved. */
    List<T> findAll();

    List<T> findAll(Predicate<? super T> filter);

    boolean existsById(String id);

    boolean deleteById(String id);

    int count();

    /** Like {@link #findById}, but a missing ID is a {@link NotFoundException} naming the entity. */
    default T getRequired(String id, String entityName) {
        return findById(id).orElseThrow(() -> new NotFoundException(entityName, id == null ? "(none)" : id.trim()));
    }
}
