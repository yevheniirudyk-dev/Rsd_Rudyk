# Приклади запитів — Практичне заняття 2.3 (PostgreSQL + пагінація і сортування)

**Перед запуском:**

```bash
docker compose up -d          # PostgreSQL 16 у Docker (порт 5432)
./mvnw spring-boot:run        # або ▶ біля BookstoreApplication в IntelliJ
```

Під час старту Liquibase сам створює таблицю `books`, VIEW `books_discounted`, функцію
`count_books_by_author` і додає **25 стартових книг** (id 1–25).

> GET-запити зручно відкривати просто в браузері. POST/PUT/DELETE — у Git Bash
> (у PowerShell пишіть `curl.exe` замість `curl`).

---

## 1. Пагінація — сторінка 0 (перша)

```bash
curl "http://localhost:8080/api/books/page?page=0&size=10"
```

Очікувано: 10 книг (id 1–10) і метадані. 25 книг / 10 = **3 сторінки**:

```json
{
  "content": [
    {"id":1,"title":"Кобзар","author":"Тарас Шевченко","price":350.00,"coverUrl":"/images/kobzar.jpg"},
    {"id":2,"title":"Тигролови","author":"Іван Багряний","price":280.00,"coverUrl":"/images/tyhrolovy.jpg"},
    "... ще 8 книг (id 3–10) ..."
  ],
  "page": 0,
  "size": 10,
  "totalElements": 25,
  "totalPages": 3
}
```

## 2. Пагінація — сторінка 1 (друга)

```bash
curl "http://localhost:8080/api/books/page?page=1&size=10"
```

Очікувано: **інші** 10 книг (id 11–20), `"page": 1`:

```json
{
  "content": [
    {"id":11,"title":"Місто","author":"Валер'ян Підмогильний","price":270.00,"coverUrl":"/images/misto.jpg"},
    {"id":12,"title":"Я, робот","author":"Айзек Азімов","price":340.00,"coverUrl":"/images/i-robot.jpg"},
    "... ще 8 книг (id 13–20) ..."
  ],
  "page": 1,
  "size": 10,
  "totalElements": 25,
  "totalPages": 3
}
```

## 3. Пагінація — остання сторінка (неповна)

```bash
curl "http://localhost:8080/api/books/page?page=2&size=10"
```

Очікувано: лише **5** книг (id 21–25), бо 25 = 10 + 10 + 5.

## 4. Без параметрів — значення за замовчуванням

```bash
curl "http://localhost:8080/api/books/page"
```

`@PageableDefault(size = 10, sort = "id")` → те саме, що `?page=0&size=10&sort=id,asc`.

---

## 5. Сортування за ціною (від найдорожчої)

```bash
curl "http://localhost:8080/api/books/page?size=5&sort=price,desc"
```

```json
{
  "content": [
    {"id":3,"title":"Дюна","author":"Френк Герберт","price":450.00,"coverUrl":"/images/dune.jpg"},
    {"id":25,"title":"Сто років самотності","author":"Габріель Гарсія Маркес","price":420.00,"coverUrl":"/images/sto-rokiv.jpg"},
    {"id":5,"title":"Фундація","author":"Айзек Азімов","price":390.00,"coverUrl":"/images/foundation.jpg"},
    {"id":1,"title":"Кобзар","author":"Тарас Шевченко","price":350.00,"coverUrl":"/images/kobzar.jpg"},
    {"id":12,"title":"Я, робот","author":"Айзек Азімов","price":340.00,"coverUrl":"/images/i-robot.jpg"}
  ],
  "page": 0, "size": 5, "totalElements": 25, "totalPages": 5
}
```

## 6. Сортування за кількома полями

```bash
curl "http://localhost:8080/api/books/page?sort=genre,asc&sort=price,desc"
```

Спочатку за жанром (А→Я), а всередині жанру — від найдорожчої. Поле сортування — це ім'я
**поля сутності** (`title`, `author`, `price`, `year`, `genre`, `pages`), а не колонки БД.

---

## 7. Фільтр за жанром + сортування (JPQL `@Query`)

```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "genre=Фантастика" --data-urlencode "sort=title,asc"
```

```json
{
  "content": [
    {"id":22,"title":"451° за Фаренгейтом","author":"Рей Бредбері","price":270.00,"coverUrl":"/images/451.jpg"},
    {"id":3,"title":"Дюна","author":"Френк Герберт","price":450.00,"coverUrl":"/images/dune.jpg"},
    {"id":23,"title":"Марсіанські хроніки","author":"Рей Бредбері","price":290.00,"coverUrl":"/images/marsianski-khroniky.jpg"},
    {"id":5,"title":"Фундація","author":"Айзек Азімов","price":390.00,"coverUrl":"/images/foundation.jpg"},
    {"id":12,"title":"Я, робот","author":"Айзек Азімов","price":340.00,"coverUrl":"/images/i-robot.jpg"}
  ],
  "page": 0, "size": 10, "totalElements": 5, "totalPages": 1
}
```

## 8. Фільтр за частиною імені автора (похідний метод `findByAuthorContainingIgnoreCase`)

```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "author=франко"
```

```json
{
  "content": [
    {"id":8,"title":"Захар Беркут","author":"Іван Франко","price":260.00,"coverUrl":"/images/zakhar-berkut.jpg"},
    {"id":9,"title":"Перехресні стежки","author":"Іван Франко","price":310.00,"coverUrl":"/images/perekhresni-stezhky.jpg"}
  ],
  "page": 0, "size": 10, "totalElements": 2, "totalPages": 1
}
```

## 9. Жанр + автор + сортування разом

```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "genre=Роман" --data-urlencode "author=жадан" --data-urlencode "sort=year,desc"
```

Очікувано: «Інтернат» (2017), потім «Ворошиловград» (2010).

---

## 10. VIEW «книги зі знижкою» (оглядово)

```bash
curl http://localhost:8080/api/books/discounted
```

View `books_discounted` (міграція 003) повертає книги дешевші за 250 грн і сам рахує ціну −20%:

```json
[
  {"id":4,"title":"Тіні забутих предків","author":"Михайло Коцюбинський","price":190.00,"discountPrice":152.00,"coverUrl":"/images/tini.jpg"},
  {"id":17,"title":"Маруся Чурай","author":"Ліна Костенко","price":200.00,"discountPrice":160.00,"coverUrl":"/images/marusia-churai.jpg"},
  {"id":7,"title":"Камінний господар","author":"Леся Українка","price":210.00,"discountPrice":168.00,"coverUrl":"/images/kaminnyi-hospodar.jpg"},
  {"id":6,"title":"Лісова пісня","author":"Леся Українка","price":220.00,"discountPrice":176.00,"coverUrl":"/images/lisova-pisnia.jpg"},
  {"id":10,"title":"Гайдамаки","author":"Тарас Шевченко","price":230.00,"discountPrice":184.00,"coverUrl":"/images/haidamaky.jpg"},
  {"id":16,"title":"Чорна рада","author":"Пантелеймон Куліш","price":240.00,"discountPrice":192.00,"coverUrl":"/images/chorna-rada.jpg"}
]
```

## 11. Збережена функція — кількість книг автора (оглядово)

```bash
curl -G "http://localhost:8080/api/books/count" --data-urlencode "author=Леся Українка"
```

Викликає в БД `SELECT count_books_by_author('Леся Українка')`. Очікувано: `2`

---

## 12. CRUD (працює на PostgreSQL)

```bash
curl http://localhost:8080/api/books/1
```

```bash
curl -i -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{"title":"Кайдашева сімʼя","author":"Іван Нечуй-Левицький","price":230.00,"year":1879,"genre":"Повість","pages":208,"coverUrl":"/images/kaidasheva.jpg","description":"Сатирична повість про родинні сварки."}'
```

Очікувано: `HTTP/1.1 201` і `"id":26`. Лічильник продовжує після 25 стартових книг
(`ALTER TABLE books ALTER COLUMN id RESTART WITH 26` у міграції 002).

```bash
curl -i -X PUT http://localhost:8080/api/books/26 \
  -H "Content-Type: application/json" \
  -d '{"title":"Кайдашева сімʼя (нове видання)","author":"Іван Нечуй-Левицький","price":260.00,"year":2020,"genre":"Повість","pages":224}'
```

Очікувано: `HTTP/1.1 200`.

```bash
curl -i -X DELETE http://localhost:8080/api/books/26
```

Очікувано: `HTTP/1.1 204`. Дані зберігаються в БД між перезапусками застосунку.

## 13. Помилки (єдиний формат `ErrorResponse`)

```bash
curl "http://localhost:8080/api/books/page?sort=foo,asc"
```

```json
{"status":400,"error":"Bad Request","message":"Неможливо сортувати за полем 'foo'","details":[]}
```

```bash
curl http://localhost:8080/api/books/999
```

```json
{"status":404,"error":"Not Found","message":"Книгу з id=999 не знайдено","details":[]}
```

---

## Перевірити саму БД (необов'язково)

```bash
docker exec -it bookstore-postgres psql -U bookstore -d bookstore -c "SELECT id, author, filename FROM databasechangelog"
```

```bash
docker exec -it bookstore-postgres psql -U bookstore -d bookstore -c "SELECT * FROM books_discounted"
```
