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
  - Использован официальный SDK `com.google.firebase:firebase-vertexai` (Gemini Developer API / free tier) без изменения Firebase BoM (`33.10.0`). Ключи API не хранятся в приложении.
  - Название модели считывается из Firestore `config/app.assistantModel` (запасная модель в `AppConfig.DEFAULT_ASSISTANT_MODEL = "gemini-1.5-flash"`).
  - Создан репозиторий `AssistantRepository` (`FirebaseAssistantRepository` и `FakeAssistantRepository`).
  - Создан билдер системных инструкций `SystemInstructionBuilder.kt` на португальском (`pt-PT`), формирующий инструкции по документам из коллекции `knowledge` (сортировка по `order`, ограничение объёма до 30 000 символов).
  - При отсутствии документов в `knowledge` ассистент отвечает, что база знаний ещё не заполнена.
  - Персональные данные жильцов (имя, квартира, код) в Gemini не передаются.
  - Поле ввода ограничено 500 символами, введена задержка 3 секунды между сообщениями для защиты от злоупотреблений.
  - Настроена поддержка App Check в `MainActivity.kt` (`DebugAppCheckProviderFactory` для debug-сборки).
  - Написано 6 новых тестов в `SystemInstructionBuilderTest.kt` и `AssistantChatViewModelTest.kt` (всего **38 тестов пройдены**: `./gradlew assembleDebug testDebugUnitTest`).

---

## Настройка Firebase и база знаний Gemini

### 1. Опубликовать правила Firestore
1. Перейдите в **Firebase Console** ➔ **Firestore Database** ➔ вкладка **Rules**.
2. Вставьте полное содержимое файла `firestore.rules` и нажмите **Publish**.

### 2. Как заполнить Базу Знаний в Firebase Console
1. Перейдите в **Firebase Console** ➔ **Firestore Database**.
2. Создайте коллекцию **`knowledge`**.
3. Добавляйте документы:
   - **ID документа:** Автоматический.
   - **Поля:**
     - `title` (string): Заголовок документа (например, `Horário de Silêncio`).
     - `text` (string): Текст правил и информации (например, `O horário de silêncio no prédio vigora diariamente das 23:00 às 07:00.`).
     - `order` (number): Порядковый номер для сортировки (например, `1`, `2`, `3`).

### 3. Выбор модели Gemini в `config/app`
* В документе `config/app` вы можете добавить поле `assistantModel` (string), например `gemini-1.5-flash`, чтобы менять используемую модель без сборки приложения.

### 4. Регистрация Debug Token для App Check
1. Запустите приложение в эмуляторе в отладочном режиме.
2. В Logcat найдите строку от `DebugAppCheckProvider`:
   `Enter this debug secret into the allow list in the Firebase Console for your project: XXXXXXXX-XXXX-XXXX-XXXX-XXXXXXXXXXXX`
3. Скопируйте токен.
4. В Firebase Console откройте **App Check** ➔ **Apps** ➔ нажмите на ваше приложение ➔ **Manage debug tokens** ➔ вставьте токен.
