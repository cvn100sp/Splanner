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
    std::wcout << L"\\n=== " << label << L" ===" << std::endl;

    CatalogStatus status = CATALOG_STATUS_IDLE;
    CatalogPausedReason pausedReason = CATALOG_PAUSED_REASON_NONE;
    HRESULT hr = catalog->GetCatalogStatus(&status, &pausedReason);
    PrintHR(L"GetCatalogStatus", hr);

    if (SUCCEEDED(hr))
    {
        std::wcout << L"CatalogStatus: "
                   << static_cast<int>(status) << std::endl;
        std::wcout << L"CatalogPausedReason: "
                   << static_cast<int>(pausedReason) << std::endl;
    }

    LPWSTR currentUrl = nullptr;
    hr = catalog->URLBeingIndexed(&currentUrl);
    PrintHR(L"URLBeingIndexed", hr);
    std::wcout << L"CurrentURL: "
               << (currentUrl ? currentUrl : L"(none)") << std::endl;
    if (currentUrl)
        CoTaskMemFree(currentUrl);

    LONG incremental = 0;
    LONG notifications = 0;
    LONG highPriority = 0;
    hr = catalog->NumberOfItemsToIndex(
        &incremental, &notifications, &highPriority);
    PrintHR(L"NumberOfItemsToIndex", hr);

    if (SUCCEEDED(hr))
    {
        std::wcout << L"IncrementalCount: " << incremental << std::endl;
        std::wcout << L"NotificationQueue: " << notifications << std::endl;
        std::wcout << L"HighPriorityQueue: " << highPriority << std::endl;
    }
}

int wmain(int argc, wchar_t** argv)
{
    const bool statusOnly = argc > 1 && _wcsicmp(argv[1], L"--status-only") == 0;
    HRESULT hr = CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED);
    PrintHR(L"CoInitializeEx", hr);

    if (FAILED(hr))
        return 1;

    ISearchManager* manager = nullptr;
    ISearchCatalogManager* catalog = nullptr;
    ISearchCrawlScopeManager* scope = nullptr;
    IEnumSearchRoots* roots = nullptr;

    const CLSID CLSID_SearchManager =
    {
        0x7D096C5F,
        0xAC08,
        0x4F1F,
        { 0xBE, 0xB7, 0x5C, 0x22, 0xC5, 0x17, 0xCE, 0x39 }
    };

    const wchar_t* rootUrl =
        L"splanner://{S-1-5-21-757306850-4102904907-4125920651-1001}/localhost/goal/";

    hr = CoCreateInstance(
        CLSID_SearchManager,
        nullptr,
        CLSCTX_LOCAL_SERVER,
        IID_PPV_ARGS(&manager)
    );
    PrintHR(L"CoCreateInstance(SearchManager)", hr);
    if (FAILED(hr))
        goto cleanup;

    hr = manager->GetCatalog(L"SystemIndex", &catalog);
    PrintHR(L"GetCatalog(SystemIndex)", hr);
    if (FAILED(hr))
        goto cleanup;

    hr = catalog->GetCrawlScopeManager(&scope);
    PrintHR(L"GetCrawlScopeManager", hr);
    if (FAILED(hr))
        goto cleanup;

    // Enumerate the actual registered search roots, not just inclusion rules.
    hr = scope->EnumerateRoots(&roots);
    PrintHR(L"EnumerateRoots", hr);
    if (SUCCEEDED(hr) && roots)
    {
        ULONG index = 0;
        for (;;)
        {
            ISearchRoot* root = nullptr;
            ULONG fetched = 0;
            HRESULT nextHr = roots->Next(1, &root, &fetched);

            if (nextHr == S_FALSE || fetched == 0)
                break;

            if (FAILED(nextHr))
            {
                PrintHR(L"IEnumSearchRoots::Next", nextHr);
                break;
            }

            LPWSTR url = nullptr;
            HRESULT urlHr = root->get_RootURL(&url);
            PrintHR(L"ISearchRoot::get_RootURL", urlHr);

            std::wcout << L"Root[" << index++ << L"]: "
                       << ((SUCCEEDED(urlHr) && url) ? url : L"(unavailable)")
                       << std::endl;

            if (url)
                CoTaskMemFree(url);
            root->Release();
        }
    }

    {
        const wchar_t* urls[] = {
            rootUrl,
            L"splanner://S-1-5-21-757306850-4102904907-4125920651-1001/localhost/goal/test"
        };

        for (const auto url : urls)
        {
            BOOL included = FALSE;
            hr = scope->IncludedInCrawlScope(url, &included);
            PrintHR(L"IncludedInCrawlScope", hr);
            std::wcout << L"URL: " << url << std::endl;
            std::wcout << L"Included: "
                       << (included ? L"TRUE" : L"FALSE")
                       << std::endl << std::endl;

            if (FAILED(hr))
                goto cleanup;
        }
    }

    if (statusOnly)
    {
        // Observe the catalog without queuing another crawl.
        PrintCatalogState(catalog, L"Catalog state (status only)");
    }
    else
    {
        // Capture catalog activity before and after requesting the crawl.
        PrintCatalogState(catalog, L"Catalog state BEFORE reindex");

        // ReindexSearchRoot requires this URL to be a registered search root.
        hr = catalog->ReindexSearchRoot(rootUrl);
        PrintHR(L"ReindexSearchRoot(Splanner)", hr);

        PrintCatalogState(catalog, L"Catalog state AFTER reindex");
    }

cleanup:
    if (roots) roots->Release();
    if (scope) scope->Release();
    if (catalog) catalog->Release();
    if (manager) manager->Release();

    CoUninitialize();
    return FAILED(hr) ? 1 : 0;
}
