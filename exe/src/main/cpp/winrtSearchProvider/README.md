# Splanner Windows Search Provider

This directory contains the native Windows Search protocol handler for Splanner.

## Implemented data flow

- The desktop application reads active goals from the existing `goals.db` database.
- `WindowsSearchIndex` writes an atomic snapshot to
  `%USERPROFILE%\\com.windows.splanner\\search-index.bin`.
- The snapshot contains only goal ID, title and description. It excludes archive,
  trash and protected goals. Completed goals follow the same
  `show_completed` setting as the active-goal list in `MainActivity`.
- The protocol handler accepts goal URLs in the form
  `splanner://{SID}/localhost/goal/{goalId}` (and retains support for
  `splanner://goal/{goalId}` links) and resolves the goal from the snapshot.
- `IUrlAccessor` supplies document metadata and binds an `IFilter`.
- `IFilter` emits the goal title and description as separate text chunks mapped
  to the Windows Search `System.Title` and `System.Comment` properties.
  Windows Search performs query matching against the indexed text; the protocol
  handler does not receive the user's Win+S query.

The binary snapshot is an IPC boundary between the JVM application and the
out-of-process Windows Search COM host. SQLite remains the source of truth; no
second goal database is created.

## Registration status

The desktop application now performs per-user COM registration when the packaged
`Splanner.exe` starts:

- extracts `SplannerSearchProvider.dll` from the application resources to
  `%USERPROFILE%\\com.windows.splanner\\native\\SplannerSearchProvider.dll`;
- registers the provider CLSID, version-independent and version-dependent
  ProgIDs, and `InprocServer32` with `ThreadingModel=Both` under
  `HKCU\\Software\\Classes`;
- maps the `splanner` protocol to the version-dependent ProgID under
  `HKCU\\Software\\Microsoft\\Windows Search\\ProtocolHandlers`.

The registration is limited to the packaged `Splanner.exe`; Gradle's
`:exe:run` process does not register the provider. Registration is per-user
and does not request administrator privileges.

At startup, after COM registration, the packaged application calls the
exported `SplannerRegisterSearchRoot` entry point. It uses the current user's
SID in the root URL (`splanner://{SID}/localhost/goal/`) so Windows Search
runs the protocol handler in the matching user context and the handler can
read that user's snapshot.

The entry point uses the Windows Search COM API:

- creates the `SystemIndex` catalog manager and obtains
  `ISearchCrawlScopeManager`;
- creates an `ISearchRoot`, marks it hierarchical, and adds it with
  `AddRoot`;
- adds a default inclusion rule for the root with `AddDefaultScopeRule` and
  commits changes with `SaveAll`;
- requests an incremental crawl with `ReindexSearchRoot`, queuing the registered root for indexing.

The protocol handler treats the SID-scoped root URL as a directory. Its
container `IFilter` enumerates every active goal URL through
`PKEY_Search_UrlToIndex`. Each goal URL is then opened by the existing
`IUrlAccessor` and indexed by the text filter. The SID component is important:
without it, Windows Search may invoke the protocol handler in the system
service context, where the current user's snapshot is not available. The
indexer must enumerate all children on each crawl so it can also detect
deleted goals.

Registration success and failures are appended to
`%USERPROFILE%\\com.windows.splanner\\logs\\windows-search-registration.log`.

The current filter indexes goal title and description only. Tasks are not
separate search documents. Snapshot updates are written by the application;
automatic incremental change notifications are not implemented yet, so
Windows Search may require a subsequent crawl or reindex to reflect changes.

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
