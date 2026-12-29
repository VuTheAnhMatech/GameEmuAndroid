#pragma once
#include <cstdint>
#include <cstddef>
#include <string>
#include <vector>

namespace player {
enum System { GBA, NES, SNES, MD, GB, DS, N64 };
constexpr unsigned maxWidth = 640, maxHeight = 576, maxSamples = 8192;
struct Frame {
    uint16_t pixels[maxWidth * maxHeight]{};
    int16_t pcm[maxSamples]{};
    unsigned width = 0, height = 0, samples = 0;
    int rate = 0;
    double fps = 0;
};
extern Frame frame;
extern std::string base;
using Bytes = std::vector<uint8_t>;
bool read(const std::string& path, Bytes& data, size_t limit);
bool write(const std::string& path, const void* data, size_t size);
bool open(System system, const std::string& path, const std::string& saveBase,
          unsigned touchPort = 0, unsigned padPort = 0);
bool run(unsigned keys, int touch, unsigned gamepad = 0);
bool connected(unsigned port);
unsigned inputForPort(unsigned port);
// -1 is the original slot. 0 is reserved for the automatic checkpoint.
bool state(bool save, int64_t slot = -1);
extern std::string statePath;
using Codes = std::vector<std::string>;
bool cheats(const Codes& codes);
bool flush();
void close();
inline uint16_t rgb(uint32_t c) {
    return ((c >> 8) & 0xf800) | ((c >> 5) & 0x7e0) | ((c >> 3) & 31);
}
struct Engine {
    bool (*open)(System, const std::string&, const uint8_t*, size_t);
    void (*run)(unsigned, int);
    bool (*state)(bool);
    bool (*flush)();
    void (*close)();
    bool (*cheats)(const Codes&);
};
extern const Engine retro, gameboy, ds, n64;
}
