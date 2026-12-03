package com.example.places.service;

import com.example.places.dto.CreatePlaceRequest;
import com.example.places.dto.NearbyDto;
import com.example.places.dto.PlaceDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;

/**
 * Бізнес-логіка місць.
 */
public interface PlaceService {

    /** Створити місце: зберегти + підтягнути координати за адресою через гео-сервіс. */
    PlaceDto create(CreatePlaceRequest req);

    /** Одне місце за id; PlaceNotFoundException, якщо немає. */
    PlaceDto get(Long id);

    /** Усі місця з пагінацією. */
    Page<PlaceDto> list(Pageable pageable);

    /** Місця однієї категорії з пагінацією. */
    Page<PlaceDto> byCategory(String category, Pageable pageable);

    /** Пошук за частиною назви (регістронезалежний). */
    List<PlaceDto> searchByName(String part);

    /** Місця в радіусі radiusKm від (lat,lon), відсортовані за відстанню (Haversine). */
    List<NearbyDto> nearby(double lat, double lon, double radiusKm);

    /** Те саме, але лише вказаної категорії (category == null → усі). */
    List<NearbyDto> nearby(double lat, double lon, double radiusKm, String category);

    /** Повторити геокодування місця без координат. GeocodingFailedException, якщо знову не вдалося. */
    PlaceDto regeocode(Long id);

    /** Догеокодувати всі місця без координат; повертає кількість успішно оновлених. */
    int regeocodeMissing();

    /** Координати → адреса (reverse-геокодування). */
    String reverse(double lat, double lon);

    /** Усі місця з координатами як GeoJSON FeatureCollection (для Leaflet). */
    Map<String, Object> geoJson();

    /** Видалити місце; кинути PlaceNotFoundException, якщо не існує. */
    void delete(Long id);
}
