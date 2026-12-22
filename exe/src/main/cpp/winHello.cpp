
#include <jni.h>
#include <windows.h>
#include <userconsentverifierinterop.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.ApplicationModel.DataTransfer.h>
#include <shobjidl_core.h>
#include <string>
#include <winrt/Windows.Security.Credentials.UI.h>
#include <cstdint>

using namespace winrt;
using namespace Windows::Foundation;
using namespace Windows::Security::Credentials::UI;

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
