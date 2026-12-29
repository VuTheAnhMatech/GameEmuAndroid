#include <m64p_types.h>

// Mupen's dummy graphics backend has no window and needs no EGL surface.
extern "C" {
int VidExt_InFullscreenMode() { return 0; }
int VidExt_VideoRunning() { return 0; }
m64p_error OverrideVideoFunctions(m64p_video_extension_functions*) { return M64ERR_UNSUPPORTED; }
}
