package com.example.places.repo;

import com.example.places.model.Place;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Тести репозиторію на H2 зі схемою від Liquibase (без демо-датасету: context=test).
 */
@DataJpaTest
@TestPropertySource(properties = "spring.liquibase.contexts=test")
class PlaceRepositoryTest {

    @Autowired
    private PlaceRepository repo;

    @BeforeEach
    void setUp() {
        repo.save(place("Площа Ринок", "меморіал", 49.8419, 24.0315));
        repo.save(place("Світ Кави", "кафе", 49.8422, 24.0318));
        repo.save(place("Кафе Друзі", "кафе", 49.8380, 24.0290));
        repo.save(place("Майдан Незалежності", "меморіал", 50.4501, 30.5234)); // Київ
        repo.save(new Place("Без координат", "невідома адреса", "кафе"));
    }

    @Test
    void savesAndGeneratesId() {
        Place saved = repo.save(place("Нове", "кафе", 1, 2));
        assertThat(saved.getId()).isNotNull();
        assertThat(repo.findById(saved.getId())).get().extracting(Place::getName).isEqualTo("Нове");
    }

    @Test
    void findsByCategoryWithPagination() {
        Page<Place> page = repo.findByCategory("кафе", PageRequest.of(0, 2, Sort.by("name")));

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getTotalPages()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Place::getName).containsExactly("Без координат", "Кафе Друзі");
    }

    @Test
    void searchesByNameIgnoringCase() {
        assertThat(repo.findByNameContainingIgnoreCase("КАВ")).extracting(Place::getName)
                .containsExactly("Світ Кави");
    }

    @Test
    void boundingBoxQueryReturnsOnlyNearbyCandidates() {
        List<Place> lviv = repo.findByLatBetweenAndLonBetween(49.80, 49.90, 23.95, 24.10);
        assertThat(lviv).extracting(Place::getName)
                .containsExactlyInAnyOrder("Площа Ринок", "Світ Кави", "Кафе Друзі");

        List<Place> lvivCafes = repo.findByCategoryAndLatBetweenAndLonBetween("кафе", 49.80, 49.90, 23.95, 24.10);
        assertThat(lvivCafes).extracting(Place::getName).containsExactlyInAnyOrder("Світ Кави", "Кафе Друзі");
    }

    @Test
    void findsPlacesWithAndWithoutCoordinates() {
        assertThat(repo.findByLatIsNotNullAndLonIsNotNull()).hasSize(4);
        assertThat(repo.findByLatIsNullOrLonIsNull()).extracting(Place::getName).containsExactly("Без координат");
    }

    private static Place place(String name, String category, double lat, double lon) {
        Place p = new Place(name, "адреса " + name, category);
        p.setCoordinates(lat, lon);
        return p;
    }
}
