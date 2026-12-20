#include <windows.h>
#include <objbase.h>
#include <searchapi.h>
#include <filter.h>

#include <algorithm>
#include <cstdint>
#include <filesystem>
#include <fstream>
#include <iterator>
#include <new>
#include <string>
#include <vector>

namespace
{
    constexpr CLSID CLSID_SplannerSearchProvider{
        0x8b6a1d20, 0x7a31, 0x4e2d,
        {0x9f, 0x10, 0x2c, 0x5e, 0x6a, 0x7b, 0x8c, 0x90}
    };

    constexpr CLSID CLSID_SplannerFilter{
        0x6a5e3c91, 0x2f47, 0x4a81,
        {0xb2, 0x6d, 0x71, 0x9c, 0x34, 0xe8, 0x52, 0xa0}
    };

    // PKEY_Title and PKEY_Comment share the SummaryInformation property set.
    constexpr GUID GUID_SUMMARY_INFORMATION{
        0xf29f85e0, 0x4ff9, 0x1068,
        {0xab, 0x91, 0x08, 0x00, 0x2b, 0x27, 0xb3, 0xd9}
    };

    // Filter HRESULTs from the Windows Structured Storage error range.
    constexpr HRESULT SP_FILTER_E_END_OF_CHUNKS = static_cast<HRESULT>(0x80041700L);
    constexpr HRESULT SP_FILTER_E_NO_MORE_TEXT = static_cast<HRESULT>(0x80041701L);
    constexpr HRESULT SP_FILTER_E_NO_MORE_VALUES = static_cast<HRESULT>(0x80041702L);

    constexpr char SNAPSHOT_MAGIC[] = "SPIDX001";
    volatile LONG g_objectCount = 0;
    volatile LONG g_lockCount = 0;

    struct SearchItem
    {
        int32_t id = 0;
        std::wstring title;
        std::wstring description;
    };

    HRESULT UnlockServer() noexcept
    {
        LONG current = InterlockedCompareExchange(&g_lockCount, 0, 0);
        while (current > 0)
        {
            const LONG previous = InterlockedCompareExchange(&g_lockCount, current - 1, current);
            if (previous == current) return S_OK;
            current = previous;
        }
        return E_UNEXPECTED;
    }

    bool ReadU32(std::istream& stream, uint32_t& value)
    {
        unsigned char bytes[4]{};
        if (!stream.read(reinterpret_cast<char*>(bytes), sizeof(bytes))) return false;
        value = (static_cast<uint32_t>(bytes[0]) << 24) |
                (static_cast<uint32_t>(bytes[1]) << 16) |
                (static_cast<uint32_t>(bytes[2]) << 8) |
                static_cast<uint32_t>(bytes[3]);
        return true;
    }

    bool ReadUtf8(std::istream& stream, std::wstring& value)
    {
        uint32_t length = 0;
        if (!ReadU32(stream, length) || length > 16 * 1024 * 1024) return false;

        std::string utf8(length, '\0');
        if (length != 0 && !stream.read(utf8.data(), length)) return false;
        if (utf8.empty())
        {
            value.clear();
            return true;
        }

        const int required = MultiByteToWideChar(
            CP_UTF8, MB_ERR_INVALID_CHARS, utf8.data(),
            static_cast<int>(utf8.size()), nullptr, 0);
        if (required <= 0) return false;

        value.resize(required);
        return MultiByteToWideChar(
            CP_UTF8, MB_ERR_INVALID_CHARS, utf8.data(),
            static_cast<int>(utf8.size()), value.data(), required) == required;
    }

    std::filesystem::path SnapshotPath()
    {
        wchar_t profile[MAX_PATH]{};
        const DWORD length = GetEnvironmentVariableW(L"USERPROFILE", profile, MAX_PATH);
        if (length == 0 || length >= MAX_PATH) return {};
        return std::filesystem::path(profile) / L"com.windows.splanner" / L"search-index.bin";
    }

    bool LoadSearchItem(int32_t requestedId, SearchItem& item)
    {
        const auto path = SnapshotPath();
        if (path.empty()) return false;

        std::ifstream stream(path, std::ios::binary);
        if (!stream) return false;

        char magic[sizeof(SNAPSHOT_MAGIC) - 1]{};
        if (!stream.read(magic, sizeof(magic)) ||
            !std::equal(std::begin(magic), std::end(magic), std::begin(SNAPSHOT_MAGIC)))
            return false;

        uint32_t count = 0;
        if (!ReadU32(stream, count) || count > 100000) return false;

        for (uint32_t index = 0; index < count; ++index)
        {
            uint32_t id = 0;
            SearchItem candidate;
            if (!ReadU32(stream, id) ||
                !ReadUtf8(stream, candidate.title) ||
                !ReadUtf8(stream, candidate.description))
                return false;

            candidate.id = static_cast<int32_t>(id);
            if (candidate.id == requestedId)
            {
                item = std::move(candidate);
                return true;
            }
        }
        return false;
    }

    bool ParseGoalUrl(const wchar_t* url, int32_t& goalId)
    {
        if (url == nullptr) return false;
        constexpr wchar_t prefix[] = L"splanner://goal/";
        constexpr size_t prefixLength = _countof(prefix) - 1;
        if (_wcsnicmp(url, prefix, prefixLength) != 0) return false;

        const wchar_t* digits = url + prefixLength;
        if (*digits == L'\0') return false;

        uint64_t value = 0;
        for (const wchar_t* current = digits; *current; ++current)
        {
            if (*current < L'0' || *current > L'9') return false;
            value = value * 10 + static_cast<unsigned>(*current - L'0');
            if (value > INT32_MAX) return false;
        }
        if (value == 0) return false;
        goalId = static_cast<int32_t>(value);
        return true;
    }

    HRESULT CopyString(const std::wstring& value, WCHAR* buffer, DWORD bufferSize, DWORD* length)
    {
        if (length == nullptr) return E_POINTER;
        *length = static_cast<DWORD>(value.size());
        if (buffer == nullptr || bufferSize <= value.size())
        {
            if (buffer != nullptr && bufferSize > 0) buffer[0] = L'\0';
            return HRESULT_FROM_WIN32(ERROR_INSUFFICIENT_BUFFER);
        }
        std::copy(value.begin(), value.end(), buffer);
        buffer[value.size()] = L'\0';
        return S_OK;
    }

    class SplannerFilter final : public IFilter
    {
    public:
        explicit SplannerFilter(const SearchItem& item)
            : title_(item.title), description_(item.description)
        {
            InterlockedIncrement(&g_objectCount);
        }

        ~SplannerFilter() { InterlockedDecrement(&g_objectCount); }

        HRESULT STDMETHODCALLTYPE QueryInterface(REFIID iid, void** object) override
        {
            if (!object) return E_POINTER;
            *object = nullptr;
            if (iid == IID_IUnknown || iid == __uuidof(IFilter))
            {
                *object = static_cast<IFilter*>(this);
                AddRef();
                return S_OK;
            }
            return E_NOINTERFACE;
        }

        ULONG STDMETHODCALLTYPE AddRef() override
        {
            return static_cast<ULONG>(InterlockedIncrement(&references_));
        }

        ULONG STDMETHODCALLTYPE Release() override
        {
            const LONG remaining = InterlockedDecrement(&references_);
            if (remaining == 0) delete this;
            return static_cast<ULONG>(remaining);
        }

        HRESULT STDMETHODCALLTYPE Init(
            ULONG, ULONG, const FULLPROPSPEC*, ULONG* flags) override
        {
            if (!flags) return E_POINTER;
            *flags = 0;
            chunkIndex_ = 0;
            textOffset_ = 0;
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE GetChunk(STAT_CHUNK* chunk) override
        {
            if (!chunk) return E_POINTER;
            if (chunkIndex_ >= 2) return SP_FILTER_E_END_OF_CHUNKS;

            *chunk = {};
            chunk->idChunk = chunkIndex_ + 1;
            chunk->breakType = CHUNK_EOP;
            chunk->flags = CHUNK_TEXT;
            chunk->locale = GetUserDefaultLCID();
            chunk->attribute.guidPropSet = GUID_SUMMARY_INFORMATION;
            chunk->attribute.psProperty.propid = chunkIndex_ == 0 ? 2 : 6;
            chunk->idChunkSource = 0;
            chunk->cwcStartSource = 0;
            chunk->cwcLenSource = 0;
            textOffset_ = 0;
            ++chunkIndex_;
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE GetText(ULONG* characterCount, WCHAR* buffer) override
        {
            if (!characterCount || !buffer) return E_POINTER;
            const std::wstring& text = chunkIndex_ == 1 ? title_ : description_;
            const ULONG capacity = *characterCount;
            const size_t remaining = text.size() - std::min(textOffset_, text.size());
            const size_t copied = std::min<size_t>(capacity, remaining);
            if (copied != 0)
            {
                std::copy_n(text.data() + textOffset_, copied, buffer);
                textOffset_ += copied;
            }
            *characterCount = static_cast<ULONG>(copied);
            return copied == 0 ? SP_FILTER_E_NO_MORE_TEXT : S_OK;
        }

        HRESULT STDMETHODCALLTYPE GetValue(PROPVARIANT** value) override
        {
            if (!value) return E_POINTER;
            *value = nullptr;
            return SP_FILTER_E_NO_MORE_VALUES;
        }

        HRESULT STDMETHODCALLTYPE BindRegion(
            FILTERREGION, REFIID, void** object) override
        {
            if (!object) return E_POINTER;
            *object = nullptr;
            return E_NOTIMPL;
        }

    private:
        volatile LONG references_ = 1;
        std::wstring title_;
        std::wstring description_;
        ULONG chunkIndex_ = 0;
        size_t textOffset_ = 0;
    };

    class UrlAccessor final : public IUrlAccessor
    {
    public:
        UrlAccessor(std::wstring url, SearchItem item)
            : url_(std::move(url)), item_(std::move(item))
        {
            InterlockedIncrement(&g_objectCount);
        }

        ~UrlAccessor() { InterlockedDecrement(&g_objectCount); }

        HRESULT STDMETHODCALLTYPE QueryInterface(REFIID iid, void** object) override
        {
            if (!object) return E_POINTER;
            *object = nullptr;
            if (iid == IID_IUnknown || iid == __uuidof(IUrlAccessor))
            {
                *object = static_cast<IUrlAccessor*>(this);
                AddRef();
                return S_OK;
            }
            return E_NOINTERFACE;
        }

        ULONG STDMETHODCALLTYPE AddRef() override
        {
            return static_cast<ULONG>(InterlockedIncrement(&references_));
        }

        ULONG STDMETHODCALLTYPE Release() override
        {
            const LONG remaining = InterlockedDecrement(&references_);
            if (remaining == 0) delete this;
            return static_cast<ULONG>(remaining);
        }

        HRESULT STDMETHODCALLTYPE AddRequestParameter(PROPSPEC*, PROPVARIANT*) override
        {
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE GetDocFormat(WCHAR* buffer, DWORD size, DWORD* length) override
        {
            return CopyString(L"text/plain", buffer, size, length);
        }

        HRESULT STDMETHODCALLTYPE GetCLSID(CLSID* classId) override
        {
            if (!classId) return E_POINTER;
            *classId = CLSID_SplannerFilter;
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE GetHost(WCHAR* buffer, DWORD size, DWORD* length) override
        {
            return CopyString(L"Splanner", buffer, size, length);
        }

        HRESULT STDMETHODCALLTYPE IsDirectory() override { return S_FALSE; }

        HRESULT STDMETHODCALLTYPE GetSize(ULONGLONG* size) override
        {
            if (!size) return E_POINTER;
            *size = static_cast<ULONGLONG>(
                (item_.title.size() + item_.description.size()) * sizeof(wchar_t));
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE GetLastModified(FILETIME* modified) override
        {
            if (!modified) return E_POINTER;
            WIN32_FILE_ATTRIBUTE_DATA attributes{};
            const auto snapshot = SnapshotPath();
            if (!snapshot.empty() &&
                GetFileAttributesExW(snapshot.c_str(), GetFileExInfoStandard, &attributes))
            {
                modified->dwLowDateTime = attributes.ftLastWriteTime.dwLowDateTime;
                modified->dwHighDateTime = attributes.ftLastWriteTime.dwHighDateTime;
            }
            else
            {
                modified->dwLowDateTime = 0;
                modified->dwHighDateTime = 0;
            }
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE GetFileName(WCHAR* buffer, DWORD size, DWORD* length) override
        {
            return CopyString(item_.title, buffer, size, length);
        }

        HRESULT STDMETHODCALLTYPE GetSecurityDescriptor(
            BYTE* buffer, DWORD bufferSize, DWORD* length) override
        {
            if (!length) return E_POINTER;
            *length = 0;

            const auto snapshot = SnapshotPath();
            if (snapshot.empty()) return HRESULT_FROM_WIN32(ERROR_PATH_NOT_FOUND);

            constexpr SECURITY_INFORMATION information =
                OWNER_SECURITY_INFORMATION |
                GROUP_SECURITY_INFORMATION |
                DACL_SECURITY_INFORMATION;

            DWORD required = 0;
            const BOOL succeeded = GetFileSecurityW(
                snapshot.c_str(),
                information,
                reinterpret_cast<PSECURITY_DESCRIPTOR>(buffer),
                bufferSize,
                &required
            );
            *length = required;
            if (!succeeded) return HRESULT_FROM_WIN32(GetLastError());
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE GetRedirectedURL(WCHAR* buffer, DWORD size, DWORD* length) override
        {
            return CopyString(url_, buffer, size, length);
        }

        HRESULT STDMETHODCALLTYPE GetSecurityProvider(CLSID* classId) override
        {
            if (!classId) return E_POINTER;
            *classId = CLSID_NULL;
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE BindToStream(IStream** stream) override
        {
            if (!stream) return E_POINTER;
            *stream = nullptr;
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE BindToFilter(IFilter** filter) override
        {
            if (!filter) return E_POINTER;
            *filter = nullptr;
            auto* instance = new (std::nothrow) SplannerFilter(item_);
            if (!instance) return E_OUTOFMEMORY;
            *filter = instance;
            return S_OK;
        }

    private:
        volatile LONG references_ = 1;
        std::wstring url_;
        SearchItem item_;
    };

    class SearchProvider final : public ISearchProtocol
    {
    public:
        SearchProvider() noexcept { InterlockedIncrement(&g_objectCount); }
        ~SearchProvider() { InterlockedDecrement(&g_objectCount); }

        HRESULT STDMETHODCALLTYPE QueryInterface(REFIID iid, void** object) override
        {
            if (!object) return E_POINTER;
            *object = nullptr;
            if (iid == IID_IUnknown || iid == __uuidof(ISearchProtocol))
            {
                *object = static_cast<ISearchProtocol*>(this);
                AddRef();
                return S_OK;
            }
            return E_NOINTERFACE;
        }

        ULONG STDMETHODCALLTYPE AddRef() override
        {
            return static_cast<ULONG>(InterlockedIncrement(&references_));
        }

        ULONG STDMETHODCALLTYPE Release() override
        {
            const LONG remaining = InterlockedDecrement(&references_);
            if (remaining == 0) delete this;
            return static_cast<ULONG>(remaining);
        }

        HRESULT STDMETHODCALLTYPE Init(TIMEOUT_INFO*, IProtocolHandlerSite*, PROXY_INFO*) override
        {
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE CreateAccessor(
            LPCWSTR url, AUTHENTICATION_INFO*, INCREMENTAL_ACCESS_INFO*,
            ITEM_INFO*, IUrlAccessor** accessor) override
        {
            if (!accessor) return E_POINTER;
            *accessor = nullptr;

            int32_t goalId = 0;
            if (!ParseGoalUrl(url, goalId)) return E_INVALIDARG;

            SearchItem item;
            if (!LoadSearchItem(goalId, item))
                return HRESULT_FROM_WIN32(ERROR_FILE_NOT_FOUND);

            auto* instance = new (std::nothrow) UrlAccessor(url, std::move(item));
            if (!instance) return E_OUTOFMEMORY;
            *accessor = instance;
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE CloseAccessor(IUrlAccessor* accessor) override
        {
            if (!accessor) return E_POINTER;
            accessor->Release();
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE ShutDown() override { return S_OK; }

    private:
        volatile LONG references_ = 1;
    };

    class SearchProviderClassFactory final : public IClassFactory
    {
    public:
        SearchProviderClassFactory() noexcept { InterlockedIncrement(&g_objectCount); }

        HRESULT STDMETHODCALLTYPE QueryInterface(REFIID iid, void** object) override
        {
            if (!object) return E_POINTER;
            *object = nullptr;
            if (iid == IID_IUnknown || iid == IID_IClassFactory)
            {
                *object = static_cast<IClassFactory*>(this);
                AddRef();
                return S_OK;
            }
            return E_NOINTERFACE;
        }

        ULONG STDMETHODCALLTYPE AddRef() override
        {
            return static_cast<ULONG>(InterlockedIncrement(&references_));
        }

        ULONG STDMETHODCALLTYPE Release() override
        {
            const LONG remaining = InterlockedDecrement(&references_);
            if (remaining == 0) delete this;
            return static_cast<ULONG>(remaining);
        }

        HRESULT STDMETHODCALLTYPE CreateInstance(IUnknown* outer, REFIID iid, void** object) override
        {
            if (!object) return E_POINTER;
            *object = nullptr;
            if (outer) return CLASS_E_NOAGGREGATION;

            auto* instance = new (std::nothrow) SearchProvider();
            if (!instance) return E_OUTOFMEMORY;
            const HRESULT result = instance->QueryInterface(iid, object);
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
        ~SearchProviderClassFactory() { InterlockedDecrement(&g_objectCount); }
        volatile LONG references_ = 1;
    };
}

extern "C" HRESULT STDAPICALLTYPE SplannerDllGetClassObject(
    REFCLSID classId, REFIID iid, void** object)
{
    if (!object) return E_POINTER;
    *object = nullptr;
    if (classId != CLSID_SplannerSearchProvider) return CLASS_E_CLASSNOTAVAILABLE;

    auto* factory = new (std::nothrow) SearchProviderClassFactory();
    if (!factory) return E_OUTOFMEMORY;
    const HRESULT result = factory->QueryInterface(iid, object);
    factory->Release();
    return result;
}

extern "C" HRESULT STDAPICALLTYPE SplannerDllCanUnloadNow()
{
    return InterlockedCompareExchange(&g_objectCount, 0, 0) == 0 &&
           InterlockedCompareExchange(&g_lockCount, 0, 0) == 0 ? S_OK : S_FALSE;
}
