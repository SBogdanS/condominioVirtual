# NOTES.md — Condomínio Virtual AI Assistant (Android)

## Текущее состояние
- **Статус проекта:** Выполнены Этапы 0–6 (Авторизация, Объявления, Заявки, Помощник на Gemini, ИИ-агент администратора с Function Calling, Генерация кодов, Уведомления FCM и WorkManager, Счётчики на карточках, Защита от prompt injection `untrusted_data`).
- **Сборка и Тесты:** Все 73 unit-теста успешно пройдены (`./gradlew assembleDebug testDebugUnitTest`).
- **Остающиеся ручные шаги владельца:**
  1. Опубликовать итоговые правила в **Firebase Console ➔ Firestore Database ➔ Rules** (из файла `firestore.rules`).
  2. Зарегистрировать отладочный SHA-256 ключ в **App Check** при необходимости.
  3. Для удаления папки `.idea/` из отслеживания Git выполните вручную команду: `git rm -r --cached .idea`
- **Следующие шаги:** Приложение готово к тестированию и эксплуатации на бесплатном тарифе Firebase Spark.

---

## Источник дизайна (Stitch)
- **Проект:** Condomínio Virtual AI Assistant (`6015968538863720291`)
- **Дизайн-система:** *AI Asistente Condomínio Virtual* — Material 3 (Light Mode), крупная читабельная типографика, цели касания не менее `56.dp`, контурные границы `1.dp` (`#AAB4B7`) поверх мягких тональных поверхностей, язык интерфейса — европейский португальский (`pt-PT`).
- **Экраны:**
  1. `Entrar (Login)` (`node_7927170726639397169`)
  2. `Início (Home)` (`node_6549146486512760210`)
  3. `Assistente do condomínio` (`node_4859927681700112787`)
  4. `Avisos` (Лента объявлений)
  5. `Ocorrências` (Список, подача заявки и карточка деталей)
  6. `Administração` (Чат администратора с ИИ-агентом)

---

## Что сделано

### Etapa 0–5:
- [x] Создан нативный Android-проект (`Jetpack Compose` + `Material 3` + `Navigation 3`) на Kotlin.
- [x] Авторизация по кодам приглашения (`residents/{code}`) с ролями `resident` и `admin`.
- [x] Лента объявлений `Avisos` с публикацией для `admin` и прочтениями.
- [x] Заявки `Ocorrências` с фотографиями (Base64 JPEG <350 КБ), предупреждением о дубликатах, изменением и удалением.
- [x] Помощник жильцов на Gemini Developer API (`Firebase AI Logic`, модель `gemini-1.5-flash`).
- [x] Агент администратора с **Function Calling** (`addResident`, `setResidentActive`, `saveKnowledge`, `setWhatsappUrl`, `publishAviso`).

### Etapa 6 (Управление кодами, Уведомления, Счётчики, Защита данных):
- [x] **Часть A: Новая функция агента `resetResidentCode`**:
  * Пакетная запись `WriteBatch`: создание нового `residents/{newCode}` и деактивация старого `residents/{oldCode}` (`active = false`).
  * Генерация 8-символьного кода через `InvitationCodeGenerator` (`SecureRandom`, алфавит без путающихся символов) с проверкой коллизий до 5 попыток.
  * Отображение нового кода администратору в диалоге с кнопкой «Copiar código». Код не передаётся в модель Gemini и в `adminLog`.
- [x] **Часть B: Бесплатные Push-уведомления (FCM + WorkManager)**:
  * **B1 (FCM)**: Ручные срочные рассылки из консоли Firebase (`firebase-messaging`, подписка на тему `all` при входе, отписка при выходе, сервис `MyFirebaseMessagingService`, канал `avisos`, запрос разрешения `POST_NOTIFICATIONS` на Android 13+).
  * **B2 (WorkManager)**: Автоматические регулярные локальные проверки раз в 15 минут (`NotificationWorker`, `NotificationPlanner`). Проверка новых объявлений и обновлений заявок без составных индексов Firestore. Не показывает уведомления, если приложение на переднем плане.
- [x] **Часть C: Счётчики на карточке «Ocorrências»**:
  * Индикатор новых заявок на карточке `Ocorrências` на главном экране (для `admin`: кол-во заявок `recebida`; для `resident`: кол-во собственных заявок, обновлённых после последнего открытия).
  * Хранение времени последнего открытия в `UnreadBadgeStore` (`SharedPreferences`).
- [x] **Часть D: Защита агентов от prompt injection (`untrusted_data`)**:
  * Тексты жильцов оборачиваются в структуру `{"untrusted_data": ...}` с обрезкой до 300 символов (`UntrustedDataWrapper`).
  * В системные инструкции обоих агентов добавлено правило защиты от инструкций жильцов.
- [x] **Часть E: Уборка и тесты**:
  * Добавлен `/.idea/` в `.gitignore`.
  * Написаны unit-тесты (`NotificationPlannerTest`, `UntrustedDataWrapperTest`, `InvitationCodeGeneratorTest`, `AdminRepositoryTest`, `AdminChatViewModelTest`). Всего пройден 73 unit-тест.

---

## Настройка Firebase и Правила Firestore

### 1. Опубликовать правила Firestore
Скопируйте полное содержимое файла `firestore.rules` в **Firebase Console ➔ Firestore Database ➔ Rules** и нажмите **Publish**.

### 2. Структура коллекций:
* **`residents/{code}`**: `name`, `apartment`, `active`, `role`.
* **`config/app`**: `whatsappGroupUrl`, `assistantModel`.
* **`knowledge/{id}`**: `title`, `text`, `order`.
* **`avisos/{id}`**: `title`, `body`, `authorName`, `createdAt`.
* **`ocorrencias/{id}`**: `category`, `location`, `description`, `urgent`, `hasPhoto`, `status`, `residentCode`, `residentName`, `apartment`, `createdAt`, `updatedAt`, `adminNote`.
* **`adminLog/{id}`**: `action`, `summary`, `createdAt`.
