
#include <jni.h>
#include <windows.h>
#include <userconsentverifierinterop.h>
#include <winrt/Windows.Foundation.h>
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

        hstring message = L"Touch ID или код-пароль";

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
    catch (const winrt::hresult_error&) {
        return -1;
    }
    catch (...) {
        return -1;
    }
}
