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
  - **Вход (`LoginScreen.kt`, `LoginViewModel.kt`):** ввод номера телефона с группировкой цифр, кнопка «Receber código» с баннером подтверждения отправки SMS, моноширинное поле 6-значного кода (`000 000`), валидация и кнопка «Entrar».
  - **Главная (`HomeScreen.kt`):** приветствие жильца (`Bem-vinda, Ana`), бейдж квартиры (`Apartamento 3.º Direito`), кнопка выхода (`Sair`), интерактивная карточка перехода к ИИ-ассистенту, карточка группы WhatsApp (запуск нативного приложения `com.whatsapp` или информативный диалог при отсутствии/незаданной ссылке) и карточка объявлений (`Avisos`).
  - **Чат с ассистентом (`AssistantChatScreen.kt`, `AssistantChatViewModel.kt`, `CondominioRepository.kt`):** верхняя панель с кнопкой возврата, лента сообщений со стартовой перепиской и автоскроллом, нижнее поле ввода с кнопкой отправки и локальным симулятором ответов на `pt-PT`.
- [x] Добавлены модульные тесты (`LoginViewModelTest.kt` — 4 теста, `AssistantChatViewModelTest.kt` — 2 теста).
- [x] Проверена сборка и тесты (`./gradlew assembleDebug testDebugUnitTest --offline`): 6/6 тестов прошли, собран `app/build/outputs/apk/debug/app-debug.apk`.

---

## Что дальше
1. **SMS-авторизация (бэкенд):** заменить локальную имитацию отправки и проверки 6-значного кода на реальный API-сервис OTP и сохранение токена сессии в `DataStore`.
2. **ИИ-ассистент (бэкенд):** подключить `AssistantChatViewModel` к реальному API ассистента кондоминиума вместо локального симулятора ответов в `CondominioRepository`.
3. **Группа WhatsApp:** подставить реальную ссылку-приглашение конкретного кондоминиума (`https://chat.whatsapp.com/...`) из конфигурации или профиля жильца.
4. **Лента объявлений (`Avisos`):** подключить получение актуальных объявлений с сервера и push-уведомления (FCM).
5. **Типографика и UI-тестирование:** при необходимости добавить файлы шрифтов *Atkinson Hyperlegible*, *Poppins* и *Spline Sans Mono* в `app/src/main/res/font/`, а также провести визуальную проверку и аудит доступности (TalkBack, увеличенный системный шрифт) на эмуляторе или физическом устройстве.
