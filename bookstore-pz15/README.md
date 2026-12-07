# Bookstore — Практичне заняття 1.5: тести та обробка помилок

Продовження [ПЗ 1.3](../bookstore-pz13): книгарня на Spring Boot (Java 21, без БД, in-memory)
з повним CRUD сутності **`Book`**. На цьому занятті додано:

- **глобальну обробку помилок** — `GlobalExceptionHandler` (`@RestControllerAdvice`) + `ErrorResponse`;
- **валідацію** вхідного `BookRequest` з повідомленнями українською;
- **модульні тести сервісу** (Mockito) та **інтеграційні тести** контролера (`@WebMvcTest` + `MockMvc` + `jsonPath`)
  і всього застосунку (`@SpringBootTest`).

**Поля `Book`:** `id`, `title`, `author`, `price`, `year`, `genre` (фільтр), `pages`, `coverUrl`, `description`.

## Що змінилось порівняно з 1.3

| Файл | Зміна |
|---|---|
| `web/dto/ErrorResponse` | **новий** — `record(status, error, message, details)`, єдиний формат усіх помилок |
| `web/GlobalExceptionHandler` | **новий** — `@RestControllerAdvice`: 404 (не знайдено), 400 (валідація / некоректний JSON / id не число) |
| `exception/BookNotFoundException` | прибрано `@ResponseStatus` — статус і тіло тепер формує обробник |
| `web/dto/BookRequest` | правила валідації з повідомленнями; `genre` тепер обов'язковий |
| `repository/BookRepository` | додано `deleteAll()` — для автономних `@SpringBootTest`-тестів |

## Формат помилки

```json
{ "status": 404, "error": "Not Found", "message": "Книгу з id=999 не знайдено", "details": [] }
```

```json
{
  "status": 400, "error": "Bad Request", "message": "Помилка валідації вхідних даних",
  "details": ["pages: кількість сторінок має бути додатною", "price: ціна має бути додатною", "title: назва обов'язкова"]
}
```

## Структура тестів

```
src/test/java/com/ua/bookstore
├── BookstoreApplicationTests        – контекст піднімається (1)
├── service/
│   ├── BookServiceImplTest          – UNIT, Mockito: репозиторій і маппер — mock() (10)
│   └── mapper/BookMapperTest        – UNIT мапера domain ↔ DTO (3)
└── web/
    ├── BookControllerTest           – @WebMvcTest + MockMvc + jsonPath, сервіс — @MockBean (13)
    └── BookApiIntegrationTest       – @SpringBootTest, усі шари справжні, без моків (5)
```

Разом **32 тести**, усі зелені:

```bash
./mvnw test
```

> ⚠️ Запускати під **Java 21** (у IntelliJ: File → Project Structure → SDK = 21).
> Mockito не працює під новішими JDK (25+).

## Звіт про покриття

### Покриті сценарії (матриця)

| Сценарій | Тип тесту | Очікуваний результат | Тести |
|---|---|---|---|
| findAll → список | unit + integration | 200, масив | `findAll_withoutGenre_returnsAllCards`, `findAll_whenEmpty_returnsEmptyList`, `list_returns200AndCards`, `getAll_whenEmpty_returnsEmptyList` |
| findAll з фільтром `?genre=` | unit + integration | 200, лише цей жанр (без урахування регістру) | `findAll_withGenre_usesFindByGenre`, `list_withGenre_passesFilterToService`, `getAll_returnsExactlyWhatTestCreated_andFiltersByGenre` |
| findById існуючий | unit + integration | 200, деталі | `findById_existing_returnsDetailDto`, `getOne_returns200WithDetails` |
| findById неіснуючий | unit + integration | 404 + тіло помилки | `findById_missing_throwsNotFound`, `getOne_missing_returns404WithErrorBody`, `getById_missing_returns404ThroughRealHandler` |
| create | unit + integration | 201, призначений `id` | `create_savesWithoutIdAndReturnsAssignedId`, `create_valid_returns201` |
| create невалідний | integration | 400 + перелік проблем у `details` | `create_invalid_returns400WithDetails`, `create_invalid_returns400ThroughRealValidation` |
| update існуючий | unit + integration | 200, той самий `id` | `update_existing_savesWithSameId`, `update_returns200`, `fullCrudCycle_throughAllLayers` |
| update неіснуючий | unit + integration | 404 + тіло, `save` не викликається | `update_missing_throwsAndDoesNotSave`, `update_missing_returns404WithErrorBody` |
| update невалідний | integration | 400 | `update_invalid_returns400` |
| delete існуючий | unit + integration | 204, далі 404 | `delete_existing_callsRepository`, `delete_returns204`, `fullCrudCycle_throughAllLayers` |
| delete неіснуючий | unit + integration | 404 + тіло помилки | `delete_missing_throwsNotFound`, `delete_missing_returns404WithErrorBody` |
| некоректний JSON у тілі | integration | 400, той самий формат | `create_malformedJson_returns400WithErrorBody` |
| `id` не є числом (`/api/books/abc`) | integration | 400, той самий формат | `getOne_notANumber_returns400WithErrorBody` |
| мапінг domain ↔ DTO | unit | поля копіюються, `id` у `toDomain` = null | `BookMapperTest` |

### Непокриті сценарії та чому

| Сценарій | Чому не покрито |
|---|---|
| `InMemoryBookRepository` окремим unit-тестом | Перевіряється опосередковано в `BookApiIntegrationTest` через справжні біни. Окремий тест мало що додасть: у Модулі 2 цей клас замінить JPA-репозиторій. |
| Паралельні запити (потокобезпечність `ConcurrentHashMap` + `AtomicLong`) | Багатопотокові тести складні й нестабільні. Потокобезпечність забезпечують стандартні класи JDK. |
| `BookSeeder` (стартові дані) | Це лише заповнення для ручного запуску. Інтеграційні тести навмисно очищують сховище (`deleteAll`) і від сиду не залежать. |
| Непередбачені помилки (500) | Окремого обробника `Exception → 500` немає. Бізнес-коду, що кидав би інші винятки, теж немає, тому імітувати 500 довелося б штучно. Можна додати разом з БД (Модуль 2), коли з'являться реальні збої. |
| Неправильний HTTP-метод (405) / тип контенту (415) | Ці відповіді формує сам Spring MVC, їх тестувати не потрібно. Вони повертаються у стандартному форматі Spring, а не в `ErrorResponse`. |
| Граничні значення ціни (дуже великі числа, багато знаків після коми) | Обмежень на них у бізнес-правилах немає. `@Positive` перевірено для від'ємного значення й нуля (`pages: 0`). |

## Ендпоінти

| Метод  | URL                       | Успіх | Помилки (тіло — `ErrorResponse`) |
|--------|---------------------------|-------|----------------------------------|
| GET    | `/api/books[?genre=...]`  | 200   | —                                |
| GET    | `/api/books/{id}`         | 200   | 404, 400 (id не число)           |
| POST   | `/api/books`              | 201   | 400 (валідація / некоректний JSON) |
| PUT    | `/api/books/{id}`         | 200   | 404, 400                         |
| DELETE | `/api/books/{id}`         | 204   | 404                              |

Приклади curl з тілами помилок — у [requests.md](requests.md).

## Запуск

```bash
./mvnw spring-boot:run
```
