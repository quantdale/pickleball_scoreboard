#include <unity.h>
#include <initializer_list>
#include "ota_layout.h"
#include "ota_startup.h"

void setUp() {}
void tearDown() {}

void test_partition_table_order_is_not_part_of_the_contract()
{
    const ota::Partition reversed[] = {ota::APPROVED_PARTITIONS[4], ota::APPROVED_PARTITIONS[3],
        ota::APPROVED_PARTITIONS[1], ota::APPROVED_PARTITIONS[0], ota::APPROVED_PARTITIONS[2]};
    TEST_ASSERT_TRUE(ota::approvedTable(reversed, ota::APPROVED_COUNT));
    TEST_ASSERT_FALSE(ota::approvedTable(reversed, ota::APPROVED_COUNT - 1));
    TEST_ASSERT_FALSE(ota::approvedTable(reversed, ota::APPROVED_COUNT + 1));
}

void test_partition_table_rejects_every_wrong_field_and_duplicate()
{
    ota::Partition entries[ota::APPROVED_COUNT];
    for (size_t i = 0; i < ota::APPROVED_COUNT; ++i) {
        for (int field = 0; field < 7; ++field) {
            std::memcpy(entries, ota::APPROVED_PARTITIONS, sizeof(entries));
            switch (field) {
                case 0: entries[i].label[0] = 'x'; break;
                case 1: entries[i].type ^= 1; break;
                case 2: entries[i].subtype ^= 1; break;
                case 3: entries[i].offset += 0x1000; break;
                case 4: entries[i].size -= 0x1000; break;
                case 5: entries[i].flags = 0x80000000; break;
                case 6: entries[i] = entries[(i + 1) % ota::APPROVED_COUNT]; break;
            }
            TEST_ASSERT_FALSE(ota::approvedTable(entries, ota::APPROVED_COUNT));
        }
    }
}

void test_partition_selection_requires_opposite_exact_sdk_descriptors()
{
    const auto& low = ota::APPROVED_PARTITIONS[2];
    const auto& high = ota::APPROVED_PARTITIONS[3];
    TEST_ASSERT_TRUE(ota::approvedSelection(low, high, 0x400000));
    TEST_ASSERT_TRUE(ota::approvedSelection(high, low, 0x400000));
    TEST_ASSERT_FALSE(ota::approvedSelection(high, high, 0x400000));
    TEST_ASSERT_FALSE(ota::approvedSelection(low, high, 0x800000));
    auto unexpected = high;
    unexpected.subtype = low.subtype;
    TEST_ASSERT_FALSE(ota::approvedSelection(low, unexpected, 0x400000));
    unexpected = high;
    unexpected.flags = 1; // effective encryption is unsupported by this profile
    TEST_ASSERT_FALSE(ota::approvedSelection(low, unexpected, 0x400000));
}

void test_watchdog_requires_successful_setup_and_enrollment()
{
    ota::TrialWatchdog watchdog;
    int enrollments = 0;
    auto enroll = [&] { return ++enrollments == 2; };
    TEST_ASSERT_FALSE(watchdog.arm([] { return false; }, enroll));
    TEST_ASSERT_EQUAL_INT(0, enrollments);
    TEST_ASSERT_FALSE(watchdog.arm([] { return true; }, enroll));
    TEST_ASSERT_FALSE(watchdog.armed());
    TEST_ASSERT_TRUE(watchdog.arm([] { return true; }, enroll));
    TEST_ASSERT_TRUE(watchdog.armed());
    watchdog.disarmed();
    TEST_ASSERT_FALSE(watchdog.armed());
}

void test_confirmation_requires_all_original_health_conditions_and_an_armed_trial()
{
    TEST_ASSERT_FALSE(ota::confirmationDue(false, true, true, 100, 6000, 1000));
    TEST_ASSERT_FALSE(ota::confirmationDue(true, false, true, 100, 6000, 1000));
    TEST_ASSERT_FALSE(ota::confirmationDue(true, true, false, 100, 6000, 1000));
    TEST_ASSERT_FALSE(ota::confirmationDue(true, true, true, 99, 6000, 1000));
    TEST_ASSERT_FALSE(ota::confirmationDue(true, true, true, 100, 5999, 1000));
    TEST_ASSERT_TRUE(ota::confirmationDue(true, true, true, 100, 6000, 1000));
}

void test_failed_trial_without_verified_fallback_never_requests_reboot()
{
    using ota::TrialFailure;
    auto never = [] { TEST_FAIL_MESSAGE("unverified rollback request"); };
    auto untrusted = [] { TEST_FAIL_MESSAGE("untrusted partition metadata read"); return false; };
    TEST_ASSERT_TRUE(ota::failTrial(false, true, false, untrusted, never) == TrialFailure::NotTrial);
    TEST_ASSERT_TRUE(ota::failTrial(true, false, false, untrusted, never) == TrialFailure::ServiceRequired);
    TEST_ASSERT_TRUE(ota::failTrial(true, true, true, [] { return false; }, never) == TrialFailure::ServiceRequired);
}

void test_returned_rollback_requires_armed_watchdog_and_still_eligible_fallback()
{
    using ota::TrialFailure;
    int calls = 0;
    auto returned = [&] { ++calls; };
    auto eligible = [] { return true; };
    TEST_ASSERT_TRUE(ota::failTrial(true, true, false, eligible, returned) == TrialFailure::RollbackReturned);
    TEST_ASSERT_EQUAL_INT(1, calls);
    TEST_ASSERT_TRUE(ota::failTrial(true, true, true, eligible, returned) == TrialFailure::WaitForWatchdog);
    TEST_ASSERT_EQUAL_INT(2, calls);
    TEST_ASSERT_TRUE(ota::failTrial(true, true, true, [&] { return calls == 2; }, returned) == TrialFailure::RollbackReturned);
    TEST_ASSERT_EQUAL_INT(3, calls);
}

void test_scan_record_failure_releases_driver_list_before_fallback()
{
    for (const bool scanWorked : {false, true}) {
        uint8_t channel = 99;
        uint16_t heard = 99;
        int reads = 0, clears = 0;
        auto readFailed = [&](ota::Neighbour*, uint16_t&, uint16_t&) { ++reads; return false; };
        TEST_ASSERT_TRUE(ota::chooseScannedChannel([&] { return scanWorked; }, readFailed,
            [&] { ++clears; return true; }, channel, heard));
        TEST_ASSERT_EQUAL_INT(scanWorked ? 1 : 0, reads);
        TEST_ASSERT_EQUAL_INT(1, clears);
        TEST_ASSERT_EQUAL_UINT8(1, channel);
        TEST_ASSERT_FALSE(ota::chooseScannedChannel([] { return true; }, readFailed,
            [] { return false; }, channel, heard)); // do not start AP if disposal failed
    }
}

void test_successful_scan_retrieval_uses_measured_channel_without_double_clear()
{
    uint8_t channel = 1;
    uint16_t heard = 0;
    auto read = [](ota::Neighbour* records, uint16_t& count, uint16_t& total) {
        records[0] = {1, -20}; records[1] = {6, -35}; count = total = 2;
        return true;
    };
    auto never = [] { TEST_FAIL_MESSAGE("successful SDK read already released list"); return false; };
    TEST_ASSERT_TRUE(ota::chooseScannedChannel([] { return true; }, read, never, channel, heard));
    TEST_ASSERT_EQUAL_UINT8(11, channel);
    TEST_ASSERT_EQUAL_UINT16(2, heard);
}

int main()
{
    UNITY_BEGIN();
    RUN_TEST(test_partition_table_order_is_not_part_of_the_contract);
    RUN_TEST(test_partition_table_rejects_every_wrong_field_and_duplicate);
    RUN_TEST(test_partition_selection_requires_opposite_exact_sdk_descriptors);
    RUN_TEST(test_watchdog_requires_successful_setup_and_enrollment);
    RUN_TEST(test_confirmation_requires_all_original_health_conditions_and_an_armed_trial);
    RUN_TEST(test_failed_trial_without_verified_fallback_never_requests_reboot);
    RUN_TEST(test_returned_rollback_requires_armed_watchdog_and_still_eligible_fallback);
    RUN_TEST(test_scan_record_failure_releases_driver_list_before_fallback);
    RUN_TEST(test_successful_scan_retrieval_uses_measured_channel_without_double_clear);
    return UNITY_END();
}
