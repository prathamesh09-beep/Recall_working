from data_processing.data_cleaner import process_extracted_text

sample_text = """
Medicine Name: Medicine A
Manufacturer: Company X
Batch No: AB12345
Reason: Quality Alert
Alert Date: 2026-12-01
"""

result = process_extracted_text(sample_text)

print("\nEXTRACTION RESULTS")

print("Medicine:", result["medicine_name"])
print("Manufacturer:", result["manufacturer"])
print("Batch Numbers:", result["batch_numbers"])
print("Reason:", result["reason"])
print("Alert Date:", result["alert_date"])