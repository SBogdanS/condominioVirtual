# NOTES.md — Condomínio Virtual AI Assistant (Android)

## Источник дизайна (Stitch)
- **Проект:** Condomínio Virtual AI Assistant (`6015968538863720291`)
- **Дизайн-система:** *AI Asistente Condomínio Virtual* — Material 3 (Light Mode), крупная читабельная типографика, цели касания не менее `56.dp`, контурные границы `1.dp` (`#AAB4B7`) поверх мягких тональных поверхностей, язык интерфейса — европейский португальский (`pt-PT`).
- **Экраны:**
  1. `Entrar (Login)` (`node_7927170726639397169`)
  2. `Início (Home)` (`node_6549146486512760210`)
  3. `Assistente do condomínio` (`node_4859927681700112787`)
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
- [x] Реализованы нативные экраны:
  - **Вход (`LoginScreen.kt`, `LoginViewModel.kt`):** ввод кода приглашения, приведение к верхнему регистру, отсечение пробелов, валидация и обработка ошибок Firebase Auth/Firestore на португальском.
  - **Главная (`HomeScreen.kt`):** динамическое отображение профиля жильца (`name` и `apartment`), 4 карточки быстрых действий (ИИ-ассистент, WhatsApp по динамической ссылке из Firestore, объявления `Avisos`, заявки `Ocorrências`), кнопка выхода (`Sair`).
  - **Чат с ассистентом (`AssistantChatScreen.kt`, `AssistantChatViewModel.kt`, `CondominioRepository.kt`):** лента сообщений с автоскроллом и локальным ассистентом на `pt-PT`.
  - **Лента объявлений (`AvisosScreen.kt`, `AvisosViewModel.kt`, `AvisosRepository.kt`):** лента объявлений в реальном времени (snapshot listener, до 50 последних), отображение заголовка, текста, имени автора и даты на `pt-PT`. Диалог публикации «Novo aviso» показывается только пользователям с ролями `admin`.
  - **Заявки и инциденты (`OcorrenciasListScreen.kt`, `NewOcorrenciaScreen.kt`, `OcorrenciaDetailScreen.kt`, `OcorrenciasRepository.kt`):**
    - Все активные жильцы видят все заявки дома. Правила `firestore.rules` обновлены на `allow read: if isResident()`.
    - Фильтрация в памяти: для жильцов («Todas», «Abertas», «Resolvidas», «As minhas»), для администратора («Todas», «Recebidas», «Em curso», «Resolvidas», «As minhas»).
    - Приватность: у обычных жильцов имя и квартира автора скрыты; на собственных заявках отображается бейдж «A minha». Администратор видит имя и квартиру автора.
    - Обнаружение дубликатов на экране «Nova ocorrência»: при совпадении категории и места с открытой заявкой выводится предупреждение с кнопкой «Ver» и возможностью отправки («Enviar mesmo assim»).
    - Подсчёт времени («Aberta há 3 dias», «Resolvida em 2 dias») с подсветкой красным при открытой заявке от 3+ дней (`OCORRENCIA_ALERTA_DIAS = 3`).
    - Встроенное сжатие изображения (`PhotoCompressor.kt`) с поворотом EXIF, макс. размером стороны 1024px, качеством JPEG до <350 КБ и Base64 без переносов строк.
    - Одномоментная пакетная запись `WriteBatch` для документов `ocorrencias` и `ocorrenciasFotos`.
- [x] **Динамическая ссылка на WhatsApp из Firestore (`ConfigRepository.kt`):**
  - Создан репозиторий `ConfigRepository` (`FirestoreConfigRepository` и `FakeConfigRepository`).
  - Ссылка считывается из Firestore документа `config/app` (поле `whatsappGroupUrl`).
  - Константа `WHATSAPP_GROUP_URL` удалена из `AppConfig.kt`.
  - При отсутствии ссылки или неверном формате (`https://chat.whatsapp.com/...`) выводится информативный диалог.
  - При отсутствии сети или ошибке чтения выводится диалог *"Sem ligação. Tente novamente."*.
  - В `firestore.rules` добавлена функция доступа `match /config/{id} { allow read: if isResident(); allow write: if false; }`.
  - Написано 4 unit-теста в `ConfigRepositoryTest.kt` (всего **31 тест** успешно пройден: `./gradlew assembleDebug testDebugUnitTest`).

---

## Настройка Firebase и структура коллекций

### 1. Как создать документ конфигурации `config/app` в Firebase Console
1. Перейдите в **Firebase Console** ➔ **Firestore Database**.
2. Создайте коллекцию **`config`**.
3. Создайте документ с ID **`app`**.
4. Добавьте поле:
   - **`whatsappGroupUrl`** (string): ссылка-приглашение в группу WhatsApp (например, `https://chat.whatsapp.com/ABC123XYZ...`).

### 2. Опубликовать правила Firestore
1. Перейдите в **Firebase Console** ➔ **Firestore Database** ➔ вкладка **Rules**.
2. Скопируйте содержимое из файла `firestore.rules` в консоль.
3. Нажмите кнопку **Publish**.

### 3. Хранение фотографий без Cloud Storage
Для соблюдения работы на бесплатном тарифе Spark фотографии сжимаются клиентской утилитой `PhotoCompressor.kt` (макс. 1024px, JPEG 40–70%, до 350 КБ) и сохраняются в отдельную коллекцию Firestore `ocorrenciasFotos/{id}` в виде строки Base64 (`NO_WRAP`). Документ фото подгружается точечно только на экране деталей заявки и только при `hasPhoto == true`.

---

## Что дальше
- **Etapa 4:** ИИ-ассистент кондоминиума на базе Gemini AI.
