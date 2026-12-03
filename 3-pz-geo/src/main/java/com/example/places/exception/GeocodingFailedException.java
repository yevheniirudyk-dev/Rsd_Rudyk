package com.example.places.exception;

/**
 * Не вдалося отримати координати/адресу із зовнішнього гео-API
 * (адресу не знайдено або Nominatim недоступний) → 422, а не 500.
 */
public class GeocodingFailedException extends RuntimeException {

    public GeocodingFailedException(String message) {
        super(message);
    }
}
