#ifndef PICKLESCORE_OTA_STARTUP_H
#define PICKLESCORE_OTA_STARTUP_H

#include "ota_core.h"

namespace ota {
// Spec 04 §7: a health window can confirm a trial only when a panic watchdog
// was configured AND the loop task was successfully enrolled.
class TrialWatchdog {
public:
    template<class Initialize, class Subscribe>
    bool arm(Initialize init, Subscribe subscribe) {
        enrolled = init() && subscribe();
        return enrolled;
    }
    bool armed() const { return enrolled; }
    void disarmed() { enrolled = false; }
private:
    bool enrolled = false;
};

// Spec 04 §7: keep the existing healthy-loop and settle window requirements.
inline bool confirmationDue(bool pending, bool armed, bool healthy, uint32_t loops, uint32_t now, uint32_t readyAt) {
    return pending && armed && healthy && loops >= 100 && elapsed(now, readyAt, 5000);
}

enum class TrialFailure { NotTrial, ServiceRequired, WaitForWatchdog, RollbackReturned };

template<class Eligible, class Rollback>
TrialFailure failTrial(bool pending, bool layoutApproved, bool watchdogArmed, Eligible eligible, Rollback rollback) {
    if (!pending) return TrialFailure::NotTrial;
    if (!layoutApproved || !eligible()) return TrialFailure::ServiceRequired;
    rollback(); // expected to reboot; a return never confirms the trial
    if (watchdogArmed && eligible()) return TrialFailure::WaitForWatchdog;
    return TrialFailure::RollbackReturned;
}

// Spec 04 §3: successful record retrieval frees the SDK list. Otherwise clear
// it while STA is still running. The caller owns the temporary record buffer.
template<class Scan, class Read, class Clear>
bool chooseScannedChannel(Scan scan, Read read, Clear clear, uint8_t& channel, uint16_t& heard) {
    constexpr uint16_t MAX_NEIGHBOURS = 16;
    Neighbour neighbours[MAX_NEIGHBOURS];
    uint16_t count = MAX_NEIGHBOURS;
    channel = AP_CHANNELS[0];
    heard = 0;
    if (scan() && read(neighbours, count, heard)) {
        if (count <= MAX_NEIGHBOURS) channel = quietestChannel(neighbours, count);
        return true;
    }
    return clear();
}
} // namespace ota

#endif
