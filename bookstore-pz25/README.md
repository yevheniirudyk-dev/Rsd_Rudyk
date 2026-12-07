# Bookstore — Практичне заняття 2.5: складні запити, пагінація і пошук

Продовження [ПЗ 2.3](../bookstore-pz23). Сутність **`Book`** (книгарня) у PostgreSQL отримала:
- **пагінацію і сортування** `/api/books/page` → `PageDto` (з 2.3, тепер з фільтром за видавництвом);
- **повнотекстовий пошук** `/api/books/search?q=` — стовпець `tsvector`, **GIN-індекс**, **тригер**,
  нативний запит з `@@` і `ts_rank`;
- **фільтри** — похідні методи (у т.ч. за вкладеною властивістю `publisher.name`) і `@Query` (JPQL);
- **зв'язок `@ManyToOne`** `Book → Publisher` (видавництво), щоб показати **N+1** і виправити його `@EntityGraph`;
- **тести репозиторію `@DataJpaTest` + Testcontainers** (`@ServiceConnection`, `postgres:16-alpine`).

**Поля `Book`:** `id`, `title`, `author`, `price`, `year`, `genre`, `pages`, `coverUrl`, `description`, `publisher`.
**Поля `Publisher`:** `id`, `name`, `city`.

## Запуск

Потрібні **Java 21** і **Docker Desktop**.

```bash
docker compose up -d          # PostgreSQL 16 (bookstore / bookstore / bookstore, порт 5432)
./mvnw spring-boot:run        # Liquibase накотить 001–006 (схема, 25 книг, FTS, видавництва)
./mvnw test                   # 87 тестів, БД — у Testcontainers
docker compose down -v        # зупинити БД і видалити дані
```

Друк усіх SQL-запитів у консоль (для демонстрації N+1):

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=sqllog
```

В IntelliJ: **Run → Edit Configurations → Active profiles: `sqllog`**.

Приклади запитів з реальними відповідями — у [requests.md](requests.md).

## Що змінилось порівняно з 2.3

### 1. Нові міграції Liquibase (`db/changelog/changes/`)
Застосовані changeSet-и **не редагуємо** (інакше не зійдеться checksum), лише додаємо нові:

| changeSet | Що робить |
|---|---|
| `004-fts-search-vector` | `ALTER TABLE books ADD COLUMN search_vector tsvector`; заповнення для 25 книг; `CREATE INDEX ... USING GIN`; функція `books_search_vector_update()` і тригер `BEFORE INSERT OR UPDATE OF title, author, description` |
| `005-create-publishers` | таблиця `publishers`, колонка `books.publisher_id` + FK + індекс, 6 видавництв |
| `006-assign-publishers` | прив'язка 25 книг до видавництв (`UPDATE`) |

### 2. Повнотекстовий пошук (Full-Text Search)
```sql
search_vector = setweight(to_tsvector('simple', title), 'A')
             || setweight(to_tsvector('simple', author), 'B')
             || setweight(to_tsvector('simple', description), 'C')
```
- **`tsvector`** — текст, розбитий на слова (лексеми) у нижньому регістрі; **вага** A/B/C — звідки слово.
- **`plainto_tsquery('simple', :q)`** — перетворює рядок користувача на запит: `'лісова' & 'пісня'`
  (між словами — логічне «І»).
- **`@@`** — оператор «документ відповідає запиту».
- **`ts_rank`** — релевантність; слово в назві (A) важить більше, ніж в описі (C).
- **GIN-індекс** — інвертований індекс «слово → рядки», тому `@@` не сканує всю таблицю.
- **Тригер** перераховує вектор при `INSERT/UPDATE`, тож нова книга одразу знаходиться пошуком.
- Конфігурація `'simple'` — без стемінгу (для української вбудованої немає), тому шукаємо
  **цілі слова**: `пісня` знаходить «Лісова пісня», а `пісн` — ні (це не `LIKE '%...%'`).
- `search_vector` **не мапиться** в `@Entity` — це суто колонка БД; `ddl-auto: validate` її не перевіряє.

Код: `BookJpaRepository.searchFullTextIds` (нативний SQL: id у порядку `ts_rank DESC`) →
`findWithPublisherByIdIn` (книги разом із видавництвами) → адаптер відновлює порядок релевантності.
Нативний запит не вміє `@EntityGraph`, тому так: **2 запити** замість 1 + N.

### 3. Фільтри (`GET /api/books/page?genre=&author=&publisher=`)
`JpaBookRepositoryAdapter.findPage` обирає запит:

| Фільтри | Метод `BookJpaRepository` | Тип |
|---|---|---|
| жодного | `findAll(Pageable)` | вбудований |
| лише `author` | `findByAuthorContainingIgnoreCase` | похідний (derived) |
| лише `publisher` | `findByPublisherNameContainingIgnoreCase` | похідний по **вкладеній** властивості `publisher.name` (Spring Data сам робить JOIN) |
| комбінація | `search(genre, authorPattern, publisherPattern, Pageable)` | `@Query` JPQL з `(:p IS NULL OR ...)` + `countQuery` |

### 4. N+1 і `@EntityGraph` (домашнє завдання)
`Book.publisher` — `@ManyToOne(fetch = LAZY)`. Якщо список книг завантажено без видавництв,
то при зверненні до `book.getPublisher().getName()` (маппер `toCard`) Hibernate робить
**окремий SELECT на кожне видавництво**.

**До** (успадкований `findAll()` без графа, лог `org.hibernate.SQL`):
```
select b1_0.id, b1_0.author, ..., b1_0.publisher_id, b1_0.title, b1_0.publish_year from books b1_0
select p1_0.id, p1_0.city, p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id, p1_0.city, p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id, p1_0.city, p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id, p1_0.city, p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id, p1_0.city, p1_0.name from publishers p1_0 where p1_0.id=?
select p1_0.id, p1_0.city, p1_0.name from publishers p1_0 where p1_0.id=?
```
1 запит на книги + 6 на видавництва (N = кількість **різних** видавництв: повторні Hibernate бере
з persistence context). Для 1000 книг і 1000 видавництв було б 1001 запитів.

**Після** (`@EntityGraph(attributePaths = "publisher")` на методах переліку):
```
select b1_0.id, b1_0.author, ..., p1_0.id, p1_0.city, p1_0.name, b1_0.title, b1_0.publish_year
from books b1_0 left join publishers p1_0 on p1_0.id=b1_0.publisher_id order by b1_0.id
```
Один запит із `LEFT JOIN`. Для сторінки (`/page`) — ще `select count(...)` для `totalElements`.

Тести `nPlusOne_withoutEntityGraph_eachPublisherIsSeparateSelect` (очікує **7** запитів) і
`entityGraph_loadsBooksWithPublishersInOneQuery` (очікує **1**) рахують SQL через Hibernate
`Statistics` (`hibernate.generate_statistics=true`).

### 5. Інші зміни
| Файл | Зміна |
|---|---|
| `domain/Publisher` | **нова** сутність `@Entity @Table("publishers")` |
| `domain/Book` | `@ManyToOne(fetch = LAZY) @JoinColumn("publisher_id") Publisher publisher` |
| `repository/PublisherRepository` + `jpa/JpaPublisherRepositoryAdapter` + `InMemoryPublisherRepository` | порт і дві реалізації (як для книг) |
| `web/dto/PublisherDto` | **новий**; `BookCardDto` + `publisher` (назва), `BookDetailDto` + `publisher` (об'єкт), `BookRequest` + `publisherId` |
| `service/BookServiceImpl` | `searchFullText(q)`; при створенні/оновленні шукає видавництво → `PublisherNotFoundException` (404) |
| `web/BookController` | `GET /api/books/search?q=` (оголошено **перед** `/{id}`), `/page` + параметр `publisher` |
| `application-sqllog.yaml` | **новий** профіль: `logging.level.org.hibernate.SQL: debug` |

## Тести — 87, усі зелені

| Клас | Тестів | Що перевіряє |
|---|---|---|
| `repository/BookJpaRepositoryDataJpaTest` | 11 | **`@DataJpaTest`** + `@AutoConfigureTestDatabase(replace = NONE)` + `@Testcontainers` + `@ServiceConnection`: розмір сторінки (10 з 25, `totalPages=3`), сортування за ціною, фільтр за видавництвом, JPQL з null-фільтрами, пошук за словом (не підрядком), кілька слів = «І», регістр, **порядок за `ts_rank`**, тригер при UPDATE, **N+1 (7 запитів) vs `@EntityGraph` (1 запит)** |
| `repository/BookRepositoryIntegrationTest` | 12 | адаптер на реальній БД: CRUD, сторінки, фільтри, + фільтр за видавництвом і порядок релевантності через адаптер |
| `LiquibaseMigrationIntegrationTest` | 4 | 7 changeSet-ів, колонки `search_vector` і `publisher_id`, GIN-індекс, тригер, FK |
| `web/BookApiIntegrationTest` | 14 | наскрізно через HTTP: пошук кількома словами, створення з `publisherId` + фільтр, 404 для неіснуючого видавництва |
| `web/BookControllerTest` | 23 | `@WebMvcTest`: `/search`, `/search` без `q` → 400, вкладений `publisher`, 404 видавництва |
| `service/BookServiceImplTest` | 17 | Mockito: видавництво встановлюється, невідоме → виняток і без `save`, `trim` запиту, порожній запит → без звернення до БД |
| `service/mapper/BookMapperTest` | 5 | маппінг видавництва в картку й деталі |
| `BookstoreApplicationTests` | 1 | контекст піднімається |

Кожен `@DataJpaTest`-тест виконується в транзакції з **відкатом**, тож тести не впливають один на одного.

## Що показати викладачу
1. `db/changelog/changes/004-fts-search-vector.yaml` — tsvector, GIN, тригер.
2. `repository/jpa/BookJpaRepository` — `@EntityGraph`, похідні методи, `@Query`, нативний FTS.
3. `repository/jpa/JpaBookRepositoryAdapter` — вибір запиту для фільтрів, відновлення порядку `ts_rank`.
4. `repository/BookJpaRepositoryDataJpaTest` — запустити (зелений), показати тести N+1 і релевантності.
5. [requests.md](requests.md) — page=0 / page=1, пошук кількома словами, фільтри.

## Ймовірні питання
- **Чому не `LIKE '%...%'`?** — `LIKE` з `%` на початку не використовує B-tree індекс і шукає
  підрядок; FTS шукає слова, використовує GIN і вміє ранжувати.
- **Навіщо тригер?** — щоб `search_vector` завжди відповідав тексту без участі Java-коду.
- **Чим `@DataJpaTest` відрізняється від `@SpringBootTest`?** — піднімає лише JPA-шар, кожен тест
  у транзакції з відкатом; `replace = NONE` — не підміняти Postgres на H2 (там немає tsvector).
- **Що таке `@ServiceConnection`?** — Spring Boot сам бере url/логін/пароль контейнера, без `@DynamicPropertySource`.
- **Що таке N+1 і як виправити?** — 1 запит на список + N на LAZY-зв'язки; `@EntityGraph`
  (або `JOIN FETCH` у JPQL) завантажує зв'язок тим самим запитом.
- **Навіщо `countQuery`?** — `Page` потрібна загальна кількість; для JPQL з JOIN краще задати
  простий count явно.
- **Чому `/search` вище за `/{id}`?** — щоб шлях був зрозумілим; Spring і так обирає точніший
  шаблон, а `/{id}` має `Long`, тож "search" дав би 400.
