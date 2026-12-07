# Bookstore — Практичне заняття 2.3: PostgreSQL + пагінація і сортування

Продовження [ПЗ 1.5](../bookstore-pz15). Сутність **`Book`** (книгарня) перенесено з пам'яті
в **PostgreSQL**:
- сутність стала `@Entity`, а репозиторій реалізовано на `JpaRepository`;
- схему й 25 стартових книг створює **Liquibase**;
- додано **пагінацію і сортування** (`Pageable` → `Page<T>` → власний `PageDto`) та фільтри;
- оглядово додано **SQL-view** і **збережену функцію**.

**Поля `Book`:** `id`, `title`, `author`, `price`, `year`, `genre`, `pages`, `coverUrl`, `description`.

## Запуск

Потрібні **Java 21** і **Docker Desktop** (для БД і для тестів).

```bash
docker compose up -d          # PostgreSQL 16 (bookstore / bookstore / bookstore, порт 5432)
./mvnw spring-boot:run        # Liquibase створить схему й дані на чистій БД
./mvnw test                   # тести з реальним Postgres у Testcontainers
docker compose down -v        # зупинити БД і видалити дані
```

Без БД, як у Модулі 1 (демонстрація DIP):

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=inmemory
```

## Що змінилось порівняно з 1.5

### 1. Заміна сховища — DIP
| Файл | Зміна |
|---|---|
| `domain/Book` | `@Entity @Table("books")`, `@Id @GeneratedValue(IDENTITY)`, `@Column`. Поле `year` → колонка `publish_year`, бо `year` — ключове слово SQL. Поля, конструктори й гетери/сетери **не змінились**. |
| `repository/jpa/BookJpaRepository` | **новий**: `extends JpaRepository<Book, Long>` + похідні методи й `@Query` |
| `repository/jpa/JpaBookRepositoryAdapter` | **новий**: `@Primary`, реалізує **наш** `BookRepository`, делегуючи в `BookJpaRepository` |
| `repository/InMemoryBookRepository` | тепер `@Profile("inmemory")` — лишився для демонстрації |
| `config/BookSeeder` | тепер `@Profile("inmemory")` — у БД дані додає Liquibase |

**CRUD-логіка сервісу й контролера не змінилась:** вони як і раніше залежать від інтерфейсу
`BookRepository`. У `BookServiceImpl` лише додано `@Transactional`, а пагінація, view і
функція — це **нові** методи. Тест `primaryImplementation_isJpaAdapter` показує, що під тим
самим інтерфейсом тепер працює JPA-реалізація.

### 2. Liquibase (`src/main/resources/db/changelog/`)
| changeSet | Що робить |
|---|---|
| `001-create-books` | `createTable books` + індекс за `genre`. Типи збігаються з сутністю, тому `ddl-auto: validate` проходить. |
| `002-seed-books` | 25 × `insert`, а потім `ALTER TABLE ... RESTART WITH 26` |
| `003-create-discounted-view` | `createView books_discounted`: книги < 250 грн і `discount_price` = −20% |
| `003-create-count-function` | `CREATE FUNCTION count_books_by_author(text)` |

`application.yaml` має `ddl-auto: validate`: Hibernate нічого не створює, а лише перевіряє схему.
На чистій БД усе створюється автоматично.

### 3. Пагінація і сортування
```
GET /api/books/page?page=0&size=10&sort=price,desc&genre=Роман&author=жадан
```
- **Контролер** приймає `Pageable`. Spring сам збирає його з `?page=&size=&sort=`, а
  `@PageableDefault(size = 10, sort = "id")` задає значення за замовчуванням.
- **Репозиторій** повертає `Page<Book>`: сторінку записів і `totalElements`/`totalPages`
  (Spring Data робить додатковий `count`-запит).
- **Сервіс** перетворює `Page<Book>` на власний `PageDto<BookCardDto>(content, page, size,
  totalElements, totalPages)`, щоб назовні не віддавати службовий Spring-тип.
- Сортування за неіснуючим полем (`?sort=foo`) повертає **400** з `ErrorResponse`, а не 500.
- `spring.data.web.pageable.max-page-size: 100` не дає запросити мільйон записів одним запитом.

### 4. Фільтр — обидва способи
| Спосіб | Метод | Коли використовується |
|---|---|---|
| Похідний метод (derived query) | `findByAuthorContainingIgnoreCase(author, pageable)` | лише `?author=` |
| Похідний метод | `findByGenreIgnoreCase(genre)` | старий `GET /api/books?genre=` |
| `@Query` (JPQL) з `(:param IS NULL OR ...)` + `countQuery` | `search(genre, authorPattern, pageable)` | `?genre=` (± `?author=`) |
| Вбудований метод `JpaRepository` | `findAll(pageable)` | без фільтрів |

### 5. VIEW і збережена функція (оглядово)
- `GET /api/books/discounted` → нативний `@Query("SELECT ... FROM books_discounted")`.
- `GET /api/books/count?author=` → нативний `@Query("SELECT count_books_by_author(:author)")`.

## Тести — 59, усі зелені

```
src/test/java/com/ua/bookstore
├── AbstractIntegrationTest                  – singleton PostgreSQLContainer + @DynamicPropertySource
├── BookstoreApplicationTests                – контекст + validate схеми (1)
├── LiquibaseMigrationIntegrationTest        – DATABASECHANGELOG, таблиця/view/функція, колонки (3)
├── repository/BookRepositoryIntegrationTest – JPA на реальному Postgres: CRUD, page, sort,
│                                              фільтри, view, функція (10)
├── service/BookServiceImplTest              – unit, Mockito: Page → PageDto, CRUD (13)
├── service/mapper/BookMapperTest            – unit (3)
└── web/
    ├── BookControllerTest                   – @WebMvcTest: ?page&size&sort → Pageable, помилки (18)
    └── BookApiIntegrationTest               – @SpringBootTest + Postgres: 25 книг → size=10 дає
                                               10 + 10 + 5, totalElements=25; сортування;
                                               фільтри; view; функція (11)
```

**Автономність:** у кожному `@SpringBootTest` метод `@BeforeEach` викликає `deleteAll()`, і
кожен тест сам створює свої записи. Тести не залежать від seed-даних Liquibase.

> ⚠️ Тести запускати під **Java 21**, і має бути запущений **Docker Desktop**
> (Testcontainers сам піднімає `postgres:16-alpine`).

Приклади запитів: дві різні сторінки, сортування, фільтри, view і функція — у [requests.md](requests.md).
