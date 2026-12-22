# NOTES.md — Condomínio Virtual AI Assistant (Android)

## Источник дизайна (Stitch)
- **Проект:** Condomínio Virtual AI Assistant (`6015968538863720291`)
- **Дизайн-система:** *AI Asistente Condomínio Virtual* — Material 3 (Light Mode), крупная читабельная типографика, цели касания не менее `56.dp`, контурные границы `1.dp` (`#AAB4B7`) поверх мягких тональных поверхностей, язык интерфейса — европейский португальский (`pt-PT`).
- **Экраны:**
  1. `Entrar (Login)` (`node_7927170726639397169`)
  2. `Início (Home)` (`node_6549146486512760210`)
  3. `Assistente do condomínio` (`node_4859927681700112787`)
  4. `Avisos` (Лента объявлений и публикация для админов)

---

## Что сделано
- [x] Получены все 3 экрана и дизайн-система из проекта Stitch через MCP.
- [x] Создан нативный Android-проект (`Jetpack Compose` + `Material 3` + `Navigation 3`, без `WebView`) в `CondominioVirtual` (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`).
- [x] Перенесены цвета, формы и типографика дизайн-системы в:
  - `app/src/main/kotlin/com/condominiovirtual/app/ui/theme/Color.kt`
  - `app/src/main/kotlin/com/condominiovirtual/app/ui/theme/Type.kt`
  - `app/src/main/kotlin/com/condominiovirtual/app/ui/theme/Theme.kt`
- [x] Реализована нативная навигация (`NavigationKeys.kt`, `Navigation.kt`, `MainActivity.kt`) между маршрутами `LoginRoute` → `HomeRoute` ↔ `AssistantChatRoute` ↔ `AvisosRoute`.
- [x] Реализованы нативные экраны:
  - **Вход (`LoginScreen.kt`, `LoginViewModel.kt`):** ввод кода приглашения, приведение к верхнему регистру, отсечение пробелов, валидация и обработка ошибок Firebase Auth/Firestore на португальском.
  - **Главная (`HomeScreen.kt`):** динамическое отображение профиля жильца (`name` и `apartment`), кликабельная карточка перехода к объявлениям (`Avisos`), кнопка выхода (`Sair`), карточка ИИ-ассистента и WhatsApp.
  - **Чат с ассистентом (`AssistantChatScreen.kt`, `AssistantChatViewModel.kt`, `CondominioRepository.kt`):** лента сообщений с автоскроллом и локальным ассистентом на `pt-PT`.
  - **Лента объявлений (`AvisosScreen.kt`, `AvisosViewModel.kt`, `AvisosRepository.kt`):** лента объявлений в реальном времени (snapshot listener, до 50 последних), отображение заголовка, текста, имени автора и даты на `pt-PT`. Диалог публикации «Novo aviso» показывается только пользователям с ролями `admin`.
- [x] **Etapa 0:**
  - Создан файл `AppConfig.kt` с константой `WHATSAPP_GROUP_URL`.
  - Кнопка WhatsApp переведена на запуск ссылки через `Intent(Intent.ACTION_VIEW, Uri.parse(...))` в `try/catch`.
  - Исправлена опечатка темы: `Theme.CondomNioVirtual` -> `Theme.CondominioVirtual` в `themes.xml` и `AndroidManifest.xml`.
  - Все тестовые данные помечены комментариями `// TEST_DATA: заменить настоящими данными`.
- [x] **Etapa 1 (Firebase Anonymous Auth + Firestore по коду приглашения):**
  - Создан файл `firestore.rules` с правилами доступа для `residents/{code}` и `users/{uid}`.
  - Подключены библиотеки Firebase (BoM `33.10.0`, Auth, Firestore) и `kotlinx-coroutines-play-services`.
  - Реализована архитектура репозитория авторизации: интерфейс `AuthRepository`, бэкенд на Firebase (`FirebaseAuthRepository`) и тестовый репозиторий (`FakeAuthRepository`).
  - Экран входа переведён на единственное поле «Código de convite».
  - Реализован автовход при старте приложения с экраном загрузки (`CircularProgressIndicator`) и кнопка выхода `Sair` (`signOut()`).
- [x] **Etapa 2 (Лента и публикация объявлений Avisos):**
  - Расширен `ResidentProfile`: добавлено поле `role: String = "resident"` и хелпер `isAdmin`.
  - Создан репозиторий `AvisosRepository` (`FirestoreAvisosRepository` & `FakeAvisosRepository`).
  - В `firestore.rules` добавлены функции `isResident()` и `isAdmin()` и правила валидации для коллекции `avisos/{id}`.
  - Реализован экран `AvisosScreen`: верхняя панель с кнопкой возврата, состояния загрузки, пустого списка («Ainda não há avisos.») и ошибки, карточки объявлений с форматированием даты на `pt-PT`.
  - Для администраторов (`role == "admin"`) добавлена кнопка и диалоговое окно «Novo aviso» с валидацией длины (заголовок 1–120, текст 1–2000) и индикатором публикации.
  - Написано 6 unit-тестов в `AvisosViewModelTest.kt` (всего 12 тестов пройдены успешно: `./gradlew assembleDebug testDebugUnitTest`).

---

## Настройка Firebase и администраторов

### 1. Как назначить администратора в Firebase Console
1. Перейдите в **Firebase Console** ➔ **Firestore Database** ➔ коллекция `residents`.
2. Выберите нужный документ жильца (например, `K7M2QP`).
3. Добавьте или измените поле:
   - **`role`** (string) ➔ установите значение **`admin`**.
4. У обычных жильцов значение должно быть `resident` (или поле может отсутствовать).

### 2. Опубликовать правила Firestore
1. Перейдите в **Firebase Console** ➔ **Firestore Database** ➔ вкладка **Rules**.
2. Вставьте полное содержимое файла `firestore.rules` из проекта.
3. Нажмите кнопку **Publish**.

### 3. Структура документов в коллекции `avisos`
Документы создаются администраторами через приложение или вручную в консоли:
* **`title`** (string): Заголовок объявления (1–120 символов).
* **`body`** (string): Текст объявления (1–2000 символов).
* **`authorName`** (string): Имя автора/администратора.
* **`createdAt`** (timestamp): Серверная метка времени (`FieldValue.serverTimestamp()`).

---

## Что дальше
- **Etapa 3:** Заявки и инциденты (`ocorrências`) от жильцов с отслеживанием статуса и комментариями.
