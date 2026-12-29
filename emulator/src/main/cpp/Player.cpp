#include "Player.h"
#include <cstdio>
#include <fcntl.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include <unistd.h>
#include <algorithm>

namespace player {
Frame frame;
std::string base;
static const Engine* engine;
static unsigned screenPort, physicalPort, screenKeys, physicalKeys;

bool connected(unsigned port) {
    return port == screenPort || port == physicalPort;
}

unsigned inputForPort(unsigned port) {
    unsigned screen = port == screenPort ? screenKeys : 0;
    unsigned pad = port == physicalPort ? physicalKeys : 0;
    // Never OR two packed signed analog axes into an unrelated direction.
    return (screen & 0xffff0000) ? screen | (pad & 0xffff) : screen | pad;
}
static void* mapping = MAP_FAILED;
static size_t length;
bool read(const std::string& path, Bytes& data, size_t limit) {
    struct stat st{};
    if (stat(path.c_str(), &st) || st.st_size <= 0 || size_t(st.st_size) > limit) return false;
    FILE* f = fopen(path.c_str(), "rb");
    if (!f) return false;
    data.resize(st.st_size);
    bool ok = fread(data.data(), 1, data.size(), f) == data.size();
    fclose(f);
    return ok;
}
bool write(const std::string& path, const void* data, size_t size) {
    if (!size || !data) return false;
    auto tmp = path + ".tmp";
    FILE* f = fopen(tmp.c_str(), "wb");
    if (!f) return false;
    bool ok = fwrite(data, 1, size, f) == size;
    ok = fclose(f) == 0 && ok && rename(tmp.c_str(), path.c_str()) == 0;
    if (!ok) unlink(tmp.c_str());
    return ok;
}
bool open(System system, const std::string& path, const std::string& saveBase,
          unsigned touchPort, unsigned padPort) {
    if (touchPort > 3 || padPort > 3) return false;
    if (engine || system < GBA || system > N64) return false;
    int fd = ::open(path.c_str(), O_RDONLY);
    if (fd < 0) return false;
    struct stat st{};
    if (fstat(fd, &st) || st.st_size < 192 || st.st_size > (512LL << 20)) {
        ::close(fd);
        return false;
    }
    length = st.st_size;
    mapping = mmap(nullptr, length, PROT_READ | PROT_WRITE, MAP_PRIVATE, fd, 0);
    ::close(fd);
    if (mapping == MAP_FAILED) return false;
    bool single = system == GB || system == GBA || system == DS;
    screenPort = single ? 0 : touchPort;
    physicalPort = single ? 0 : padPort;
    screenKeys = physicalKeys = 0;
    base = saveBase;
    statePath.clear();
    frame.width = frame.height = frame.samples = frame.rate = 0;
    frame.fps = 0;
    std::fill_n(frame.pixels, maxWidth * maxHeight, 0);
    engine = system == GB ? &gameboy : system == DS ? &ds : &retro;
    if (system == N64) engine = &n64;
    if (!engine->open(system, path, static_cast<uint8_t*>(mapping), length)
        || frame.rate < 8000 || frame.rate > 192000 || !(frame.fps >= 20 && frame.fps <= 120)) {
        close();
        return false;
    }
    return true;
}
bool run(unsigned keys, int touch, unsigned gamepad) {
    if (!engine) return false;
    frame.samples = 0;
    screenKeys = keys;
    physicalKeys = gamepad;
    engine->run(inputForPort(0), touch);
    return engine != &n64 || frame.width != 0;
}
std::string statePath;
bool state(bool save, int64_t slot) {
    if (!engine || slot < -1) return false;
    statePath = base + (slot == -1 ? "" : "." + std::to_string(slot)) + ".state";
    return engine->state(save);
}
bool cheats(const Codes& codes) {
    if (!engine || codes.size() > 64) return false;
    for (const auto& line : codes) {
        if (line.empty() || line.size() > 17 ||
            line.find_first_not_of("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ -:") != std::string::npos)
            return false;
    }
    return engine->cheats(codes);
}
bool flush() { return engine && engine->flush(); }
void close() {
    if (!engine) return;
    engine->close();
    engine = nullptr;
    munmap(mapping, length);
    mapping = MAP_FAILED;
}
}
