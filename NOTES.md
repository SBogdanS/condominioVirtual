# NOTES.md — Condomínio Virtual AI Assistant (Android)

## Источник дизайна (Stitch)
- **Проект:** Condomínio Virtual AI Assistant (`6015968538863720291`)
- **Дизайн-система:** *AI Asistente Condomínio Virtual* — Material 3 (Light Mode), крупная читабельная типографика, цели касания не менее `56.dp`, контурные границы `1.dp` (`#AAB4B7`) поверх мягких тональных поверхностей, язык интерфейса — европейский португальский (`pt-PT`).
- **Экраны:**
  1. `Entrar (Login)` (`node_7927170726639397169`)
  2. `Início (Home)` (`node_6549146486512760210`)
  3. `Assistente do condomínio` (`node_4859927681700112787`)

---

## Что сделано
- [x] Получены все 3 экрана и дизайн-система из проекта Stitch через MCP.
- [x] Создан нативный Android-проект (`Jetpack Compose` + `Material 3` + `Navigation 3`, без `WebView`) в `CondominioVirtual` (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`).
- [x] Перенесены цвета, формы и типографика дизайн-системы в:
  - `app/src/main/kotlin/com/condominiovirtual/app/ui/theme/Color.kt`
  - `app/src/main/kotlin/com/condominiovirtual/app/ui/theme/Type.kt`
  - `app/src/main/kotlin/com/condominiovirtual/app/ui/theme/Theme.kt`
- [x] Реализована нативная навигация (`NavigationKeys.kt`, `Navigation.kt`, `MainActivity.kt`) между маршрутами `LoginRoute` → `HomeRoute` ↔ `AssistantChatRoute`.
- [x] Реализованы 3 нативных экрана:
  - **Вход (`LoginScreen.kt`, `LoginViewModel.kt`):** ввод кода приглашения, приведение к верхнему регистру, отсечение пробелов, валидация и обработка ошибок Firebase Auth/Firestore на португальском.
  - **Главная (`HomeScreen.kt`):** динамическое отображение профиля жильца (`name` и `apartment`), загруженное из Firestore (`residents/{code}`), кнопка выхода (`Sair`), карточка ИИ-ассистента, карточка WhatsApp и объявлений (`Avisos`).
  - **Чат с ассистентом (`AssistantChatScreen.kt`, `AssistantChatViewModel.kt`, `CondominioRepository.kt`):** лента сообщений с автоскроллом и локальным ассистентом на `pt-PT`.
- [x] **Etapa 0:**
  - Создан файл `AppConfig.kt` с константой `WHATSAPP_GROUP_URL`.
  - Кнопка WhatsApp переведена на запуск ссылки через `Intent(Intent.ACTION_VIEW, Uri.parse(...))` в `try/catch`.
  - Исправлена опечатка темы: `Theme.CondomNioVirtual` -> `Theme.CondominioVirtual` в `themes.xml` и `AndroidManifest.xml`.
  - Все тестовые данные помечены комментариями `// TEST_DATA: заменить настоящими данными`.
- [x] **Etapa 1 (Firebase Anonymous Auth + Firestore по коду приглашения):**
  - Создан файл `firestore.rules` с правилами доступа для `residents/{code}` и `users/{uid}`.
  - Подключены библиотеки Firebase (BoM `33.10.0`, Auth, Firestore) и `kotlinx-coroutines-play-services`.
  - Реализована архитектура репозитория авторизации: интерфейс `AuthRepository`, бэкенд на Firebase (`FirebaseAuthRepository`) и тестовый репозиторий (`FakeAuthRepository`).
  - Экран входа переведён на единственное поле «Código de convite» (автоматический uppercase, отсечение пробелов, обработка ошибок сетевого подключения и недействительного кода).
  - Реализован автовход при старте приложения с экраном загрузки (`CircularProgressIndicator`) и кнопка выхода `Sair` (`signOut()`).
  - Обновлены модульные тесты (`LoginViewModelTest.kt` — 4 теста, `AssistantChatViewModelTest.kt` — 2 теста).
  - Проведена успешная сборка и тесты: 6/6 тестов прошли (`./gradlew assembleDebug testDebugUnitTest`).

---

## Как создавать жильцов в консоли Firebase
1. Перейдите в **Firebase Console** ➔ **Firestore Database**.
2. Создайте коллекцию с именем `residents` (если её еще нет).
3. Добавьте документ:
   - **ID документа:** Код приглашения в верхнем регистре без пробелов (например, `K7M2QP`).
   - **Поля документа:**
     - `name` (string): Имя и фамилия жильца (например, `Ana Silva`).
     - `apartment` (string): Название/номер квартиры (например, `Apartamento 3.º Direito`).
     - `active` (boolean): `true` (для активного жильца) или `false` (для заблокированного).
     - `role` (string): `resident`.
