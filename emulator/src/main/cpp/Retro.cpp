#include "Player.h"
#include "libretro.h"
#include <dlfcn.h>
#include <cstring>
#include <algorithm>
#include <unistd.h>

namespace player {
namespace {
#define API_LIST(X) X(set_environment) X(set_video_refresh) X(set_audio_sample) X(set_audio_sample_batch) \
 X(set_controller_port_device) X(set_input_poll) X(set_input_state) X(init) X(deinit) X(load_game) X(unload_game) X(run) \
 X(cheat_reset) X(cheat_set) X(serialize_size) X(serialize) X(unserialize) X(get_memory_size) X(get_memory_data) X(get_system_av_info)
struct Api {
#define FIELD(name) decltype(&retro_##name) name;
    API_LIST(FIELD)
#undef FIELD
} api;
void* library;
bool initialized, loaded, writable, variableStateSize;
std::string directory, romPath;
Bytes previous;
System current;
void discardLog(retro_log_level, const char*, ...) {}
retro_pixel_format format;
bool environment(unsigned cmd, void* out) {
    switch (cmd) {
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            // VBA-M calls the log function unconditionally when adding codes.
            static_cast<retro_log_callback*>(out)->log = discardLog;
            return true;
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            *static_cast<const char**>(out) = directory.c_str();
            return true;
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT:
            format = *static_cast<retro_pixel_format*>(out);
            return format == RETRO_PIXEL_FORMAT_RGB565 || format == RETRO_PIXEL_FORMAT_XRGB8888 ||
                   format == RETRO_PIXEL_FORMAT_0RGB1555;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            *static_cast<bool*>(out) = true;
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
            *static_cast<bool*>(out) = false;
            return true;
        default: return false;
    }
}
void video(const void* data, unsigned w, unsigned h, size_t pitch) {
    if (!data || !w || !h || w > maxWidth || h > maxHeight ||
        pitch < w * (format == RETRO_PIXEL_FORMAT_XRGB8888 ? 4 : 2)) return;
    frame.width = w;
    frame.height = h;
    auto src = static_cast<const uint8_t*>(data);
    for (unsigned y = 0; y < h; ++y, src += pitch) {
        auto dst = frame.pixels + y * w;
        if (format == RETRO_PIXEL_FORMAT_RGB565) memcpy(dst, src, w * 2);
        else if (format == RETRO_PIXEL_FORMAT_XRGB8888) {
            auto row = reinterpret_cast<const uint32_t*>(src);
            for (unsigned x = 0; x < w; ++x) dst[x] = rgb(row[x]);
        } else {
            auto row = reinterpret_cast<const uint16_t*>(src);
            for (unsigned x = 0; x < w; ++x)
                dst[x] = ((row[x] & 0x7fe0) << 1) | (row[x] & 31);
        }
    }
}
size_t audio(const int16_t* data, size_t count) {
    size_t n = std::min<size_t>(count, (maxSamples - frame.samples) / 2);
    if (n) memcpy(frame.pcm + frame.samples, data, n * 4);
    frame.samples += n * 2;
    return count;
}
void sample(int16_t l, int16_t r) { int16_t pair[] = {l, r}; audio(pair, 1); }
int16_t input(unsigned port, unsigned device, unsigned, unsigned id) {
    return port < 4 && device == RETRO_DEVICE_JOYPAD && id < 16 && (inputForPort(port) & (1u << id));
}
bool start(System system, const std::string& path, const uint8_t* data, size_t size) {
    static const char* names[] = {"emu_gba", "emu_nes", "emu_snes", "emu_md"};
    current = system;
    variableStateSize = system == NES;
    if (system > MD || (system == GBA && (size > 33554432 || data[0xb2] != 0x96))) return false;
    auto name = std::string(LIB_PREFIX "lib") + names[system] + LIB_SUFFIX;
    library = dlopen(name.c_str(), RTLD_NOW | RTLD_LOCAL);
    if (!library) { fprintf(stderr, "%s\n", dlerror()); return false; }
#define BIND(key) api.key = reinterpret_cast<decltype(api.key)>(dlsym(library, "retro_" #key)); if (!api.key) return false;
    API_LIST(BIND)
#undef BIND
    directory = base.substr(0, base.find_last_of('/'));
    romPath = path;
    format = RETRO_PIXEL_FORMAT_0RGB1555;
    api.set_environment(environment);
    api.set_video_refresh(video);
    api.set_audio_sample_batch(audio);
    api.set_audio_sample(sample);
    api.set_input_poll([] {});
    api.set_input_state(input);
    api.init();
    initialized = true;
    retro_game_info game{romPath.c_str(), data, size, nullptr};
    if (!api.load_game(&game)) return false;
    loaded = true;
    // Genesis Plus GX registers its six-button pad as joypad subclass 1.
    const bool multitap = connected(2) || connected(3);
    if (system == MD) {
        // Genesis Plus GX subclass 6 is a Team Player with four six-button pads.
        api.set_controller_port_device(0, RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, multitap ? 6 : 1));
        if (!multitap) api.set_controller_port_device(1, RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 1));
    } else if (system == SNES) {
        api.set_controller_port_device(1, multitap ? RETRO_DEVICE_SUBCLASS(RETRO_DEVICE_JOYPAD, 0)
                                                   : RETRO_DEVICE_JOYPAD);
    }
    retro_system_av_info info{};
    api.get_system_av_info(&info);
    frame.rate = int(info.timing.sample_rate + .5);
    frame.fps = info.timing.fps;
    auto file = base + ".sav";
    writable = access(file.c_str(), F_OK) != 0;
    if (!writable) {
        auto memory = api.get_memory_data(RETRO_MEMORY_SAVE_RAM);
        auto length = api.get_memory_size(RETRO_MEMORY_SAVE_RAM);
        if (memory && read(file, previous, length) && previous.size() == length) {
            memcpy(memory, previous.data(), length);
            writable = true;
        }
    }
    return true;
}
bool store(bool save) {
    auto file = statePath;
    // Nestopia encodes a variable-length stream. Its size before frame one
    // can differ from the checkpoint saved later in the same game.
    if (!save && variableStateSize) {
        Bytes bytes;
        return read(file, bytes, 32u << 20) && api.unserialize(bytes.data(), bytes.size());
    }
    size_t length = api.serialize_size();
    if (!length || length > (32u << 20)) return false;
    Bytes bytes(length);
    if (save) return api.serialize(bytes.data(), length) && write(file, bytes.data(), length);
    return read(file, bytes, length) && bytes.size() == length && api.unserialize(bytes.data(), length);
}
bool battery() {
    if (!writable) return false;
    auto data = static_cast<uint8_t*>(api.get_memory_data(RETRO_MEMORY_SAVE_RAM));
    size_t size = api.get_memory_size(RETRO_MEMORY_SAVE_RAM);
    if (!size || !data || (size == previous.size() && !memcmp(data, previous.data(), size))) return true;
    if (!write(base + ".sav", data, size)) return false;
    previous.assign(data, data + size);
    return true;
}
bool apply(const Codes& codes) {
    for (const auto& line : codes) {
        if (current == GBA) {
            // VBA-M requires an exact pair and only accepts plain CBA writes here.
            if (line.size() != 13 || line[8] != ' ' || (line[0] != '3' && line[0] != '8') ||
                line.substr(0, 8).find_first_not_of("0123456789ABCDEF") != std::string::npos ||
                line.substr(9).find_first_not_of("0123456789ABCDEF") != std::string::npos) return false;
        } else if (current == NES && line.size() != 6 && line.size() != 8) return false;
        else if (current == SNES && line.size() != 8 && line.size() != 9) return false;
        else if (current == MD && line.size() != 9 && line.size() != 11) return false;
    }
    api.cheat_reset();
    // Each of these cores appends on set. VBA-M also uses index as a string offset.
    for (const auto& line : codes) api.cheat_set(0, true, line.c_str());
    return true;
}
void end() {
    if (loaded) api.cheat_reset();
    if (loaded) api.unload_game();
    if (initialized) api.deinit();
    if (library) dlclose(library);
    library = nullptr;
    previous.clear();
    loaded = initialized = writable = false;
}
}
const Engine retro{start, [](unsigned, int) { api.run(); }, store, battery, end, apply};
}
