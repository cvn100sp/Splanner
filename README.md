# Splanner

**Splanner** — приложение для планирования целей и связанных с ними задач. Проект разрабатывается в рамках олимпиады «Физтех» (МФТИ).

Репозиторий содержит отдельные модули приложения для **Android** и **Windows Desktop**.

---

## Содержание

- [Возможности](#возможности)
- [Платформы и версии](#платформы-и-версии)
- [Технологический стек](#технологический-стек)
- [Структура репозитория](#структура-репозитория)
- [Сборка и запуск](#сборка-и-запуск)
  - [Android](#android)
  - [Windows Desktop](#windows-desktop)
- [Хранение данных](#хранение-данных)
- [Разработка](#разработка)
- [Автор](#автор)

---

## Возможности

Splanner предназначен для организации целей и контроля связанных с ними задач.

Основные функции приложения:

- создание и редактирование целей;
- описание целей;
- установка срока выполнения цели;
- добавление задач к цели;
- установка сроков для отдельных задач;
- отметка выполнения задач;
- просмотр прогресса выполнения цели;
- перенос целей в архив и восстановление;
- перемещение целей в корзину;
- восстановление элементов из корзины и их удаление;
- просмотр отчётов.

Набор и доступность отдельных возможностей могут различаться между платформенными версиями.

---

## Платформы и версии

| Платформа | Модуль | Формат распространения | Версия в конфигурации      |
|---|---|---|----------------------------|
| Android | `:apk` | APK | `1.6.5` (versionCode `23`) |
| Windows Desktop | `:exe` | EXE | `1.6.5`                    |

Версии Android и Windows задаются независимо.

### Android

- `minSdk`: 24 (Android 7.0)
- `targetSdk`: 36
- `compileSdk`: 36
- `applicationId`: `com.windows.splanner`

### Windows Desktop

Для Windows используется Compose Desktop. Конфигурация дистрибутива предусматривает создание EXE-установщика, ярлыка в меню «Пуск» и включение необходимых модулей Java Runtime в пакет.

---

## Технологический стек

### Общие технологии

- **Kotlin** — основной язык разработки.
- **Jetpack Compose / Compose Multiplatform** — декларативный пользовательский интерфейс.
- **Material 3** — компоненты и оформление интерфейса.
- **Kotlinx Serialization** — сериализация данных в JSON.

### Android

- Android SDK;
- AndroidX Activity Compose;
- Jetpack Compose UI;
- Material 3;
- Compose Animation.

### Windows Desktop

- Compose Desktop;
- Compose Navigation;
- Material 3;
- Compose Animation;
- [Notification4J](https://github.com/PreetJagani/Notification4J) — интеграция с уведомлениями Windows.

> Notification4J используется в Windows-модуле и не является кроссплатформенным API уведомлений.

---

## Структура репозитория

```text
Splanner/
├── apk/                    # Android-приложение
├── exe/                    # Windows Desktop-приложение
├── gradle/
│   └── libs.versions.toml  # Каталог версий и зависимостей Gradle
├── build.gradle.kts        # Корневая конфигурация Gradle
├── settings.gradle.kts     # Подключение модулей проекта
├── gradle.properties
├── gradlew                 # Gradle Wrapper для Unix-подобных систем
└── gradlew.bat             # Gradle Wrapper для Windows
```

Модули `apk` и `exe` имеют отдельные конфигурации сборки и платформенные зависимости.

---

## Сборка и запуск

### Требования

Для сборки проекта необходимы:

- Git;
- JDK, совместимый с используемыми версиями Kotlin и Gradle;
- Android SDK — для сборки Android-модуля;
- Windows — для создания и проверки Windows EXE-дистрибутива.

Используйте Gradle Wrapper из корня репозитория. Он позволяет запускать сборку с версией Gradle, зафиксированной проектом.

Клонирование репозитория:

```bash
git clone https://github.com/cvn100sp/Splanner.git
cd Splanner
```

### Android

Сборка debug APK:

```bash
./gradlew :apk:assembleDebug
```

В Windows:

```powershell
.\gradlew.bat :apk:assembleDebug
```

Установка на подключённое Android-устройство или эмулятор:

```bash
./gradlew :apk:installDebug
```

Собранный APK:

```text
apk/build/outputs/apk/debug/apk-debug.apk
```

Для сборки Android-модуля должен быть установлен Android SDK. При необходимости укажите путь к нему в `local.properties` или через переменную окружения `ANDROID_HOME`.

### Windows Desktop

Запуск Desktop-приложения из исходников:

```bash
./gradlew :exe:run
```

Создание Windows EXE-дистрибутива:

```bash
./gradlew :exe:packageExe
```

В Windows PowerShell команды выполняются через Wrapper:

```powershell
.\gradlew.bat :exe:run
.\gradlew.bat :exe:packageExe
```

Результат упаковки Compose Desktop находится в каталоге:

```text
exe/build/compose/binaries/main/
```

Точный путь к установщику зависит от конфигурации Gradle и версии Compose Desktop.

---

## Хранение данных

Приложение сохраняет пользовательские данные локально в JSON-файлах.

В реализации используются файлы:

- `goals.json` — активные цели;
- `goals_archive.json` — архив целей;
- `goals_trashed.json` — цели в корзине;
- `properties.json` — настройки приложения.

Для сериализации JSON используется `kotlinx.serialization`.

На Windows Desktop каталог данных создаётся в домашней директории пользователя:

```text
%USERPROFILE%\com.windows.splanner
```

На Android данные приложения хранятся во внутреннем хранилище приложения и недоступны другим приложениям напрямую без предусмотренного системного механизма доступа.

---

## Разработка

Проект использует Gradle Kotlin DSL (`.gradle.kts`) и Gradle Wrapper.

Подключённые модули:

- `:apk` — Android;
- `:exe` — Windows Desktop.

При изменении платформенно-зависимого функционала учитывайте, что Android и Windows предоставляют разные системные API. Наличие похожего интерфейса в обеих версиях не означает, что их системная реализация общая.

---

## Автор

**cvn100sp**

- GitHub: [@cvn100sp](https://github.com/cvn100sp)
- Репозиторий: [cvn100sp/Splanner](https://github.com/cvn100sp/Splanner)

Проект создан в рамках олимпиады «Физтех» (МФТИ).
