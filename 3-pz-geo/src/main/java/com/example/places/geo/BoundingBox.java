package com.example.places.geo;

/**
 * Прямокутник (у градусах), що гарантовано містить коло радіусом {@code radiusKm} навколо точки.
 * Потрібен, щоб у БД відібрати лише кандидатів, а не тягнути всю таблицю.
 *
 * <p>1° широти ≈ 111.2 км завжди; 1° довготи ≈ 111.2·cos(lat) км (меридіани сходяться до полюсів).
 */
public record BoundingBox(double minLat, double maxLat, double minLon, double maxLon) {

    private static final double KM_PER_DEGREE = 111.195; // 2πR/360, R = 6371 км

    public static BoundingBox around(double lat, double lon, double radiusKm) {
        double dLat = radiusKm / KM_PER_DEGREE;
        double cos = Math.cos(Math.toRadians(lat));
        // біля полюса cos→0: тоді беремо всю довготу
        double dLon = cos < 1e-6 ? 180 : Math.min(180, radiusKm / (KM_PER_DEGREE * cos));
        return new BoundingBox(
                Math.max(-90, lat - dLat), Math.min(90, lat + dLat),
                Math.max(-180, lon - dLon), Math.min(180, lon + dLon));
    }
}
