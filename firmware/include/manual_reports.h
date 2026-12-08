#ifndef MANUAL_REPORTS_H
#define MANUAL_REPORTS_H

#include "ble_sync_gate.h"

enum class ManualReport : uint8_t { State = 1, Brightness = 2, Color = 4 };

// Spec 02 §§5a–6: submission order of the three initial reports is strict.
// Ordinary changes try immediately once initial sync is complete. A failed
// submission retains only the latest value (serialized by the loop on retry).
class ManualReports {
public:
    template<class Send>
    void changed(const BleSyncGate& gate, ManualReport report, Send send) {
        observe(gate.snapshot());
        if (!BleSyncGate::subscribed(generation)) return;
        if (!initial) {
            record(report, submit(gate, report, send));
        } else if (!(initial & bit(report))) {
            pending |= bit(report); // changed after its initial report was sent
        }
    }

    template<class Send>
    void flush(const BleSyncGate& gate, Send send) {
        observe(gate.snapshot());
        if (!BleSyncGate::subscribed(generation)) return;
        const ManualReport order[] = {ManualReport::State, ManualReport::Brightness, ManualReport::Color};
        for (auto report : order) {
            if (!(initial & bit(report))) continue;
            if (!submit(gate, report, send)) return; // no later initial step can pass this one
            initial &= uint8_t(~bit(report));
        }
        for (auto report : order) {
            if (!(pending & bit(report))) continue;
            const bool sent = submit(gate, report, send);
            record(report, sent);
            if (!sent && report == ManualReport::State) return;
        }
    }

private:
    static constexpr uint8_t bit(ManualReport report) { return static_cast<uint8_t>(report); }
    void observe(uint32_t current) {
        if (current == generation) return;
        generation = current;
        const uint8_t all = bit(ManualReport::State) | bit(ManualReport::Brightness) | bit(ManualReport::Color);
        initial = BleSyncGate::subscribed(current) ? all : 0;
        pending = 0;
    }
    template<class Send>
    bool submit(const BleSyncGate& gate, ManualReport report, Send send) const {
        return gate.snapshot() == generation && send(report, generation);
    }
    void record(ManualReport report, bool sent) {
        if (sent) pending &= uint8_t(~bit(report));
        else pending |= bit(report);
    }
    uint32_t generation = 0;
    uint8_t initial = 0, pending = 0;
};

#endif
