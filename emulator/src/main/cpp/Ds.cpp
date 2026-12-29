#include "Player.h"
#include "NDS.h"
#include "GPU.h"
#include "AREngine.h"
#include <cstdlib>
#include "SPU.h"
#include "Savestate.h"
#include <cstdio>
#include <algorithm>

namespace Platform { extern player::Bytes battery; }
namespace player {
namespace {
bool initialized;
bool start(System, const std::string&, const uint8_t* data, size_t size) {
    static bool renderer;
    if (!renderer) { GPU::InitRenderer(0); renderer = true; }
    NDS::SetConsoleType(0);
    if (!NDS::Init()) return false;
    initialized = true;
    GPU::RenderSettings settings{};
    GPU::SetRenderSettings(0, settings);
    NDS::Reset();
    Bytes save;
    read(base + ".sav", save, 64u << 20);
    if (!NDS::LoadCart(data, size, save.data(), save.size())) return false;
    NDS::SetupDirectBoot("game.nds");
    NDS::Start();
    frame.width = 256;
    frame.height = 384;
    frame.rate = 32768;
    frame.fps = 33513982.0 / 560190;
    return true;
}
void step(unsigned keys, int touch) {
    const unsigned order[] = {8, 0, 2, 3, 7, 6, 4, 5, 11, 10, 9, 1};
    unsigned mask = 0xfff;
    for (int i = 0; i < 12; ++i) if (keys & (1u << order[i])) mask ^= 1u << i;
    NDS::SetKeyMask(mask);
    if (touch >= 0 && touch < 256 * 192) NDS::TouchScreen(touch % 256, touch / 256);
    else NDS::ReleaseScreen();
    NDS::RunFrame();
    frame.samples = SPU::ReadOutput(frame.pcm, maxSamples / 2) * 2;
    for (int i = 0; i < 2; ++i) {
        auto src = GPU::Framebuffer[GPU::FrontBuffer][i];
        std::transform(src, src + 256 * 192, frame.pixels + i * 256 * 192, rgb);
    }
}
bool store(bool save) {
    auto name = statePath;
    auto path = save ? name + ".tmp" : name;
    {
        Savestate state(path, save);
        if (state.Error || !NDS::DoSavestate(&state) || state.Error) return false;
    }
    return !save || rename(path.c_str(), name.c_str()) == 0;
}
bool battery() {
    auto& bytes = Platform::battery;
    if (bytes.empty()) return true;
    if (!write(base + ".sav", bytes.data(), bytes.size())) return false;
    bytes.clear();
    return true;
}
bool apply(const Codes& codes) {
    static ARCodeFile file("");
    ARCode code{};
    code.Enabled = true;
    for (const auto& line : codes) {
        if (line.size() != 17 || line[8] != ' ' || code.CodeLen + 2 > 128) return false;
        auto address = std::strtoul(line.c_str(), nullptr, 16);
        // Only fixed-size Action Replay writes into DS main RAM.
        if (address >> 28 > 2 || (address & 0x0fc00000) != 0x02000000) return false;
        code.Code[code.CodeLen++] = address;
        code.Code[code.CodeLen++] = std::strtoul(line.c_str()+9, nullptr, 16);
    }
    file.Categories.clear();
    if (!codes.empty()) file.Categories.push_back({"GameEmu", {code}});
    AREngine::SetCodeFile(codes.empty() ? nullptr : &file);
    return true;
}
void end() {
    AREngine::SetCodeFile(nullptr);
    if (initialized) { NDS::Stop(); NDS::DeInit(); }
    initialized = false;
    Platform::battery.clear();
}
}
const Engine ds{start, step, store, battery, end, apply};
}
