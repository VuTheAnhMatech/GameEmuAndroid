@file:Suppress("EnumEntryName")

package com.vutheanh.gameemuandroid.data

/**
 * Key Remote Config, gom nhóm bằng enum lồng. Tên enum chính là key trên Firebase.
 * Thêm nhóm: tạo enum mới implement [RemoteConfigKey], nhóm con thì lồng thêm một sealed interface con.
 */
internal sealed interface RemoteConfigKey {
    val name: String

    enum class General : RemoteConfigKey {
        config_dialog_push_update,
        config_show_status_data
    }

    /** Position của FlowKit: giá trị là JSON, đọc bằng [RemoteConfigService.json]. Mặc định trong position_config_defaults.json, không thêm vào XML. */
    enum class Position : RemoteConfigKey, SdkPosition {
        position_show_inapp_intro,
        position_show_inapp_after_intro,
        position_show_inapp_reopen_app,
        position_show_inapp_resume_app,
        position_show_inapp_banner_setting,
        position_show_inapp_vip_icon,
        position_show_inapp_playing_game,
        position_show_inapp_save_state,
        position_show_inapp_history_state,
        position_show_inapp_fast_forward,
        position_show_inapp_hold_buttons,
        position_show_inapp_screenshot,
        position_show_inapp_resume,
        position_show_inapp_quit,
        position_show_inapp_add_cheat_code,
        position_show_inapp_next_level,
        position_show_inapp_funnel,
        position_show_inapp_reward_funnel,
        position_show_inapp_iap_funnel
    }

    /** Placement của AdKit: giá trị là JSON, đọc bằng [RemoteConfigService.json]. Mặc định trong adkit_placements.json, không thêm vào XML. */
    enum class Ad : RemoteConfigKey {
        config_show_banner_ad,
        config_show_native_ad
    }
}
