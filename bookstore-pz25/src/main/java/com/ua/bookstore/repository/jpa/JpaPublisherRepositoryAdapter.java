package com.ua.bookstore.repository.jpa;

import com.ua.bookstore.domain.Publisher;
import com.ua.bookstore.repository.PublisherRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Адаптер доменного {@link PublisherRepository} поверх Spring Data JPA (заняття 2.5).
 * Той самий патерн, що й {@link JpaBookRepositoryAdapter}: сервіс знає лише інтерфейс (DIP).
 */
@Repository
@Primary
@Profile("!inmemory")
public class JpaPublisherRepositoryAdapter implements PublisherRepository {

    private final PublisherJpaRepository jpa;

    public JpaPublisherRepositoryAdapter(PublisherJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Publisher> findById(Long id) {
        return jpa.findById(id);
    }

    @Override
    public Publisher save(Publisher publisher) {
        return jpa.save(publisher);
    }

    @Override
    public void deleteAll() {
        jpa.deleteAllInBatch();
    }
}
