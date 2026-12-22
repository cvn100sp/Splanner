#include <windows.h>
#include <searchapi.h>
#include <iostream>
#include <iomanip>

void PrintHR(const wchar_t* name, HRESULT hr)
{
    std::wcout << name << L": 0x"
               << std::hex << std::uppercase
               << static_cast<unsigned long>(hr)
               << std::dec << std::endl;
}

void PrintCatalogState(ISearchCatalogManager* catalog, const wchar_t* label)
{
    std::wcout << L"\n=== " << label << L" ===" << std::endl;

    CatalogStatus status = CATALOG_STATUS_IDLE;
    CatalogPausedReason pausedReason = CATALOG_PAUSED_REASON_NONE;
    HRESULT hr = catalog->GetCatalogStatus(&status, &pausedReason);
    PrintHR(L"GetCatalogStatus", hr);

    if (SUCCEEDED(hr))
    {
        std::wcout << L"CatalogStatus: " << static_cast<int>(status) << std::endl;
        std::wcout << L"CatalogPausedReason: " << static_cast<int>(pausedReason) << std::endl;
    }

    LPWSTR currentUrl = nullptr;
    hr = catalog->URLBeingIndexed(&currentUrl);
    PrintHR(L"URLBeingIndexed", hr);
    std::wcout << L"CurrentURL: " << (currentUrl ? currentUrl : L"(none)") << std::endl;
    if (currentUrl) CoTaskMemFree(currentUrl);

    LONG incremental = 0;
    LONG notifications = 0;
    LONG highPriority = 0;
    hr = catalog->NumberOfItemsToIndex(&incremental, &notifications, &highPriority);
    PrintHR(L"NumberOfItemsToIndex", hr);

    if (SUCCEEDED(hr))
    {
        std::wcout << L"IncrementalCount: " << incremental << std::endl;
        std::wcout << L"NotificationQueue: " << notifications << std::endl;
        std::wcout << L"HighPriorityQueue: " << highPriority << std::endl;
    }
}

void PrintScopeRules(ISearchCrawlScopeManager* scope)
{
    std::wcout << L"\n=== ALL CRAWL SCOPE RULES ===" << std::endl;

    IEnumSearchScopeRules* rules = nullptr;
    HRESULT hr = scope->EnumerateScopeRules(&rules);
    PrintHR(L"EnumerateScopeRules", hr);
    if (FAILED(hr) || !rules) return;

    ULONG index = 0;
    for (;;)
    {
        ISearchScopeRule* rule = nullptr;
        ULONG fetched = 0;
        const HRESULT nextHr = rules->Next(1, &rule, &fetched);
        if (nextHr == S_FALSE || fetched == 0) break;
        if (FAILED(nextHr))
        {
            PrintHR(L"IEnumSearchScopeRules::Next", nextHr);
            break;
        }

        LPWSTR pattern = nullptr;
        BOOL included = FALSE;
        BOOL isDefault = FALSE;

        const HRESULT urlHr = rule->get_PatternOrURL(&pattern);
        const HRESULT includeHr = rule->get_IsIncluded(&included);
        const HRESULT defaultHr = rule->get_IsDefault(&isDefault);

        std::wcout << L"Rule[" << index++ << L"] "
                   << ((SUCCEEDED(includeHr) && included) ? L"INCLUDE" : L"EXCLUDE")
                   << L" "
                   << ((SUCCEEDED(defaultHr) && isDefault) ? L"DEFAULT" : L"USER")
                   << L" URL="
                   << ((SUCCEEDED(urlHr) && pattern) ? pattern : L"(unavailable)")
                   << std::endl;

        if (pattern) CoTaskMemFree(pattern);
        rule->Release();
    }

    rules->Release();
}

void CheckUrl(ISearchCrawlScopeManager* scope, const wchar_t* url)
{
    BOOL included = FALSE;
    CLUSION_REASON reason = CLUSIONREASON_UNKNOWNSCOPE;

    const HRESULT hr = scope->IncludedInCrawlScopeEx(url, &included, &reason);
    PrintHR(L"IncludedInCrawlScopeEx", hr);
    std::wcout << L"URL: " << url << std::endl;

    if (SUCCEEDED(hr))
    {
        std::wcout << L"Included: " << (included ? L"TRUE" : L"FALSE") << std::endl;
        std::wcout << L"ClusionReason: " << static_cast<int>(reason) << std::endl;
    }
    std::wcout << std::endl;
}

int wmain(int argc, wchar_t** argv)
{
    const bool statusOnly = argc > 1 && _wcsicmp(argv[1], L"--status-only") == 0;
    const HRESULT initialization = CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED);
    PrintHR(L"CoInitializeEx", initialization);

    if (FAILED(initialization)) return 1;
    const bool uninitialize = initialization == S_OK || initialization == S_FALSE;

    ISearchManager* manager = nullptr;
    ISearchCatalogManager* catalog = nullptr;
    ISearchCrawlScopeManager* scope = nullptr;
    IEnumSearchRoots* roots = nullptr;
    HRESULT hr = E_FAIL;

    const CLSID CLSID_SearchManager =
    {
        0x7D096C5F, 0xAC08, 0x4F1F,
        { 0xBE, 0xB7, 0x5C, 0x22, 0xC5, 0x17, 0xCE, 0x39 }
    };

    const wchar_t* currentRoot =
        L"splanner://{S-1-5-21-757306850-4102904907-4125920651-1001}/localhost/";
    const wchar_t* legacyRoot =
        L"splanner://S-1-5-21-757306850-4102904907-4125920651-1001/localhost/";

    hr = CoCreateInstance(CLSID_SearchManager, nullptr, CLSCTX_LOCAL_SERVER, IID_PPV_ARGS(&manager));
    PrintHR(L"CoCreateInstance(SearchManager)", hr);
    if (FAILED(hr)) goto cleanup;

    hr = manager->GetCatalog(L"SystemIndex", &catalog);
    PrintHR(L"GetCatalog(SystemIndex)", hr);
    if (FAILED(hr)) goto cleanup;

    hr = catalog->GetCrawlScopeManager(&scope);
    PrintHR(L"GetCrawlScopeManager", hr);
    if (FAILED(hr)) goto cleanup;

    hr = scope->EnumerateRoots(&roots);
    PrintHR(L"EnumerateRoots", hr);
    if (SUCCEEDED(hr) && roots)
    {
        ULONG index = 0;
        for (;;)
        {
            ISearchRoot* root = nullptr;
            ULONG fetched = 0;
            const HRESULT nextHr = roots->Next(1, &root, &fetched);
            if (nextHr == S_FALSE || fetched == 0) break;
            if (FAILED(nextHr))
            {
                PrintHR(L"IEnumSearchRoots::Next", nextHr);
                break;
            }

            LPWSTR url = nullptr;
            const HRESULT urlHr = root->get_RootURL(&url);
            PrintHR(L"ISearchRoot::get_RootURL", urlHr);
            std::wcout << L"Root[" << index++ << L"]: "
                       << ((SUCCEEDED(urlHr) && url) ? url : L"(unavailable)")
                       << std::endl;
            if (url) CoTaskMemFree(url);
            root->Release();
        }
    }

    PrintScopeRules(scope);

    CheckUrl(scope, currentRoot);
    CheckUrl(scope, L"splanner://{S-1-5-21-757306850-4102904907-4125920651-1001}/localhost/goal/1");
    CheckUrl(scope, L"splanner://{S-1-5-21-757306850-4102904907-4125920651-1001}/localhost/task/1/1");
    CheckUrl(scope, legacyRoot);
    CheckUrl(scope, L"splanner://S-1-5-21-757306850-4102904907-4125920651-1001/localhost/goal/1");
    CheckUrl(scope, L"splanner://S-1-5-21-757306850-4102904907-4125920651-1001/localhost/task/1/1");

    if (statusOnly)
    {
        PrintCatalogState(catalog, L"Catalog state (status only)");
    }
    else
    {
        PrintCatalogState(catalog, L"Catalog state BEFORE reindex");
        hr = catalog->ReindexSearchRoot(currentRoot);
        PrintHR(L"ReindexSearchRoot(Splanner)", hr);
        PrintCatalogState(catalog, L"Catalog state AFTER reindex");
    }

cleanup:
    if (roots) roots->Release();
    if (scope) scope->Release();
    if (catalog) catalog->Release();
    if (manager) manager->Release();
    if (uninitialize) CoUninitialize();
    return FAILED(hr) ? 1 : 0;
}
