#ifndef BLE_SYNC_GATE_H
#define BLE_SYNC_GATE_H

#include <atomic>
#include <cstdint>

// Spec 02 §6: Bluedroid callbacks publish subscription events; only the
// state-owning loop consumes them. Flags and generation are one atomic snapshot.
class BleSyncGate {
public:
    void connect() { publish(CONNECTED); }
    void disconnect() { publish(0); }
    void subscription(bool enabled) {
        if (snapshot() & CONNECTED) publish(CONNECTED | (enabled ? SUBSCRIBED : 0));
    }
    uint32_t snapshot() const { return event.load(); }
    static bool subscribed(uint32_t state) { return (state & SUBSCRIBED) != 0; }
    bool canNotify() const { return subscribed(snapshot()); }
    bool takeSync() {
        const uint32_t current = snapshot();
        const bool sync = current != consumed && subscribed(current);
        consumed = current;
        return sync;
    }
private:
    static constexpr uint32_t CONNECTED = 1, SUBSCRIBED = 2, FLAGS = 3;
    void publish(uint32_t flags) {
        // Single producer: connect, disconnect and CCCD writes share the GATT callback thread.
        event.store(((event.load() & ~FLAGS) + 4) | flags);
    }
    std::atomic<uint32_t> event{0};
    uint32_t consumed = 0; // Legacy stream only; loop-owned.
};

#endif
