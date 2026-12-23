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
  - **Главная (`HomeScreen.kt`):** динамическое отображение профиля жильца (`name` и `apartment`), 4 карточки быстрых действий (ИИ-ассистент, WhatsApp, объявления `Avisos`, заявки `Ocorrências`), кнопка выхода (`Sair`).
  - **Чат с ассистентом (`AssistantChatScreen.kt`, `AssistantChatViewModel.kt`, `CondominioRepository.kt`):** лента сообщений с автоскроллом и локальным ассистентом на `pt-PT`.
  - **Лента объявлений (`AvisosScreen.kt`, `AvisosViewModel.kt`, `AvisosRepository.kt`):** лента объявлений в реальном времени (snapshot listener, до 50 последних), отображение заголовка, текста, имени автора и даты на `pt-PT`. Диалог публикации «Novo aviso» показывается только пользователям с ролями `admin`.
  - **Заявки и инциденты (`OcorrenciasListScreen.kt`, `NewOcorrenciaScreen.kt`, `OcorrenciaDetailScreen.kt`, `OcorrenciasRepository.kt`):**
    - Список заявок с фильтром по статусу для админа («Todas», «Recebidas», «Em curso», «Resolvidas»).
    - Подсчёт времени («Aberta há 3 dias», «Resolvida em 2 dias») с подсветкой красным при открытой заявке от 3+ дней (`OCORRENCIA_ALERTA_DIAS = 3`).
    - Подача новой заявки с выбором категорий/места, переключателем «Urgente», опциональным многострочным описанием и выбором фото из галереи через системный Photo Picker (`PickVisualMedia`).
    - Встроенное сжатие изображения (`PhotoCompressor.kt`) с поворотом EXIF, макс. размером стороны 1024px, качеством JPEG до <350 КБ и Base64 без переносов строк.
    - Одномоментная пакетная запись `WriteBatch` для документов `ocorrencias` и `ocorrenciasFotos`.
    - Управление статусом и комментариями администрации с очисткой/установкой `resolvedAt` и `updatedAt`.
- [x] **Исправление навигации (Часть 0):**
  - Добавлены `entryDecorators` (`rememberSaveableStateHolderNavEntryDecorator()`, `rememberViewModelStoreNavEntryDecorator()`) в оба `NavDisplay`, благодаря чему ViewModels очищаются при выходе из экрана.
- [x] **Etapa 3 (Ocorrências):**
  - Обновлены правила `firestore.rules` для `ocorrencias/{id}` и `ocorrenciasFotos/{id}`.
  - Написано 14 unit-тестов в `OcorrenciasListViewModelTest.kt`, `NewOcorrenciaViewModelTest.kt`, `OcorrenciaDetailViewModelTest.kt`, `OcorrenciaTimeFormatterTest.kt` (всего 26 тестов пройдены успешно: `./gradlew assembleDebug testDebugUnitTest`).

---

## Настройка Firebase и структура коллекций Ocorrências

### 1. Опубликовать правила Firestore
1. Перейдите в **Firebase Console** ➔ **Firestore Database** ➔ вкладка **Rules**.
2. Скопируйте содержимое из файла `firestore.rules` в консоль.
3. Нажмите кнопку **Publish**.

### 2. Хранение фотографий без Cloud Storage
Для соблюдения работы на бесплатном тарифе Spark фотографии сжимаются клиентским утилитой `PhotoCompressor.kt` (макс. 1024px, JPEG 40–70%, до 350 КБ) и сохраняются в отдельную коллекцию Firestore `ocorrenciasFotos/{id}` в виде строки Base64 (`NO_WRAP`). Документ фото подгружается точечно только на экране деталей заявки и только при `hasPhoto == true`.

### 3. Структура коллекций
* **`ocorrencias/{id}`**:
  - `category` (string): `elevador`, `iluminacao`, `limpeza`, `garagem`, `agua`, `ruido`, `outro`.
  - `location` (string): `entrada`, `escadas`, `garagem`, `andar`, `exterior`, `outro`.
  - `description` (string): описание проблемы (до 1000 символов).
  - `urgent` (boolean): `true`/`false`.
  - `hasPhoto` (boolean): `true`/`false`.
  - `status` (string): `recebida`, `em_curso`, `resolvida`.
  - `residentCode` (string), `residentName` (string), `apartment` (string).
  - `createdAt` (timestamp), `updatedAt` (timestamp), `resolvedAt` (timestamp, optional).
  - `adminNote` (string): комментарий администрации (до 500 символов).
* **`ocorrenciasFotos/{id}`**:
  - `data` (string): закодированное Base64 изображение.
  - `residentCode` (string), `apartment` (string), `createdAt` (timestamp).

---

## Что дальше
- **Etapa 4:** ИИ-ассистент кондоминиума на базе Gemini AI.
