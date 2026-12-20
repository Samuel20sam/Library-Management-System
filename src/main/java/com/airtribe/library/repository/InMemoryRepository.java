package com.airtribe.library.repository;

import com.airtribe.library.model.Identifiable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * A {@link Repository} backed by a {@link LinkedHashMap}: lookups by ID are O(1) and listing
 * keeps insertion order, which is also ID order because IDs are sequential. One generic class
 * serves books, copies, patrons, loans and the rest. Nothing is written to disk.
 */
public class InMemoryRepository<T extends Identifiable> implements Repository<T> {

    private final Map<String, T> items = new LinkedHashMap<>();

    @Override
    public T save(T entity) {
        Objects.requireNonNull(entity, "entity");
        items.put(key(entity.getId()), entity);
        return entity;
    }

    @Override
    public Optional<T> findById(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(items.get(key(id)));
    }

    @Override
    public List<T> findAll() {
        return List.copyOf(items.values());
    }

    @Override
    public List<T> findAll(Predicate<? super T> filter) {
        return items.values().stream().filter(filter).toList();
    }

    @Override
    public boolean existsById(String id) {
        return id != null && items.containsKey(key(id));
    }

    @Override
    public boolean deleteById(String id) {
        return id != null && items.remove(key(id)) != null;
    }

    @Override
    public int count() {
        return items.size();
    }

    private static String key(String id) {
        return Objects.requireNonNull(id, "id").trim().toUpperCase(Locale.ROOT);
    }
}
