#include "Player.h"
#include <string>
#include <unistd.h>
using namespace player;
#include <cstdio>
#include <cstring>
#include <vector>
#include <cstdlib>
#define REQUIRE(expr) do { if (!(expr)) { fprintf(stderr, "Failed: %s\n", #expr); return 1; } } while(0)

// Tiny homebrew ROM. Enable mode 3 and color pixel zero red or blue based
// on the A key. No BIOS or game file is needed.
Bytes gbaProbe() {
    std::vector<uint8_t> rom(32768);
    uint32_t code[] = {
        0xe3a00301, // mov r0, #0x04000000
        0xe3a01c04, // mov r1, #0x400
        0xe2811003, // add r1, r1, #3
        0xe1c010b0, // strh r1, [r0]
        0xe3a02406, // mov r2, #0x06000000
        0xe5903130, // ldr r3, [r0,#0x130]
        0xe3130001, // tst r3, #1
        0x13a0101f, // movne r1, #31
        0x03a01b1f, // moveq r1, #0x7c00
        0xe1c210b0, // strh r1, [r2]
        0xeafffff9, // b read_keys
    };
    memcpy(rom.data(), code, sizeof(code));
    memcpy(rom.data()+0xac, "TEST", 4);
    memcpy(rom.data()+0x200, "SRAM_V", 6);
    rom[0xb2] = 0x96;
    return rom;
}
Bytes probe(System system) {
    if (system == GBA) return gbaProbe();
    if (system == NES) {
        Bytes rom(16 + 16384 + 8192);
        memcpy(rom.data(), "NES\032\001\001", 6);
        // NROM. Set the background palette and idle.
        uint8_t program[] = {0x78,0xa9,0x3f,0x8d,6,0x20,0xa9,0,0x8d,6,0x20,
                             0xa9,0x21,0x8d,7,0x20,0x4c,0x10,0x80};
        memcpy(rom.data()+16, program, sizeof(program));
        rom[16+0x3ffd] = 0x80;
        return rom;
    }
    if (system == SNES) {
        Bytes rom(32768);
        memset(rom.data()+0x7fc0, ' ', 21);
        memcpy(rom.data()+0x7fc0,"COLOR TEST",10);
        rom[0x7fd5] = 0x20;
        rom[0x7fd7] = 5;
        rom[0x7fdc] = rom[0x7fdd] = 255;
        rom[0x7ffd] = 0x80;
        uint8_t program[] = {0x78,0xa9,0x0f,0x8d,0,0x21,0x80,0xfe};
        memcpy(rom.data(), program, sizeof(program));
        return rom;
    }
    if (system == MD) {
        Bytes rom(65536);
        memcpy(rom.data(), "\0\xff\xfe\0\0\0\2\0", 8);
        memset(rom.data()+256, ' ', 256);
        memcpy(rom.data()+256, "SEGA GENESIS", 12);
        rom[0x1f0] = 'U';
        rom[0x200] = 0x60;
        rom[0x201] = 0xfe;
        return rom;
    }
    if (system == GB) {
        Bytes rom(32768);
        rom[0x100] = 0x18;
        rom[0x101] = 0xfe;
        rom[0x143] = 0x80;
        for (int i=0x134; i<=0x14c; ++i) rom[0x14d] -= rom[i]+1;
        return rom;
    }
    if (system == N64) {
        Bytes rom(65536);
        memcpy(rom.data(), "\x80\x37\x12\x40", 4);
        memcpy(rom.data()+32, "TEST", 4);
        rom[0x3e] = 'E';
        // Configure VI and feed silent buffers through AI whenever the FIFO has space.
        const uint32_t instructions[] = {0x3c08a440,0x2409020d,0xad090018,0x24090002,
                                         0xad09000c,0x3c08a450,0x240905f0,0xad090010,
                                         0x24090800,0x8d0a000c,0x0540fffe,0,
                                         0xad000000,0xad090004,0x1000fffa,0};
        for (int i=0; i<sizeof(instructions)/sizeof(instructions[0]); ++i) {
            auto word = __builtin_bswap32(instructions[i]);
            memcpy(rom.data()+0x40+i*4,&word,4);
        }
        return rom;
    }
    Bytes rom(131072);
    memcpy(rom.data(),"DUAL TEST   ####",16);
    uint32_t code[] = {0x9000,0x02000000,0x02000000,4,0x8000,0x03800000,0x03800000,4};
    memcpy(rom.data()+0x20,code,sizeof(code));
    uint32_t loop = 0xeafffffe;
    memcpy(rom.data()+0x9000,&loop,4);
    memcpy(rom.data()+0x8000,&loop,4);
    return rom;
}
int main(int argc, char** argv) {
    char temp[] = "/tmp/gameemu-XXXXXX";
    REQUIRE(mkdtemp(temp));
    const char* ext[] = {"gba","nes","sfc","md","gbc","nds","z64"};
    for (int i=0; i<=N64; ++i) {
        if (argc > 1 && strcmp(argv[1], ext[i])) continue;
        auto system = static_cast<System>(i);
        auto rom = probe(system);
        std::string prefix = std::string(temp) + "/" + ext[i];
        std::string path = prefix + "." + ext[i];
        REQUIRE(write(path, rom.data(), rom.size()));
        for (int round=1; round<=2; ++round) {
            fprintf(stderr, "Opening %s round %d\n", ext[i], round);
            REQUIRE(!open(system, path, prefix, 4, 0));
            if (round == 1) {
                REQUIRE(open(system, path, prefix));
            } else {
                REQUIRE(open(system, path, prefix, 2, 3));
                REQUIRE(run(1 << 8, -1, 1));
                if (system == GBA || system == GB || system == DS) {
                    REQUIRE(inputForPort(0) == 257 && !connected(3));
                } else {
                    REQUIRE(inputForPort(2) == 256 && inputForPort(3) == 1);
                    REQUIRE(inputForPort(0) == 0 && !connected(1));
                }
            }
            if (round == 2) {
                REQUIRE(state(false, 0));
                REQUIRE(state(false, 1700000000001LL));
            }
            size_t samples = 0;
            for (int f=0; f<60; ++f) {
                REQUIRE(run(0,-1));
                samples += frame.samples;
            }
            fprintf(stderr,"%ux%u %.2f fps %d Hz %zu samples\n",
                    frame.width,frame.height,frame.fps,frame.rate,samples);
            REQUIRE(frame.width && frame.height && samples > 0);
            if (system == N64) REQUIRE(samples > 80000 && samples < 110000);
            if (system == GBA) REQUIRE(samples > 60000 && samples < 72000);
            const char* code[] = {"86000002 03E0", "AAAAAA", "7E004201", "FF0100:0001",
                                  "010100C0", "02001000 00000001", "80001000 0001"};
            REQUIRE(!cheats(Codes(65, code[i])));
            REQUIRE(!cheats({"?"}));
            REQUIRE(cheats({code[i]}));
            for (int f=0; f<4; ++f) REQUIRE(run(0,-1));
            // Write the second pixel on the synthetic GBA screen via CodeBreaker.
            if (system == GBA) REQUIRE(frame.pixels[1] == 0x07c0);
            REQUIRE(cheats({}));
            REQUIRE(!state(true, -2));
            REQUIRE(state(true));
            REQUIRE(state(true, 0));
            if (system == GBA) REQUIRE(frame.pixels[0] == 0xf800);
            for (int f=0; f<5; ++f) REQUIRE(run(1 << 8, 123));
            if (system == GBA) REQUIRE(frame.pixels[0] == 31);
            REQUIRE(state(true, 1700000000001LL));
            REQUIRE(state(false, 0));
            REQUIRE(state(false, 1700000000001LL));
            REQUIRE(state(false));
            REQUIRE(run(0, -1));
            REQUIRE(flush());
            if (system == GBA) {
                Bytes battery;
                REQUIRE(read(prefix + ".sav", battery, 2u << 20));
            }
            close();
        }
        if (system == N64) rmdir((prefix+".n64").c_str());
        unlink(path.c_str());
        unlink((prefix+".state").c_str());
        unlink((prefix+".0.state").c_str());
        unlink((prefix+".1700000000001.state").c_str());
        unlink((prefix+".sav").c_str());
    }
    rmdir(temp);
    return 0;
}
