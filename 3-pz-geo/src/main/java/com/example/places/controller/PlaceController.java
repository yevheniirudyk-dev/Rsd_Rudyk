package com.example.places.controller;

import com.example.places.dto.CreatePlaceRequest;
import com.example.places.dto.NearbyDto;
import com.example.places.dto.PlaceDto;
import com.example.places.service.PlaceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * REST-контролер місць. Лише HTTP: параметри, статуси, валідація.
 * Уся логіка (включно з Haversine) — у {@link PlaceService}.
 */
@Validated
@RestController
@RequestMapping("/places")
public class PlaceController {

    private final PlaceService service;

    public PlaceController(PlaceService service) {
        this.service = service;
    }

    /** POST /places — координати підтягнуться з Nominatim автоматично. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlaceDto create(@Valid @RequestBody CreatePlaceRequest req) {
        return service.create(req);
    }

    /** GET /places?category=кафе&page=0&size=20 (category необов'язкова). */
    @GetMapping
    public Page<PlaceDto> list(@RequestParam(required = false) String category,
                               @RequestParam(defaultValue = "0") @Min(0) int page,
                               @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("name"));
        return (category == null || category.isBlank())
                ? service.list(pageable)
                : service.byCategory(category, pageable);
    }

    /** GET /places/{id} */
    @GetMapping("/{id}")
    public PlaceDto get(@PathVariable Long id) {
        return service.get(id);
    }

    /** GET /places/search?name=part */
    @GetMapping("/search")
    public List<PlaceDto> search(@RequestParam @NotBlank String name) {
        return service.searchByName(name);
    }

    /** GET /places/nearby?lat=49.84&lon=24.03&radiusKm=5[&category=кафе] */
    @GetMapping("/nearby")
    public List<NearbyDto> nearby(@RequestParam @DecimalMin("-90") @DecimalMax("90") double lat,
                                  @RequestParam @DecimalMin("-180") @DecimalMax("180") double lon,
                                  @RequestParam(defaultValue = "5") @Positive @Max(20000) double radiusKm,
                                  @RequestParam(required = false) String category) {
        return service.nearby(lat, lon, radiusKm, category);
    }

    /** GET /places/reverse?lat=..&lon=.. — координати → адреса (бонус). */
    @GetMapping("/reverse")
    public Map<String, Object> reverse(@RequestParam @DecimalMin("-90") @DecimalMax("90") double lat,
                                       @RequestParam @DecimalMin("-180") @DecimalMax("180") double lon) {
        return Map.of("lat", lat, "lon", lon, "address", service.reverse(lat, lon));
    }

    /** GET /places/geojson — FeatureCollection для Leaflet (бонус). */
    @GetMapping(value = "/geojson", produces = {"application/geo+json", "application/json"})
    public Map<String, Object> geoJson() {
        return service.geoJson();
    }

    /** POST /places/{id}/geocode — повторити геокодування місця, збереженого без координат. */
    @PostMapping("/{id}/geocode")
    public PlaceDto regeocode(@PathVariable Long id) {
        return service.regeocode(id);
    }

    /** POST /places/geocode-missing — догеокодувати всі місця без координат. */
    @PostMapping("/geocode-missing")
    public Map<String, Integer> regeocodeMissing() {
        return Map.of("updated", service.regeocodeMissing());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
