# NOTES.md — Condomínio Virtual AI Assistant (Android)

## Текущее состояние
- **Статус проекта:** Выполнены Этапы 0–7 (авторизация с привязкой кода к одному телефону, объявления с прочтениями/реакциями/удалением админом, заявки с редактированием/удалением/реакциями, помощник жильцов, ИИ-агент администратора с 6 инструментами чтения + 7 инструментами записи включая `unbindDevice`, 30-дневный локальный кэш чатов, генерация кодов с удалением старой карточки, уведомления FCM и WorkManager с deep-link переходом, счётчики на карточках, защита от prompt injection `untrusted_data`).
- **Остающиеся ручные шаги владельца:**
  1. Опубликовать итоговые правила в **Firebase Console ➔ Firestore Database ➔ Rules** (из файла `firestore.rules`) **одновременно** с установкой новой сборки приложения (иначе старая версия приложения перестанет входить).
  2. Все жильцы и администратор должны **один раз заново войти своим кодом** (у старых документов `users/{uid}` нет `deviceHash`).
  3. Зарегистрировать отладочный SHA-256 ключ в **App Check** при необходимости.
  4. Для удаления папки `.idea/` из отслеживания Git выполните вручную команду: `git rm -r --cached .idea`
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
- [x] Лента объявлений `Avisos`: публикация и удаление для `admin` (с диалогом подтверждения), отметки прочтения (`readBy`), диалог «Quem leu o aviso» для администратора, реакции-эмодзи (`👍`, `❤️`, `👌`, `🙏`, `👀`), кнопка «Marcar lidos» и красная подсветка непрочитанных.
- [x] Заявки `Ocorrências`: фотографии (Base64 JPEG <350 КБ), предупреждение о дубликатах, реакции-эмодзи (`👍`, `❤️`, `👌`, `🙏`, `👀`) в карточке деталей и счётчики реакций в списке, редактирование автором (пока не решена), удаление автором (после статуса `resolvida`), удаление админом спустя 7 дней после `resolvedAt` (вместе с фото в `ocorrenciasFotos`).
- [x] Помощник жильцов на Gemini (`Firebase AI Logic`, основная модель `gemini-4-hydrogen`, резервная `gemini-3.5-flash-lite`) с доступом **только для чтения** к базе знаний, ссылке WhatsApp, свежим `avisos` и обезличенным `ocorrencias`.
- [x] Агент администратора с **Function Calling** (`FunctionResponsePart` отправляется с `role = "user"` для совместимости с Gemini Developer API):
  * **6 инструментов чтения** (`AdminDatabaseReader`, автовыполнение без подтверждения, коды приглашений никогда не передаются в LLM): `listResidents(query?)`, `listKnowledge`, `listAvisos`, `listOcorrencias`, `getConfig`, `listAdminLog`.
  * **6 инструментов записи** (с карточкой подтверждения): `addResident`, `setResidentActive`, `resetResidentCode`, `saveKnowledge`, `setWhatsappUrl`, `publishAviso`.

### Etapa 6 (Управление кодами, Уведомления, Счётчики, Защита данных):
- [x] **Часть A: Новая функция агента `resetResidentCode`**:
  * Пакетная запись `WriteBatch`: создание нового `residents/{newCode}` и автоматическое удаление старой карточки `residents/{oldCode}` (`batch.delete`, в правилах запрещено удалять админов).
  * Генерация 8-символьного кода через `InvitationCodeGenerator` (`SecureRandom`, алфавит без путающихся символов) с проверкой коллизий до 5 попыток.
  * Отображение нового кода администратору в диалоге с кнопкой «Copiar código». Код не передаётся в модель Gemini и в `adminLog`.
- [x] **Часть B: Бесплатные Push-уведомления (FCM + WorkManager)**:
  * **B1 (FCM)**: Ручные срочные рассылки из консоли Firebase (`firebase-messaging`, подписка на тему `all` при входе, отписка при выходе, сервис `MyFirebaseMessagingService`, канал `avisos`, запрос разрешения `POST_NOTIFICATIONS` на Android 13+).
  * **B2 (WorkManager)**: Автоматические регулярные локальные проверки раз в 15 минут (`NotificationWorker`, `NotificationPlanner`). Проверка новых объявлений и обновлений заявок без составных индексов Firestore.
  * **B3 (Deep-link в `MainActivity`)**: Обработка `navigate_to` из уведомления в `onCreate()` и `onNewIntent()` с передачей `initialNavigateTo` в `MainNavigation()`.
- [x] **Часть C: Счётчики и индикаторы на главном экране (`HomeScreen`)**:
  * Карточка **`Avisos`**: красная подсветка, красная рамка, бейдж с числом непрочитанных объявлений и подпись «N aviso(s) novo(s) por ler».
  * Карточка **`Ocorrências`**: счётчик новых заявок (для `admin`: кол-во заявок `recebida`; для `resident`: кол-во собственных заявок, обновлённых после последнего открытия). Хранение времени последнего открытия в `UnreadBadgeStore` (`SharedPreferences`).
  * Корректное снятие Firestore `SnapshotListener` в `DisposableEffect`.
- [x] **Часть D: Защита агентов от prompt injection (`untrusted_data`)**:
  * Тексты жильцов (описания и примечания в `ocorrencias`) оборачиваются в структуру `{"untrusted_data": ...}` с обрезкой до 300 символов (`UntrustedDataWrapper`).
  * Административные документы базы знаний (`knowledge`) и `avisos` больше не обрезаются по 300 символов — они передаются полностью в пределах общих лимитов секций (`MAX_KNOWLEDGE_CHARS = 30000`, `MAX_AVISOS_CHARS = 8000`).
  * В системные инструкции обоих агентов добавлено правило защиты от инструкций жильцов.
- [x] **Часть E: Кэш чатов на 30 дней (`ChatCacheStore`)**:
  * Локальное JSON-хранилище (`FileChatCacheStore` в `filesDir/chat_cache/`) отдельно для каждого пользователя и отдельно для чата жильца и чата администратора с автоочисткой сообщений старше 30 дней.
  * Подключено в `AssistantChatViewModel` и `AdminChatViewModel` (с изоляцией через `InMemoryChatCacheStore` по умолчанию в тестах).
  * При публикации объявления через агента админа (`publishAviso`) передаются `authorCode` и `authorApartment`, чтобы автор сразу отмечался прочитавшим; при отмене действия в `AdminChatScreen` передаётся `action.functionName`.
- [x] **Часть F: Уборка и тесты**:
  * Убраны тестовые данные (`TEST_DATA`) из приветствия чата в `CondominioRepository.kt`.
  * Добавлен `/.idea/` в `.gitignore`.
  * Покрыты unit-тестами все модули (`AdminAgentRepositoryTest`, `AdminChatViewModelTest`, `SystemInstructionBuilderTest`, `ChatCacheStoreTest`, `AvisosViewModelTest`, `OcorrenciaDetailViewModelTest`, `NotificationPlannerTest`, `UntrustedDataWrapperTest`, `InvitationCodeGeneratorTest`, `AdminRepositoryTest`, `DeviceHashUtilTest`, `AuthRepositoryDeviceBindingTest`).

### Etapa 7 (Код приглашения работает только на одном телефоне):
- [x] **Хеш устройства (`util/DeviceBindingHelper.kt`)**:
  * `SHA-256(ANDROID_ID + ":" + код + ":condominiovirtual")`, 64 символа hex в нижнем регистре. Сам `ANDROID_ID` нигде не сохраняется и не логируется — в Firestore пишется только хеш.
  * Если `Settings.Secure.ANDROID_ID` пустой или равен известному дефектному значению `9774d56d682e549c`, генерируется и сохраняется случайный UUID в `SharedPreferences` (`device_binding_prefs`). **Ограничение:** при переустановке на таком устройстве запасной UUID сменится и потребуется снятие привязки администратором.
- [x] **Логика входа и коллекция `bindings/{code}` (`AuthRepository.kt`, `MainActivity.kt`, `Navigation.kt`, `LoginScreen.kt`)**:
  * **Попытка А (первый вход):** `WriteBatch` создаёт `users/{uid}` (`residentCode`, `deviceHash`) и `bindings/{code}` (`deviceHash`).
  * **Попытка Б (повторный вход / переустановка на том же телефоне):** при `PERMISSION_DENIED` на А записывается только `users/{uid}`; правила пропускают, если `deviceHash` совпадает с `bindings/{code}`.
  * Если и Б отклонена с `PERMISSION_DENIED`: `signOut()`, очистка локального кэша и ошибка `«Este código já está a ser utilizado noutro telemóvel. Peça à administração para o libertar.»`.
  * **Проверка сессии при запуске (`checkAutoLogin`):** после загрузки профиля делается пробное чтение `config/app` (доступно только при действующем `isResident()` с `bindingOk()`). При `PERMISSION_DENIED` — `signOut()`, очистка кэша и баннер на экране входа `«A sua sessão foi terminada. Contacte a administração.»`. При отсутствии сети жилец остаётся в приложении с кэшированным профилем (`SharedPrefsSessionCacheStore`).
- [x] **Правила Firestore (`firestore.rules`)**:
  * Добавлены `myDeviceHash()` и `bindingOk()`, `isResident()` усилена условием `bindingOk()`.
  * В `users/{uid}` разрешены только поля `['residentCode', 'deviceHash']` (строка длиной 64), со сверкой через `get`/`getAfter` с `bindings/{residentCode}`.
  * В `bindings/{code}`: `allow get: if isAdmin(); allow list: if false; allow create` (только в одном `WriteBatch` с `users/{uid}` для активного жильца); `allow update: if false; allow delete: if isAdmin();`.
- [x] **Новое действие агента администратора `unbindDevice` и признак `vinculado`**:
  * `unbindDevice(name, apartment)` удаляет `bindings/{code}` и пишет действие в `adminLog` (без кодов и хешей), запрещено для `role == "admin"`. Карточка подтверждения: `«Libertar o telemóvel de <Nome>, <Apartamento>? O telemóvel atual perderá o acesso.»`, поддержаны статусы `ambiguous` и `not_found`.
  * `listResidents` проверяет `bindings/{code}` поштучно (так как `list` запрещён) и передаёт в модель только булево поле `vinculado` (без кодов и хешей).
  * `resetResidentCode` дополнительно удаляет старый `bindings/{oldCode}` в том же `WriteBatch`; новый код создаётся без привязки.

#### Порядок развёртывания Этапа 7 и ограничения:
- **Порядок:** опубликовать новые `firestore.rules` и установить новую сборку приложения нужно **одновременно** — после публикации правил все старые сессии перестанут работать (у старых `users/{uid}` нет `deviceHash`), и старая версия приложения входить не сможет. Каждый жилец и администратор должны один раз заново войти своим кодом.
- **Восстановление доступа администратора:** если администратор потеряет доступ к своему телефону, привязку можно снять вручную в **Firebase Console ➔ Firestore Database**, удалив документ `bindings/{код}`.
- **Ограничения `ANDROID_ID`:** значение может меняться при сбросе до заводских настроек и при смене ключа подписи (`debug` и `release` сборки дают разные значения). Поэтому привязка защищает от случайного совместного использования кода, а не от опытного злоумышленника с рутованным телефоном.

---

## Настройка Firebase и Правила Firestore

### 1. Опубликовать правила Firestore
Скопируйте полное содержимое файла `firestore.rules` в **Firebase Console ➔ Firestore Database ➔ Rules** и нажмите **Publish**.

### 2. Структура коллекций:
* **`residents/{code}`**: `name`, `apartment`, `active`, `role`.
* **`users/{uid}`**: `residentCode`, `deviceHash` (SHA-256 hex, 64 символа).
* **`bindings/{code}`**: `deviceHash` (SHA-256 hex, 64 символа; чтение запрещено жильцам, `list` запрещён всем).
* **`config/app`**: `whatsappGroupUrl`, `assistantModel`.
* **`knowledge/{id}`**: `title`, `text`, `order`.
* **`avisos/{id}`**: `title`, `body`, `authorName`, `createdAt`, `readBy`, `reactions`.
* **`ocorrencias/{id}`**: `category`, `location`, `description`, `urgent`, `hasPhoto`, `status`, `residentCode`, `residentName`, `apartment`, `createdAt`, `updatedAt`, `resolvedAt`, `adminNote`, `reactions`.
* **`ocorrenciasFotos/{id}`**: `data`, `residentCode`, `apartment`, `createdAt`.
* **`adminLog/{id}`**: `action`, `summary`, `createdAt`.
