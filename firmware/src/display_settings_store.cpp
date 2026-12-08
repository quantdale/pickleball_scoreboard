// Spec 03 §§2a/3: persisted operator display settings. initArduino() has already
// initialized NVS; Preferences holds its handle only for the call.
#include "display_settings_store.h"
#include <Preferences.h>

namespace {
constexpr char NAMESPACE[] = "pksdisp";

bool readByte(Preferences& storage, const char* key, uint8_t& value)
{
    if (!storage.isKey(key)) return false;
    value = storage.getUChar(key, 0);
    return true;
}
}

DisplaySettings loadDisplaySettings()
{
    Preferences storage;
    uint8_t level = 0, color = 0;
    bool levelFound = false, colorFound = false;
    if (storage.begin(NAMESPACE, true)) {
        levelFound = readByte(storage, DISPLAY_LEVEL_KEY, level);
        colorFound = readByte(storage, DISPLAY_COLOR_KEY, color);
        storage.end();
    }
    return DisplaySettings(restoredBrightnessLevel(levelFound, level), restoredLedColor(colorFound, color));
}

SettingsSaveResult storeDisplaySettings(const DisplaySettings& settings)
{
    Preferences storage;
    if (!storage.begin(NAMESPACE, false)) {
        return writeDirtyDisplaySettings(settings, [](const char*, uint8_t) { return SaveOutcome::NotOpened; });
    }
    const auto result = writeDirtyDisplaySettings(settings, [&](const char* key, uint8_t value) {
        return storage.putUChar(key, value) == 1 ? SaveOutcome::Committed : SaveOutcome::Uncertain;
    });
    storage.end();
    return result;
}
