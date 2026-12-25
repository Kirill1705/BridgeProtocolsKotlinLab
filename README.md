# Электронные протоколы бриджа

## Запуск

Нужны Docker и Compose. Встроенный DDS рассчитан на Linux x86-64. Из папки проекта:

```sh
cp .env.example .env
docker compose up --build -d
```

API: `http://localhost:8080/api`.
[Swagger UI](http://localhost:8080/api/swagger-ui/index.html).
Порты: приложение — 8080, PostgreSQL — 5432.
Остановка с сохранением данных: `docker compose down`.

Проверки с JDK 25 и Docker: `./gradlew test ktlintCheck`.
В IntelliJ IDEA откройте корень репозитория как Gradle-проект с JDK 25.
Конфигурация **Backend** в меню Run (`Alt+Shift+F10`) запускает весь Docker Compose. Логи сервисов видны в окне Run.

- `protocol-service` — REST, протоколы и PostgreSQL.
- `minimax-service` — расчёт DDS, приём заданий Kafka и сервер gRPC.
- `minimax-contracts` — форматы событий и общий контракт gRPC.

## Деплой на VPS

GitHub Actions запускает деплой при обновлении `main`, в том числе после мёрджа PR.
Образы собираются на GitHub, передаются по SSH и запускаются отдельным Compose-проектом на `177.1.188.63:8080`.

Для первого запуска добавьте переменную Actions `VPS_USER` с именем пользователя VPS,
у которого есть доступ к Docker Compose, и секрет `VPS_SSH_KEY` с приватным ключом для этого пользователя.
Публичный ключ должен быть в его `authorized_keys`. На сервере также нужен `openssl`.
При первом запуске пароли PostgreSQL генерируются и сохраняются в `~/.local/share/bridge-protocol-lab/.env`.

## Клиент для Android и Desktop

Запустите backend по инструкции выше. Клиент — отдельный Gradle-проект в `client/`. Используйте JDK 21 и Android SDK Platform 36. Путь к SDK можно указать через `ANDROID_HOME` или выбрать его в Android Studio.

В IntelliJ IDEA откройте корень репозитория и выберите **Android APK** или **Desktop** в меню Run (`Alt+Shift+F10`). Первая конфигурация собирает APK, вторая открывает Desktop-клиент. Для сборки APK можно также указать `sdk.dir` в локальном файле `client/local.properties`.

- **Desktop.** В папке `client/` выполните `./gradlew :composeApp:run`. Адрес сервера по умолчанию — `localhost:8080`.
- **Android.** Откройте `client/` в Android Studio и запустите конфигурацию `androidApp` на телефоне или эмуляторе. Для сборки APK из `client/` выполните `./gradlew :androidApp:assembleDebug`. Файл появится в `androidApp/build/outputs/apk/debug/androidApp-debug.apk`. Адрес для стандартного Android Emulator — `10.0.2.2:8080`.

В меню **Настройки** можно указать адрес и порт сервера, например `192.168.1.25:8080`, и выбрать тему. Чтобы сохранить изменения, нажмите **Применить**. По умолчанию используется светлая тема.

Вход в аккаунт не требуется. Чтобы добавить тестовых игроков, после запуска backend выполните из корня проекта `python3 scripts/seed-demo-users.py`. Повторный запуск пропустит существующих игроков. Для удалённого backend передайте его базовый URL с `/api` первым аргументом.

Сценарии и ручная проверка ошибок описаны в [USE_CASES.md](USE_CASES.md). Скриншоты находятся в [screens/](screens/).

Проверки клиента из `client/`:

```sh
./gradlew :composeApp:desktopTest :androidApp:assembleDebug ktlintCheck
```

## Ручки

Все пути относительно `/api`.

| Метод | Путь | Результат |
| --- | --- | --- |
| POST | `/users` | Создать пользователя, вернуть UUID и `201` |
| GET | `/users` | Все пользователи |
| GET | `/users/{userId}` | Пользователь по UUID |
| GET | `/users/by-surname?surname=Иванов` | Поиск по точной фамилии |
| GET | `/users/by-username?username=player` | Поиск по точному username |
| POST | `/boards` | Создать сдачу, вернуть ID и `201` |
| GET | `/boards` | Все сдачи |
| GET | `/boards/{boardId}` | Сдача по ID |
| DELETE | `/boards/{boardId}` | Удалить сдачу вместе с записями протокола и раскладом, `204` |
| POST | `/boards/{boardId}/deal` | Сохранить полный расклад и поставить расчёт в очередь, `202` |
| GET | `/boards/{boardId}/minimax` | Статус и результат последнего расчёта |
| POST | `/minimax/preview` | Рассчитать таблицу взяток сразу, без записи в БД |
| POST | `/boards/{boardId}/entries/{userId}/mp` | Записать результат и рассчитать MP |
| POST | `/boards/{boardId}/entries/{userId}/imps` | Записать результат и рассчитать IMP |
| GET | `/boards/{boardId}/entries` | Записи протокола с очками за контракты |
| GET | `/boards/{boardId}/entries/scores?countType=MP` | Все записи с зачётными очками. Допустимы `MP` и `IMP` |
| DELETE | `/boards/{boardId}/entries/{entryId}` | Удалить одну запись из протокола сдачи, `204` |

Тело создания пользователя: `{"username":"player","name":"Иван","surname":"Иванов"}`.
Создание сдачи: `{"number":1}`.
Запись результата: `{"contract":"4S","declarer":"N","lead":"cK","result":1}`.
`result` — отклонение от контракта; распасовка — `{"contract":"pass","result":0}`.
Повторная запись того же автора исправляет его результат.
У `/imps` есть необязательный параметр `throwAwayPercent` от 0 до 0.5
(не включая 0.5), по умолчанию 0.

## Расклад и минимакс

Для сохранения и предпросмотра тело одинаковое. Каждая рука записывается
в формате PBN, масти по порядку ♠.♥.♦.♣, десятка обозначается `T`.

```json
{
  "north": "AQ95.Q852.KQ4.Q4",
  "east": "KT4.J3.T9653.A97",
  "south": "876.AKT97.AJ8.J5",
  "west": "J32.64.72.KT8632"
}
```

- Сервис протоколов сохраняет расклад и исходящий запрос одной строкой в `board_deals`.
  Это его Outbox для топика `minimax.requests.v1`. Входящие результаты отмечаются
  в `minimax_result_inbox` в той же транзакции, в которой применяется результат.
- Сервис минимакса использует отдельную PostgreSQL. После расчёта он одной
  транзакцией отмечает запрос в `calculation_inbox` и сохраняет результат в
  `calculation_outbox` для топика `minimax.results.v1`. Уже обработанная версия
  расклада при повторной доставке пропускается.
- Оба публикатора отмечают запись отправленной после подтверждения Kafka.
- Предпросмотр вызывает `CalculateMinimax` по gRPC. Оба пути используют один рабочий
  поток DDS и ограниченную очередь, чтобы расчёты не перегружали сервис.
- Статус фонового расчёта — `PENDING`, `READY` или `FAILED`. При недоступном брокере
  задание ждёт отправки в БД. Предпросмотр ограничен дедлайном, недоступность
  решателя возвращает `503`, таймаут — `504`, ошибка DDS — `502`.
- При остановке сервисы дают активным операциям время завершиться. Kafka фиксирует входящее сообщение
  после транзакции в PostgreSQL. Неподтверждённое сообщение может прийти снова,
  а просроченный нативный вызов может занимать поток до возврата.
