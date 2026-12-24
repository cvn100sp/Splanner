# Splanner

**Splanner** — приложение для планирования долгосрочных целей и управления связанными с ними задачами. Проект разработан в рамках олимпиады «Физтех» (МФТИ).

Репозиторий содержит две платформенные версии: **Android** и **Windows Desktop**. Их набор функций и способы хранения данных различаются.

## Возможности

### Планирование

- создание, редактирование и удаление целей;
- описание целей и задач;
- сроки выполнения с поддержкой времени в Windows-версии;
- несколько задач в рамках одной цели;
- отметка выполнения задач и автоматический пересчёт прогресса;
- статусы целей: не начата, в процессе, приостановлена, завершена и отменена;
- сортировка и фильтрация списка целей;
- архив целей и корзина с возможностью восстановления.

### Организация и аналитика

- папки для группировки целей и задач в Windows-версии;
- календарь сроков в Windows-версии;
- отчёты и статистика по целям, задачам, срокам и прогрессу;
- фильтрация отчётов по периоду и выбранной цели;
- экспорт отчётов в JSON и CSV в Windows-версии.

### Уведомления и интеграция с Windows

- напоминания о приближающихся и просроченных сроках;
- системные уведомления с действиями для связанных целей и задач;
- интеграция целей и задач с поиском Windows;
- открытие элементов приложения по ссылкам схемы `splanner://`;
- ярлыки быстрых действий в списке переходов Windows (Jump List);
- системный диалог общего доступа Windows.

### Защищённая папка Windows

Windows-версия включает отдельную защищённую область для целей и задач:

- доступ после проверки Windows Hello;
- отдельная зашифрованная база SQLite;
- шифрование базы в режиме совместимости с SQLCipher;
- случайный 256-битный ключ, защищённый средствами Windows DPAPI для текущего пользователя;
- блокировка доступа к ключу и базе после закрытия защищённой области.

Защищённая папка и интеграции с Windows доступны только в Windows-версии. Они не являются общими функциями Android-приложения.

## Платформы и версии

| Платформа | Gradle-модуль | Формат | Версия в конфигурации |
|---|---|---|---|
| Android | `:apk` | APK | `1.6.5` (versionCode `23`) |
| Windows Desktop | `:exe` | EXE-установщик | `2.4.1` |

Номера версий платформ задаются независимо и могут отличаться.

### Android

- Минимальная версия: Android 7.0 (API 24).
- Целевая и compile-версия SDK: API 36.
- Application ID: `com.windows.splanner`.
- Интерфейс реализован на Jetpack Compose.

### Windows Desktop

- Интерфейс реализован на Compose Multiplatform for Desktop.
- Формат дистрибутива — per-user EXE-установщик.
- Установщик настраивает ярлык в меню «Пуск» и включает необходимые модули Java Runtime.
- Нативные компоненты Windows собираются на C++ и используются для системных интеграций.

Актуальные опубликованные сборки размещаются в разделе [GitHub Releases](https://github.com/cvn100sp/Splanner/releases).

## Технологический стек

| Область | Технологии |
|---|---|
| Язык | Kotlin 2.3.0 |
| UI | Jetpack Compose, Compose Multiplatform, Material 3 |
| Сериализация | kotlinx.serialization |
| Сборка | Gradle, Kotlin DSL |
| Android | Android Gradle Plugin, Android SDK |
| Windows UI | Compose Desktop, Navigation Compose |
| Обычное хранилище Windows | SQLite через JDBC |
| Защищённое хранилище Windows | SQLite Multiple Ciphers в режиме совместимости с SQLCipher |
| Защита ключа | Windows DPAPI, JNA, Windows Hello |
| Нативная интеграция | C++, CMake, Windows SDK |
| Уведомления Windows | [Notification4J](https://github.com/PreetJagani/Notification4J) |

## Структура репозитория

```text
Splanner/
├── apk/
│   └── src/main/
│       ├── kotlin/          # Android-логика и интерфейс
│       └── res/             # Ресурсы Android
├── exe/
│   └── src/main/
│       ├── kotlin/          # Windows Desktop-логика и интерфейс
│       ├── cpp/             # Windows Hello и Windows Search COM provider
│       └── resources/       # Ресурсы Desktop-приложения
├── gradle/
│   └── libs.versions.toml   # Каталог версий и зависимостей
├── .github/workflows/       # CI-сборка Windows
├── settings.gradle.kts
├── gradle.properties
├── gradlew
└── gradlew.bat
```

## Сборка и запуск

### Требования

Общие требования:

- Git;
- JDK, совместимый с Gradle и Kotlin, используемыми в проекте;
- Gradle Wrapper из репозитория.

Дополнительно для Android:

- Android SDK;
- настроенный путь к SDK через Android Studio, `local.properties` или переменную окружения `ANDROID_HOME`.

Дополнительно для полной Windows-сборки:

- Windows;
- Visual Studio Build Tools или Visual Studio с компонентами C++ для настольной разработки;
- Windows SDK;
- CMake.

Клонирование:

```bash
git clone https://github.com/cvn100sp/Splanner.git
cd Splanner
```

### Android

Сборка debug APK:

```bash
./gradlew :apk:assembleDebug
```

В Windows PowerShell:

```powershell
.\gradlew.bat :apk:assembleDebug
```

Установка на подключённое устройство или эмулятор:

```bash
./gradlew :apk:installDebug
```

APK debug-сборки:

```text
apk/build/outputs/apk/debug/apk-debug.apk
```

### Windows Desktop

Запуск приложения из исходников:

```bash
./gradlew :exe:run
```

Сборка EXE-установщика выполняется в Windows:

```powershell
.\gradlew.bat :exe:packageExe
```

Задача `packageExe` собирает необходимые нативные DLL через CMake и упаковывает Desktop-приложение в EXE-дистрибутив. Для этой части сборки нужны MSVC и Windows SDK.

Результаты упаковки Compose Desktop находятся в:

```text
exe/build/compose/binaries/
```

Точное имя и вложенный каталог установщика определяются конфигурацией Compose Desktop.

## Хранение данных

### Android

Android-версия использует локальные файлы JSON во внутреннем хранилище приложения. Данные не требуют сетевого сервиса для основной работы приложения.

### Windows Desktop

Обычные данные Windows-версии хранятся локально в SQLite:

- `goals.db` — обычные цели, задачи, архив, корзина и папки;
- `settings.db` — настройки приложения;
- `notifications.db` — состояние и история запланированных уведомлений.

Защищённые цели и задачи хранятся отдельно в `protected_goals.db`. Ключ базы защищается DPAPI и становится доступен приложению после успешного прохождения Windows Hello.

Каталог данных Windows-версии:

```text
%USERPROFILE%\\com.windows.splanner
```

Резервное копирование каталога данных следует выполнять при закрытом приложении. Не удаляйте файлы базы данных и ключа защищённой папки, если хотите сохранить пользовательские данные.

## Разработка

В проекте используются Gradle Kotlin DSL и Gradle Wrapper. Подключены два независимых модуля:

- `:apk` — Android-приложение;
- `:exe` — Windows Desktop-приложение.

Платформенно-зависимые функции реализованы отдельно. В частности, Windows Hello, DPAPI, Windows Search и нативные уведомления не предоставляются Android-модулем.

## Автор

**cvn100sp**

- GitHub: [@cvn100sp](https://github.com/cvn100sp)
- Репозиторий: [cvn100sp/Splanner](https://github.com/cvn100sp/Splanner)

Проект создан в рамках олимпиады «Физтех» (МФТИ).
