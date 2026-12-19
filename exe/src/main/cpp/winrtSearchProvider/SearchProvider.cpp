#include <windows.h>
#include <objbase.h>
#include <new>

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

    class SearchProvider final : public IUnknown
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

            if (interfaceId == IID_IUnknown)
            {
                *object = static_cast<IUnknown*>(this);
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

    private:
        volatile LONG referenceCount_ = 1;
    };

    class SearchProviderClassFactory final : public IClassFactory
    {
    public:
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
            }
            else
            {
                InterlockedDecrement(&g_lockCount);
            }

            return S_OK;
        }

    private:
        ~SearchProviderClassFactory() = default;
        volatile LONG referenceCount_ = 1;
    };
}

extern "C" __declspec(dllexport) HRESULT STDAPICALLTYPE DllGetClassObject(
    REFCLSID classId,
    REFIID interfaceId,
    void** object
)
{
    if (classId != CLSID_SplannerSearchProvider)
    {
        return CLASS_E_CLASSNOTAVAILABLE;
    }

    if (object == nullptr)
    {
        return E_POINTER;
    }

    *object = nullptr;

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
