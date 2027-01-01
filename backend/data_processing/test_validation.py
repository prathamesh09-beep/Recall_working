from data_processing.data_cleaner import validate_alert


# Valid sample record
valid_alert = {
    "medicine_name": "Test Medicine",
    "manufacturer": "Test Company",
    "batch_number": "RC20261201",
    "reason": "Fictional testing alert",
    "alert_date": "2026-12-15",
    "source_url": "Fictional test record"
}


def run_test(test_name, alert):

    result = validate_alert(alert)

    print(f"\nTEST: {test_name}")

    if result["valid"]:
        print("PASSED: Record is valid.")
    else:
        print("PASSED: Invalid record detected.")
        for error in result["errors"]:
            print("-", error)


# TEST 1: Valid record
run_test("Valid Record", valid_alert)


# TEST 2: Missing medicine name
test2 = valid_alert.copy()
test2["medicine_name"] = ""
run_test("Missing Medicine Name", test2)


# TEST 3: Invalid batch number
test3 = valid_alert.copy()
test3["batch_number"] = "RC@123"
run_test("Invalid Batch Number", test3)


# TEST 4: Incorrect date format
test4 = valid_alert.copy()
test4["alert_date"] = "15-12-2026"
run_test("Incorrect Date Format", test4)


# TEST 5: Future date
test5 = valid_alert.copy()
test5["alert_date"] = "2035-12-15"
run_test("Future Alert Date", test5)


print("\nAll validation tests completed!")