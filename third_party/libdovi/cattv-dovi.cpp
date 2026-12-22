#include <jni.h>
#include <cstdint>
#include <memory>
#include <vector>

extern "C" {
struct RpuOpaque;
struct RpuDataHeader;
struct DoviData { const uint8_t* data; size_t len; };
RpuOpaque* dovi_parse_unspec62_nalu(const uint8_t*, size_t);
void dovi_rpu_free(RpuOpaque*);
const RpuDataHeader* dovi_rpu_get_header(const RpuOpaque*);
void dovi_rpu_free_header(const RpuDataHeader*);
int32_t dovi_convert_rpu_with_mode(RpuOpaque*, uint8_t);
const DoviData* dovi_write_unspec62_nalu(RpuOpaque*);
void dovi_data_free(const DoviData*);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_github_avbox_osc_player_engine_DolbyVisionRpu_convertProfile7(
    JNIEnv* env, jclass, jbyteArray source, jint offset, jint length) {
    constexpr jint maxRpuBytes = 1024 * 1024;
    if (!source || offset < 0 || length < 2 || length > maxRpuBytes) return nullptr;
    const jsize sourceLength = env->GetArrayLength(source);
    if (offset > sourceLength || length > sourceLength - offset) return nullptr;
    std::vector<uint8_t> input(static_cast<size_t>(length));
    env->GetByteArrayRegion(source, offset, length, reinterpret_cast<jbyte*>(input.data()));
    if (env->ExceptionCheck()) return nullptr;
    if ((input[0] >> 1 & 0x3f) != 62) return nullptr;
    std::unique_ptr<RpuOpaque, decltype(&dovi_rpu_free)> rpu(
        dovi_parse_unspec62_nalu(input.data(), input.size()), dovi_rpu_free);
    if (!rpu) return nullptr;
    std::unique_ptr<const RpuDataHeader, decltype(&dovi_rpu_free_header)> header(
        dovi_rpu_get_header(rpu.get()), dovi_rpu_free_header);
    if (!header || *reinterpret_cast<const uint8_t*>(header.get()) != 7) return nullptr;
    if (dovi_convert_rpu_with_mode(rpu.get(), 2) != 0) return nullptr;
    std::unique_ptr<const DoviData, decltype(&dovi_data_free)> output(
        dovi_write_unspec62_nalu(rpu.get()), dovi_data_free);
    if (!output || !output->data || output->len < 2 || output->len > maxRpuBytes) return nullptr;
    jbyteArray result = env->NewByteArray(static_cast<jsize>(output->len));
    if (!result) return nullptr;
    env->SetByteArrayRegion(result, 0, static_cast<jsize>(output->len),
        reinterpret_cast<const jbyte*>(output->data));
    return env->ExceptionCheck() ? nullptr : result;
}
