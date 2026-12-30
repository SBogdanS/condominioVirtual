# NOTES.md — Condomínio Virtual AI Assistant (Android)

## Текущее состояние
- **Статус проекта:** Выполнены Этапы 0–8 и фиксы после ревью Этапа 8 (авторизация с привязкой к устройству, объявления с прочтениями/реакциями/удалением админом, заявки с редактированием/удалением/реакциями, помощник жильцов, ИИ-агент администратора с инструментами чтения и записи включая `resetResidentCode` и `deleteResident`, 30-дневный кэш чатов, уведомления FCM и WorkManager, счётчики непрочитанных, защита от prompt injection `untrusted_data`, обработчик потери доступа `handleAccessDenied` во всех репозиториях включая все методы `AdminRepository`, экран и правила RGPD `config/privacy`, флаг `ADMIN_AGENT_SHARES_RESIDENT_NAMES` во всех форматтерах ответов для Gemini, обезличенный лог `deleteResident` и очистка `readBy`/`reactions` при удалении жильца, ревизия чтений Firestore).
- **Остающиеся ручные шаги владельца:**
  1. Опубликовать итоговые правила в **Firebase Console ➔ Firestore Database ➔ Rules** (из файла `firestore.rules` — обновлены ветки `update` для `avisos` и `ocorrencias` для RGPD-очистки `readBy`/`reactions`).
  2. Создать документ **`config/privacy`** в Firestore с полем `text` (содержащим текст политики конфиденциальности).
  3. Все жильцы и администратор должны **один раз заново войти своим кодом** (у старых документов `users/{uid}` нет `deviceHash`).
  4. Зарегистрировать отладочный SHA-256 ключ в **App Check** при необходимости.
  5. Для удаления папки `.idea/` из отслеживания Git выполните вручную команду: `git rm -r --cached .idea`
- **Следующие шаги:** Приложение полностью готово к тестированию и эксплуатации на бесплатном тарифе Firebase Spark. При желании дополнительно скрыть имена авторов `ocorrencias` и `avisos.readBy` от остальных жильцов см. план миграции ниже.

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
  7. `Privacidade` (Политика конфиденциальности и перечень данных)

---

## Что сделано

### Etapa 0–7:
- [x] Авторизация по кодам приглашения (`residents/{code}`) с привязкой к единственному устройству (`bindings/{code}`).
- [x] Лента объявлений `Avisos` с прочтениями, реакциями и удалением.
- [x] Заявки `Ocorrências` с фотографиями (Base64 JPEG <350 КБ), реакциями, редактированием и удалением.
- [x] Помощник жильцов на Gemini (`Firebase AI Logic`) с доступом только для чтения.
- [x] Агент администратора с Function Calling (чтение и запись данных здания, включая `resetResidentCode` и `unbindDevice`).
- [x] Уведомления FCM (ручная рассылка) и WorkManager (автоматические фоновые проверки).
- [x] Счётчики непрочитанных на карточках `Avisos` и `Ocorrências` на главном экране.
- [x] Локальный кэш чатов на 30 дней (`ChatCacheStore`).
- [x] Защита агентов от prompt injection через обёртку `{"untrusted_data": ...}`.

### Etapa 8 (Безопасность, RGPD и Аудит чтений Firestore):
- [x] **Часть A: Общий обработчик потери доступа (`handleAccessDenied`)**:
  * При перехвате `PERMISSION_DENIED` репозиториями/вьюмоделями выполняется проверочное чтение `config/app`. Если оно также возвращает отказ, сессия завершается (`signOut()`), кэш очищается, а на экране входа отображается баннер: `«A sua sessão foi terminada. Contacte a administração.»`. Ошибки сети (`UNAVAILABLE`) игнорируются.
- [x] **Часть B: Конфиденциальность и RGPD**:
  * Создан экран **«Privacidade»** (`PrivacyScreen` и `PrivacyViewModel`), доступный со страницы входа и с главного экрана. Отображает текст из Firestore (`config/privacy`) или заглушку, а также официальный перечень обрабатываемых данных на португальском (`pt-PT`).
  * Добавлено публичное правило чтения `config/privacy` в `firestore.rules`.
  * В оба чата добавлена постоянная подсказка: `«As mensagens são processadas pelo Google Gemini. Não partilhe dados pessoais sensíveis.»`.
  * Добавлен флаг `AppConfig.ADMIN_AGENT_SHARES_RESIDENT_NAMES = true` для управления отправкой имён жильцов в Gemini.
- [x] **Часть C: Удаление данных жильца (право на стирание — `deleteResident`)**:
  * Новое действие агента администратора `deleteResident(name, apartment)` с карточкой подтверждения.
  * Пакетное удаление (`WriteBatch` порциями до 450 операций): карточка жильца в `residents`, привязка в `bindings`, учётные записи `users`, а также все заявки `ocorrencias` и фотографии в `ocorrenciasFotos`. Первая пачка удаляет карточку жильца.
  * Правила Firestore дополнены условием `!existsAfter(...)` для безопасного каскадного удаления заявок.
- [x] **Часть D: Аудит расхода чтений Firestore (Ревизия)**:
  * Составлена сводная таблица периодических запросов и подписок в `NOTES.md`.
  * Интервал воркера вынесен в `AppConfig.NOTIFICATION_INTERVAL_MINUTES = 15`.
- [x] **Часть E: Фиксы после ревью Этапа 8**:
  * Флаг `ADMIN_AGENT_SHARES_RESIDENT_NAMES` теперь учитывается во **всех** форматтерах `AdminReadToolFormatter`: `residentsResponse` (`name`), `avisosResponse` (`authorName`), `ocorrenciasResponse` (`residentName`) и `adminLogResponse` (`summary`). При `false` имена и сырой `summary` не отправляются в Gemini.
  * Запись `adminLog` в `deleteResident` обезличена (без имени, квартиры и кода приглашения): `"Eliminada conta de morador e respetivos dados (RGPD)"`.
  * Во все методы `FirestoreAdminRepository` (`createResident`, `findResidents`, `setResidentActive`, `resetResidentCode`, `saveKnowledge`, `setWhatsappUrl`, `writeLog`, а также ранее добавленные `unbindDevice` и `deleteResident`) добавлены `catch (e: CancellationException) { throw e }` и вызов `if (AuthMessages.isPermissionDenied(e)) onAccessDenied()`.
  * При `deleteResident` дополнительно очищаются ключи удаляемого `residentCode` из `avisos.readBy`, `avisos.reactions` и из `ocorrencias.reactions` в чужих заявках (через `FieldPath.of(..., trimmedCode)` и `FieldValue.delete()`).
  * В `firestore.rules` для `avisos/{id}` и `ocorrencias/{id}` добавлены узкие ветки `allow update` для `isAdmin()` только на **удаление** ключей в `readBy`/`reactions` (`addedKeys().size() == 0 && changedKeys().size() == 0`). **Ограничение Firestore Rules:** язык правил не позволяет извлечь элемент из `Set` (`diff().removedKeys()`), чтобы проверить `!existsAfter(residents/$(deletedCode))` для произвольного удалённого ключа, поэтому администратору запрещено добавлять или менять чужие значения, разрешено лишь удалять ключи.
  * **Проверена защита от регрессий:** `role = "user"` в `AdminAgentRepository.kt`, удаление старых `residents/{oldCode}` и `bindings/{oldCode}` в `resetResidentCode`, `deleteAviso`, реакции в `Ocorrências`, `unbindDevice`, флаг `vinculado`, `entryDecorators` в обеих ветках `Navigation.kt`.

### План миграции (опционально): скрытие авторов заявок и `readBy` от остальных жильцов
Сейчас `ocorrencias` (`residentName`, `residentCode`, `apartment`) и `avisos.readBy` читаются всеми жильцами. Чтобы не ломать существующие данные и не выполнять миграцию молча, схема не менялась. Если потребуется полная приватность между жильцами:
1. Вынести `residentName` (и при необходимости `apartment`) в коллекцию `ocorrenciasMeta/{id}` с правилом `allow read: if isAdmin() || resource.data.residentCode == myCode()`.
2. Вынести `readBy` объявлений в `avisosReadBy/{avisoId}` с правилом `allow read: if isAdmin()` (а личную отметку «прочитано» хранить либо на устройстве, либо в `avisosReadBy/{avisoId}/readers/{myCode}` с доступом для владельца кода и админа).
3. Выполнить одноразовый скрипт/действие администратора для переноса полей из существующих документов, затем обновить UI и `firestore.rules` (и убрать чувствительные поля из общих документов).
4. Учесть рост числа чтений на тарифе Spark (особенно для экрана администратора).

---

## Ревизия расхода чтений Firestore (Таблица для 15 жильцов)

| Источник запроса / Подписки | Где находится / Частота | Ли по одному полю? | Примерный расход чтений в сутки (при 15 жильцах) |
| :--- | :--- | :--- | :--- |
| **Подписка на ленту `avisos`** | `AvisosScreen` (при открытии экрана) | Да (`orderBy` с `.limit()`) | ~150 чтений (при активном открытии) |
| **Подписка на `ocorrencias` (Админ)** | `HomeScreen` (счётчик `recebida`) | Да (`whereEqualTo`) | ~100 чтений |
| **Подписка на `ocorrencias` (Жилец)** | `HomeScreen` (счётчик обновлений) | Да (`whereEqualTo`) | ~150 чтений |
| **Фоновый воркер `NotificationWorker`** | Каждые 15 минут (`15 мин`) | Да (`limit(5)`, `whereEqualTo`) | ~4 300 чтений (при 96 запусках в сутки) |
| **Проверка автологина (`checkAutoLogin`)** | При старте приложения | Да (по ID документов) | ~30 чтений |
| **Чат помощника жильцов** | Загрузка `knowledge` и `config/app` | Да (все документы коллекции) | ~75 чтений |
| **Итого расчетный расход:** | | | **~4 805 чтений в сутки** (укладывается в бесплатный лимит Spark в 50 000 чтений в сутки). |

---

## Настройка Firebase и Правила Firestore

### 1. Опубликовать правила Firestore
Скопируйте полное содержимое файла `firestore.rules` в **Firebase Console ➔ Firestore Database ➔ Rules** и нажмите **Publish**.

### 2. Создать документ `config/privacy`
В Firestore создайте документ **`config/privacy`** с полем `text` (string), содержащим текст политики конфиденциальности.
