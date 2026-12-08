#ifndef DISPLAY_SETTINGS_STORE_H
#define DISPLAY_SETTINGS_STORE_H

#include "display_settings.h"

// Spec 03 §§2a/3: one byte per setting in NVS namespace "pksdisp", apart from
// OTA credentials. Load never fails: a missing or invalid record restores its default.
DisplaySettings loadDisplaySettings();
// Persist each dirty byte independently. Reconcile successful writes separately.
SettingsSaveResult storeDisplaySettings(const DisplaySettings& settings);

constexpr char DISPLAY_LEVEL_KEY[] = "level";
constexpr char DISPLAY_COLOR_KEY[] = "color";

template<class Put>
SettingsSaveResult writeDirtyDisplaySettings(const DisplaySettings& settings, Put put) {
    SettingsSaveResult result{SaveOutcome::Skipped, SaveOutcome::Skipped};
    if (settings.levelUnsaved()) result.level = put(DISPLAY_LEVEL_KEY, settings.level());
    if (settings.colorUnsaved()) result.color = put(DISPLAY_COLOR_KEY, static_cast<uint8_t>(settings.color()));
    return result;
}

#endif
