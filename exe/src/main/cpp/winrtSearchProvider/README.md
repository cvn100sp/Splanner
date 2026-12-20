# Splanner Windows Search Provider

This directory contains the native Windows COM DLL for the Splanner Windows
Search protocol handler.

## Current implementation

The DLL currently provides:

- COM class factory and DLL entry points (`DllGetClassObject`,
  `DllCanUnloadNow`);
- reference-counted `ISearchProtocol` implementation;
- URL accessor creation and release through `CreateAccessor` and
  `CloseAccessor`;
- reference-counted `IUrlAccessor` objects;
- safe module lifetime accounting for protocol objects, accessors, class
  factories, and explicit server locks.

The current `IUrlAccessor` implementation is an interface skeleton. Metadata
retrieval, content streams, security information, and filter binding return
`E_NOTIMPL` until the Splanner data source and property filter are implemented.
The provider is not yet registered with Windows Search and does not yet produce
searchable Splanner results.

## Splanner URI protocol

The desktop application registers the `splanner://` URL scheme under the
current user's `HKCU\\Software\\Classes` registry key at startup. No
administrator privileges are required.

Supported links:

- `splanner://goal/{goalId}` — opens an active goal;
- `splanner://task/{goalId}/{taskId}` — opens a task inside an active goal.

IDs must be positive integers. Invalid or unsupported URI forms are ignored.
The registration points to the running packaged executable and passes the
clicked URI as its first command-line argument.

## Build

Use a Windows machine with Visual Studio Build Tools (C++ workload), Windows
SDK, and CMake:

```powershell
cmake -S . -B build -A x64
cmake --build build --config Release
```

The resulting DLL is written to `build/Release/SplannerSearchProvider.dll`.

## Next implementation step

Implement the Splanner item metadata and an `IFilter` that exposes goal and task
properties to the Windows Search indexer. Then connect the accessor to the
SQLite data source and add Windows Search protocol registration.
