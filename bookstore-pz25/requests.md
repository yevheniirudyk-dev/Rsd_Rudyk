# Запити до API — ПЗ 2.5

Реальні відповіді застосунку на чистій БД (`docker compose up -d` → `./mvnw spring-boot:run`).
У PowerShell використовуйте `curl.exe` (не `curl`), а кирилицю в параметрах — через `--data-urlencode`
або Git Bash. Можна також відкривати GET-запити в браузері.

## 1. Пагінація: page=0 і page=1

```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "page=0" --data-urlencode "size=5"
```
```json
{
  "content": [
    {"id": 1, "title": "Кобзар", "author": "Тарас Шевченко", "price": 350.00, "coverUrl": "/images/kobzar.jpg", "publisher": "А-БА-БА-ГА-ЛА-МА-ГА"},
    {"id": 2, "title": "Тигролови", "author": "Іван Багряний", "price": 280.00, "coverUrl": "/images/tyhrolovy.jpg", "publisher": "Фоліо"},
    {"id": 3, "title": "Дюна", "author": "Френк Герберт", "price": 450.00, "coverUrl": "/images/dune.jpg", "publisher": "Клуб Сімейного Дозвілля"},
    {"id": 4, "title": "Тіні забутих предків", "author": "Михайло Коцюбинський", "price": 190.00, "coverUrl": "/images/tini.jpg", "publisher": "Фоліо"},
    {"id": 5, "title": "Фундація", "author": "Айзек Азімов", "price": 390.00, "coverUrl": "/images/foundation.jpg", "publisher": "Клуб Сімейного Дозвілля"}
  ],
  "page": 0,
  "size": 5,
  "totalElements": 25,
  "totalPages": 5
}
```

```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "page=1" --data-urlencode "size=5"
```
```json
{
  "content": [
    {"id": 6, "title": "Лісова пісня", "author": "Леся Українка", "price": 220.00, "coverUrl": "/images/lisova-pisnia.jpg", "publisher": "А-БА-БА-ГА-ЛА-МА-ГА"},
    {"id": 7, "title": "Камінний господар", "author": "Леся Українка", "price": 210.00, "coverUrl": "/images/kaminnyi-hospodar.jpg", "publisher": "Фоліо"},
    {"id": 8, "title": "Захар Беркут", "author": "Іван Франко", "price": 260.00, "coverUrl": "/images/zakhar-berkut.jpg", "publisher": "Фоліо"},
    {"id": 9, "title": "Перехресні стежки", "author": "Іван Франко", "price": 310.00, "coverUrl": "/images/perekhresni-stezhky.jpg", "publisher": "Фоліо"},
    {"id": 10, "title": "Гайдамаки", "author": "Тарас Шевченко", "price": 230.00, "coverUrl": "/images/haidamaky.jpg", "publisher": "А-БА-БА-ГА-ЛА-МА-ГА"}
  ],
  "page": 1,
  "size": 5,
  "totalElements": 25,
  "totalPages": 5
}
```

SQL (профіль `sqllog`): один запит із `LEFT JOIN` (без N+1) і count:
```
select b1_0.id, ..., p1_0.id, p1_0.city, p1_0.name, ... from books b1_0
  left join publishers p1_0 on p1_0.id=b1_0.publisher_id order by b1_0.id offset ? rows fetch first ? rows only
select count(b1_0.id) from books b1_0
```

## 2. Сортування

```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "size=3" --data-urlencode "sort=price,desc"
```
```json
{
  "content": [
    {"id": 3, "title": "Дюна", "author": "Френк Герберт", "price": 450.00, "coverUrl": "/images/dune.jpg", "publisher": "Клуб Сімейного Дозвілля"},
    {"id": 25, "title": "Сто років самотності", "author": "Габріель Гарсія Маркес", "price": 420.00, "coverUrl": "/images/sto-rokiv.jpg", "publisher": "Віват"},
    {"id": 5, "title": "Фундація", "author": "Айзек Азімов", "price": 390.00, "coverUrl": "/images/foundation.jpg", "publisher": "Клуб Сімейного Дозвілля"}
  ],
  "page": 0, "size": 3, "totalElements": 25, "totalPages": 9
}
```

## 3. Повнотекстовий пошук

### Кілька слів — між ними «І»
```bash
curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=Агата Крісті"
```
```json
[
  {"id": 20, "title": "Вбивство у «Східному експресі»", "author": "Агата Крісті", "price": 290.00, "coverUrl": "/images/skhidnyi-ekspres.jpg", "publisher": "Наш Формат"},
  {"id": 21, "title": "І не лишилось жодного", "author": "Агата Крісті", "price": 280.00, "coverUrl": "/images/zhodnoho.jpg", "publisher": "Наш Формат"}
]
```

```bash
curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=лісова пісня"
```
```json
[
  {"id": 6, "title": "Лісова пісня", "author": "Леся Українка", "price": 220.00, "coverUrl": "/images/lisova-pisnia.jpg", "publisher": "А-БА-БА-ГА-ЛА-МА-ГА"}
]
```

### Слово, а не підрядок
```bash
curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=пісн"
```
```json
[]
```

### Релевантність (`ts_rank`) і тригер
Додаємо книгу, у якої слово «роман» є в **назві** (вага A). Тригер одразу заповнює `search_vector`:
```bash
curl -X POST "http://localhost:8080/api/books" -H "Content-Type: application/json" \
  -d '{"title":"Роман про Київ","author":"Тест Автор","price":199.90,"year":2024,"genre":"Роман","pages":150,"publisherId":3}'
```
```json
{"id": 26, "title": "Роман про Київ", "author": "Тест Автор", "price": 199.90, "year": 2024, "genre": "Роман", "pages": 150,
 "coverUrl": null, "description": null, "publisher": {"id": 3, "name": "Фоліо", "city": "Харків"}}
```
```bash
curl -G "http://localhost:8080/api/books/search" --data-urlencode "q=роман"
```
Нова книга (слово в назві) — **перша**; у решти «роман» є лише в описі (вага C, `ts_rank = 0.1216`):
```
26 Роман про Київ                     | Фоліо
 2 Тигролови                          | Фоліо
 9 Перехресні стежки                  | Фоліо
11 Місто                              | Віват
13 Інтернат                           | Видавництво Старого Лева
14 Ворошиловград                      | Видавництво Старого Лева
16 Чорна рада                         | Віват
17 Маруся Чурай                       | А-БА-БА-ГА-ЛА-МА-ГА
18 Записки українського самашедшого   | А-БА-БА-ГА-ЛА-МА-ГА
```
SQL пошуку — 2 запити (id за рангом, потім книги з видавництвами одним JOIN):
```
SELECT id FROM books WHERE search_vector @@ plainto_tsquery('simple', ?)
  ORDER BY ts_rank(search_vector, plainto_tsquery('simple', ?)) DESC, id LIMIT 50
select b1_0.id, ..., p1_0.name, ... from books b1_0 left join publishers p1_0 on p1_0.id=b1_0.publisher_id
  where b1_0.id in (?,?,?,?,?,?,?,?,?)
```

### Без параметра `q` → 400
```bash
curl "http://localhost:8080/api/books/search"
```
```json
{"status": 400, "error": "Bad Request", "message": "Не передано обов'язковий параметр 'q'", "details": []}
```

## 4. Фільтри

### За жанром (+ сортування за ціною)
```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "genre=Фантастика" --data-urlencode "sort=price,asc"
```
```json
{
  "content": [
    {"id": 22, "title": "451° за Фаренгейтом", "author": "Рей Бредбері", "price": 270.00, "coverUrl": "/images/451.jpg", "publisher": "Клуб Сімейного Дозвілля"},
    {"id": 23, "title": "Марсіанські хроніки", "author": "Рей Бредбері", "price": 290.00, "coverUrl": "/images/marsianski-khroniky.jpg", "publisher": "Наш Формат"},
    {"id": 12, "title": "Я, робот", "author": "Айзек Азімов", "price": 340.00, "coverUrl": "/images/i-robot.jpg", "publisher": "Клуб Сімейного Дозвілля"},
    {"id": 5, "title": "Фундація", "author": "Айзек Азімов", "price": 390.00, "coverUrl": "/images/foundation.jpg", "publisher": "Клуб Сімейного Дозвілля"},
    {"id": 3, "title": "Дюна", "author": "Френк Герберт", "price": 450.00, "coverUrl": "/images/dune.jpg", "publisher": "Клуб Сімейного Дозвілля"}
  ],
  "page": 0, "size": 10, "totalElements": 5, "totalPages": 1
}
```

### За видавництвом (похідний метод `findByPublisherNameContainingIgnoreCase`)
```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "publisher=фоліо"
```
```json
{
  "content": [
    {"id": 2, "title": "Тигролови", "author": "Іван Багряний", "price": 280.00, "coverUrl": "/images/tyhrolovy.jpg", "publisher": "Фоліо"},
    {"id": 4, "title": "Тіні забутих предків", "author": "Михайло Коцюбинський", "price": 190.00, "coverUrl": "/images/tini.jpg", "publisher": "Фоліо"},
    {"id": 7, "title": "Камінний господар", "author": "Леся Українка", "price": 210.00, "coverUrl": "/images/kaminnyi-hospodar.jpg", "publisher": "Фоліо"},
    {"id": 8, "title": "Захар Беркут", "author": "Іван Франко", "price": 260.00, "coverUrl": "/images/zakhar-berkut.jpg", "publisher": "Фоліо"},
    {"id": 9, "title": "Перехресні стежки", "author": "Іван Франко", "price": 310.00, "coverUrl": "/images/perekhresni-stezhky.jpg", "publisher": "Фоліо"}
  ],
  "page": 0, "size": 10, "totalElements": 5, "totalPages": 1
}
```

### Автор + видавництво (`@Query` JPQL)
```bash
curl -G "http://localhost:8080/api/books/page" --data-urlencode "author=франко" --data-urlencode "publisher=фоліо"
```
```json
{
  "content": [
    {"id": 8, "title": "Захар Беркут", "author": "Іван Франко", "price": 260.00, "coverUrl": "/images/zakhar-berkut.jpg", "publisher": "Фоліо"},
    {"id": 9, "title": "Перехресні стежки", "author": "Іван Франко", "price": 310.00, "coverUrl": "/images/perekhresni-stezhky.jpg", "publisher": "Фоліо"}
  ],
  "page": 0, "size": 10, "totalElements": 2, "totalPages": 1
}
```

## 5. Видавництво в деталях книги і 404

```bash
curl "http://localhost:8080/api/books/1"
```
```json
{"id": 1, "title": "Кобзар", "author": "Тарас Шевченко", "price": 350.00, "year": 1840, "genre": "Поезія", "pages": 416,
 "coverUrl": "/images/kobzar.jpg", "description": "Збірка поетичних творів Тараса Шевченка.",
 "publisher": {"id": 2, "name": "А-БА-БА-ГА-ЛА-МА-ГА", "city": "Київ"}}
```

```bash
curl -X POST "http://localhost:8080/api/books" -H "Content-Type: application/json" \
  -d '{"title":"X","author":"Y","price":10,"genre":"Роман","publisherId":99}'
```
```json
{"status": 404, "error": "Not Found", "message": "Видавництво з id=99 не знайдено", "details": []}
```
