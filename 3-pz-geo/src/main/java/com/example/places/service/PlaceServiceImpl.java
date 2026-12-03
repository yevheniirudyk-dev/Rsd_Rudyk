package com.example.places.service;

import com.example.places.dto.CreatePlaceRequest;
import com.example.places.dto.NearbyDto;
import com.example.places.dto.PlaceDto;
import com.example.places.exception.GeocodingFailedException;
import com.example.places.exception.PlaceNotFoundException;
import com.example.places.geo.BoundingBox;
import com.example.places.geo.Coordinates;
import com.example.places.geo.GeoDistance;
import com.example.places.geo.GeocodingService;
import com.example.places.model.Place;
import com.example.places.repo.PlaceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Реалізація бізнес-логіки місць.
 *
 * <p>Haversine рахується тут (а не в контролері), а БД попередньо відсікає далекі місця
 * за bounding box — тож для пошуку поблизу не тягнемо всю таблицю в пам'ять.
 */
@Service
public class PlaceServiceImpl implements PlaceService {

    private static final Logger log = LoggerFactory.getLogger(PlaceServiceImpl.class);

    private final PlaceRepository repo;
    private final GeocodingService geocoding;

    public PlaceServiceImpl(PlaceRepository repo, GeocodingService geocoding) {
        this.repo = repo;
        this.geocoding = geocoding;
    }

    @Override
    @Transactional
    public PlaceDto create(CreatePlaceRequest req) {
        Place p = new Place(req.name().trim(), req.address().trim(), normalizeCategory(req.category()));
        Optional<Coordinates> coords = geocoding.geocode(p.getAddress());
        coords.ifPresentOrElse(
                c -> p.setCoordinates(c.lat(), c.lon()),
                () -> log.info("Місце '{}' збережено без координат — догеокодуємо пізніше", p.getName()));
        return PlaceDto.of(repo.save(p));
    }

    @Override
    @Transactional(readOnly = true)
    public PlaceDto get(Long id) {
        return PlaceDto.of(find(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PlaceDto> list(Pageable pageable) {
        return repo.findAll(pageable).map(PlaceDto::of);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PlaceDto> byCategory(String category, Pageable pageable) {
        return repo.findByCategory(normalizeCategory(category), pageable).map(PlaceDto::of);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlaceDto> searchByName(String part) {
        return repo.findByNameContainingIgnoreCase(part.trim()).stream().map(PlaceDto::of).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<NearbyDto> nearby(double lat, double lon, double radiusKm) {
        return nearby(lat, lon, radiusKm, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NearbyDto> nearby(double lat, double lon, double radiusKm, String category) {
        BoundingBox box = BoundingBox.around(lat, lon, radiusKm);
        String cat = normalizeCategory(category);
        List<Place> candidates = cat == null
                ? repo.findByLatBetweenAndLonBetween(box.minLat(), box.maxLat(), box.minLon(), box.maxLon())
                : repo.findByCategoryAndLatBetweenAndLonBetween(cat,
                        box.minLat(), box.maxLat(), box.minLon(), box.maxLon());

        return candidates.stream()
                .map(p -> new NearbyDto(PlaceDto.of(p), GeoDistance.km(lat, lon, p.getLat(), p.getLon())))
                .filter(n -> n.distanceKm() <= radiusKm)
                .sorted(Comparator.comparingDouble(NearbyDto::distanceKm))
                .toList();
    }

    @Override
    @Transactional
    public PlaceDto regeocode(Long id) {
        Place p = find(id);
        Coordinates c = geocoding.geocode(p.getAddress())
                .orElseThrow(() -> new GeocodingFailedException(
                        "Не вдалося визначити координати для адреси '" + p.getAddress()
                                + "' (адресу не знайдено або гео-сервіс недоступний)"));
        p.setCoordinates(c.lat(), c.lon());
        return PlaceDto.of(p);
    }

    @Override
    @Transactional
    public int regeocodeMissing() {
        int updated = 0;
        for (Place p : repo.findByLatIsNullOrLonIsNull()) {
            Optional<Coordinates> c = geocoding.geocode(p.getAddress());
            if (c.isPresent()) {
                p.setCoordinates(c.get().lat(), c.get().lon());
                updated++;
            }
        }
        return updated;
    }

    @Override
    public String reverse(double lat, double lon) {
        return geocoding.reverse(lat, lon)
                .orElseThrow(() -> new GeocodingFailedException(
                        "Не вдалося визначити адресу для (" + lat + ", " + lon + ")"));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> geoJson() {
        List<Map<String, Object>> features = repo.findByLatIsNotNullAndLonIsNotNull().stream()
                .map(p -> {
                    Map<String, Object> props = new LinkedHashMap<>();
                    props.put("id", p.getId());
                    props.put("name", p.getName());
                    props.put("address", p.getAddress());
                    props.put("category", p.getCategory());
                    Map<String, Object> f = new LinkedHashMap<>();
                    f.put("type", "Feature");
                    // GeoJSON: порядок координат — [довгота, широта]!
                    f.put("geometry", Map.of("type", "Point", "coordinates", List.of(p.getLon(), p.getLat())));
                    f.put("properties", props);
                    return f;
                })
                .toList();
        Map<String, Object> fc = new LinkedHashMap<>();
        fc.put("type", "FeatureCollection");
        fc.put("features", features);
        return fc;
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repo.existsById(id)) {
            throw new PlaceNotFoundException(id);
        }
        repo.deleteById(id);
    }

    private Place find(Long id) {
        return repo.findById(id).orElseThrow(() -> new PlaceNotFoundException(id));
    }

    /** Категорії зберігаємо в нижньому регістрі без зайвих пробілів; порожня → null. */
    private static String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        return category.trim().toLowerCase();
    }
}
