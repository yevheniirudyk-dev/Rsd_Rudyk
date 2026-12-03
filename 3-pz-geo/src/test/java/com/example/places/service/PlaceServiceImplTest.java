package com.example.places.service;

import com.example.places.dto.CreatePlaceRequest;
import com.example.places.dto.NearbyDto;
import com.example.places.dto.PlaceDto;
import com.example.places.exception.GeocodingFailedException;
import com.example.places.exception.PlaceNotFoundException;
import com.example.places.geo.Coordinates;
import com.example.places.geo.GeocodingService;
import com.example.places.model.Place;
import com.example.places.repo.PlaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Юніт-тести сервісу з МОКАМИ репозиторію та гео-сервісу (без БД і мережі).
 */
class PlaceServiceImplTest {

    private PlaceRepository repo;
    private GeocodingService geocoding;
    private PlaceServiceImpl service;

    @BeforeEach
    void setUp() {
        repo = mock(PlaceRepository.class);
        geocoding = mock(GeocodingService.class);
        service = new PlaceServiceImpl(repo, geocoding);
        when(repo.save(any(Place.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void createFillsCoordinatesFromGeocoder() {
        when(geocoding.geocode("Львів, площа Ринок")).thenReturn(Optional.of(new Coordinates(49.84, 24.03)));

        PlaceDto dto = service.create(new CreatePlaceRequest(" Ринок ", "Львів, площа Ринок", " Меморіал "));

        assertThat(dto.name()).isEqualTo("Ринок");
        assertThat(dto.category()).isEqualTo("меморіал");
        assertThat(dto.lat()).isEqualTo(49.84);
        assertThat(dto.lon()).isEqualTo(24.03);
    }

    @Test
    void createSavesWithoutCoordinatesWhenGeocoderFails() {
        when(geocoding.geocode(any())).thenReturn(Optional.empty());

        PlaceDto dto = service.create(new CreatePlaceRequest("Х", "неіснуюча адреса", null));

        assertThat(dto.lat()).isNull();
        assertThat(dto.lon()).isNull();
        verify(repo).save(any(Place.class));
    }

    @Test
    void nearbyFiltersByRadiusAndSortsByDistance() {
        Place rynok = place("Площа Ринок", 49.8419, 24.0315);       // 0 км
        Place opera = place("Оперний театр", 49.8440, 24.0263);     // ~0.43 км
        Place zamok = place("Високий Замок", 49.8486, 24.0393);     // ~0.95 км
        Place far = place("За межами кола", 49.8419, 24.0730);      // ~3 км, але в «квадраті»
        when(repo.findByLatBetweenAndLonBetween(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(List.of(far, zamok, rynok, opera));

        List<NearbyDto> result = service.nearby(49.8419, 24.0315, 1.5);

        assertThat(result).extracting(n -> n.place().name())
                .containsExactly("Площа Ринок", "Оперний театр", "Високий Замок");
        assertThat(result.get(0).distanceKm()).isLessThan(0.01);
        assertThat(result.get(1).distanceKm()).isBetween(0.3, 0.6);
    }

    @Test
    void nearbyWithCategoryUsesCategoryQuery() {
        when(repo.findByCategoryAndLatBetweenAndLonBetween(eq("кафе"), anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(List.of(place("Світ Кави", 49.8422, 24.0318)));

        List<NearbyDto> result = service.nearby(49.8419, 24.0315, 1, "Кафе");

        assertThat(result).hasSize(1);
        verify(repo, never()).findByLatBetweenAndLonBetween(anyDouble(), anyDouble(), anyDouble(), anyDouble());
    }

    @Test
    void deleteThrowsWhenMissing() {
        when(repo.existsById(42L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(42L)).isInstanceOf(PlaceNotFoundException.class);
        verify(repo, never()).deleteById(any());
    }

    @Test
    void regeocodeUpdatesCoordinatesOrFails() {
        Place p = new Place("Х", "Львів", "кафе");
        when(repo.findById(1L)).thenReturn(Optional.of(p));

        when(geocoding.geocode("Львів")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.regeocode(1L)).isInstanceOf(GeocodingFailedException.class);

        when(geocoding.geocode("Львів")).thenReturn(Optional.of(new Coordinates(49.8, 24.0)));
        assertThat(service.regeocode(1L).lat()).isEqualTo(49.8);
    }

    @Test
    void regeocodeMissingCountsOnlySuccessful() {
        Place a = new Place("A", "адреса A", null);
        Place b = new Place("B", "адреса B", null);
        when(repo.findByLatIsNullOrLonIsNull()).thenReturn(List.of(a, b));
        when(geocoding.geocode("адреса A")).thenReturn(Optional.of(new Coordinates(1, 2)));
        when(geocoding.geocode("адреса B")).thenReturn(Optional.empty());

        assertThat(service.regeocodeMissing()).isEqualTo(1);
        assertThat(a.hasCoordinates()).isTrue();
        assertThat(b.hasCoordinates()).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void geoJsonUsesLonLatOrder() {
        when(repo.findByLatIsNotNullAndLonIsNotNull()).thenReturn(List.of(place("Ринок", 49.84, 24.03)));

        Map<String, Object> fc = service.geoJson();

        assertThat(fc.get("type")).isEqualTo("FeatureCollection");
        Map<String, Object> feature = ((List<Map<String, Object>>) fc.get("features")).get(0);
        Map<String, Object> geometry = (Map<String, Object>) feature.get("geometry");
        assertThat(geometry.get("coordinates")).isEqualTo(List.of(24.03, 49.84));
    }

    private static Place place(String name, double lat, double lon) {
        Place p = new Place(name, "адреса " + name, "кафе");
        p.setCoordinates(lat, lon);
        return p;
    }
}
