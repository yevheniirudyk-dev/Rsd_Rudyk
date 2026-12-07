package com.ua.bookstore.repository;

import com.ua.bookstore.domain.Publisher;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory сховище видавництв — лише під профілем {@code inmemory} (як і для книг). */
@Repository
@Profile("inmemory")
public class InMemoryPublisherRepository implements PublisherRepository {

    private final Map<Long, Publisher> storage = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public Optional<Publisher> findById(Long id) {
        return Optional.ofNullable(storage.get(id));
    }

    @Override
    public Publisher save(Publisher publisher) {
        if (publisher.getId() == null) {
            publisher.setId(sequence.incrementAndGet());
        }
        storage.put(publisher.getId(), publisher);
        return publisher;
    }

    @Override
    public void deleteAll() {
        storage.clear();
        sequence.set(0);
    }
}
