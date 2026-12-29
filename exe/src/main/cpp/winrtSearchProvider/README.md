# Splanner Windows Search Provider

This directory contains the native Windows Search protocol handler for Splanner.

## Implemented data flow

- The desktop application reads active goals and their tasks from the existing
  `goals.db` database through Kotlin.
- `WindowsSearchIndex` writes an atomic `SPIDX002` snapshot to
  `%USERPROFILE%\\com.windows.splanner\\search-index.bin`. This file is the
  IPC boundary between the JVM application and the out-of-process native
  Windows Search host; JNI is not required.
- The snapshot contains an individual record for each goal and task:
  item kind, parent goal ID, task ID (zero for a goal), title and description.
  It excludes archive, trash and protected goals. Completed goals follow the
  same `show_completed` setting as the active-goal list in `MainActivity`.
- The common catalog root is `splanner://{SID}/localhost/`. Its child document
  URLs are `splanner://{SID}/localhost/goal/{goalId}` and
  `splanner://{SID}/localhost/task/{goalId}/{taskId}`. The app-facing aliases
  `splanner://goal/{goalId}` and `splanner://task/{goalId}/{taskId}` remain
  supported.
- `IUrlAccessor` supplies document metadata and binds an `IFilter`.
- `IFilter` emits the goal title and description as separate text chunks mapped
  to the Windows Search `System.Title` and `System.Comment` properties.
  Windows Search performs query matching against the indexed text; the protocol
  handler does not receive the user's Win+S query.

The binary snapshot is an IPC boundary between the JVM application and the
out-of-process Windows Search COM host. SQLite remains the source of truth; no
second goal database is created.

## Registration status

Windows Search provider registration is an explicit user action. The application
does not register the Search provider when it starts:

- `Main.kt` registers only the separate `splanner://` URI scheme at startup.
- `WindowsSearchIndex.sync()` writes the local `search-index.bin` snapshot;
  it does not create COM registrations or add a Windows Search crawl root.
- `WindowsSearchProviderRegistration.register()` is called from the
  "Регистрация поискового провайдера" button in `StartupActivity.kt`.

When the user clicks the button, the application:

- rebuilds `search-index.bin` from the current SQLite goals and tasks and
  atomically replaces the previous snapshot before making any Windows Search
  reindex request; snapshot write errors abort the operation, so stale data is
  not deliberately queued for crawling;
- extracts `SplannerSearchProvider.dll` to
  `%USERPROFILE%\\com.windows.splanner\\native\\`;
- checks the machine-wide COM registration and, when it is missing or outdated,
  requests elevation through UAC and writes the CLSID, ProgIDs, and
  `InprocServer32` entries under `HKLM\\Software\\Classes`, plus the
  `splanner` protocol mapping under
  `HKLM\\Software\\Microsoft\\Windows Search\\ProtocolHandlers`;
- registers the current user's SID-scoped crawl root
  `splanner://{SID}/localhost/` with `ISearchCrawlScopeManager`, adds its
  default inclusion rule, and commits the scope changes with `SaveAll`;
- calls `ISearchCatalogManager::ReindexSearchRoot` for that same root after
  saving the crawl scope.

The snapshot is rebuilt by `WindowsSearchIndex.syncForReindex()` inside
`WindowsSearchProviderRegistration.register()`, immediately before the COM
registration and crawl-root reindex sequence. This is separate from the
best-effort snapshot refreshes performed during normal application startup and
goal-list updates.

The reindex call is made on every successful button-triggered registration,
including when the machine-wide COM registration was already up to date.
A successful return means Windows Search accepted the request and starts an
incremental crawl of URLs under the root. It does not mean the crawl has
finished synchronously, and it does not reset the entire `SystemIndex`
catalog. Existing indexed data remains until the crawl replaces it.

The crawl root is per-user so the protocol handler runs in the matching user
context and can read that user's snapshot. The root is stored in the user's
Windows Search crawl scope; the COM server registration is machine-wide.

Registration and reindex request status are recorded in
`%USERPROFILE%\\com.windows.splanner\\logs\\windows-search-registration.log`.
The native provider also writes the `Registration.ReindexSearchRoot` event,
including whether the reindex request was accepted, to
`windows-search-provider.log`.

The filter indexes each goal title and description and each task title and
description. A task record also includes its parent goal title in the
description to preserve context. Snapshot updates are written by the
application; automatic incremental change notifications are not implemented
yet, so changes made after a crawl may require another explicit registration
click to queue a new crawl.

## Splanner URI protocol

The desktop application separately registers the `splanner://` URL scheme
under the current user's `HKCU\\Software\\Classes` registry key.

- `splanner://goal/{goalId}` — opens an active goal.
- `splanner://task/{goalId}/{taskId}` — opens a task inside an active goal.

This URI registration is distinct from Windows Search protocol-handler
registration.

## Build

Use a Windows machine with Visual Studio Build Tools (C++ workload), Windows
SDK, and CMake:

```powershell
cmake -S . -B build -A x64
cmake --build build --config Release
```

The resulting DLL is written to `build/winrtSearchProvider/Release/SplannerSearchProvider.dll` when using the Visual Studio multi-configuration generator invoked by the Gradle build.
