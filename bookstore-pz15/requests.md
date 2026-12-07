# Приклади запитів — Практичне заняття 1.5 (CRUD `Book` + єдиний формат помилок)

Бек має бути запущений: `./mvnw spring-boot:run` (або ▶ біля `BookstoreApplication` в IntelliJ IDEA),
порт 8080, JDK 21.

При старті `BookSeeder` додає 5 книг (id 1–5).

---

## 1. Перелік книг (GET → 200)

```bash
curl http://localhost:8080/api/books
```
Очікувано: `HTTP/1.1 200` і масив карток `BookCardDto` (лише `id`, `title`, `author`, `price`, `coverUrl`):

```json
[
  {"id":1,"title":"Кобзар","author":"Тарас Шевченко","price":350.00,"coverUrl":"/images/kobzar.jpg"},
  {"id":2,"title":"Тигролови","author":"Іван Багряний","price":280.00,"coverUrl":"/images/tyhrolovy.jpg"},
  {"id":3,"title":"Дюна","author":"Френк Герберт","price":450.00,"coverUrl":"/images/dune.jpg"},
  {"id":4,"title":"Тіні забутих предків","author":"Михайло Коцюбинський","price":190.00,"coverUrl":"/images/tini.jpg"},
  {"id":5,"title":"Фундація","author":"Айзек Азімов","price":390.00,"coverUrl":"/images/foundation.jpg"}
]
```

## 2. Перелік із фільтром за жанром (GET ?genre=... → 200)

```bash
curl -G http://localhost:8080/api/books --data-urlencode "genre=Фантастика"
```
(`-G --data-urlencode` правильно кодує кирилицю у URL; рівнозначно `GET /api/books?genre=Фантастика`.)

Очікувано: лише книги цього жанру:

```json
[
  {"id":3,"title":"Дюна","author":"Френк Герберт","price":450.00,"coverUrl":"/images/dune.jpg"},
  {"id":5,"title":"Фундація","author":"Айзек Азімов","price":390.00,"coverUrl":"/images/foundation.jpg"}
]
```

## 3. Одна книга з деталями (GET /{id} → 200)

```bash
curl http://localhost:8080/api/books/1
```
Очікувано: `BookDetailDto` з усіма полями:

```json
{"id":1,"title":"Кобзар","author":"Тарас Шевченко","price":350.00,"year":1840,"genre":"Поезія","pages":416,"coverUrl":"/images/kobzar.jpg","description":"Збірка поетичних творів Тараса Шевченка."}
```

## 4. Неіснуюча книга → 404

```bash
curl -i http://localhost:8080/api/books/999
```
Очікувано: `HTTP/1.1 404` і структуроване тіло `ErrorResponse`:

```json
{"status":404,"error":"Not Found","message":"Книгу з id=999 не знайдено","details":[]}
```

## 5. Створити книгу (POST → 201 Created)

```bash
curl -i -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Лісова пісня",
    "author": "Леся Українка",
    "price": 220.00,
    "year": 1911,
    "genre": "Драма",
    "pages": 160,
    "coverUrl": "/images/lisova.jpg",
    "description": "Драма-феєрія про Мавку і Лукаша."
  }'
```
Очікувано: `HTTP/1.1 201` і JSON створеної книги з призначеним `id`:

```json
{"id":6,"title":"Лісова пісня","author":"Леся Українка","price":220.00,"year":1911,"genre":"Драма","pages":160,"coverUrl":"/images/lisova.jpg","description":"Драма-феєрія про Мавку і Лукаша."}
```

## 6. Оновити книгу (PUT → 200 OK)

```bash
curl -i -X PUT http://localhost:8080/api/books/1 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Кобзар (ювілейне видання)",
    "author": "Тарас Шевченко",
    "price": 499.90,
    "year": 2014,
    "genre": "Поезія",
    "pages": 640,
    "coverUrl": "/images/kobzar-2014.jpg",
    "description": "Ювілейне видання до 200-річчя від дня народження поета."
  }'
```
Очікувано: `HTTP/1.1 200` і JSON оновленої книги (той самий `id` = 1).

## 7. Оновити неіснуючу книгу → 404

```bash
curl -i -X PUT http://localhost:8080/api/books/999 \
  -H "Content-Type: application/json" \
  -d '{ "title": "X", "author": "Y", "price": 1, "genre": "Драма" }'
```
Очікувано: `HTTP/1.1 404` з тим самим форматом тіла (`"status":404`, `"message":"Книгу з id=999 не знайдено"`).

## 8. Видалити книгу (DELETE → 204 No Content)

```bash
curl -i -X DELETE http://localhost:8080/api/books/2
```
Очікувано: `HTTP/1.1 204` (без тіла).

## 9. Видалити неіснуючу книгу → 404

```bash
curl -i -X DELETE http://localhost:8080/api/books/2
```
(повторне видалення тієї самої книги) Очікувано: `HTTP/1.1 404`:

```json
{"status":404,"error":"Not Found","message":"Книгу з id=2 не знайдено","details":[]}
```

---

## 10. Валідація: запит, що порушує правила → 400 з переліком проблем

У `BookRequest`: `@NotBlank` на `title`, `author`, `genre`; `@NotNull @Positive` на `price`;
`@Positive` на `year` і `pages`; у контролері — `@Valid @RequestBody`.
`GlobalExceptionHandler` перехоплює `MethodArgumentNotValidException`.

```bash
curl -i -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{ "title": "", "author": "Невідомий", "price": -10, "year": 2020, "genre": "Драма", "pages": 0 }'
```
Очікувано: `HTTP/1.1 400`:

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Помилка валідації вхідних даних",
  "details": [
    "pages: кількість сторінок має бути додатною",
    "price: ціна має бути додатною",
    "title: назва обов'язкова"
  ]
}
```

## 11. Некоректний JSON → 400

```bash
curl -i -X POST http://localhost:8080/api/books \
  -H "Content-Type: application/json" \
  -d '{ це не json'
```
Очікувано: `HTTP/1.1 400`:

```json
{"status":400,"error":"Bad Request","message":"Некоректне тіло запиту (очікується JSON книги)","details":[]}
```

## 12. id не є числом → 400

```bash
curl -i http://localhost:8080/api/books/abc
```
Очікувано: `HTTP/1.1 400`:

```json
{"status":400,"error":"Bad Request","message":"Параметр 'id' має некоректне значення: abc","details":[]}
```

Усі помилки (404 і 400) мають **один формат** — `ErrorResponse { status, error, message, details }`.

---

> **Windows (cmd / PowerShell):** одинарні лапки `'...'` там не працюють. Найпростіше —
> запускати ці команди в **Git Bash** або у вбудованому терміналі IntelliJ, вибравши Git Bash.
