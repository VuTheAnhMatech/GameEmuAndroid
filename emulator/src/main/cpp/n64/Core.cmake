set(mupen_sources
    src/api/callbacks.c
    src/api/common.c
    src/api/config.c
    src/api/debugger.c
    src/api/frontend.c
    src/backends/api/video_capture_backend.c
    src/backends/clock_ctime_plus_difference.c
    src/backends/dummy_video_capture.c
    src/backends/file_storage.c
    src/backends/plugins_compat/audio_plugin_compat.c
    src/backends/plugins_compat/input_plugin_compat.c
    src/device/cart/af_rtc.c
    src/device/cart/cart.c
    src/device/cart/cart_rom.c
    src/device/cart/eeprom.c
    src/device/cart/flashram.c
    src/device/cart/sram.c
    src/device/controllers/game_controller.c
    src/device/controllers/paks/biopak.c
    src/device/controllers/paks/mempak.c
    src/device/controllers/paks/rumblepak.c
    src/device/controllers/paks/transferpak.c
    src/device/dd/dd_controller.c
    src/device/device.c
    src/device/gb/gb_cart.c
    src/device/gb/m64282fp.c
    src/device/gb/mbc3_rtc.c
    src/device/memory/memory.c
    src/device/pif/bootrom_hle.c
    src/device/pif/cic.c
    src/device/pif/n64_cic_nus_6105.c
    src/device/pif/pif.c
    src/device/r4300/cached_interp.c
    src/device/r4300/cp0.c
    src/device/r4300/cp1.c
    src/device/r4300/idec.c
    src/device/r4300/interrupt.c
    src/device/r4300/pure_interp.c
    src/device/r4300/r4300_core.c
    src/device/r4300/tlb.c
    src/device/rcp/ai/ai_controller.c
    src/device/rcp/mi/mi_controller.c
    src/device/rcp/pi/pi_controller.c
    src/device/rcp/rdp/fb.c
    src/device/rcp/rdp/rdp_core.c
    src/device/rcp/ri/ri_controller.c
    src/device/rcp/rsp/rsp_core.c
    src/device/rcp/si/si_controller.c
    src/device/rcp/vi/vi_controller.c
    src/device/rdram/rdram.c
    src/main/cheat.c
    src/main/lirc.c
    src/main/main.c
    src/main/rom.c
    src/main/savestates.c
    src/main/util.c
    src/plugin/dummy_audio.c
    src/plugin/dummy_input.c
    src/plugin/dummy_rsp.c
    src/plugin/dummy_video.c
    src/plugin/plugin.c
    subprojects/md5/md5.c
    subprojects/minizip/ioapi.c
    subprojects/minizip/unzip.c
    subprojects/minizip/zip.c
    subprojects/xxhash/xxhash.c
    src/osal/dynamiclib_unix.c
    src/osal/files_unix.c)
set(root "${CORES}/N64MTCore/Mupen64Plus")
set(mupen "${root}/mupen64plus-core")
list(TRANSFORM mupen_sources PREPEND "${mupen}/")
add_library(mupen STATIC ${mupen_sources} n64/PlayerCheats.c)
target_include_directories(mupen PUBLIC "${mupen}/src" "${mupen}/src/api" "${root}/../libMupen64Plus/SDL"
    PRIVATE "${mupen}/subprojects/md5" "${mupen}/subprojects/xxhash" "${mupen}/subprojects/minizip")
target_compile_definitions(mupen PRIVATE NO_ASM M64P_CORE_PROTOTYPES NDEBUG PIC USE_GLES)
target_compile_options(mupen PRIVATE -O2 -fno-strict-aliasing -fwrapv -include sys/cdefs.h)
target_sources(player PRIVATE n64/N64.cpp)
target_link_libraries(player PRIVATE mupen z)
target_compile_definitions(player PRIVATE M64P_CORE_PROTOTYPES)
set_source_files_properties("${mupen}/src/osal/files_unix.c" PROPERTIES COMPILE_DEFINITIONS
    "osal_get_user_datapath=desktop_data;osal_get_user_cachepath=desktop_cache")
if(NOT ANDROID)
    # Exercise the CPU, VI handoff and state files using Mupen's dummy video plugin.
    target_sources(player PRIVATE ../../test/cpp/Headless.cpp)
    return()
endif()
file(GLOB rsp_files CONFIGURE_DEPENDS "${root}/mupen64plus-rsp-hle/src/*.c")
list(FILTER rsp_files EXCLUDE REGEX "win32")
add_library(emu_rsp SHARED ${rsp_files})
target_include_directories(emu_rsp PRIVATE "${mupen}/src/api")
target_link_libraries(emu_rsp PRIVATE dl)

set(glide "${root}/GLideN64/src")
set(png "${root}/libpng")
configure_file("${png}/scripts/pnglibconf.h.prebuilt" pnglibconf.h COPYONLY)
file(GLOB png_files CONFIGURE_DEPENDS "${png}/png*.c")
list(FILTER png_files EXCLUDE REGEX "pngtest")
set(gl_sources)
foreach(mk mupen64plus-video-gliden64.mk GLideNHQ/mupen64plus-video-glidenhq.mk)
    file(READ "${glide}/${mk}" content)
    string(REGEX MATCHALL "SRCDIR[)]/[a-zA-Z0-9_/-]+[.](cpp|c)" files "${content}")
    list(FILTER files EXCLUDE REGEX "/Neon/|/TextDrawer.cpp")
    get_filename_component(subdir "${mk}" DIRECTORY)
    list(TRANSFORM files REPLACE "^SRCDIR[)]" "${glide}/${subdir}")
    list(APPEND gl_sources ${files})
endforeach()
add_library(emu_glide SHARED ${gl_sources} ${png_files} "${glide}/TextDrawerStub.cpp" "${glide}/osal/osal_files_unix.c")
target_include_directories(emu_glide PRIVATE "${glide}" "${glide}/inc" "${glide}/osal" "${png}" "${CMAKE_CURRENT_BINARY_DIR}")
target_compile_definitions(emu_glide PRIVATE MUPENPLUSAPI TXFILTER_LIB OS_ANDROID EGL EGL_EGLEXT_PROTOTYPES PNG_ARM_NEON_OPT=0 __VEC4_OPT)
target_compile_options(emu_glide PRIVATE -fsigned-char -O2 -Wno-c++11-narrowing)
target_link_libraries(emu_glide PRIVATE EGL log dl android z)
foreach(lib emu_glide emu_rsp)
    target_link_options(${lib} PRIVATE "-Wl,-z,max-page-size=16384")
endforeach()

target_sources(player PRIVATE n64/Video.cpp)
target_link_libraries(player PRIVATE EGL GLESv3 log)
target_link_libraries(gameemu PRIVATE "-Wl,--whole-archive" mupen "-Wl,--no-whole-archive")
add_dependencies(gameemu emu_glide emu_rsp)
