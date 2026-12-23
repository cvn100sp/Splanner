 
#include <jni.h>
#include <windows.h>
#include <userconsentverifierinterop.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.ApplicationModel.DataTransfer.h>
#include <shobjidl_core.h>
#include <string>
#include <winrt/Windows.Security.Credentials.UI.h>
#include <shobjidl_core.h>
#include <propkey.h>
#include <propvarutil.h>
#include <wrl/client.h>
#include <cstdint>
#include <string>
#include <vector>
#include <iterator>

namespace wf = winrt::Windows::Foundation;
namespace wsc = winrt::Windows::Security::Credentials::UI;

using Microsoft::WRL::ComPtr;

extern "C"
JNIEXPORT jint JNICALL
Java_com_windows_splanner_WindowsHelloManager_authenticate(
        JNIEnv* env,
        jobject,
        jlong hwndValue
) {
    try {
        winrt::init_apartment(winrt::apartment_type::multi_threaded);
        HWND hwnd = reinterpret_cast<HWND>(
                static_cast<intptr_t>(hwndValue)
        );
        if (hwnd == nullptr) {
            return -1;
        }
        //winhello interface
        auto interop = winrt::get_activation_factory<
                wsc::UserConsentVerifier,
                IUserConsentVerifierInterop
        >();

        winrt::hstring message = L"Touch ID or passcode";

        // Request.
        auto operation = winrt::capture<
                         wf::IAsyncOperation<wsc::UserConsentVerificationResult>
                         >(
                                 interop,
                                         &IUserConsentVerifierInterop::RequestVerificationForWindowAsync,
                                         hwnd,
                                         reinterpret_cast<HSTRING>(winrt::get_abi(message))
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
    ComPtr<ICustomDestinationList> destinationList;

    do {
        std::vector<wchar_t> pathBuffer(32768);
        DWORD pathLength = GetModuleFileNameW(
                nullptr,
                pathBuffer.data(),
                static_cast<DWORD>(pathBuffer.size())
        );
        if (pathLength == 0 || pathLength >= pathBuffer.size()) {
            const DWORD error = GetLastError();
            hr = error == ERROR_SUCCESS ? E_FAIL : HRESULT_FROM_WIN32(error);
            break;
        }
        const std::wstring executablePath(pathBuffer.data(), pathLength);

        hr = CoCreateInstance(
                CLSID_DestinationList,
                nullptr,
                CLSCTX_INPROC_SERVER,
                IID_PPV_ARGS(&destinationList)
        );
        if (FAILED(hr)) break;

        // Keep the Shell's existing application identity; this avoids
        // assigning an AppUserModelID that differs from the installed shortcut.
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

        UINT removedCount = 0;
        if (removedItems.Get() != nullptr) {
            hr = removedItems->GetCount(&removedCount);
            if (FAILED(hr)) break;
        }

        UINT addedCount = 0;
        for (const auto& task : jumpTasks) {
            bool wasRemoved = false;

            // Windows returns destinations explicitly removed by the user.
            // Do not immediately re-add those tasks on the next refresh.
            for (UINT i = 0; i < removedCount; ++i) {
                ComPtr<IShellLinkW> removedLink;
                if (FAILED(removedItems->GetAt(i, IID_PPV_ARGS(&removedLink)))) {
                    continue;
                }

                wchar_t removedArguments[2048] = {};
                if (SUCCEEDED(removedLink->GetArguments(
                        removedArguments,
                        static_cast<int>(std::size(removedArguments))
                )) && std::wstring(removedArguments) == task.arguments) {
                    wasRemoved = true;
                    break;
                }
            }

            if (wasRemoved || addedCount >= maximumSlots) {
                continue;
            }

            hr = createJumpTask(executablePath, task, tasks.Get());
            if (FAILED(hr)) break;
            ++addedCount;
        }
        if (FAILED(hr)) break;

        ComPtr<IObjectArray> taskArray;
        hr = tasks.As(&taskArray);
        if (FAILED(hr)) break;

        if (addedCount > 0) {
            hr = destinationList->AddUserTasks(taskArray.Get());
            if (FAILED(hr)) break;
        }

        hr = destinationList->CommitList();
        if (SUCCEEDED(hr)) {
            listStarted = false;
        }
    } while (false);

    if (listStarted && destinationList.Get() != nullptr) {
        destinationList->AbortList();
    }

    if (shouldUninitialize) {
        CoUninitialize();
    }

    return static_cast<jint>(hr);
}

namespace {
using winrt::Windows::ApplicationModel::DataTransfer::DataTransferManager;
using winrt::Windows::ApplicationModel::DataTransfer::DataRequestedEventArgs;
using winrt::Windows::ApplicationModel::DataTransfer::DataPackageOperation;

DataTransferManager shareManager{nullptr};
winrt::event_token shareEventToken{};
bool hasShareEvent = false;
HWND shareWindow = nullptr;

std::wstring JStringToWString(JNIEnv* env, jstring value) {
    if (value == nullptr) return {};
    const jchar* chars = env->GetStringChars(value, nullptr);
    if (chars == nullptr) return {};
    const jsize length = env->GetStringLength(value);
    std::wstring result(reinterpret_cast<const wchar_t*>(chars), static_cast<size_t>(length));
    env->ReleaseStringChars(value, chars);
    return result;
}
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_windows_splanner_WindowsHelloManager_shareTextNative(
        JNIEnv* env, jobject, jlong hwndValue, jstring titleValue, jstring textValue
) {
    try {
        try {
            winrt::init_apartment(winrt::apartment_type::multi_threaded);
        } catch (winrt::hresult_error const& error) {
            // The Compose/AWT UI thread may already have an STA apartment.
            if (error.code() != RPC_E_CHANGED_MODE) throw;
        }

        HWND hwnd = reinterpret_cast<HWND>(static_cast<intptr_t>(hwndValue));
        if (hwnd == nullptr || titleValue == nullptr || textValue == nullptr) return JNI_FALSE;

        std::wstring title = JStringToWString(env, titleValue);
        std::wstring text = JStringToWString(env, textValue);
        if (title.empty()) title = L"Задача";
        if (text.empty()) return JNI_FALSE;

        auto interop = winrt::get_activation_factory<DataTransferManager, IDataTransferManagerInterop>();
        constexpr winrt::guid dataTransferManagerIid{
            0xa5caee9b, 0x8708, 0x49d1,
            {0x8d, 0x36, 0x67, 0xd2, 0x5a, 0x8d, 0xa0, 0x0c}
        };

        if (!shareManager || shareWindow != hwnd) {
            if (hasShareEvent && shareManager) {
                shareManager.DataRequested(shareEventToken);
                hasShareEvent = false;
            }
            winrt::check_hresult(interop->GetForWindow(hwnd, dataTransferManagerIid, winrt::put_abi(shareManager)));
            shareWindow = hwnd;
        }

        if (hasShareEvent) {
            shareManager.DataRequested(shareEventToken);
            hasShareEvent = false;
        }

        const winrt::hstring shareTitle{title};
        const winrt::hstring shareText{text};

        shareEventToken = shareManager.DataRequested(
            [shareTitle, shareText](DataTransferManager const&, DataRequestedEventArgs const& args) {
                auto request = args.Request();
                auto data = request.Data();
                data.Properties().Title(shareTitle);
                data.Properties().Description(L"Задача из Splanner");
                data.SetText(shareText);
                data.RequestedOperation(DataPackageOperation::Copy);
            }
        );
        hasShareEvent = true;

        winrt::check_hresult(interop->ShowShareUIForWindow(hwnd));
        return JNI_TRUE;
    } catch (winrt::hresult_error const& error) {
        wchar_t message[256]{};
        swprintf_s(message, L"Splanner Share failed: 0x%08X\n",
                   static_cast<unsigned int>(error.code().value));
        OutputDebugStringW(message);
        return JNI_FALSE;
    } catch (...) {
        OutputDebugStringW(L"Splanner Share failed with an unknown error.\n");
        return JNI_FALSE;
    }
}
