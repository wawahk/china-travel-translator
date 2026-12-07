#include <jni.h>
#include <llama.h>
#include <algorithm>
#include <chrono>
#include <unistd.h>
#include <android/log.h>
#include <cstdint>
#include <memory>
#include <mutex>
#include <stdexcept>
#include <string>
#include <vector>
namespace {
constexpr int kContext = 3072;
constexpr int kMaxOutput = 650;
std::once_flag initialized;
struct Engine {
    std::unique_ptr<llama_model, decltype(&llama_model_free)> model{nullptr, llama_model_free};
    std::unique_ptr<llama_context, decltype(&llama_free)> ctx{nullptr, llama_free};
    std::vector<llama_token> previousPrompt;
    explicit Engine(const char *path) {
        std::call_once(initialized, [] { llama_backend_init(); });
        auto params = llama_model_default_params();
        params.n_gpu_layers = 0;
        params.load_mode = LLAMA_LOAD_MODE_MMAP;
        model.reset(llama_model_load_from_file(path, params));
        if (!model) throw std::runtime_error("The translation model could not be loaded");
        auto options = llama_context_default_params();
        options.n_ctx = kContext;
        options.n_batch = 512;
        options.n_ubatch = 128;
        const auto usable = sysconf(_SC_NPROCESSORS_ONLN);
        int threads = static_cast<int>(std::clamp(usable, 1L, 4L));
        options.n_threads = threads;
        options.n_threads_batch = threads;
        __android_log_print(ANDROID_LOG_INFO, "ChinaTravelTiming", "workers=%d backend=%s", threads, llama_print_system_info());
        ctx.reset(llama_init_from_model(model.get(), options));
        if (!ctx) throw std::runtime_error("Not enough memory for the translation model");
    }
    std::string translate(const std::string &instruction) {
        // Hy-MT2's official chat_template.jinja: one user turn, no system turn.
        const std::string prompt = u8"<｜hy_begin▁of▁sentence｜><｜hy_User｜>" + instruction + u8"<｜hy_Assistant｜>";
        using Clock = std::chrono::steady_clock;
        const auto started = Clock::now();
        const auto elapsed = [&] { return std::chrono::duration_cast<std::chrono::milliseconds>(Clock::now() - started).count(); };
        const auto *vocab = llama_model_get_vocab(model.get());
        int count = llama_tokenize(vocab, prompt.data(), prompt.size(), nullptr, 0, false, true);
        if (count >= 0 || -int64_t(count) + kMaxOutput >= kContext)
            throw std::runtime_error("Text is too long for one translation");
        std::vector<llama_token> tokens(-count);
        count = llama_tokenize(vocab, prompt.data(), prompt.size(), tokens.data(), tokens.size(), false, true);
        if (count != static_cast<int>(tokens.size())) throw std::runtime_error("Cannot tokenize input");
        auto memory = llama_get_memory(ctx.get());
        // Keep only the exact shared token prefix; erase the old request and generated tail.
        // Re-decode at least the final prompt token so the new request has its own fresh logits.
        const int maxPrefix = std::min(count - 1, static_cast<int>(previousPrompt.size()));
        int prefix = 0;
        while (prefix < maxPrefix && previousPrompt[prefix] == tokens[prefix]) ++prefix;
        previousPrompt.clear();
        if (prefix == 0 || !llama_memory_seq_rm(memory, 0, prefix, -1)) {
            llama_memory_clear(memory, false);
            prefix = 0;
        }
        for (int off = prefix; off < count; off += 512) {
            auto batch = llama_batch_get_one(tokens.data() + off, std::min(512, count - off));
            if (llama_decode(ctx.get(), batch) != 0) throw std::runtime_error("Cannot encode input");
        }
        __android_log_print(ANDROID_LOG_INFO, "ChinaTravelTiming", "encoded tokens=%d reused=%d ms=%lld", count, prefix, (long long)elapsed());
        std::unique_ptr<llama_sampler, decltype(&llama_sampler_free)> sampler(
            llama_sampler_init_greedy(), llama_sampler_free);
        if (!sampler) throw std::runtime_error("Cannot initialize decoder");
        std::string translation;
        for (int i = 0; i < kMaxOutput; ++i) {
            llama_token next = llama_sampler_sample(sampler.get(), ctx.get(), -1);
            if (llama_vocab_is_eog(vocab, next)) {
                __android_log_print(ANDROID_LOG_INFO, "ChinaTravelTiming", "finished tokens=%d ms=%lld", i, (long long)elapsed());
                previousPrompt = std::move(tokens);
                return translation;
            }
            if (elapsed() > 95000) {
                __android_log_print(ANDROID_LOG_WARN, "ChinaTravelTiming", "deadline tokens=%d ms=%lld", i, (long long)elapsed());
                throw std::runtime_error("ระบบแปลใช้เวลานานเกินไป กรุณาลองแบ่งข้อความ");
            }
            char small[512];
            int size = llama_token_to_piece(vocab, next, small, sizeof(small), 0, false);
            if (size < 0) {
                std::vector<char> large(-size);
                size = llama_token_to_piece(vocab, next, large.data(), large.size(), 0, false);
                if (size < 0) throw std::runtime_error("Cannot decode token");
                translation.append(large.data(), size);
            } else {
                translation.append(small, size);
            }
            if (llama_decode(ctx.get(), llama_batch_get_one(&next, 1)) != 0)
                throw std::runtime_error("Cannot complete translation");
        }
        throw std::runtime_error("Translation exceeded output limit");
    }
};
void raise(JNIEnv *env, const char *message) {
    jclass e = env->FindClass("java/io/IOException");
    if (e != nullptr) env->ThrowNew(e, message);
}
}
extern "C" JNIEXPORT jlong JNICALL
Java_com_wawahk_chinatravel_DirectTranslator_nativeOpen(JNIEnv *env, jclass, jstring path) {
    const char *p = env->GetStringUTFChars(path, nullptr);
    if (!p) return 0;
    try {
        Engine *result = new Engine(p);
        env->ReleaseStringUTFChars(path, p);
        return reinterpret_cast<jlong>(result);
    } catch (const std::exception &e) {
        env->ReleaseStringUTFChars(path, p);
        raise(env, e.what());
        return 0;
    }
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_wawahk_chinatravel_DirectTranslator_nativeTranslate(JNIEnv *env, jclass, jlong handle, jbyteArray input) {
    try {
        if (!handle || !input) throw std::runtime_error("Invalid translation request");
        std::string str(env->GetArrayLength(input), '\0');
        env->GetByteArrayRegion(input, 0, str.size(), reinterpret_cast<jbyte *>(&str[0]));
        if (env->ExceptionCheck()) return nullptr;
        auto result = reinterpret_cast<Engine *>(handle)->translate(str);
        jbyteArray bytes = env->NewByteArray(result.size());
        if (bytes) env->SetByteArrayRegion(bytes, 0, result.size(), reinterpret_cast<const jbyte *>(result.data()));
        return bytes;
    } catch (const std::exception &e) {
        raise(env, e.what());
        return nullptr;
    }
}
extern "C" JNIEXPORT void JNICALL
Java_com_wawahk_chinatravel_DirectTranslator_nativeClose(JNIEnv *, jclass, jlong handle) {
    delete reinterpret_cast<Engine *>(handle);
}
