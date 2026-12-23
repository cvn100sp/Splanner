
#include <jni.h>
#include <windows.h>
#include <userconsentverifierinterop.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Security.Credentials.UI.h>
#include <shobjidl_core.h>
#include <propkey.h>
#include <propvarutil.h>
#include <wrl/client.h>
#include <cstdint>
#include <string>
#include <vector>

using namespace winrt;
using namespace Windows::Foundation;
using namespace Windows::Security::Credentials::UI;
using Microsoft::WRL::ComPtr;

extern "C"
JNIEXPORT jint JNICALL
Java_com_windows_splanner_WindowsHelloManager_authenticate(
        JNIEnv* env,
        jobject,
        jlong hwndValue
) {
    try {
        init_apartment(apartment_type::multi_threaded);
        HWND hwnd = reinterpret_cast<HWND>(
                static_cast<intptr_t>(hwndValue)
        );
        if (hwnd == nullptr) {
            return -1;
        }
        //winhello interface
        auto interop = get_activation_factory<
                UserConsentVerifier,
                IUserConsentVerifierInterop
        >();

        hstring message = L"Touch ID or passcode";

        // Request.
        auto operation = capture<
                         IAsyncOperation<UserConsentVerificationResult>
                         >(
                                 interop,
                                         &IUserConsentVerifierInterop::RequestVerificationForWindowAsync,
                                         hwnd,
                                         reinterpret_cast<HSTRING>(get_abi(message))
                         );

        auto result = operation.get();
        return static_cast<jint>(result);
    }
    catch (...) {
        return -1;
    }
}

namespace {

struct JumpTask {
    const wchar_t* title;
    const wchar_t* description;
    const wchar_t* arguments;
};

HRESULT createJumpTask(
        const std::wstring& executablePath,
        const JumpTask& task,
        IObjectCollection* collection
) {
    ComPtr<IShellLinkW> link;
    HRESULT hr = CoCreateInstance(
            CLSID_ShellLink,
            nullptr,
            CLSCTX_INPROC_SERVER,
            IID_PPV_ARGS(&link)
    );
    if (FAILED(hr)) return hr;

    hr = link->SetPath(executablePath.c_str());
    if (FAILED(hr)) return hr;

    hr = link->SetArguments(task.arguments);
    if (FAILED(hr)) return hr;

    hr = link->SetIconLocation(executablePath.c_str(), 0);
    if (FAILED(hr)) return hr;

    hr = link->SetDescription(task.description);
    if (FAILED(hr)) return hr;

    ComPtr<IPropertyStore> properties;
    hr = link.As(&properties);
    if (FAILED(hr)) return hr;

    PROPVARIANT titleValue;
    PropVariantInit(&titleValue);
    hr = InitPropVariantFromString(task.title, &titleValue);
    if (SUCCEEDED(hr)) {
        hr = properties->SetValue(PKEY_Title, titleValue);
    }
    PropVariantClear(&titleValue);
    if (FAILED(hr)) return hr;

    hr = properties->Commit();
    if (FAILED(hr)) return hr;

    return collection->AddObject(link.Get());
}

} // namespace

extern "C"
JNIEXPORT jint JNICALL
Java_com_windows_splanner_WindowsHelloManager_registerJumpListNative(
        JNIEnv*,
        jobject
) {
    HRESULT apartmentResult = CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED);
    const bool shouldUninitialize = SUCCEEDED(apartmentResult);

    if (FAILED(apartmentResult) && apartmentResult != RPC_E_CHANGED_MODE) {
        return static_cast<jint>(apartmentResult);
    }

    HRESULT hr = S_OK;
    bool listStarted = false;

    do {
        std::vector<wchar_t> pathBuffer(32768);
        DWORD pathLength = GetModuleFileNameW(
                nullptr,
                pathBuffer.data(),
                static_cast<DWORD>(pathBuffer.size())
        );
        if (pathLength == 0 || pathLength >= pathBuffer.size()) {
            hr = HRESULT_FROM_WIN32(GetLastError());
            if (SUCCEEDED(hr)) hr = E_FAIL;
            break;
        }
        const std::wstring executablePath(pathBuffer.data(), pathLength);

        ComPtr<ICustomDestinationList> destinationList;
        hr = CoCreateInstance(
                CLSID_DestinationList,
                nullptr,
                CLSCTX_INPROC_SERVER,
                IID_PPV_ARGS(&destinationList)
        );
        if (FAILED(hr)) break;

        // Leave AppUserModelID inferred by the Shell so the list follows
        // the identity of the existing unpackaged application shortcut.
        UINT maximumSlots = 0;
        ComPtr<IObjectArray> removedItems;
        hr = destinationList->BeginList(
                &maximumSlots,
                IID_PPV_ARGS(&removedItems)
        );
        if (FAILED(hr)) break;
        listStarted = true;

        ComPtr<IObjectCollection> tasks;
        hr = CoCreateInstance(
                CLSID_EnumerableObjectCollection,
                nullptr,
                CLSCTX_INPROC_SERVER,
                IID_PPV_ARGS(&tasks)
        );
        if (FAILED(hr)) break;

        const JumpTask jumpTasks[] = {
                {L"Создать цель", L"Создать новую цель в Splanner", L"--splanner-action=create-goal"},
                {L"Активные цели", L"Открыть список целей", L"--splanner-action=main"},
                {L"Календарь", L"Открыть календарь целей", L"--splanner-action=calendar"},
                {L"Отчёты", L"Открыть отчёты Splanner", L"--splanner-action=reports"},
                {L"Настройки", L"Открыть настройки Splanner", L"--splanner-action=settings"}
        };

        for (const auto& task : jumpTasks) {
            hr = createJumpTask(executablePath, task, tasks.Get());
            if (FAILED(hr)) break;
        }
        if (FAILED(hr)) break;

        ComPtr<IObjectArray> taskArray;
        hr = tasks.As(&taskArray);
        if (FAILED(hr)) break;

        hr = destinationList->AddUserTasks(taskArray.Get());
        if (FAILED(hr)) break;

        hr = destinationList->CommitList();
        if (SUCCEEDED(hr)) {
            listStarted = false;
        }
    } while (false);

    if (listStarted) {
        // Preserve the previous list if the new one could not be completed.
        ComPtr<ICustomDestinationList> destinationList;
        if (SUCCEEDED(CoCreateInstance(
                CLSID_DestinationList,
                nullptr,
                CLSCTX_INPROC_SERVER,
                IID_PPV_ARGS(&destinationList)))) {
            destinationList->AbortList();
        }
    }

    if (shouldUninitialize) {
        CoUninitialize();
    }

    return static_cast<jint>(hr);
}
