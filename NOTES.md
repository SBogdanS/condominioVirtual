# NOTES.md — Condomínio Virtual AI Assistant (Android)

## Источник дизайна (Stitch)
- **Проект:** Condomínio Virtual AI Assistant (`6015968538863720291`)
- **Дизайн-система:** *AI Asistente Condomínio Virtual* — Material 3 (Light Mode), крупная читабельная типографика, цели касания не менее `56.dp`, контурные границы `1.dp` (`#AAB4B7`) поверх мягких тональных поверхностей, язык интерфейса — европейский португальский (`pt-PT`).
- **Экраны:**
  1. `Entrar (Login)` (`node_7927170726639397169`)
  2. `Início (Home)` (`node_6549146486512760210`)
  3. `Assistente do condomínio` (`node_4859927681700112787`) (ИИ-ассистент на Gemini)
  4. `Avisos` (Лента объявлений)
  5. `Ocorrências` (Список, подача заявки и карточка деталей)

---

## Что сделано
- [x] Получены все 3 экрана и дизайн-система из проекта Stitch через MCP.
- [x] Создан нативный Android-проект (`Jetpack Compose` + `Material 3` + `Navigation 3`, без `WebView`) в `CondominioVirtual` (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`).
- [x] Перенесены цвета, формы и типографика дизайн-системы в:
  - `app/src/main/kotlin/com/condominiovirtual/app/ui/theme/Color.kt`
  - `app/src/main/kotlin/com/condominiovirtual/app/ui/theme/Type.kt`
  - `app/src/main/kotlin/com/condominiovirtual/app/ui/theme/Theme.kt`
- [x] Реализована нативная навигация (`NavigationKeys.kt`, `Navigation.kt`, `MainActivity.kt`) между маршрутами `LoginRoute` → `HomeRoute` ↔ `AssistantChatRoute` ↔ `AvisosRoute` ↔ `OcorrenciasRoute` ↔ `NewOcorrenciaRoute` ↔ `OcorrenciaDetailRoute(id)`.
- [x] **Etapa 0:**
  - Создан файл `AppConfig.kt` с настройками приложения.
  - Кнопка WhatsApp переведена на запуск ссылки через `Intent(Intent.ACTION_VIEW, Uri.parse(...))` в `try/catch`.
  - Исправлена опечатка темы в `themes.xml` и `AndroidManifest.xml`.
- [x] **Etapa 1 (Firebase Anonymous Auth + Firestore по коду приглашения):**
  - Создан файл `firestore.rules` с правилами доступа для `residents/{code}` и `users/{uid}`.
  - Подключены библиотеки Firebase (BoM `33.10.0`, Auth, Firestore) и `kotlinx-coroutines-play-services`.
  - Реализована архитектура репозитория авторизации (`AuthRepository`).
  - Реализован автовход при старте приложения с экраном загрузки (`CircularProgressIndicator`) и кнопка выхода `Sair` (`signOut()`).
- [x] **Etapa 2 (Лента и публикация объявлений Avisos):**
  - Расширен `ResidentProfile`: добавлено поле `role: String = "resident"` и хелпер `isAdmin`.
  - Создан репозиторий `AvisosRepository`.
  - Реализован экран `AvisosScreen`: подписка в реальном времени, публикации «Novo aviso» только для `admin`.
- [x] **Etapa 3 (Ocorrências):**
  - Обновлены правила `firestore.rules` для `ocorrencias/{id}` и `ocorrenciasFotos/{id}`.
  - Очистка ViewModels при закрытии экрана с помощью `entryDecorators` (`rememberSaveableStateHolderNavEntryDecorator()`, `rememberViewModelStoreNavEntryDecorator()`).
  - Все жильцы видят заявки дома (`allow read: if isResident();`), фильтры в памяти, бейдж «A minha» для своих заявок, предупреждение о дубликатах на экране подачи.
  - Сжатие фотографий (`PhotoCompressor.kt`) без платных сервисов (до 1024px, JPEG <350 КБ, Base64).
- [x] **Etapa 4 (Виртуальный помощник на Gemini via Firebase AI Logic):**
  - Использован официальный SDK `com.google.firebase:firebase-ai` (Gemini Developer API / free tier). Ключи API не хранятся в приложении.
  - Название модели считывается из Firestore `config/app.assistantModel` (актуальная модель по умолчанию `AppConfig.DEFAULT_ASSISTANT_MODEL = "gemini-4-hydrogen"`, запасная `FALLBACK_ASSISTANT_MODEL = "gemini-3.5-flash-lite"`, устаревшие версии 1.x/2.x игнорируются).
  - Создан репозиторий `AssistantRepository` (`FirebaseAssistantRepository` и `FakeAssistantRepository`).
  - Создан билдер системных инструкций `SystemInstructionBuilder.kt` на португальском (`pt-PT`), формирующий инструкции по документам из коллекции `knowledge` (сортировка по `order`, ограничение объёма до 30 000 символов).
  - При отсутствии документов в `knowledge` ассистент отвечает, что база знаний ещё не заполнена.
  - Персональные данные жильцов (имя, квартира, код) в Gemini не передаются.
  - Поле ввода ограничено 500 символами, введена задержка 3 секунды между сообщениями для защиты от злоупотреблений.
  - Настроена поддержка App Check в `MainActivity.kt` (`DebugAppCheckProviderFactory` для debug-сборки).
- [x] **Etapa 5 (ИИ-агент администратора «Administração»):**
  - Добавлен маршрут `AdminRoute` (`NavigationKeys.kt`, `Navigation.kt`) с сохранением `entryDecorators` и карточка «Administração» на `HomeScreen.kt` (отображается только при `resident.isAdmin`, на экране роль проверяется повторно).
  - Создан генератор кодов приглашений `InvitationCodeGenerator.kt` (8 символов из алфавита `ABCDEFGHJKLMNPQRSTUVWXYZ23456789`, `SecureRandom`, проверка коллизий до 5 попыток) и репозиторий `AdminRepository.kt` (`createResident`, `findResidents`, `setResidentActive`, `saveKnowledge`, `setWhatsappUrl`, `writeLog`).
  - Реализован `AdminAgentRepository.kt` с поддержкой Gemini Function Calling (`Tool.functionDeclarations`, `FunctionResponsePart`), фильтрацией устаревших моделей, `ThinkingLevel`, таймаутами и резервной моделью `gemini-3.5-flash-lite`.
  - **Список функций агента:**
    1. `addResident(name, apartment)` — создаёт жильца (`role = "resident"`, `active = true`, `name` до 80, `apartment` до 40), показывает код приглашения в диалоге с кнопкой «Copiar código», не передавая код в модель и в журнал.
    2. `setResidentActive(name, apartment, active)` — локальный поиск в `residents`, защита от отключения `role == "admin"`, статус `ambiguous` / `not_found` модели и список совпадений администратору.
    3. `saveKnowledge(title, text)` — создание или обновление по `title` (до 120 символов, `text` до 20 000 символов на `pt-PT`) с сохранением/инкрементом `order`.
    4. `setWhatsappUrl(url)` — обновление `config/app.whatsappGroupUrl` (только `https://chat.whatsapp.com/...`).
    5. `publishAviso(title, body)` — публикация в `avisos` через `AvisosRepository` (`authorName` из профиля администратора, `title` до 120, `body` до 2000 символов на `pt-PT`).
  - **Структура журнала `adminLog/{id}`:**
    - `action` (string): имя функции (`addResident`, `setResidentActive`, `saveKnowledge`, `setWhatsappUrl`, `publishAviso`).
    - `summary` (string): краткое описание выполненного действия без кодов приглашения.
    - `createdAt` (timestamp): серверная метка времени (`FieldValue.serverTimestamp()`).
    - Доступ только для `isAdmin()` на чтение и создание (`update`/`delete` запрещены).
  - **Изменения правил в `firestore.rules`:**
    - `residents/{code}`: добавлены `allow list: if isAdmin()`, `allow create` с проверкой полей (`name`, `apartment`, `active == true`, `role == 'resident'`) и `allow update` только поля `active`.
    - `knowledge/{id}`: добавлено `allow create, update: if isAdmin()` с валидацией `title`, `text` и `order`.
    - `config/{id}`: правила разделены на `allow create` (т.к. при первом создании `resource` не существует) и `allow update` с `diff(resource.data).affectedKeys().hasOnly(['whatsappGroupUrl'])`, а также проверкой `https://chat.whatsapp.com/.+`.
    - `adminLog/{id}`: добавлена коллекция журнала только для администратора (`allow read, create: if isAdmin()`, без `update`/`delete`).
  - Реализован экран `AdminChatScreen.kt` и `AdminChatViewModel.kt`: обязательная карточка подтверждения (`Confirmar` / `Cancelar`) с полным текстом для `saveKnowledge` и `publishAviso`, отправка в Gemini только системной инструкции, истории (до 10 последних сообщений) и короткого статуса функции (`ok`, `cancelled`, `error`, `ambiguous`, `not_found`).
- [x] **Обновления после Этапа 5 (кэш чатов, чтение базы агентом, прочтения/реакции в Avisos, редактирование/удаление Ocorrências):**
  - **Локальное кэширование чатов (`ChatCacheStore.kt`):** файловое хранение истории для `AssistantChatViewModel` и `AdminChatViewModel` (отдельно по ключу пользователя, инициализация в `MainActivity.kt`), срок хранения 30 дней (`RETENTION_MS`) с автоматической очисткой устаревших сообщений.
  - **Инструменты чтения для агента администратора (`AdminDatabaseReader.kt`, `AdminAgentRepository.kt`):** добавлены 6 автовыполняемых read-only функций без подтверждения (`listResidents` без кодов приглашения, `listKnowledge`, `listAvisos`, `listOcorrencias`, `getConfig`, `listAdminLog`, до `MAX_READ_TOOL_ROUNDS = 5` раундов за запрос).
  - **Расширенный контекст помощника жильцов (`AssistantRepository.kt`, `SystemInstructionBuilder.kt`):** помощник теперь получает только read-only данные: документы `knowledge`, `whatsappGroupUrl`, недавние `avisos` и обезличенные публичные `ocorrencias` (без имён, квартир и кодов).
  - **Avisos — прочтения и реакции (`AvisosRepository.kt`, `AvisosScreen.kt`, `AvisosViewModel.kt`, `HomeScreen.kt`):** отметка прочтения `readBy` по коду жильца (автор автоматически отмечается при публикации), счётчик непрочитанных объявлений и бейдж на карточке «Avisos» на `HomeScreen`, реакции эмодзи (`👍`, `❤️`, `👌`, `🙏`, `👀`).
  - **Ocorrências — редактирование и удаление (`OcorrenciasRepository.kt`, `OcorrenciaDetailScreen.kt`, `OcorrenciaDetailViewModel.kt`):** жилец может редактировать свою заявку до статуса `resolvida` и удалять её (вместе с фото в `ocorrenciasFotos`) после решения (`status == 'resolvida'`); администратор может удалить решённую заявку спустя 7 дней (`resolvedAt`).
  - **Правила Firestore (`firestore.rules`):** обновлены правила `avisos` (добавлен `allow update` для `readBy`/`reactions` только своего ключа жильца), `ocorrencias` и `ocorrenciasFotos` (добавлены `allow update` жильца и `allow delete` с проверкой статуса и 7-дневного срока).
  - Пройдено **66 модульных тестов** (`:app:assembleDebug :app:testDebugUnitTest`).

---

## Настройка Firebase и база знаний Gemini

### 1. Опубликовать правила Firestore (обязательно при обновлении правил)
1. Перейдите в **Firebase Console** ➔ **Firestore Database** ➔ вкладка **Rules**.
2. Вставьте полное содержимое файла `firestore.rules` и нажмите **Publish**.

### 2. Проверка Этапа 5 в эмуляторе
1. **Вход администратором и добавление жильца:** войдите с кодом администратора (`role == "admin"`), откройте «Administração», попросите агента добавить жильца (на русском или португальском), нажмите **Confirmar**, скопируйте 8-символьный код из диалога и войдите этим кодом в приложении.
2. **Отключение жильца:** войдите администратором и попросите агента отключить этого жильца, подтвердите. Проверьте, что вход по его коду больше не пускает в приложение (и при перезапуске сбрасывается на экран входа).
3. **База знаний:** попросите агента сохранить правило в базу знаний (например, по-русски), проверьте перевод на `pt-PT` в карточке подтверждения, нажмите **Confirmar**, затем откройте «Assistente» и задайте вопрос по новому правилу.
4. **Ссылка WhatsApp:** попросите агента изменить ссылку WhatsApp на новую `https://chat.whatsapp.com/...`, подтвердите и проверьте, что кнопка WhatsApp на главном экране открывает обновлённую ссылку.

### 3. Как заполнить Базу Знаний в Firebase Console вручную
1. Перейдите в **Firebase Console** ➔ **Firestore Database**.
2. Создайте коллекцию **`knowledge`**.
3. Добавляйте документы:
   - **ID документа:** Автоматический.
   - **Поля:**
     - `title` (string): Заголовок документа (например, `Horário de Silêncio`).
     - `text` (string): Текст правил и информации (например, `O horário de silêncio no prédio vigora diariamente das 23:00 às 07:00.`).
     - `order` (number): Порядковый номер для сортировки (например, `1`, `2`, `3`).

### 4. Выбор модели Gemini в `config/app`
* В документе `config/app` вы можете добавить поле `assistantModel` (string), например `gemini-4-hydrogen`, чтобы менять используемую модель без сборки приложения.

### 5. Регистрация Debug Token для App Check
1. Запустите приложение в эмуляторе в отладочном режиме.
2. В Logcat найдите строку от `DebugAppCheckProvider`:
   `Enter this debug secret into the allow list in the Firebase Console for your project: XXXXXXXX-XXXX-XXXX-XXXX-XXXXXXXXXXXX`
3. Скопируйте токен.
4. В Firebase Console откройте **App Check** ➔ **Apps** ➔ нажмите на ваше приложение ➔ **Manage debug tokens** ➔ вставьте токен.
