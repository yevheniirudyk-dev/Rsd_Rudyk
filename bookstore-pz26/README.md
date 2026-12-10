# Bookstore — Практичне заняття 2.6: MongoDB на практиці (рецензії на книги)

Продовження [ПЗ 2.5](../bookstore-pz25). Книги й видавництва лишаються в **PostgreSQL**, а
**читацькі рецензії** (`BookReview`) зберігаються як документи в **MongoDB** — це
**polyglot persistence** (кожні дані — у придатному для них сховищі).

## Запуск

Потрібні **Java 21** і **Docker Desktop**.

```bash
docker compose up -d          # PostgreSQL 16 (порт 5432) + MongoDB 7 (порт 27017)
./mvnw spring-boot:run        # Liquibase створить таблиці в Postgres; колекцію Mongo створить перший запис
./mvnw test                   # 115 тестів; Postgres і Mongo — у Testcontainers
docker compose down -v        # зупинити й видалити дані
```

Приклади запитів із реальними відповідями — у [requests.md](requests.md).

## Чому рецензії в MongoDB, а книги — в PostgreSQL

| | Книги (`Book`) → **PostgreSQL** | Рецензії (`BookReview`) → **MongoDB** |
|---|---|---|
| Структура | однакова для всіх книг, жорсткі типи (ціна `NUMERIC(10,2)`), схема через Liquibase | гнучка: у рецензії може бути довільна кількість **міток** і **відповідей**; нові поля додаються без міграцій |
| Зв'язки | книга ↔ видавництво (FK, JOIN), фільтри, пагінація, FTS | рецензія читається **цілком одним документом** разом із вкладеними відповідями — без JOIN |
| Цілісність | транзакції, обмеження, зовнішні ключі | достатньо атомарного запису одного документа |
| Навантаження | рідко змінюється, важливі точні запити | багато дрібних записів «на льоту», читання списком за `bookId` |

У реляційній БД для того самого знадобилися б 3 таблиці (`reviews`, `review_tags`, `review_replies`)
і JOIN при кожному читанні. У Mongo рецензія з мітками й відповідями — **один документ**:

```json
{
  "_id": ObjectId("6b1a8a7fabe6b37eb39cbc1f"),
  "bookId": 6,
  "reader": "Олена",
  "rating": 4,
  "text": "Після другого прочитання — 4 з 5.",
  "tags": ["сюжет"],
  "spoiler": false,
  "createdAt": ISODate("2026-12-10T11:18:23.302Z"),
  "replies": [
    { "author": "Марта", "text": "Згодна, Мавка — найкращий образ!", "createdAt": ISODate("2026-12-10T11:18:23.506Z") }
  ]
}
```
(справжній документ із запущеного застосунку, `mongosh` → `db.book_reviews.findOne()`)

## Що додано порівняно з 2.5

| Файл | Що це |
|---|---|
| `pom.xml` | `spring-boot-starter-data-mongodb`; для тестів — `org.testcontainers:mongodb` |
| `docker-compose.yml` | сервіс `mongo` (`mongo:7`, порт `27017`, том, healthcheck через `mongosh`) |
| `application.yaml` | `spring.data.mongodb.uri: mongodb://localhost:27017/bookstore`, `auto-index-creation: true` |
| `domain/BookReview` | **`@Document("book_reviews")`**, **`@Id String id`** (→ `_id`), `@Indexed Long bookId`, `reader`, `rating`, `text`, `tags[]`, `spoiler`, `createdAt`, `replies[]` |
| `domain/ReviewReply` | вкладений документ (без `@Id`, без окремої колекції) |
| `repository/mongo/BookReviewRepository` | **`MongoRepository<BookReview, String>`** — готовий CRUD + похідні методи + `@Query` |
| `service/ReviewService(Impl)` | логіка рецензій і **перевірка узгодженості сховищ** |
| `web/ReviewController` | ендпоінти під-ресурсу `/api/books/{id}/reviews` і `/api/reviews/{id}` |
| `web/dto/Review*`, `Reply*` | DTO (назовні не віддаємо документ) з `@Valid`-обмеженнями |
| `exception/ReviewNotFoundException` | 404 через `GlobalExceptionHandler` |
| `BookRepository.existsById` | перевірка книги в Postgres без завантаження сутності |
| `BookServiceImpl.delete` | після видалення книги — `deleteByBookId` у Mongo («каскад» у коді) |

### Похідні методи (derived queries) і `@Query`

| Метод `BookReviewRepository` | Mongo-фільтр |
|---|---|
| `findByBookIdOrderByCreatedAtDesc(bookId)` | `{bookId: ?}` + `sort {createdAt: -1}` |
| `findByBookIdAndRatingGreaterThanEqualOrderByCreatedAtDesc(bookId, min)` | `{bookId: ?, rating: {$gte: ?}}` |
| `findByBookIdAndTagsOrderByCreatedAtDesc(bookId, tag)` | `{bookId: ?, tags: ?}` — для масиву: «містить елемент» |
| `findByRepliesAuthorIgnoreCaseOrderByCreatedAtDesc(author)` | `{"replies.author": /^?$/i}` — **вкладене поле** |
| `@Query("{ 'replies.text': { $regex: ?0, $options: 'i' } }")` | пошук фрагмента в тексті відповідей |
| `countByBookId`, `deleteByBookId` | лічильник / видалення рецензій книги |

## Ендпоінти

| Метод | Шлях | Результат |
|---|---|---|
| `GET` | `/api/books/{id}/reviews` | перелік, найновіші спершу; `?minRating=4`, `?tag=сюжет`; `404` — книги немає |
| `POST` | `/api/books/{id}/reviews` | `201`; `404` — книги немає; `400` — порожній текст/оцінка поза 1..5 |
| `GET` | `/api/reviews/{reviewId}` | одна рецензія; `404` |
| `PUT` | `/api/reviews/{reviewId}` | оновлення (bookId, createdAt і відповіді не змінюються) |
| `DELETE` | `/api/reviews/{reviewId}` | `204`; `404` |
| `POST` | `/api/reviews/{reviewId}/replies` | додати вкладену відповідь, `201` |
| `GET` | `/api/reviews?replyAuthor=Марта` | рецензії, де відповідав автор (запит за вкладеним полем) |

## Узгодженість двох сховищ

Між PostgreSQL і MongoDB **немає зовнішнього ключа** (це різні СУБД), тому цілісність тримає застосунок:
1. **Додавання**: `ReviewServiceImpl.add` спершу викликає `books.existsById(bookId)`; якщо книги немає —
   `BookNotFoundException` → `404`, у Mongo нічого не пишеться (перевірено тестом).
2. **Видалення книги**: `BookServiceImpl.delete` після видалення з Postgres викликає
   `reviewRepository.deleteByBookId(id)`, щоб не лишалось рецензій-«сиріт».
   Живий приклад: 1 рецензія на книгу 10 → `DELETE /api/books/10` → `204` → у Mongo 0.
3. Спільної транзакції немає: якщо Mongo впаде між двома кроками, рецензії можуть лишитися —
   для навчального проєкту прийнятно; у продакшені це вирішують патерном outbox (заняття 3.2).

## Тести — 115, усі зелені

| Клас | Тестів | Що перевіряє |
|---|---|---|
| `repository/mongo/BookReviewRepositoryMongoTest` | 6 | **`@DataMongoTest` + Testcontainers `MongoDBContainer("mongo:7")` + `@ServiceConnection`**: CRUD, похідні методи (за `bookId`, `rating >=`, елементом масиву `tags`), вкладені документи в одній колекції, запит за `replies.author`, `@Query` з `$regex`, `deleteByBookId`. `@BeforeEach deleteAll()`, **`MethodOrderer.Random`** |
| `web/ReviewApiIntegrationTest` | 7 | наскрізно з **реальними Postgres і Mongo**: додати 2 → перелік (найновіший перший), `404` до неіснуючої книги (і в Mongo порожньо), `400`, фільтри, повний CRUD, відповіді + пошук, видалення книги прибирає рецензії. Випадковий порядок |
| `web/ReviewControllerTest` | 8 | `@WebMvcTest`: 201/204/404/400 і тексти помилок |
| `service/ReviewServiceImplTest` | 7 | Mockito: перевірка книги, нормалізація міток, вибір запиту, оновлення, відповіді |
| тести з 2.5 | 87 | без змін (у `AbstractIntegrationTest` додано singleton-контейнер Mongo; `BookServiceImplTest` перевіряє каскад) |

## Ймовірні питання
- **Документна БД** — зберігає записи як JSON/BSON-документи без жорсткої схеми; доречна для
  гнучких, вкладених даних, що читаються цілком (коментарі, відгуки, логи). Реляційна — коли
  потрібні зв'язки, JOIN, транзакції, обмеження цілісності.
- **`@Document`** — клас відображається в колекцію (тут `book_reviews`); **`@Id`** — поле `_id`,
  значення генерує MongoDB (ObjectId, у Java — `String`).
- **`MongoRepository<T, ID>`** — готовий CRUD; **похідні методи** — запит з імені методу.
- **Polyglot persistence** — різні дані в різних сховищах, кожне під свою задачу.
- **Чому немає FK** — Postgres і Mongo — різні СУБД; узгодженість — у сервісі (`existsById`, `deleteByBookId`).
- **Docker** — `mongo:7`, порт `27017`; стартер `spring-boot-starter-data-mongodb`, URI в `application.yaml`.
- **Тест** — `MongoDBContainer` + `@ServiceConnection`; автономність: `deleteAll()` перед кожним тестом,
  кожен тест створює свої документи, випадковий порядок методів.
- **Чому `@DataMongoTest` чистить вручну**, а `@DataJpaTest` ні — у JPA-зрізі тест у транзакції з відкатом,
  у Mongo-зрізі транзакції немає.
