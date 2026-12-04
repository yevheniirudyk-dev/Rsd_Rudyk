# Bookstore — Практичне заняття 1.3: CRUD власної сутності

Книгарня на Spring Boot (Java 21, без БД, in-memory). Повний CRUD сутності **`Book`**
за тим самим патерном, що й товари в еталоні `amazonua-gz12`.

**Поля `Book`:** `id`, `title`, `author`, `price`, `year`, `genre` (фільтр), `pages`, `coverUrl`, `description`.

## Структура (шари з інтерфейсами на межах)

```
com.ua.bookstore
├── BookstoreApplication
├── config/       BookSeeder                 — ApplicationRunner, 5 стартових книг
├── domain/       Book                       — доменна модель (без Spring)
├── exception/    BookNotFoundException      — @ResponseStatus(NOT_FOUND) → 404
├── repository/   BookRepository             — «interface»
│                 InMemoryBookRepository     — @Repository, ConcurrentHashMap + AtomicLong
├── service/      BookService                — «interface»
│                 BookServiceImpl            — @Service, залежить від BookRepository + BookMapper
│   └── mapper/   BookMapper                 — toCard / toDetail / toDomain
└── web/          BookController             — @RestController /api/books
    └── dto/      BookCardDto, BookDetailDto — вихідні (record)
                  BookRequest                — вхідний для POST/PUT, без id (record)
```

## Ендпоінти

| Метод  | URL                       | Відповідь                          |
|--------|---------------------------|------------------------------------|
| GET    | `/api/books`              | 200 — список `BookCardDto`         |
| GET    | `/api/books?genre=...`    | 200 — лише книги цього жанру       |
| GET    | `/api/books/{id}`         | 200 `BookDetailDto` / 404          |
| POST   | `/api/books`              | 201 `BookDetailDto` / 400          |
| PUT    | `/api/books/{id}`         | 200 `BookDetailDto` / 404 / 400    |
| DELETE | `/api/books/{id}`         | 204 / 404                          |

Приклади curl — у [requests.md](requests.md).

## Самостійна робота

- Фільтр за жанром: `GET /api/books?genre=...` (`@RequestParam`, `findByGenre` у репозиторії).
- Валідація `BookRequest`: `@NotBlank`, `@Positive`, `@Valid` у контролері → 400.

## Запуск і тести

```bash
./mvnw spring-boot:run
./mvnw test
```

Тести: `BookServiceImplTest` (unit, мок репозиторію), `BookMapperTest` (unit),
`BookControllerTest` (`@WebMvcTest`, мок сервісу), `BookstoreApplicationTests`.
