#include <windows.h>
#include <objbase.h>
#include <searchapi.h>
#include <filter.h>

#include <new>
#include <string>

namespace
{
    // Stable CLSID reserved for the Splanner Windows Search protocol handler.
    constexpr CLSID CLSID_SplannerSearchProvider{
        0x8b6a1d20,
        0x7a31,
        0x4e2d,
        {0x9f, 0x10, 0x2c, 0x5e, 0x6a, 0x7b, 0x8c, 0x90}
    };

    volatile LONG g_objectCount = 0;
    volatile LONG g_lockCount = 0;

    HRESULT UnlockServer() noexcept
    {
        LONG current = InterlockedCompareExchange(&g_lockCount, 0, 0);

        while (current > 0)
        {
            const LONG previous = InterlockedCompareExchange(
                &g_lockCount,
                current - 1,
                current
            );

            if (previous == current)
            {
                return S_OK;
            }

            current = previous;
        }

        return E_UNEXPECTED;
    }

    HRESULT ResetStringOutput(WCHAR* buffer, DWORD bufferSize, DWORD* length) noexcept
    {
        if (length == nullptr)
        {
            return E_POINTER;
        }

        *length = 0;

        if (buffer != nullptr && bufferSize > 0)
        {
            buffer[0] = L'\0';
        }

        return E_NOTIMPL;
    }

    // Represents one item URL supplied by the Windows Search gatherer.
    // Actual item metadata and filter binding will be implemented with the data layer.
    class UrlAccessor final : public IUrlAccessor
    {
    public:
        explicit UrlAccessor(const wchar_t* url)
            : url_(url)
        {
            InterlockedIncrement(&g_objectCount);
        }

        ~UrlAccessor()
        {
            InterlockedDecrement(&g_objectCount);
        }

        HRESULT STDMETHODCALLTYPE QueryInterface(
            REFIID interfaceId,
            void** object
        ) override
        {
            if (object == nullptr)
            {
                return E_POINTER;
            }

            *object = nullptr;

            if (interfaceId == IID_IUnknown || interfaceId == __uuidof(IUrlAccessor))
            {
                *object = static_cast<IUrlAccessor*>(this);
                AddRef();
                return S_OK;
            }

            return E_NOINTERFACE;
        }

        ULONG STDMETHODCALLTYPE AddRef() override
        {
            return static_cast<ULONG>(InterlockedIncrement(&referenceCount_));
        }

        ULONG STDMETHODCALLTYPE Release() override
        {
            const LONG remaining = InterlockedDecrement(&referenceCount_);
            if (remaining == 0)
            {
                delete this;
            }

            return static_cast<ULONG>(remaining);
        }

        HRESULT STDMETHODCALLTYPE AddRequestParameter(
            PROPSPEC*,
            PROPVARIANT*
        ) override
        {
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE GetDocFormat(
            WCHAR* buffer,
            DWORD bufferSize,
            DWORD* length
        ) override
        {
            return ResetStringOutput(buffer, bufferSize, length);
        }

        HRESULT STDMETHODCALLTYPE GetCLSID(CLSID* classId) override
        {
            if (classId == nullptr)
            {
                return E_POINTER;
            }

            *classId = CLSID_NULL;
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE GetHost(
            WCHAR* buffer,
            DWORD bufferSize,
            DWORD* length
        ) override
        {
            return ResetStringOutput(buffer, bufferSize, length);
        }

        HRESULT STDMETHODCALLTYPE IsDirectory() override
        {
            // Splanner goals and tasks are individual leaf items, not containers.
            return S_FALSE;
        }

        HRESULT STDMETHODCALLTYPE GetSize(ULONGLONG* size) override
        {
            if (size == nullptr)
            {
                return E_POINTER;
            }

            *size = 0;
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE GetLastModified(FILETIME* lastModified) override
        {
            if (lastModified == nullptr)
            {
                return E_POINTER;
            }

            lastModified->dwLowDateTime = 0;
            lastModified->dwHighDateTime = 0;
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE GetFileName(
            WCHAR* buffer,
            DWORD bufferSize,
            DWORD* length
        ) override
        {
            return ResetStringOutput(buffer, bufferSize, length);
        }

        HRESULT STDMETHODCALLTYPE GetSecurityDescriptor(
            BYTE*,
            DWORD,
            DWORD* length
        ) override
        {
            if (length == nullptr)
            {
                return E_POINTER;
            }

            *length = 0;
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE GetRedirectedURL(
            WCHAR* buffer,
            DWORD bufferSize,
            DWORD* length
        ) override
        {
            return ResetStringOutput(buffer, bufferSize, length);
        }

        HRESULT STDMETHODCALLTYPE GetSecurityProvider(CLSID* providerClassId) override
        {
            if (providerClassId == nullptr)
            {
                return E_POINTER;
            }

            *providerClassId = CLSID_NULL;
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE BindToStream(IStream** stream) override
        {
            if (stream == nullptr)
            {
                return E_POINTER;
            }

            *stream = nullptr;
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE BindToFilter(IFilter** filter) override
        {
            if (filter == nullptr)
            {
                return E_POINTER;
            }

            *filter = nullptr;
            return E_NOTIMPL;
        }

    private:
        volatile LONG referenceCount_ = 1;
        std::wstring url_;
    };

    class SearchProvider final : public ISearchProtocol
    {
    public:
        SearchProvider() noexcept
        {
            InterlockedIncrement(&g_objectCount);
        }

        ~SearchProvider()
        {
            InterlockedDecrement(&g_objectCount);
        }

        HRESULT STDMETHODCALLTYPE QueryInterface(
            REFIID interfaceId,
            void** object
        ) override
        {
            if (object == nullptr)
            {
                return E_POINTER;
            }

            *object = nullptr;

            if (interfaceId == IID_IUnknown || interfaceId == __uuidof(ISearchProtocol))
            {
                *object = static_cast<ISearchProtocol*>(this);
                AddRef();
                return S_OK;
            }

            return E_NOINTERFACE;
        }

        ULONG STDMETHODCALLTYPE AddRef() override
        {
            return static_cast<ULONG>(InterlockedIncrement(&referenceCount_));
        }

        ULONG STDMETHODCALLTYPE Release() override
        {
            const LONG remaining = InterlockedDecrement(&referenceCount_);
            if (remaining == 0)
            {
                delete this;
            }

            return static_cast<ULONG>(remaining);
        }

        HRESULT STDMETHODCALLTYPE Init(
            TIMEOUT_INFO*,
            IProtocolHandlerSite*,
            PROXY_INFO*
        ) override
        {
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE CreateAccessor(
            LPCWSTR url,
            AUTHENTICATION_INFO*,
            INCREMENTAL_ACCESS_INFO*,
            ITEM_INFO*,
            IUrlAccessor** accessor
        ) override
        {
            if (accessor == nullptr)
            {
                return E_POINTER;
            }

            *accessor = nullptr;

            if (url == nullptr || url[0] == L'\0')
            {
                return E_INVALIDARG;
            }

            UrlAccessor* instance = nullptr;
            try
            {
                instance = new (std::nothrow) UrlAccessor(url);
            }
            catch (const std::bad_alloc&)
            {
                return E_OUTOFMEMORY;
            }
            catch (...)
            {
                return E_FAIL;
            }

            if (instance == nullptr)
            {
                return E_OUTOFMEMORY;
            }

            *accessor = static_cast<IUrlAccessor*>(instance);
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE CloseAccessor(IUrlAccessor* accessor) override
        {
            if (accessor == nullptr)
            {
                return E_POINTER;
            }

            accessor->Release();
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE ShutDown() override
        {
            return S_OK;
        }

    private:
        volatile LONG referenceCount_ = 1;
    };

    class SearchProviderClassFactory final : public IClassFactory
    {
    public:
        SearchProviderClassFactory() noexcept
        {
            InterlockedIncrement(&g_objectCount);
        }

        HRESULT STDMETHODCALLTYPE QueryInterface(
            REFIID interfaceId,
            void** object
        ) override
        {
            if (object == nullptr)
            {
                return E_POINTER;
            }

            *object = nullptr;

            if (interfaceId == IID_IUnknown || interfaceId == IID_IClassFactory)
            {
                *object = static_cast<IClassFactory*>(this);
                AddRef();
                return S_OK;
            }

            return E_NOINTERFACE;
        }

        ULONG STDMETHODCALLTYPE AddRef() override
        {
            return static_cast<ULONG>(InterlockedIncrement(&referenceCount_));
        }

        ULONG STDMETHODCALLTYPE Release() override
        {
            const LONG remaining = InterlockedDecrement(&referenceCount_);
            if (remaining == 0)
            {
                delete this;
            }

            return static_cast<ULONG>(remaining);
        }

        HRESULT STDMETHODCALLTYPE CreateInstance(
            IUnknown* outer,
            REFIID interfaceId,
            void** object
        ) override
        {
            if (object == nullptr)
            {
                return E_POINTER;
            }

            *object = nullptr;

            if (outer != nullptr)
            {
                return CLASS_E_NOAGGREGATION;
            }

            auto* instance = new (std::nothrow) SearchProvider();
            if (instance == nullptr)
            {
                return E_OUTOFMEMORY;
            }

            const HRESULT result = instance->QueryInterface(interfaceId, object);
            instance->Release();
            return result;
        }

        HRESULT STDMETHODCALLTYPE LockServer(BOOL lock) override
        {
            if (lock)
            {
                InterlockedIncrement(&g_lockCount);
                return S_OK;
            }

            return UnlockServer();
        }

    private:
        ~SearchProviderClassFactory()
        {
            InterlockedDecrement(&g_objectCount);
        }

        volatile LONG referenceCount_ = 1;
    };
}

extern "C" __declspec(dllexport) HRESULT STDAPICALLTYPE DllGetClassObject(
    REFCLSID classId,
    REFIID interfaceId,
    void** object
)
{
    if (object == nullptr)
    {
        return E_POINTER;
    }

    *object = nullptr;

    if (classId != CLSID_SplannerSearchProvider)
    {
        return CLASS_E_CLASSNOTAVAILABLE;
    }

    auto* factory = new (std::nothrow) SearchProviderClassFactory();
    if (factory == nullptr)
    {
        return E_OUTOFMEMORY;
    }

    const HRESULT result = factory->QueryInterface(interfaceId, object);
    factory->Release();
    return result;
}

extern "C" __declspec(dllexport) HRESULT STDAPICALLTYPE DllCanUnloadNow()
{
    return InterlockedCompareExchange(&g_objectCount, 0, 0) == 0 &&
           InterlockedCompareExchange(&g_lockCount, 0, 0) == 0
        ? S_OK
        : S_FALSE;
}
