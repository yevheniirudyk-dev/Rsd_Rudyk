package com.example._pz12.sheets;

import com.example._pz12.config.AttendanceProperties;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.SheetsScopes;
import com.google.api.services.sheets.v4.model.ValueRange;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.util.List;

/**
 * Читання Google Sheet через Sheets API v4 від імені сервіс-акаунта.
 *
 * <p>Таблицю треба пошарити на email сервіс-акаунта (поле {@code client_email} у JSON-ключі)
 * з правом Viewer. Scope — лише читання ({@code spreadsheets.readonly}).
 *
 * <p>Клієнт створюється ліниво при першому зверненні: застосунок і тести стартують
 * навіть без ключа, а помилка (немає файлу / немає доступу) з'явиться лише під час читання.
 */
@Component
public class GoogleSheetsReader implements SheetsReader {

    private static final Logger log = LoggerFactory.getLogger(GoogleSheetsReader.class);

    private final AttendanceProperties.Sheet props;
    private final ResourceLoader resourceLoader;
    private volatile Sheets sheets;

    public GoogleSheetsReader(AttendanceProperties properties, ResourceLoader resourceLoader) {
        this.props = properties.sheet();
        this.resourceLoader = resourceLoader;
    }

    @Override
    public List<List<Object>> readValues() {
        try {
            ValueRange response = client().spreadsheets().values()
                    .get(props.spreadsheetId(), props.range())
                    .execute();
            List<List<Object>> values = response.getValues();
            log.info("Прочитано рядків із Google Sheets: {}", values == null ? 0 : values.size());
            return values == null ? List.of() : values; // порожня таблиця → API повертає null
        } catch (IOException e) {
            throw new SheetsReadException("Не вдалося прочитати таблицю " + props.spreadsheetId()
                    + " (" + props.range() + "): " + e.getMessage(), e);
        }
    }

    private Sheets client() {
        Sheets local = sheets;
        if (local == null) {
            synchronized (this) {
                if (sheets == null) {
                    sheets = buildClient();
                }
                local = sheets;
            }
        }
        return local;
    }

    private Sheets buildClient() {
        Resource key = resourceLoader.getResource(props.credentialsPath());
        if (!key.exists()) {
            throw new SheetsReadException("Не знайдено ключ сервіс-акаунта: " + props.credentialsPath()
                    + ". Поклади google-credentials.json у src/main/resources (він у .gitignore)"
                    + " або задай GOOGLE_CREDENTIALS_PATH=file:/шлях/до/ключа.json", null);
        }
        try (InputStream in = key.getInputStream()) {
            GoogleCredentials credentials = ServiceAccountCredentials.fromStream(in)
                    .createScoped(List.of(SheetsScopes.SPREADSHEETS_READONLY));
            return new Sheets.Builder(
                    GoogleNetHttpTransport.newTrustedTransport(),
                    GsonFactory.getDefaultInstance(),
                    new HttpCredentialsAdapter(credentials))
                    .setApplicationName(props.applicationName())
                    .build();
        } catch (IOException | GeneralSecurityException e) {
            throw new SheetsReadException("Не вдалося ініціалізувати Google Sheets клієнт: " + e.getMessage(), e);
        }
    }
}
