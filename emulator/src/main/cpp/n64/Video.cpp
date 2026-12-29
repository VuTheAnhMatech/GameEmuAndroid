#include "../Player.h"
#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <m64p_vidext.h>
#include <algorithm>

namespace {
EGLDisplay display = EGL_NO_DISPLAY;
EGLSurface surface = EGL_NO_SURFACE;
EGLContext context = EGL_NO_CONTEXT;
constexpr int width = 640, height = 480;
uint32_t rgba[width * height];
}

// The emulator worker owns its own offscreen GLES context. Surface recreation
// on the UI thread never tears down GLideN64's textures.
extern "C" {
m64p_error VidExt_Init() {
    display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (display == EGL_NO_DISPLAY || !eglInitialize(display, nullptr, nullptr)) return M64ERR_SYSTEM_FAIL;
    return M64ERR_SUCCESS;
}
m64p_error VidExt_SetVideoMode(int, int, int, m64p_video_mode, m64p_video_flags) {
    const EGLint attributes[] = {EGL_SURFACE_TYPE, EGL_PBUFFER_BIT, EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
        EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_DEPTH_SIZE, 24, EGL_NONE};
    EGLConfig config;
    EGLint count;
    if (!eglChooseConfig(display, attributes, &config, 1, &count) || !count) return M64ERR_SYSTEM_FAIL;
    const EGLint params[] = {EGL_WIDTH,width,EGL_HEIGHT,height,EGL_NONE};
    surface = eglCreatePbufferSurface(display, config, params);
    const EGLint version[] = {EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE};
    context = eglCreateContext(display, config, EGL_NO_CONTEXT, version);
    return context && surface && eglMakeCurrent(display, surface, surface, context)
        ? M64ERR_SUCCESS : M64ERR_SYSTEM_FAIL;
}
m64p_error VidExt_Quit() {
    if (display != EGL_NO_DISPLAY) {
        eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        if (surface) eglDestroySurface(display, surface);
        if (context) eglDestroyContext(display, context);
        eglTerminate(display);
    }
    surface = EGL_NO_SURFACE;
    context = EGL_NO_CONTEXT;
    display = EGL_NO_DISPLAY;
    return M64ERR_SUCCESS;
}
m64p_error VidExt_GL_SwapBuffers() {
    GLint previous;
    glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING, &previous);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, 0);
    glReadPixels(0,0,width,height,GL_RGBA,GL_UNSIGNED_BYTE,rgba);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, previous);
    for (int y=0; y<height; ++y) {
        auto row = rgba + (height-1-y) * width;
        auto dest = player::frame.pixels + y * width;
        for (int x=0; x<width; ++x) dest[x] = player::rgb(__builtin_bswap32(row[x]) >> 8);
    }
    return M64ERR_SUCCESS;
}
m64p_error VidExt_ListFullscreenModes(m64p_2d_size* modes, int* count) {
    if (*count > 0 && modes) { modes[0] = {width,height}; *count = 1; }
    return M64ERR_SUCCESS;
}
m64p_error VidExt_ResizeWindow(int, int) { return M64ERR_UNSUPPORTED; }
m64p_error VidExt_SetCaption(const char*) { return M64ERR_SUCCESS; }
m64p_error VidExt_ToggleFullScreen() { return M64ERR_UNSUPPORTED; }
m64p_function VidExt_GL_GetProcAddress(const char* name) { return eglGetProcAddress(name); }
m64p_error VidExt_GL_SetAttribute(m64p_GLattr, int) { return M64ERR_SUCCESS; }
m64p_error VidExt_GL_GetAttribute(m64p_GLattr, int* value) { *value = 0; return M64ERR_SUCCESS; }
uint32_t VidExt_GL_GetDefaultFramebuffer() { return 0; }
m64p_error OverrideVideoFunctions(m64p_video_extension_functions*) { return M64ERR_UNSUPPORTED; }
int VidExt_InFullscreenMode() { return 0; }
int VidExt_VideoRunning() { return context != EGL_NO_CONTEXT; }
}
