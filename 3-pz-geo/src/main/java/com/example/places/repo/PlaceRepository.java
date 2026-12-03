package com.example.places.repo;

import com.example.places.model.Place;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Репозиторій місць. Spring Data сам генерує реалізацію derived-queries.
 */
public interface PlaceRepository extends JpaRepository<Place, Long> {

    /** Місця однієї категорії з пагінацією. */
    Page<Place> findByCategory(String category, Pageable pageable);

    /** Пошук за частиною назви (регістронезалежний). */
    List<Place> findByNameContainingIgnoreCase(String part);

    /** Усі місця з координатами (для GeoJSON-експорту на карту). */
    List<Place> findByLatIsNotNullAndLonIsNotNull();

    /** Місця, які ще не мають координат (геокодування не вдалося — догеокодуємо пізніше). */
    List<Place> findByLatIsNullOrLonIsNull();

    /**
     * Попередній фільтр для пошуку поблизу: «квадрат» (bounding box) навколо точки.
     * Індекс/WHERE у БД відсікає далекі місця, тож у пам'ять не тягнеться вся таблиця;
     * точну відстань (Haversine) рахує вже сервіс лише для кандидатів.
     */
    List<Place> findByLatBetweenAndLonBetween(double minLat, double maxLat, double minLon, double maxLon);

    /** Те саме + фільтр за категорією («кафе в радіусі 3 км»). */
    List<Place> findByCategoryAndLatBetweenAndLonBetween(String category,
                                                         double minLat, double maxLat,
                                                         double minLon, double maxLon);
}
