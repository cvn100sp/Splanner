#include <windows.h>
#include <objbase.h>
#include <searchapi.h>
#include <filter.h>
#include <propkey.h>
#include <propsys.h>
#include <sddl.h>

#include <algorithm>
#include <cstdint>
#include <cwchar>
#include <cwctype>
#include <filesystem>
#include <fstream>
#include <iterator>
#include <cstdarg>
#include <cstdio>
#include <new>
#include <string>
#include <string_view>
#include <vector>

using namespace std;
using namespace filesystem;

namespace
{
    constexpr CLSID CLSID_SplannerSearchProvider{
        0x8b6a1d20, 0x7a31, 0x4e2d,
        {0x9f, 0x10, 0x2c, 0x5e, 0x6a, 0x7b, 0x8c, 0x90}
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

    constexpr char SNAPSHOT_MAGIC[] = "SPIDX002";
    volatile LONG g_objectCount = 0;
    volatile LONG g_lockCount = 0;

    // Best-effort diagnostics; logging must never break COM activation or crawling.
    void LogSearchEvent(const wchar_t* eventName, const wchar_t* format = L"", ...) noexcept
    {
        try
        {
            wchar_t profile[MAX_PATH]{};
            const DWORD profileLength = GetEnvironmentVariableW(L"USERPROFILE", profile, MAX_PATH);
            if (profileLength == 0 || profileLength >= MAX_PATH) return;
            const path directory = path(profile) / L"com.windows.splanner" / L"logs";
            create_directories(directory);
            const path logPath = directory / L"windows-search-provider.log";

            SYSTEMTIME now{};
            GetLocalTime(&now);
            wchar_t detail[2048]{};
            va_list arguments;
            va_start(arguments, format);
            _vsnwprintf_s(detail, _countof(detail), _TRUNCATE, format, arguments);
            va_end(arguments);

            wchar_t line[3072]{};
            _snwprintf_s(line, _countof(line), _TRUNCATE,
                L"%04u-%02u-%02u %02u:%02u:%02u.%03u pid=%lu tid=%lu [%s] %s\r\n",
                now.wYear, now.wMonth, now.wDay, now.wHour, now.wMinute,
                now.wSecond, now.wMilliseconds, GetCurrentProcessId(),
                GetCurrentThreadId(), eventName ? eventName : L"event", detail);
            OutputDebugStringW(line);

            const int byteCount = WideCharToMultiByte(CP_UTF8, 0, line, -1, nullptr, 0, nullptr, nullptr);
            if (byteCount <= 1) return;
            string utf8(static_cast<size_t>(byteCount), '\0');
            WideCharToMultiByte(CP_UTF8, 0, line, -1, utf8.data(), byteCount, nullptr, nullptr);

            HANDLE file = CreateFileW(logPath.c_str(), FILE_APPEND_DATA,
                FILE_SHARE_READ | FILE_SHARE_WRITE | FILE_SHARE_DELETE, nullptr,
                OPEN_ALWAYS, FILE_ATTRIBUTE_NORMAL, nullptr);
            if (file == INVALID_HANDLE_VALUE) return;
            DWORD written = 0;
            WriteFile(file, utf8.data(), static_cast<DWORD>(byteCount - 1), &written, nullptr);
            CloseHandle(file);
        }
        catch (...) { }
    }

    const wchar_t* HrText(HRESULT value) noexcept
    {
        static thread_local wchar_t buffer[16];
        _snwprintf_s(buffer, _countof(buffer), _TRUNCATE, L"0x%08lX",
            static_cast<unsigned long>(value));
        return buffer;
    }

    enum class SearchItemKind : uint32_t
    {
        Goal = 1,
        Task = 2
    };

    struct SearchItem
    {
        SearchItemKind kind = SearchItemKind::Goal;
        int32_t goalId = 0;
        int32_t taskId = 0; // Zero for a goal record.
        wstring title;
        wstring description;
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

    bool ReadU32(istream& stream, uint32_t& value)
    {
        unsigned char bytes[4]{};
        if (!stream.read(reinterpret_cast<char*>(bytes), sizeof(bytes))) return false;
        value = (static_cast<uint32_t>(bytes[0]) << 24) |
                (static_cast<uint32_t>(bytes[1]) << 16) |
                (static_cast<uint32_t>(bytes[2]) << 8) |
                static_cast<uint32_t>(bytes[3]);
        return true;
    }

    bool ReadUtf8(istream& stream, wstring& value)
    {
        uint32_t length = 0;
        if (!ReadU32(stream, length) || length > 16 * 1024 * 1024) return false;

        string utf8(length, '\0');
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

    path SnapshotPath()
    {
        wchar_t profile[MAX_PATH]{};
        const DWORD length = GetEnvironmentVariableW(L"USERPROFILE", profile, MAX_PATH);
        if (length == 0 || length >= MAX_PATH) return {};
        return path(profile) / L"com.windows.splanner" / L"search-index.bin";
    }

    bool ReadSearchItem(istream& stream, SearchItem& item)
    {
        uint32_t kind = 0;
        uint32_t goalId = 0;
        uint32_t taskId = 0;

        if (!ReadU32(stream, kind) ||
            !ReadU32(stream, goalId) ||
            !ReadU32(stream, taskId) ||
            !ReadUtf8(stream, item.title) ||
            !ReadUtf8(stream, item.description))
            return false;

        if (goalId == 0 || goalId > static_cast<uint32_t>(INT32_MAX) ||
            taskId > static_cast<uint32_t>(INT32_MAX))
            return false;

        if (kind == static_cast<uint32_t>(SearchItemKind::Goal))
        {
            if (taskId != 0) return false;
            item.kind = SearchItemKind::Goal;
        }
        else if (kind == static_cast<uint32_t>(SearchItemKind::Task))
        {
            if (taskId == 0) return false;
            item.kind = SearchItemKind::Task;
        }
        else
        {
            return false;
        }

        item.goalId = static_cast<int32_t>(goalId);
        item.taskId = static_cast<int32_t>(taskId);
        return true;
    }

    bool LoadSearchItems(vector<SearchItem>& items)
    {
        const auto snapshot = SnapshotPath();
        if (snapshot.empty()) return false;

        ifstream stream(snapshot, ios::binary);
        if (!stream) return false;

        char magic[sizeof(SNAPSHOT_MAGIC) - 1]{};
        if (!stream.read(magic, sizeof(magic)) ||
            !equal(begin(magic), end(magic), begin(SNAPSHOT_MAGIC)))
            return false;

        uint32_t count = 0;
        if (!ReadU32(stream, count) || count > 100000) return false;

        items.clear();
        items.reserve(count);
        for (uint32_t index = 0; index < count; ++index)
        {
            SearchItem item;
            if (!ReadSearchItem(stream, item)) return false;
            items.push_back(move(item));
        }
        return true;
    }

    bool LoadSearchItem(
        SearchItemKind requestedKind,
        int32_t requestedGoalId,
        int32_t requestedTaskId,
        SearchItem& item)
    {
        const auto snapshot = SnapshotPath();
        if (snapshot.empty()) return false;

        ifstream stream(snapshot, ios::binary);
        if (!stream) return false;

        char magic[sizeof(SNAPSHOT_MAGIC) - 1]{};
        if (!stream.read(magic, sizeof(magic)) ||
            !equal(begin(magic), end(magic), begin(SNAPSHOT_MAGIC)))
            return false;

        uint32_t count = 0;
        if (!ReadU32(stream, count) || count > 100000) return false;

        for (uint32_t index = 0; index < count; ++index)
        {
            SearchItem candidate;
            if (!ReadSearchItem(stream, candidate)) return false;

            if (candidate.kind == requestedKind &&
                candidate.goalId == requestedGoalId &&
                candidate.taskId == requestedTaskId)
            {
                item = move(candidate);
                return true;
            }
        }
        return false;
    }

    bool EqualsIgnoreCase(wstring_view value, const wchar_t* expected) noexcept
    {
        const size_t expectedLength = wcslen(expected);
        return value.size() == expectedLength &&
            _wcsnicmp(value.data(), expected, expectedLength) == 0;
    }

    bool SplitSplannerUrl(
        const wchar_t* url,
        wstring& normalized,
        wstring_view& authority,
        wstring_view& urlPath)
    {
        if (!url) return false;

        normalized.assign(url);
        if (normalized.empty()) return false;

        // URL canonicalizers may escape braces around the SID.
        for (size_t position = 0; position + 2 < normalized.size(); ++position)
        {
            if (normalized[position] != L'%') continue;

            const wchar_t a = towupper(normalized[position + 1]);
            const wchar_t b = towupper(normalized[position + 2]);
            if (a == L'7' && b == L'B')
                normalized.replace(position, 3, L"{");
            else if (a == L'7' && b == L'D')
                normalized.replace(position, 3, L"}");
        }

        constexpr wchar_t scheme[] = L"splanner://";
        constexpr size_t schemeLength = _countof(scheme) - 1;
        const wstring_view full(normalized);
        if (full.size() <= schemeLength ||
            _wcsnicmp(full.data(), scheme, schemeLength) != 0 ||
            full.find_first_of(L"?#") != wstring_view::npos)
            return false;

        const wstring_view remainder = full.substr(schemeLength);
        const size_t slash = remainder.find(L'/');
        authority = remainder.substr(0, slash);
        urlPath = slash == wstring_view::npos
            ? wstring_view{}
            : remainder.substr(slash);

        return !authority.empty();
    }

    bool IsSidAuthority(wstring_view authority)
    {
        if (authority.size() >= 2 &&
            authority.front() == L'{' &&
            authority.back() == L'}')
        {
            authority.remove_prefix(1);
            authority.remove_suffix(1);
        }

        if (authority.empty() || authority.size() > 184) return false;

        const wstring sid(authority);
        PSID parsedSid = nullptr;
        if (!ConvertStringSidToSidW(sid.c_str(), &parsedSid))
            return false;

        LocalFree(parsedSid);
        return true;
    }

    bool ParsePositiveId(wstring_view text, int32_t& value)
    {
        if (text.empty()) return false;

        uint32_t parsed = 0;
        for (const wchar_t character : text)
        {
            if (character < L'0' || character > L'9') return false;
            const uint32_t digit = static_cast<uint32_t>(character - L'0');
            if (parsed > (static_cast<uint32_t>(INT32_MAX) - digit) / 10)
                return false;
            parsed = parsed * 10 + digit;
        }

        if (parsed == 0) return false;
        value = static_cast<int32_t>(parsed);
        return true;
    }

    bool ParseSearchItemRoute(
        wstring_view route,
        SearchItemKind& kind,
        int32_t& goalId,
        int32_t& taskId)
    {
        if (!route.empty() && route.back() == L'/')
            route.remove_suffix(1);

        const size_t firstSlash = route.find(L'/');
        if (firstSlash == wstring_view::npos) return false;

        const wstring_view itemType = route.substr(0, firstSlash);
        wstring_view ids = route.substr(firstSlash + 1);

        if (EqualsIgnoreCase(itemType, L"goal"))
        {
            kind = SearchItemKind::Goal;
            taskId = 0;
            return ids.find(L'/') == wstring_view::npos &&
                ParsePositiveId(ids, goalId);
        }

        if (!EqualsIgnoreCase(itemType, L"task"))
            return false;

        const size_t secondSlash = ids.find(L'/');
        if (secondSlash == wstring_view::npos ||
            ids.find(L'/', secondSlash + 1) != wstring_view::npos)
            return false;

        kind = SearchItemKind::Task;
        return ParsePositiveId(ids.substr(0, secondSlash), goalId) &&
            ParsePositiveId(ids.substr(secondSlash + 1), taskId);
    }

    // The catalog itself is a directory. Keep accepting the previous
    // /localhost/goal/ root while Windows Search finishes migrating it.
    bool IsCatalogRootUrl(const wchar_t* url)
    {
        wstring normalized;
        wstring_view authority;
        wstring_view urlPath;
        if (!SplitSplannerUrl(url, normalized, authority, urlPath) ||
            !IsSidAuthority(authority))
            return false;

        while (!urlPath.empty() && urlPath.back() == L'/')
            urlPath.remove_suffix(1);

        return EqualsIgnoreCase(urlPath, L"/localhost") ||
            EqualsIgnoreCase(urlPath, L"/localhost/goal");
    }

    bool ParseSearchItemUrl(
        const wchar_t* url,
        SearchItemKind& kind,
        int32_t& goalId,
        int32_t& taskId)
    {
        wstring normalized;
        wstring_view authority;
        wstring_view urlPath;
        if (!SplitSplannerUrl(url, normalized, authority, urlPath))
            return false;

        if (IsSidAuthority(authority))
        {
            constexpr wchar_t catalogPrefix[] = L"/localhost/";
            constexpr size_t catalogPrefixLength = _countof(catalogPrefix) - 1;
            if (urlPath.size() < catalogPrefixLength ||
                _wcsnicmp(urlPath.data(), catalogPrefix, catalogPrefixLength) != 0)
                return false;

            return ParseSearchItemRoute(
                urlPath.substr(catalogPrefixLength), kind, goalId, taskId);
        }

        // Keep compatibility with the app-facing, non-SID URI contract.
        if (EqualsIgnoreCase(authority, L"goal"))
        {
            if (urlPath.empty() || urlPath.front() != L'/') return false;
            kind = SearchItemKind::Goal;
            taskId = 0;
            return ParsePositiveId(urlPath.substr(1), goalId);
        }

        if (EqualsIgnoreCase(authority, L"task"))
        {
            if (urlPath.empty() || urlPath.front() != L'/') return false;
            const wstring_view ids = urlPath.substr(1);
            const size_t slash = ids.find(L'/');
            if (slash == wstring_view::npos ||
                ids.find(L'/', slash + 1) != wstring_view::npos)
                return false;

            kind = SearchItemKind::Task;
            return ParsePositiveId(ids.substr(0, slash), goalId) &&
                ParsePositiveId(ids.substr(slash + 1), taskId);
        }

        return false;
    }

    HRESULT CopyString(const wstring& value, WCHAR* buffer, DWORD bufferSize, DWORD* length)
    {
        if (length == nullptr) return E_POINTER;
        *length = static_cast<DWORD>(value.size());
        if (buffer == nullptr || bufferSize <= value.size())
        {
            if (buffer != nullptr && bufferSize > 0) buffer[0] = L'\0';
            return HRESULT_FROM_WIN32(ERROR_INSUFFICIENT_BUFFER);
        }
        copy(value.begin(), value.end(), buffer);
        buffer[value.size()] = L'\0';
        return S_OK;
    }

    class SplannerFilter final : public IFilter
    {
    public:
        explicit SplannerFilter(const SearchItem& item)
            : title_(item.title), description_(item.description), directory_(false)
        {
            InterlockedIncrement(&g_objectCount);
        }

        explicit SplannerFilter(vector<wstring> childUrls)
            : childUrls_(move(childUrls)), directory_(true)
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
            ULONG flagsIn, ULONG attributeCount, const FULLPROPSPEC* attributes, ULONG* flagsOut) override
        {
            LogSearchEvent(L"Filter.Init.Enter",
                L"directory=%d flagsIn=0x%08lX attributeCount=%lu attributes=%p flagsOut=%p",
                directory_ ? 1 : 0, flagsIn, attributeCount, attributes, flagsOut);
            if (!flagsOut) {
                LogSearchEvent(L"Filter.Init.Exit", L"result=%s", HrText(E_POINTER));
                return E_POINTER;
            }
            for (ULONG i = 0; attributes && i < attributeCount; ++i) {
                wchar_t guid[64]{};
                StringFromGUID2(attributes[i].guidPropSet, guid, _countof(guid));
                if (attributes[i].psProperty.ulKind == PRSPEC_PROPID)
                    LogSearchEvent(L"Filter.Init.Attribute", L"index=%lu guid=%s kind=PROPID id=%lu",
                        i, guid, attributes[i].psProperty.propid);
                else if (attributes[i].psProperty.ulKind == PRSPEC_LPWSTR)
                    LogSearchEvent(L"Filter.Init.Attribute", L"index=%lu guid=%s kind=LPWSTR name=%s",
                        i, guid, attributes[i].psProperty.lpwstr);
                else
                    LogSearchEvent(L"Filter.Init.Attribute", L"index=%lu guid=%s kind=%u",
                        i, guid, attributes[i].psProperty.ulKind);
            }
            *flagsOut = 0;
            chunkIndex_ = 0;
            textOffset_ = 0;
            valueRead_ = false;
            LogSearchEvent(L"Filter.Init.Exit", L"directory=%d flagsOut=0 result=%s",
                directory_ ? 1 : 0, HrText(S_OK));
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE GetChunk(STAT_CHUNK* chunk) override
        {
            if (!chunk) { LogSearchEvent(L"Filter.GetChunk", L"null output result=%s", HrText(E_POINTER)); return E_POINTER; }
            LogSearchEvent(L"Filter.GetChunk.Enter", L"directory=%d index=%lu childCount=%zu",
                directory_ ? 1 : 0, static_cast<unsigned long>(chunkIndex_), childUrls_.size());
            if (directory_)
            {
                if (chunkIndex_ >= childUrls_.size())
                {
                    LogSearchEvent(L"Filter.GetChunk", L"directory=1 end index=%lu childCount=%zu",
                        static_cast<unsigned long>(chunkIndex_), childUrls_.size());
                    return SP_FILTER_E_END_OF_CHUNKS;
                }
                *chunk = {};
                chunk->idChunk = chunkIndex_ + 1;
                chunk->breakType = CHUNK_NO_BREAK;
                chunk->flags = CHUNK_VALUE;
                chunk->locale = GetUserDefaultLCID();
                chunk->attribute.guidPropSet = PKEY_Search_UrlToIndex.fmtid;
                chunk->attribute.psProperty.ulKind = PRSPEC_PROPID;
                chunk->attribute.psProperty.propid = PKEY_Search_UrlToIndex.pid;
                LogSearchEvent(L"Filter.GetChunk",
                    L"directory=1 chunk=%lu property=%lu url=%s",
                    static_cast<unsigned long>(chunk->idChunk),
                    static_cast<unsigned long>(chunk->attribute.psProperty.propid),
                    childUrls_[chunkIndex_].c_str());
                ++chunkIndex_;
                valueRead_ = false;
                return S_OK;
            }
            if (chunkIndex_ >= 2) return SP_FILTER_E_END_OF_CHUNKS;

            *chunk = {};
            chunk->idChunk = chunkIndex_ + 1;
            chunk->breakType = CHUNK_EOP;
            chunk->flags = CHUNK_TEXT;
            chunk->locale = GetUserDefaultLCID();
            chunk->attribute.guidPropSet = GUID_SUMMARY_INFORMATION;
            chunk->attribute.psProperty.ulKind = PRSPEC_PROPID;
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
            if (!characterCount || !buffer) { LogSearchEvent(L"Filter.GetText", L"invalid pointers count=%p buffer=%p", characterCount, buffer); return E_POINTER; }
            LogSearchEvent(L"Filter.GetText.Enter", L"directory=%d chunkIndex=%lu requested=%lu offset=%zu",
                directory_ ? 1 : 0, static_cast<unsigned long>(chunkIndex_), *characterCount, textOffset_);
            if (directory_) { LogSearchEvent(L"Filter.GetText.Exit", L"result=%s", HrText(E_NOTIMPL)); return E_NOTIMPL; }
            const wstring& text = chunkIndex_ == 1 ? title_ : description_;
            const ULONG capacity = *characterCount;
            const size_t remaining = text.size() - min(textOffset_, text.size());
            const size_t copied = min<size_t>(capacity, remaining);
            if (copied != 0)
            {
                copy_n(text.data() + textOffset_, copied, buffer);
                textOffset_ += copied;
            }
            *characterCount = static_cast<ULONG>(copied);
            const HRESULT result = copied == 0 ? SP_FILTER_E_NO_MORE_TEXT : S_OK;
            LogSearchEvent(L"Filter.GetText.Exit", L"copied=%zu newOffset=%zu result=%s",
                copied, textOffset_, HrText(result));
            return result;
        }

        HRESULT STDMETHODCALLTYPE GetValue(PROPVARIANT** value) override
        {
            if (!value) return E_POINTER;
            *value = nullptr;
            if (!directory_ || valueRead_)
            {
                LogSearchEvent(L"Filter.GetValue",
                    L"no more values directory=%d valueRead=%d chunkIndex=%lu",
                    directory_ ? 1 : 0, valueRead_ ? 1 : 0,
                    static_cast<unsigned long>(chunkIndex_));
                return SP_FILTER_E_NO_MORE_VALUES;
            }
            const wstring& url = childUrls_[chunkIndex_ - 1];
            LogSearchEvent(L"Filter.GetValue", L"begin chunk=%lu url=%s",
                static_cast<unsigned long>(chunkIndex_), url.c_str());
            auto* property = static_cast<PROPVARIANT*>(CoTaskMemAlloc(sizeof(PROPVARIANT)));
            if (!property) return E_OUTOFMEMORY;
            PropVariantInit(property);
            const size_t bytes = (url.size() + 1) * sizeof(WCHAR);
            property->pwszVal = static_cast<PWSTR>(CoTaskMemAlloc(bytes));
            if (!property->pwszVal)
            {
                CoTaskMemFree(property);
                return E_OUTOFMEMORY;
            }
            copy(url.begin(), url.end(), property->pwszVal);
            property->pwszVal[url.size()] = L'\0';
            property->vt = VT_LPWSTR;
            *value = property;
            valueRead_ = true;
            LogSearchEvent(L"Filter.GetValue", L"success chunk=%lu url=%s",
                static_cast<unsigned long>(chunkIndex_), url.c_str());
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE BindRegion(
            FILTERREGION region, REFIID, void** object) override
        {
            if (!object) { LogSearchEvent(L"Filter.BindRegion", L"null output result=%s", HrText(E_POINTER)); return E_POINTER; }
            *object = nullptr;
            LogSearchEvent(L"Filter.BindRegion", L"region={%lu,%lu,%lu,%lu} result=%s",
                region.idChunk, region.cwcStart, region.cwcExtent, 0UL, HrText(E_NOTIMPL));
            return E_NOTIMPL;
        }

    private:
        volatile LONG references_ = 1;
        wstring title_;
        wstring description_;
        vector<wstring> childUrls_;
        bool directory_ = false;
        bool valueRead_ = false;
        ULONG chunkIndex_ = 0;
        size_t textOffset_ = 0;
    };

    class UrlAccessor final : public IUrlAccessor
    {
    public:
        UrlAccessor(wstring url, SearchItem item)
            : url_(move(url)), item_(move(item)), directory_(false)
        {
            InterlockedIncrement(&g_objectCount);
        }

        UrlAccessor(wstring url, vector<SearchItem> children)
            : url_(move(url)),
              item_{SearchItemKind::Goal, 0, 0, L"Splanner", L""},
              directory_(true)
        {
            while (!url_.empty() && url_.back() == L'/') url_.pop_back();

            // Older builds registered /localhost/goal/ as the root. Normalize
            // that root to the common /localhost catalog before creating item URLs.
            constexpr wchar_t oldRootSuffix[] = L"/goal";
            constexpr size_t oldRootSuffixLength = _countof(oldRootSuffix) - 1;
            if (url_.size() >= oldRootSuffixLength &&
                _wcsicmp(url_.c_str() + url_.size() - oldRootSuffixLength,
                         oldRootSuffix) == 0)
            {
                url_.resize(url_.size() - oldRootSuffixLength);
            }

            childUrls_.reserve(children.size());
            for (const auto& child : children)
            {
                if (child.kind == SearchItemKind::Goal)
                {
                    childUrls_.push_back(
                        url_ + L"/goal/" + to_wstring(child.goalId));
                }
                else
                {
                    childUrls_.push_back(
                        url_ + L"/task/" + to_wstring(child.goalId) +
                        L"/" + to_wstring(child.taskId));
                }
            }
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
            const HRESULT hr = CopyString(L"text/plain", buffer, size, length);
            LogSearchEvent(L"Accessor.GetDocFormat", L"directory=%d url=%s buffer=%p size=%lu length=%p chars=%lu result=%s",
                directory_ ? 1 : 0, url_.c_str(), buffer, size, length,
                length ? *length : 0, HrText(hr));
            return hr;
        }

        HRESULT STDMETHODCALLTYPE GetCLSID(CLSID* classId) override
        {
            if (!classId) { LogSearchEvent(L"Accessor.GetCLSID", L"null output result=%s", HrText(E_POINTER)); return E_POINTER; }
            LogSearchEvent(L"Accessor.GetCLSID", L"directory=%d url=%s result=%s",
                directory_ ? 1 : 0, url_.c_str(), HrText(E_NOTIMPL));
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE GetHost(WCHAR* buffer, DWORD size, DWORD* length) override
        {
            const HRESULT hr = CopyString(L"Splanner", buffer, size, length);
            LogSearchEvent(L"Accessor.GetHost", L"url=%s buffer=%p size=%lu length=%p chars=%lu result=%s",
                url_.c_str(), buffer, size, length, length ? *length : 0, HrText(hr));
            return hr;
        }

        HRESULT STDMETHODCALLTYPE IsDirectory() override
        {
            const HRESULT hr = directory_ ? S_OK : S_FALSE;
            LogSearchEvent(L"Accessor.IsDirectory", L"url=%s directory=%d result=%s",
                url_.c_str(), directory_ ? 1 : 0, HrText(hr));
            return hr;
        }

        HRESULT STDMETHODCALLTYPE GetSize(ULONGLONG* size) override
        {
            if (!size) return E_POINTER;
            *size = directory_ ? 0 : static_cast<ULONGLONG>(
                (item_.title.size() + item_.description.size()) * sizeof(wchar_t));
            LogSearchEvent(L"Accessor.GetSize", L"directory=%d url=%s size=%llu result=%s",
                directory_ ? 1 : 0, url_.c_str(), *size, HrText(S_OK));
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE GetLastModified(FILETIME* modified) override
        {
            if (!modified) return E_POINTER;

            WIN32_FILE_ATTRIBUTE_DATA attributes{};
            const auto snapshot = SnapshotPath();
            BOOL found = FALSE;
            DWORD error = ERROR_PATH_NOT_FOUND;

            if (!snapshot.empty())
            {
                found = GetFileAttributesExW(
                    snapshot.c_str(),
                    GetFileExInfoStandard,
                    &attributes
                );
                error = found ? ERROR_SUCCESS : GetLastError();
            }

            if (found)
            {
                modified->dwLowDateTime = attributes.ftLastWriteTime.dwLowDateTime;
                modified->dwHighDateTime = attributes.ftLastWriteTime.dwHighDateTime;
            }
            else
            {
                modified->dwLowDateTime = 0;
                modified->dwHighDateTime = 0;
            }

            LogSearchEvent(
                L"Accessor.GetLastModified",
                L"directory=%d url=%s found=%d error=%lu FILETIME=%08lX:%08lX",
                directory_ ? 1 : 0,
                url_.c_str(),
                found ? 1 : 0,
                error,
                modified->dwHighDateTime,
                modified->dwLowDateTime
            );

            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE GetFileName(WCHAR* buffer, DWORD size, DWORD* length) override
        {
            return CopyString(item_.title, buffer, size, length);
        }

        HRESULT STDMETHODCALLTYPE GetSecurityDescriptor(
            BYTE* buffer, DWORD size, DWORD* length) override
        {
            if (!length) { LogSearchEvent(L"Accessor.GetSecurityDescriptor", L"null length result=%s", HrText(E_POINTER)); return E_POINTER; }
            *length = 0;
            LogSearchEvent(L"Accessor.GetSecurityDescriptor", L"url=%s buffer=%p size=%lu result=%s",
                url_.c_str(), buffer, size, HrText(E_NOTIMPL));

            // The registered Splanner root URL contains the user's SID.
            // Windows Search invokes this protocol handler in that user's
            // security context, so the protocol handler must not provide an
            // explicit security descriptor.
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE GetRedirectedURL(WCHAR*, DWORD, DWORD*) override
        {
            // GetRedirectedURL is intended for HTTP content sources.
            // Splanner uses stable local protocol URLs and does not redirect them.
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE GetSecurityProvider(CLSID* classId) override
        {
            if (!classId) { LogSearchEvent(L"Accessor.GetSecurityProvider", L"null output result=%s", HrText(E_POINTER)); return E_POINTER; }
            *classId = CLSID_NULL;
            LogSearchEvent(L"Accessor.GetSecurityProvider", L"url=%s classId=CLSID_NULL result=%s",
                url_.c_str(), HrText(S_OK));
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE BindToStream(IStream** stream) override
        {
            if (!stream) { LogSearchEvent(L"Accessor.BindToStream", L"null output result=%s", HrText(E_POINTER)); return E_POINTER; }
            *stream = nullptr;
            LogSearchEvent(L"Accessor.BindToStream", L"url=%s result=%s", url_.c_str(), HrText(E_NOTIMPL));
            return E_NOTIMPL;
        }

        HRESULT STDMETHODCALLTYPE BindToFilter(IFilter** filter) override
        {
            if (!filter) { LogSearchEvent(L"Accessor.BindToFilter", L"null output url=%s result=%s", url_.c_str(), HrText(E_POINTER)); return E_POINTER; }
            *filter = nullptr;
            LogSearchEvent(L"Accessor.BindToFilter.Enter", L"directory=%d url=%s childCount=%zu",
                directory_ ? 1 : 0, url_.c_str(), childUrls_.size());
            auto* instance = directory_
                ? new (nothrow) SplannerFilter(childUrls_)
                : new (nothrow) SplannerFilter(item_);
            if (!instance) { LogSearchEvent(L"Accessor.BindToFilter.Exit", L"result=%s", HrText(E_OUTOFMEMORY)); return E_OUTOFMEMORY; }
            *filter = instance;
            LogSearchEvent(L"Accessor.BindToFilter.Exit", L"filter=%p result=%s", instance, HrText(S_OK));
            return S_OK;
        }

    private:
        volatile LONG references_ = 1;
        wstring url_;
        SearchItem item_;
        vector<wstring> childUrls_;
        bool directory_ = false;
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
                LogSearchEvent(L"Protocol.QueryInterface", L"ISearchProtocol accepted");
                return S_OK;
            }
            wchar_t requestedIid[64]{};
            StringFromGUID2(iid, requestedIid, _countof(requestedIid));
            LogSearchEvent(L"Protocol.QueryInterface", L"unsupported IID=%s", requestedIid);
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

        HRESULT STDMETHODCALLTYPE Init(TIMEOUT_INFO* timeout, IProtocolHandlerSite* site, PROXY_INFO* proxy) override
        {
            LogSearchEvent(L"Protocol.Init", L"timeout=%p site=%p proxy=%p result=%s",
                timeout, site, proxy, HrText(S_OK));
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE CreateAccessor(
            LPCWSTR url, AUTHENTICATION_INFO* authentication, INCREMENTAL_ACCESS_INFO* incremental,
            ITEM_INFO* itemInfo, IUrlAccessor** accessor) override
        {
            if (!accessor) return E_POINTER;
            *accessor = nullptr;
            LogSearchEvent(L"Protocol.CreateAccessor.Enter",
                L"url=%s authentication=%p incremental=%p itemInfo=%p output=%p",
                url ? url : L"(null)", authentication, incremental, itemInfo, accessor);

            if (IsCatalogRootUrl(url))
            {
                vector<SearchItem> children;
                if (!LoadSearchItems(children))
                {
                    LogSearchEvent(L"Protocol.CreateAccessor", L"catalog snapshot load failed");
                    return HRESULT_FROM_WIN32(ERROR_FILE_NOT_FOUND);
                }
                LogSearchEvent(L"Protocol.CreateAccessor", L"catalog snapshot loaded; itemCount=%zu", children.size());
                auto* instance = new (nothrow) UrlAccessor(url, move(children));
                if (!instance) return E_OUTOFMEMORY;
                *accessor = instance;
                return S_OK;
            }

            SearchItemKind kind = SearchItemKind::Goal;
            int32_t goalId = 0;
            int32_t taskId = 0;
            if (!ParseSearchItemUrl(url, kind, goalId, taskId))
            {
                LogSearchEvent(L"Protocol.CreateAccessor", L"invalid item URL: %s", url ? url : L"(null)");
                return E_INVALIDARG;
            }

            SearchItem item;
            if (!LoadSearchItem(kind, goalId, taskId, item))
            {
                LogSearchEvent(L"Protocol.CreateAccessor",
                    L"item not found; kind=%u goalId=%ld taskId=%ld",
                    static_cast<unsigned>(kind),
                    static_cast<long>(goalId),
                    static_cast<long>(taskId));
                return HRESULT_FROM_WIN32(ERROR_FILE_NOT_FOUND);
            }

            LogSearchEvent(L"Protocol.CreateAccessor",
                L"item loaded; kind=%u goalId=%ld taskId=%ld title=%s",
                static_cast<unsigned>(item.kind),
                static_cast<long>(item.goalId),
                static_cast<long>(item.taskId),
                item.title.c_str());

            auto* instance = new (nothrow) UrlAccessor(url, move(item));
            if (!instance) return E_OUTOFMEMORY;
            *accessor = instance;
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE CloseAccessor(IUrlAccessor* accessor) override
        {
            if (!accessor) { LogSearchEvent(L"Protocol.CloseAccessor", L"null accessor result=%s", HrText(E_POINTER)); return E_POINTER; }
            LogSearchEvent(L"Protocol.CloseAccessor", L"accessor=%p", accessor);
            accessor->Release();
            LogSearchEvent(L"Protocol.CloseAccessor.Exit", L"result=%s", HrText(S_OK));
            return S_OK;
        }

        HRESULT STDMETHODCALLTYPE ShutDown() override
        {
            LogSearchEvent(L"Protocol.ShutDown", L"provider shutdown");
            return S_OK;
        }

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
            LogSearchEvent(L"COM.CreateInstance", L"provider instance requested");

            auto* instance = new (nothrow) SearchProvider();
            if (!instance) return E_OUTOFMEMORY;
            const HRESULT result = instance->QueryInterface(iid, object);
            wchar_t requestedIid[64]{};
            StringFromGUID2(iid, requestedIid, _countof(requestedIid));
            LogSearchEvent(L"COM.CreateInstance.Result",
                L"iid=%s result=%s", requestedIid, HrText(result));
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
    if (classId != CLSID_SplannerSearchProvider)
    {
        LogSearchEvent(L"COM.DllGetClassObject", L"unknown CLSID requested");
        return CLASS_E_CLASSNOTAVAILABLE;
    }
    LogSearchEvent(L"COM.DllGetClassObject", L"Splanner provider CLSID requested");

    auto* factory = new (nothrow) SearchProviderClassFactory();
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

extern "C" HRESULT WINAPI SplannerRegisterSearchRoot()
{
    HRESULT initialization = CoInitializeEx(nullptr, COINIT_MULTITHREADED);
    const bool uninitialize = SUCCEEDED(initialization);
    if (FAILED(initialization) && initialization != RPC_E_CHANGED_MODE)
        return initialization;

    HRESULT result = E_FAIL;
    LogSearchEvent(L"Registration.Start", L"CoInitializeEx result=%s", HrText(initialization));
    HANDLE token = nullptr;
    DWORD required = 0;
    vector<unsigned char> tokenBuffer;
    LPWSTR sidText = nullptr;
    wstring rootUrl;
    ISearchManager* manager = nullptr;
    ISearchCatalogManager* catalog = nullptr;
    ISearchCrawlScopeManager* scope = nullptr;
    ISearchRoot* root = nullptr;

    if (!OpenProcessToken(GetCurrentProcess(), TOKEN_QUERY, &token))
    {
        result = HRESULT_FROM_WIN32(GetLastError());
        goto cleanup;
    }

    GetTokenInformation(token, TokenUser, nullptr, 0, &required);
    if (required == 0)
    {
        result = HRESULT_FROM_WIN32(GetLastError());
        goto cleanup;
    }

    tokenBuffer.resize(required);
    if (!GetTokenInformation(token, TokenUser, tokenBuffer.data(), required, &required))
    {
        result = HRESULT_FROM_WIN32(GetLastError());
        goto cleanup;
    }

    if (!ConvertSidToStringSidW(
            reinterpret_cast<TOKEN_USER*>(tokenBuffer.data())->User.Sid, &sidText))
    {
        result = HRESULT_FROM_WIN32(GetLastError());
        goto cleanup;
    }

    rootUrl = wstring(L"splanner://{") + sidText + L"}/localhost/";

    result = CoCreateInstance(
        __uuidof(CSearchManager), nullptr, CLSCTX_LOCAL_SERVER,
        IID_PPV_ARGS(&manager));
    if (SUCCEEDED(result))
        result = manager->GetCatalog(L"SystemIndex", &catalog);
    if (SUCCEEDED(result))
        result = catalog->GetCrawlScopeManager(&scope);
    if (SUCCEEDED(result))
        result = CoCreateInstance(
            __uuidof(CSearchRoot), nullptr, CLSCTX_ALL,
            IID_PPV_ARGS(&root));
    if (SUCCEEDED(result))
        result = root->put_RootURL(rootUrl.c_str());
    if (SUCCEEDED(result))
        result = root->put_IsHierarchical(TRUE);
    if (SUCCEEDED(result))
        result = root->put_FollowDirectories(TRUE);
    if (SUCCEEDED(result))
        result = root->put_ProvidesNotifications(FALSE);
    if (SUCCEEDED(result))
        result = root->put_UseNotificationsOnly(FALSE);
    if (SUCCEEDED(result))
    {
        // Remove the previous goal-only root and its scope rules. The new
        // catalog root enumerates both goal and task documents as separate items.
        const wstring previousRootUrl =
            wstring(L"splanner://{") + sidText + L"}/localhost/goal/";
        const HRESULT removePrevious = scope->RemoveRoot(previousRootUrl.c_str());
        LogSearchEvent(L"Registration.RemovePreviousRoot",
            L"root=%s result=%s", previousRootUrl.c_str(), HrText(removePrevious));

        // Also remove the unbraced legacy root created by older builds.
        const wstring legacyRootUrl =
            wstring(L"splanner://") + sidText + L"/localhost/goal/";
        const HRESULT removeLegacy = scope->RemoveRoot(legacyRootUrl.c_str());
        LogSearchEvent(L"Registration.RemoveLegacyRoot",
            L"root=%s result=%s", legacyRootUrl.c_str(), HrText(removeLegacy));

        result = scope->AddRoot(root);
        LogSearchEvent(L"Registration.AddRoot",
            L"root=%s result=%s", rootUrl.c_str(), HrText(result));
    }
    if (SUCCEEDED(result))
    {
        // Protocol handlers should register application-owned locations as
        // default scope rules. Keep this exact root URL: pattern URLs are not
        // appropriate for an inclusion rule here.
        result = scope->AddDefaultScopeRule(rootUrl.c_str(), TRUE, 0);
        LogSearchEvent(L"Registration.AddDefaultScopeRule",
            L"root=%s include=TRUE followFlags=0 result=%s",
            rootUrl.c_str(), HrText(result));
    }
    if (SUCCEEDED(result))
    {
        result = scope->SaveAll();
        LogSearchEvent(L"Registration.SaveAll", L"result=%s", HrText(result));
    }
    if (SUCCEEDED(result))
    {
        // ReindexSearchRoot queues an incremental crawl for this registered
        // root. It does not reset or rebuild the entire SystemIndex catalog.
        result = catalog->ReindexSearchRoot(rootUrl.c_str());
        LogSearchEvent(L"Registration.ReindexSearchRoot",
            L"root=%s queued=%d result=%s",
            rootUrl.c_str(), SUCCEEDED(result) ? 1 : 0, HrText(result));
    }

    LogSearchEvent(L"Registration.Finish", L"root=%s result=%s",
        rootUrl.empty() ? L"(not created)" : rootUrl.c_str(), HrText(result));

cleanup:
    if (root) root->Release();
    if (scope) scope->Release();
    if (catalog) catalog->Release();
    if (manager) manager->Release();
    if (sidText) LocalFree(sidText);
    if (token) CloseHandle(token);
    if (uninitialize) CoUninitialize();
    return result;
}

extern "C" HRESULT WINAPI SplannerReindexSearchRoot()
{
    HRESULT initialization = CoInitializeEx(nullptr, COINIT_MULTITHREADED);
    const bool uninitialize = SUCCEEDED(initialization);
    if (FAILED(initialization) && initialization != RPC_E_CHANGED_MODE)
        return initialization;

    HRESULT result = E_FAIL;
    HANDLE token = nullptr;
    DWORD required = 0;
    vector<unsigned char> tokenBuffer;
    LPWSTR sidText = nullptr;
    wstring rootUrl;
    ISearchManager* manager = nullptr;
    ISearchCatalogManager* catalog = nullptr;
    ISearchCrawlScopeManager* scope = nullptr;
    BOOL included = FALSE;

    LogSearchEvent(L"Reindex.Start", L"CoInitializeEx result=%s", HrText(initialization));

    if (!OpenProcessToken(GetCurrentProcess(), TOKEN_QUERY, &token))
    {
        result = HRESULT_FROM_WIN32(GetLastError());
        goto cleanup;
    }

    GetTokenInformation(token, TokenUser, nullptr, 0, &required);
    if (required == 0)
    {
        result = HRESULT_FROM_WIN32(GetLastError());
        goto cleanup;
    }

    tokenBuffer.resize(required);
    if (!GetTokenInformation(token, TokenUser, tokenBuffer.data(), required, &required))
    {
        result = HRESULT_FROM_WIN32(GetLastError());
        goto cleanup;
    }

    if (!ConvertSidToStringSidW(
            reinterpret_cast<TOKEN_USER*>(tokenBuffer.data())->User.Sid, &sidText))
    {
        result = HRESULT_FROM_WIN32(GetLastError());
        goto cleanup;
    }

    rootUrl = wstring(L"splanner://{") + sidText + L"}/localhost/";

    result = CoCreateInstance(
        __uuidof(CSearchManager), nullptr, CLSCTX_LOCAL_SERVER,
        IID_PPV_ARGS(&manager));
    if (SUCCEEDED(result))
        result = manager->GetCatalog(L"SystemIndex", &catalog);
    if (SUCCEEDED(result))
        result = catalog->GetCrawlScopeManager(&scope);
    if (SUCCEEDED(result))
        result = scope->IncludedInCrawlScope(rootUrl.c_str(), &included);

    if (SUCCEEDED(result) && !included)
    {
        LogSearchEvent(L"Reindex.Skip",
            L"root is not included in the current user's crawl scope: %s", rootUrl.c_str());
        result = S_FALSE;
        goto cleanup;
    }

    if (SUCCEEDED(result))
    {
        result = catalog->ReindexSearchRoot(rootUrl.c_str());
        LogSearchEvent(L"Reindex.Request",
            L"root=%s queued=%d result=%s",
            rootUrl.c_str(), SUCCEEDED(result) ? 1 : 0, HrText(result));
    }

cleanup:
    LogSearchEvent(L"Reindex.Finish",
        L"root=%s result=%s",
        rootUrl.empty() ? L"(not created)" : rootUrl.c_str(), HrText(result));
    if (scope) scope->Release();
    if (catalog) catalog->Release();
    if (manager) manager->Release();
    if (sidText) LocalFree(sidText);
    if (token) CloseHandle(token);
    if (uninitialize) CoUninitialize();
    return result;
}
