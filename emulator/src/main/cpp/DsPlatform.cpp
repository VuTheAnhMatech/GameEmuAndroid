#include "Player.h"
#include "Platform.h"
#include <mutex>
#include <condition_variable>
#include <thread>
#include <chrono>
#include <cstring>

namespace Platform {
player::Bytes battery;
void WriteNDSSave(const u8* data, u32 size, u32, u32) {
    if (data && size) battery.assign(data, data + size);
}
void WriteGBASave(const u8*, u32, u32, u32) {}
void StopEmu() {}
int InstanceID() { return 0; }
std::string InstanceFileSuffix() { return {}; }
int GetConfigInt(ConfigEntry key) {
    return key == Firm_Language || key == Firm_BirthdayDay || key == Firm_BirthdayMonth ? 1 : 0;
}
bool GetConfigBool(ConfigEntry key) { return key == Firm_OverrideSettings; }
std::string GetConfigString(ConfigEntry key) { return key == Firm_Username ? "Player" : ""; }
bool GetConfigArray(ConfigEntry, void*) { return false; }

// Only the per-ROM state belongs on disk. Use melonDS' internal BIOS and firmware.
FILE* OpenFile(std::string path, std::string mode, bool) {
    if (player::statePath.empty() || (path != player::statePath && path != player::statePath + ".tmp")) return nullptr;
    return fopen(path.c_str(), mode.c_str());
}
FILE* OpenLocalFile(std::string path, std::string mode) { return OpenFile(path, mode); }
FILE* OpenDataFile(std::string) { return nullptr; }
struct Thread { std::thread native; };
Thread* Thread_Create(std::function<void()> f) { return new Thread{std::thread(std::move(f))}; }
void Thread_Wait(Thread* t) { if (t && t->native.joinable()) t->native.join(); }
void Thread_Free(Thread* t) { Thread_Wait(t); delete t; }
struct Mutex { std::mutex m; };
Mutex* Mutex_Create() { return new Mutex; }
void Mutex_Free(Mutex* m) { delete m; }
void Mutex_Lock(Mutex* m) { m->m.lock(); }
void Mutex_Unlock(Mutex* m) { m->m.unlock(); }
bool Mutex_TryLock(Mutex* m) { return m->m.try_lock(); }
struct Semaphore { std::mutex m; std::condition_variable cv; int count = 0; };
Semaphore* Semaphore_Create() { return new Semaphore; }
void Semaphore_Free(Semaphore* s) { delete s; }
void Semaphore_Reset(Semaphore* s) { std::lock_guard<std::mutex> lock(s->m); s->count = 0; }
void Semaphore_Wait(Semaphore* s) {
    std::unique_lock<std::mutex> lock(s->m);
    s->cv.wait(lock, [&] { return s->count > 0; });
    --s->count;
}
void Semaphore_Post(Semaphore* s, int count) {
    std::lock_guard<std::mutex> lock(s->m);
    s->count += count;
    s->cv.notify_all();
}
void Sleep(u64 usecs) { std::this_thread::sleep_for(std::chrono::microseconds(usecs)); }

// Offline DS mode, no DSi camera, microphone or multiplayer.
bool MP_Init() { return false; }
void MP_DeInit() {}
void MP_Begin() {}
void MP_End() {}
int MP_SendPacket(u8*, int, u64) { return 0; }
int MP_RecvPacket(u8*, u64*) { return 0; }
int MP_SendCmd(u8*, int, u64) { return 0; }
int MP_SendReply(u8*, int, u64, u16) { return 0; }
int MP_SendAck(u8*, int, u64) { return 0; }
int MP_RecvHostPacket(u8*, u64*) { return 0; }
u16 MP_RecvReplies(u8*, u64, u16) { return 0; }
bool LAN_Init() { return false; }
void LAN_DeInit() {}
int LAN_SendPacket(u8*, int) { return 0; }
int LAN_RecvPacket(u8*) { return 0; }
void Camera_Start(int) {}
void Camera_Stop(int) {}
void Camera_CaptureFrame(int, u32*, int, int, bool) {}
void Mic_Prepare() {}
}
