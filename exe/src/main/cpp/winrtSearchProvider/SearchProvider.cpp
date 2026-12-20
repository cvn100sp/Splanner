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

    // Counts every live COM object owned by this DLL, including class factories.
    volatile LONG g_objectCount = 0;

    // Counts explicit locks requested through IClassFactory::LockServer.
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

        // Do not allow an unbalanced unlock to make the module lock count negative.
        return E_UNEXPECTED;
    }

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
