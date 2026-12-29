#include "main/main.h"

// Our frame handoff replaces Mupen's default new_vi. Keep the core's boot delay.
void player_apply_n64_cheats(void) {
    if (g_gs_vi_counter < 60) {
        if (g_gs_vi_counter++ == 0)
            cheat_apply_cheats(&g_cheat_ctx, &g_dev.r4300, ENTRY_BOOT);
    } else {
        cheat_apply_cheats(&g_cheat_ctx, &g_dev.r4300, ENTRY_VI);
    }
}
