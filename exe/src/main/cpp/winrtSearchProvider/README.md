# Splanner Windows Search Provider

This directory contains the native Windows COM DLL for the future Splanner
Windows Search protocol handler.

## Current stage

The project currently builds a minimal in-process COM server skeleton:

- exports `DllGetClassObject` and `DllCanUnloadNow`;
- exposes a stable CLSID for the Splanner provider;
- implements a class factory and reference-counted COM object.

The object currently exposes only `IUnknown`. It is **not yet a functional
Windows Search protocol handler** and is not registered with Windows Search.

## Build

Use a Windows machine with Visual Studio Build Tools (C++ workload), Windows
SDK, and CMake:

```powershell
cmake -S . -B build -A x64
cmake --build build --config Release
```

The resulting DLL is written to `build/Release/SplannerSearchProvider.dll`.

## Next implementation step

Implement the Windows Search protocol interfaces (`ISearchProtocol` and
`IUrlAccessor`), then add the protocol registration and URL enumeration.
