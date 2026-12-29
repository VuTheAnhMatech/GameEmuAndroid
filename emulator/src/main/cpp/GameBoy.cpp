#include "Player.h"
#include "gambatte.h"
#include "inputgetter.h"
#include <memory>
#include <cstdio>
#include <algorithm>

namespace player {
namespace {
struct Buttons : gambatte::InputGetter {
    unsigned mask = 0;
    unsigned operator()() override { return mask; }
} input;
std::unique_ptr<gambatte::GB> gb;
gambatte::uint_least32_t pixels[160 * 144], sound[35112 + 2064];
int left, right, pending;
bool start(System, const std::string& path, const uint8_t*, size_t) {
    input.mask = 0;
    std::fill_n(pixels, 160 * 144, 0);
    gb.reset(new gambatte::GB());
    gb->setInputGetter(&input);
    gb->setSaveDir(base.substr(0, base.find_last_of('/')));
    if (gb->load(path) != gambatte::LOADRES_OK) return false;
    frame.width = 160;
    frame.height = 144;
    frame.fps = 4194304.0 / 70224;
    frame.rate = 32768;
    left = right = pending = 0;
    return true;
}
void step(unsigned keys, int) {
    input.mask = ((keys >> 8) & 1) | ((keys & 1) << 1) | (keys & 12) |
                 ((keys >> 3) & 16) | ((keys >> 1) & 32) | ((keys << 2) & 192);
    // Gambatte produces one packed stereo sample per two CPU clocks.
    size_t samples = 35112;
    gb->runFor(pixels, 160, sound, samples);
    std::transform(pixels, pixels + 160 * 144, frame.pixels, rgb);
    for (size_t i = 0; i < samples; ++i) {
        left += int16_t(sound[i]);
        right += int16_t(sound[i] >> 16);
        if (++pending == 64) {
            frame.pcm[frame.samples++] = left / 64;
            frame.pcm[frame.samples++] = right / 64;
            left = right = pending = 0;
        }
    }
}
bool apply(const Codes& codes) {
    std::string genie, shark;
    for (const auto& line : codes) {
        if (line.size() == 8) shark += line + ";";
        else if (line.size() == 7 || line.size() == 11) genie += line + ";";
        else return false;
    }
    gb->setGameGenie(genie);
    gb->setGameShark(shark);
    return true;
}
bool store(bool save) {
    auto file = statePath;
    if (!save) return gb->loadState(file);
    auto temp = file + ".tmp";
    return gb->saveState(pixels, 160, temp) && rename(temp.c_str(), file.c_str()) == 0;
}
}
const Engine gameboy{start, step, store, [] { gb->saveSavedata(); return true; }, [] { gb.reset(); }, apply};
}
