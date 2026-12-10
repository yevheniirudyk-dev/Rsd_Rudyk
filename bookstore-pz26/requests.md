# Запити до API — ПЗ 2.6 (рецензії в MongoDB)

Реальні відповіді застосунку (`docker compose up -d` → `./mvnw spring-boot:run`).
У PowerShell пишіть `curl.exe`; JSON у `-d` зручніше передавати з Git Bash або IntelliJ HTTP Client.
Книга з id=6 — «Лісова пісня» (з міграцій Liquibase).

## 1. Додати рецензію → 201
```bash
curl -X POST http://localhost:8080/api/books/6/reviews -H "Content-Type: application/json" \
  -d '{"reader":"Олена","rating":5,"text":"Найкраща драма-феєрія: Мавка тут жива, а не шкільна.","tags":["сюжет","Для школи"],"spoiler":false}'
```
```json
{"id":"6b1a8a7fabe6b37eb39cbc1f","bookId":6,"reader":"Олена","rating":5,
 "text":"Найкраща драма-феєрія: Мавка тут жива, а не шкільна.","tags":["сюжет","для школи"],
 "spoiler":false,"createdAt":"2026-12-10T11:18:23.302974229Z","replies":[]}
```
`id` згенерувала MongoDB (ObjectId); мітки нормалізовано в нижній регістр.

```bash
curl -X POST http://localhost:8080/api/books/6/reviews -H "Content-Type: application/json" \
  -d '{"reader":"Ігор","rating":3,"text":"Фінал сумний, перечитувати не буду.","tags":["фінал"],"spoiler":true}'
```
```json
{"id":"6b1a8a7fabe6b37eb39cbc20","bookId":6,"reader":"Ігор","rating":3,"text":"Фінал сумний, перечитувати не буду.",
 "tags":["фінал"],"spoiler":true,"createdAt":"2026-12-10T11:18:23.366426687Z","replies":[]}
```

## 2. Перелік — найновіші спершу
```bash
curl http://localhost:8080/api/books/6/reviews
```
```json
[
  {"id":"6b1a8a7fabe6b37eb39cbc20","bookId":6,"reader":"Ігор","rating":3,"text":"Фінал сумний, перечитувати не буду.",
   "tags":["фінал"],"spoiler":true,"createdAt":"2026-12-10T11:18:23.366Z","replies":[]},
  {"id":"6b1a8a7fabe6b37eb39cbc1f","bookId":6,"reader":"Олена","rating":5,"text":"Найкраща драма-феєрія: Мавка тут жива, а не шкільна.",
   "tags":["сюжет","для школи"],"spoiler":false,"createdAt":"2026-12-10T11:18:23.302Z","replies":[]}
]
```

## 3. Похідні методи: фільтр за оцінкою і за міткою
```bash
curl "http://localhost:8080/api/books/6/reviews?minRating=4"
curl -G "http://localhost:8080/api/books/6/reviews" --data-urlencode "tag=сюжет"
```
Обидва повертають лише рецензію Олени:
```json
[{"id":"6b1a8a7fabe6b37eb39cbc1f","bookId":6,"reader":"Олена","rating":5, "...": "...", "tags":["сюжет","для школи"],"replies":[]}]
```

## 4. Вкладений документ: відповідь на рецензію → 201
```bash
curl -X POST http://localhost:8080/api/reviews/6b1a8a7fabe6b37eb39cbc1f/replies -H "Content-Type: application/json" \
  -d '{"author":"Марта","text":"Згодна, Мавка — найкращий образ!"}'
```
```json
{"id":"6b1a8a7fabe6b37eb39cbc1f","bookId":6,"reader":"Олена","rating":5, "...": "...",
 "replies":[{"author":"Марта","text":"Згодна, Мавка — найкращий образ!","createdAt":"2026-12-10T11:18:23.506254241Z"}]}
```

## 5. Запит за вкладеним полем `replies.author`
```bash
curl -G "http://localhost:8080/api/reviews" --data-urlencode "replyAuthor=марта"
```
```json
[{"id":"6b1a8a7fabe6b37eb39cbc1f","reader":"Олена", "...": "...",
  "replies":[{"author":"Марта","text":"Згодна, Мавка — найкращий образ!","createdAt":"2026-12-10T11:18:23.506Z"}]}]
```

## 6. Оновлення → 200
```bash
curl -X PUT http://localhost:8080/api/reviews/6b1a8a7fabe6b37eb39cbc1f -H "Content-Type: application/json" \
  -d '{"reader":"Олена","rating":4,"text":"Після другого прочитання — 4 з 5.","tags":["сюжет"],"spoiler":false}'
```
```json
{"id":"6b1a8a7fabe6b37eb39cbc1f","bookId":6,"reader":"Олена","rating":4,"text":"Після другого прочитання — 4 з 5.",
 "tags":["сюжет"],"spoiler":false,"createdAt":"2026-12-10T11:18:23.302Z",
 "replies":[{"author":"Марта","text":"Згодна, Мавка — найкращий образ!","createdAt":"2026-12-10T11:18:23.506Z"}]}
```
`createdAt` і відповіді збереглися.

## 7. Видалення → 204, повторно → 404
```bash
curl -i -X DELETE http://localhost:8080/api/reviews/6b1a8a7fabe6b37eb39cbc20
```
```
HTTP/1.1 204
```
```json
{"status":404,"error":"Not Found","message":"Рецензію з id=6b1a8a7fabe6b37eb39cbc20 не знайдено","details":[]}
```

## 8. Рецензія до неіснуючої книги → 404 (узгодженість сховищ)
```bash
curl -X POST http://localhost:8080/api/books/999/reviews -H "Content-Type: application/json" \
  -d '{"reader":"X","rating":5,"text":"Y"}'
```
```json
{"status":404,"error":"Not Found","message":"Книгу з id=999 не знайдено","details":[]}
```

## 9. Порожній текст / оцінка поза 1..5 → 400
```bash
curl -X POST http://localhost:8080/api/books/6/reviews -H "Content-Type: application/json" \
  -d '{"reader":"","rating":9,"text":"  "}'
```
```json
{"status":400,"error":"Bad Request","message":"Помилка валідації вхідних даних",
 "details":["rating: Оцінка від 1 до 5","reader: Ім'я читача не може бути порожнім","text: Текст рецензії не може бути порожнім"]}
```
```bash
curl "http://localhost:8080/api/books/6/reviews?minRating=9"
```
```json
{"status":400,"error":"Bad Request","message":"Некоректний параметр запиту","details":["minRating: Оцінка від 1 до 5"]}
```

## 10. Видалення книги прибирає її рецензії в Mongo
```bash
curl -X POST http://localhost:8080/api/books/10/reviews -H "Content-Type: application/json" -d '{"reader":"Тарас","rating":5,"text":"Класика"}'
docker exec bookstore-mongo mongosh bookstore --quiet --eval 'db.book_reviews.countDocuments({bookId:10})'   # 1
curl -i -X DELETE http://localhost:8080/api/books/10                                                         # 204
docker exec bookstore-mongo mongosh bookstore --quiet --eval 'db.book_reviews.countDocuments({bookId:10})'   # 0
```

## 11. Як документ виглядає в самій MongoDB
```bash
docker exec -it bookstore-mongo mongosh bookstore --eval 'db.book_reviews.findOne()'
docker exec -it bookstore-mongo mongosh bookstore --eval 'db.book_reviews.getIndexes()'
```
Індекси: `_id_` (автоматичний) і `bookId` (з `@Indexed`).
