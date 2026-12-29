#include "../Player.h"
#ifdef __ANDROID__
#include <android/log.h>
#endif
#include <dlfcn.h>
#include <sys/stat.h>
#include <thread>
#include <mutex>
#include <condition_variable>
#include <chrono>
#include <algorithm>
#include <cstring>
#include <cstdlib>
extern "C" void player_apply_n64_cheats(void);
#include <SDL.h>
#include <m64p_config.h>
#include <m64p_frontend.h>
#include <m64p_vidext.h>
#include <main/version.h>
extern "C" {
#include <plugin/plugin.h>
}

namespace {
std::string folder;
std::thread cpu;
std::mutex lock;
std::condition_variable condition;
bool ready, stopping, done, initialized, cart;
int result;
unsigned buttons[4];
AUDIO_INFO sound;
unsigned sourceRate, phase;

void debug(void*, int level, const char* message) {
#ifdef __ANDROID__
    if (level <= M64MSG_WARNING) __android_log_write(ANDROID_LOG_WARN, "GameEmu64", message);
#else
    if (level <= M64MSG_WARNING) fprintf(stderr, "%s\n", message);
#endif
}
void changed(void*, m64p_core_param param, int value) {
    if (param == M64CORE_STATE_LOADCOMPLETE || param == M64CORE_STATE_SAVECOMPLETE) result = value;
}

struct Plugin {
    const char* library;
    m64p_plugin_type type;
    void* handle = nullptr;
    bool started = false;

    bool attach(void* core) {
        handle = dlopen(library, RTLD_NOW | RTLD_LOCAL);
        if (!handle) return false;
        auto init = reinterpret_cast<ptr_PluginStartup>(dlsym(handle, "PluginStartup"));
        started = init && init(core, nullptr, debug) == M64ERR_SUCCESS;
        return started && CoreAttachPlugin(type, handle) == M64ERR_SUCCESS;
    }
    void release() {
        if (!handle) return;
        if (started) {
            CoreDetachPlugin(type);
            auto shutdown = reinterpret_cast<ptr_PluginShutdown>(dlsym(handle, "PluginShutdown"));
            if (shutdown) shutdown();
        }
        dlclose(handle);
        handle = nullptr;
        started = false;
    }
};
Plugin video{"libemu_glide.so", M64PLUGIN_GFX};
Plugin signalProcessor{"libemu_rsp.so", M64PLUGIN_RSP};

void rate(int system) {
    const unsigned clock = system == SYSTEM_PAL ? 49656530 : 48681812;
    sourceRate = clock / ((*sound.AI_DACRATE_REG & 0x3fff) + 1);
    if (sourceRate < 8000 || sourceRate > 192000) sourceRate = 32000;
    phase = 0;
}
void samples() {
    auto& frame = player::frame;
    unsigned start = *sound.AI_DRAM_ADDR_REG & 0x7ffff8;
    unsigned size = std::min(*sound.AI_LEN_REG & 0x3fff8u, 0x800000u - start);
    auto src = reinterpret_cast<const int16_t*>(sound.RDRAM + start);
    for (unsigned i = 0; i < size/2; i+=2) {
        phase += frame.rate;
        while (phase >= sourceRate) {
            phase -= sourceRate;
            if (frame.samples+2 > player::maxSamples) return;
            frame.pcm[frame.samples++] = src[i+1];
            frame.pcm[frame.samples++] = src[i];
        }
    }
}
void keys(int port, BUTTONS* k) {
    k->Value = 0;
    if (port < 0 || port >= 4) return;
    const unsigned value = buttons[port];
    auto key = [value](int i) { return (value >> i) & 1u; };
    k->A_BUTTON = key(8);
    k->B_BUTTON = key(0);
    k->Z_TRIG = key(2);
    k->START_BUTTON = key(3);
    k->L_TRIG = key(10);
    k->R_TRIG = key(11);
    k->U_CBUTTON = key(9);
    k->D_CBUTTON = key(1);
    k->L_CBUTTON = key(12);
    k->R_CBUTTON = key(13);
    k->U_DPAD = key(4);
    k->D_DPAD = key(5);
    k->L_DPAD = key(6);
    k->R_DPAD = key(7);
    k->X_AXIS = int8_t(value >> 16);
    k->Y_AXIS = int8_t(value >> 24);
}

bool start(player::System, const std::string&, const uint8_t* data, size_t size) {
    if (size < 4096 || size > (64u << 20) || (size & 3)) return false;
    // The fallback save name comes from the cartridge title.
    if (memchr(data + 32, '/', 20) || memchr(data + 32, '\\', 20)) return false;
    folder = player::base + ".n64/";
    if (mkdir(folder.c_str(), 0700) && errno != EEXIST) return false;
    if (CoreStartup(FRONTEND_API_VERSION, folder.c_str(), folder.c_str(), nullptr, debug, nullptr, changed)) return false;
    initialized = true;
    // The pinned core initializes the other three plugin slots but omits RSP.
    plugin_connect(M64PLUGIN_RSP, nullptr);
    m64p_handle config;
    int interpreter = 1;
    if (ConfigOpenSection("Core", &config) ||
        ConfigSetParameter(config, "R4300Emulator", M64TYPE_INT, &interpreter) ||
        ConfigSetParameter(config, "SaveSRAMPath", M64TYPE_STRING, folder.c_str()) ||
        ConfigSetParameter(config, "SaveStatePath", M64TYPE_STRING, folder.c_str())) return false;
    m64p_handle screen;
    int width = 640, height = 480;
    if (ConfigOpenSection("Video-General", &screen)) return false;
    ConfigSetParameter(screen, "ScreenWidth", M64TYPE_INT, &width);
    ConfigSetParameter(screen, "ScreenHeight", M64TYPE_INT, &height);
    if (CoreDoCommand(M64CMD_ROM_OPEN, size, const_cast<uint8_t*>(data))) return false;
    cart = true;
    std::fill_n(buttons, 4, 0u);
    phase = 0;
    sourceRate = 32000;
    player::frame.width = width;
    player::frame.height = height;
    player::frame.rate = 48000;
    int order = data[0] == 0x80 ? 0 : data[0] == 0x37 ? 1 : 3;
    player::frame.fps = strchr("DFIPSUXY", data[0x3e ^ order]) ? 50 : 60;
    audio.initiateAudio = [](AUDIO_INFO info) { sound = info; return 1; };
    audio.aiDacrateChanged = rate;
    audio.aiLenChanged = samples;
    audio.setSpeedFactor = [](int) {};
    input.initiateControllers = [](CONTROL_INFO info) {
        for (int i = 0; i < 4; ++i) {
            info.Controls[i].Present = player::connected(i);
            info.Controls[i].Plugin = player::connected(i) ? PLUGIN_MEMPAK : PLUGIN_NONE;
        }
    };
    input.getKeys = keys;
    input.controllerCommand = [](int, unsigned char*) {};
    if (plugin_start(M64PLUGIN_AUDIO) || plugin_start(M64PLUGIN_INPUT)) return false;
#ifdef __ANDROID__
    void* handle = dlopen("libgameemu.so", RTLD_NOW | RTLD_LOCAL);
    if (!handle) return false;
    bool ok = video.attach(handle) && signalProcessor.attach(handle);
    dlclose(handle);
    if (!ok) return false;
#endif
    stopping = ready = done = false;
    cpu = std::thread([] {
        CoreDoCommand(M64CMD_EXECUTE, 0, nullptr);
        std::lock_guard<std::mutex> guard(lock);
        done = true;
        condition.notify_all();
    });
    std::unique_lock<std::mutex> guard(lock);
    return condition.wait_for(guard, std::chrono::seconds(15), [] { return ready || done; }) && ready;
}
void step(unsigned keys, int) {
    std::unique_lock<std::mutex> guard(lock);
    if (done) { player::frame.width = 0; return; }
    buttons[0] = keys;
    for (unsigned i = 1; i < 4; ++i) buttons[i] = player::inputForPort(i);
    ready = false;
    condition.notify_all();
    if (!condition.wait_for(guard, std::chrono::seconds(5), [] { return ready || done; })) {
        // A stopped VI stream must not block the session queue indefinitely.
        stopping = true;
        CoreDoCommand(M64CMD_STOP, 0, nullptr);
        condition.notify_all();
        condition.wait(guard, [] { return done; });
    }
    if (done) player::frame.width = 0;
}
bool store(bool save) {
    auto name = player::statePath;
    auto path = save ? name + ".tmp" : name;
    result = -1;
    if (CoreDoCommand(save ? M64CMD_STATE_SAVE : M64CMD_STATE_LOAD, 1, &path[0])) return false;
    for (int i = 0; i < 60 && result == -1; ++i) step(0, -1);
    return result == 1 && (!save || rename(path.c_str(), name.c_str()) == 0);
}
bool apply(const player::Codes& lines) {
    std::vector<m64p_cheat_code> codes;
    for (const auto& line : lines) {
        if (line.size() != 13 || line[8] != ' ') return false;
        uint32_t address = std::strtoul(line.c_str(), nullptr, 16);
        if ((address >> 24 != 0x80 && address >> 24 != 0x81) ||
            (address & 0x00800000) || ((address & 0x01000000) && (address & 1))) return false;
        codes.push_back({address, int(std::strtoul(line.c_str()+9, nullptr, 16))});
    }
    if (codes.empty()) {
        CoreCheatEnabled("GameEmu", 0);
        return true;
    }
    return CoreAddCheat("GameEmu", codes.data(), int(codes.size())) == M64ERR_SUCCESS;
}
void end() {
    if (cpu.joinable()) {
        {
            std::lock_guard<std::mutex> guard(lock);
            stopping = true;
            CoreDoCommand(M64CMD_STOP, 0, nullptr);
            condition.notify_all();
        }
        cpu.join();
    }
    signalProcessor.release();
    video.release();
    if (cart) CoreDoCommand(M64CMD_ROM_CLOSE, 0, nullptr);
    if (initialized) CoreShutdown();
    cart = initialized = false;
}
}
namespace player {
const Engine n64{start, step, store, [] { return true; }, end, apply};
}

// Mupen's execution loop yields at each vertical interrupt. Only one thread
// accesses the frame and input at a time, including while saving or pausing.
extern "C" {
void new_vi() {
    player_apply_n64_cheats();
    std::unique_lock<std::mutex> guard(lock);
    ready = true;
    condition.notify_all();
    condition.wait(guard, [] { return !ready || stopping; });
}
const char* osal_get_user_datapath() { return folder.c_str(); }
const char* osal_get_user_cachepath() { return folder.c_str(); }
int event_set_core_defaults() { return 1; }
void event_initialize() {}
void event_sdl_keydown(int,int) {}
void event_sdl_keyup(int,int) {}
int event_gameshark_active() { return 0; }
void event_set_gameshark(int) {}
void ScreenshotRomOpen() {}
void TakeScreenshot(int) {}
void SDL_Quit() {}
void SDL_Delay(Uint32 ms) { std::this_thread::sleep_for(std::chrono::milliseconds(ms)); }
Uint32 SDL_GetTicks() {
    return std::chrono::duration_cast<std::chrono::milliseconds>(std::chrono::steady_clock::now().time_since_epoch()).count();
}
SDL_mutex* SDL_CreateMutex() { return new std::recursive_mutex; }
void SDL_DestroyMutex(SDL_mutex* p) { delete static_cast<std::recursive_mutex*>(p); }
int SDL_LockMutex(SDL_mutex* p) { static_cast<std::recursive_mutex*>(p)->lock(); return 0; }
int SDL_UnlockMutex(SDL_mutex* p) { static_cast<std::recursive_mutex*>(p)->unlock(); return 0; }
}
