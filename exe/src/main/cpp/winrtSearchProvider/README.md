# Splanner Windows Search Provider

This directory contains the native Windows Search protocol handler for Splanner.

## Implemented data flow

- The desktop application reads active goals from the existing `goals.db` database.
- `WindowsSearchIndex` writes an atomic snapshot to
  `%USERPROFILE%\\com.windows.splanner\\search-index.bin`.
- The snapshot contains only goal ID, title and description. It excludes archive,
  trash and protected goals. Completed goals follow the same
  `show_completed` setting as the active-goal list in `MainActivity`.
- The protocol handler accepts URLs in the form
  `splanner://goal/{goalId}` and resolves the goal from the snapshot.
- `IUrlAccessor` supplies document metadata and binds an `IFilter`.
- `IFilter` emits the goal title and description as separate text chunks mapped
  to the Windows Search `System.Title` and `System.Comment` properties.
  Windows Search performs query matching against the indexed text; the protocol
  handler does not receive the user's Win+S query.

The binary snapshot is an IPC boundary between the JVM application and the
out-of-process Windows Search COM host. SQLite remains the source of truth; no
second goal database is created.

## Current limitations

The COM classes and per-document filtering are implemented, but the provider is
not yet registered in the Windows Search protocol-handler registry and goal
URLs are not yet added to the SystemIndex crawl scope. Consequently, this build
can resolve and filter a supplied goal URL, but it is not yet sufficient to make
goals appear in Win+S. Search protocol registration and crawl-scope population
are the remaining integration steps. Windows Search registration generally
requires machine-level configuration and may require administrator privileges.

The current filter indexes goal title and description only. Tasks are not
separate search documents.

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

The resulting DLL is written to `build/Release/SplannerSearchProvider.dll`.
