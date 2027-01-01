from verification.batch_matcher import verify_batch


print("================================")
print("       RECALLCHECK SYSTEM")
print("================================")

batch_number = input(
    "Enter medicine batch number: "
)

result = verify_batch(batch_number)

print("\nVerification Result:")
print(result)

print("================================")