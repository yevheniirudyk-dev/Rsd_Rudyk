package com.ua.bookstore.repository.jpa;

import com.ua.bookstore.domain.Publisher;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA репозиторій видавництв (заняття 2.5). */
public interface PublisherJpaRepository extends JpaRepository<Publisher, Long> {
}
