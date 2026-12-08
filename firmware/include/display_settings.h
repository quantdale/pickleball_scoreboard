#ifndef DISPLAY_SETTINGS_H
#define DISPLAY_SETTINGS_H

#include <atomic>
#include <cstdint>
#include "display_brightness.h"
#include "display_color.h"

// A failed commit can leave storage uncertain; a failed open writes nothing.
enum class SaveOutcome : uint8_t { Skipped, Committed, NotOpened, Uncertain };
struct SettingsSaveResult {
    SaveOutcome level, color;
};

// Spec 03 §2a and Spec 04 §3: OTA can request the radio while a save is
// running, but cannot become exclusive until that save has released NVS.
class SettingsMaintenanceGate {
public:
    bool beginSave() {
        uint32_t idle = 0;
        return flags.compare_exchange_strong(idle, SAVING);
    }
    void finishSave() { flags.fetch_and(~SAVING); }
    void request() { flags.fetch_or(MAINTENANCE); }
    bool requested() const { return (flags.load() & MAINTENANCE) != 0; }
    bool exclusive() const { return flags.load() == MAINTENANCE; }
    bool cancel() { return (flags.fetch_and(~MAINTENANCE) & MAINTENANCE) != 0; }
private:
    static constexpr uint32_t SAVING = 1, MAINTENANCE = 2;
    std::atomic<uint32_t> flags{0};
};

// Spec 03 §§2a/3: loop-owned operator display settings, never part of GameState
// or Undo. They are saved only after SAVE_DELAY_MS without any change, and only
// the setting that differs from storage is written, bounding flash writes.
class DisplaySettings {
public:
    static constexpr uint32_t SAVE_DELAY_MS = 3000;
    explicit DisplaySettings(uint8_t level = BRIGHTNESS_DEFAULT_LEVEL, LedColor color = LED_COLOR_DEFAULT)
        : currentLevel(level), storedLevel(level), currentColor(color), storedColor(color) {}
    uint8_t level() const { return currentLevel; }
    LedColor color() const { return currentColor; }
    bool applyLevel(uint8_t level, uint32_t now) { return change(currentLevel, level, now); }
    bool applyColor(LedColor color, uint32_t now) { return change(currentColor, color, now); }
    bool levelUnsaved() const { return levelUncertain || currentLevel != storedLevel; }
    bool colorUnsaved() const { return colorUncertain || currentColor != storedColor; }
    bool saveDue(uint32_t now) const
    {
        return (levelUnsaved() || colorUnsaved()) && uint32_t(now - changedAt) >= SAVE_DELAY_MS;
    }
    // Spec 03 §§2a/3: these are separate keys, not a cross-key transaction.
    // Power loss may expose the last separately committed byte of each key.
    template<class Store>
    bool saveIfDue(uint32_t now, SettingsMaintenanceGate& gate, Store store)
    {
        if (!saveDue(now) || !gate.beginSave()) return false;
        struct Release {
            SettingsMaintenanceGate& gate;
            ~Release() { gate.finishSave(); }
        } release{gate};
        const SettingsSaveResult result = store(*this);
        updateBaseline(result.level, currentLevel, storedLevel, levelUncertain);
        updateBaseline(result.color, currentColor, storedColor, colorUncertain);
        if (levelUnsaved() || colorUnsaved()) changedAt = now; // retry after the full delay
        return true;
    }

private:
    template<class T>
    static void updateBaseline(SaveOutcome result, T current, T& stored, bool& uncertain) {
        if (result == SaveOutcome::Committed) {
            stored = current;
            uncertain = false;
        } else if (result == SaveOutcome::Uncertain) {
            uncertain = true;
        }
    }

    template <typename T>
    bool change(T& current, T next, uint32_t now)
    {
        if (next == current) return false;
        current = next;
        changedAt = now;
        return true;
    }
    uint8_t currentLevel;
    uint8_t storedLevel;
    LedColor currentColor;
    LedColor storedColor;
    bool levelUncertain = false, colorUncertain = false;
    uint32_t changedAt = 0;
};

#endif
