package com.example.places.controller;

import com.example.places.geo.Coordinates;
import com.example.places.geo.GeocodingClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Наскрізні тести REST API на H2 з демо-датасетом (context=dev) і МОКОМ гео-клієнта:
 * у мережу (Nominatim) тести не ходять.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class PlaceApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private GeocodingClient client;

    @Test
    void createGeocodesAddressAndCachesRepeatedLookups() throws Exception {
        when(client.geocode("Львів, вул. Тестова, 1")).thenReturn(Optional.of(new Coordinates(49.80, 24.00)));
        String body = "{\"name\":\"Тест\",\"address\":\"Львів, вул. Тестова, 1\",\"category\":\"кафе\"}";

        mvc.perform(post("/places").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lat").value(49.80))
                .andExpect(jsonPath("$.lon").value(24.00));
        mvc.perform(post("/places").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        // та сама адреса вдруге в зовнішній API НЕ пішла — спрацював кеш
        verify(client, times(1)).geocode("Львів, вул. Тестова, 1");
    }

    @Test
    void apiFailureDoesNotCause500() throws Exception {
        when(client.geocode(anyString())).thenThrow(new RuntimeException("Nominatim down"));

        mvc.perform(post("/places").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Х\",\"address\":\"будь-що\",\"category\":\"кафе\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lat").value(nullValue()));

        mvc.perform(post("/places/1/geocode")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void validationErrorsReturn400() throws Exception {
        mvc.perform(post("/places").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"address\":\"Львів\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").exists());

        mvc.perform(get("/places/nearby").param("lat", "100").param("lon", "24"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/places/nearby").param("lat", "abc").param("lon", "24"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nearbyReturnsSortedByDistance() throws Exception {
        mvc.perform(get("/places/nearby").param("lat", "49.8419").param("lon", "24.0315").param("radiusKm", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].place.name").value("Площа Ринок"))
                .andExpect(jsonPath("$[0].distanceKm").value(closeTo(0.0, 0.01)));

        mvc.perform(get("/places/nearby").param("lat", "49.8419").param("lon", "24.0315")
                        .param("radiusKm", "3").param("category", "кафе"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].place.category").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is("кафе"))));
    }

    @Test
    void categoryPaginationSearchGetAndDelete() throws Exception {
        mvc.perform(get("/places").param("category", "меморіал").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.size").value(2));

        mvc.perform(get("/places/search").param("name", "кав"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Кав'ярня Світ Кави"));

        mvc.perform(get("/places/1")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
        mvc.perform(delete("/places/1")).andExpect(status().isNoContent());
        mvc.perform(get("/places/1")).andExpect(status().isNotFound());
        mvc.perform(delete("/places/1")).andExpect(status().isNotFound());
    }

    @Test
    void reverseAndGeoJson() throws Exception {
        when(client.reverse(49.8419, 24.0315)).thenReturn(Optional.of("площа Ринок, Львів"));

        mvc.perform(get("/places/reverse").param("lat", "49.8419").param("lon", "24.0315"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.address").value("площа Ринок, Львів"));

        mvc.perform(get("/places/geojson"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("FeatureCollection"))
                .andExpect(jsonPath("$.features[0].geometry.type").value("Point"));
    }
}
