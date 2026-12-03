package com.example.places.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Запит на створення місця. Координати НЕ передаються —
 * їх сервіс підтягне з Nominatim за адресою.
 */
public record CreatePlaceRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String address,
        @Size(max = 50) String category) {
}
