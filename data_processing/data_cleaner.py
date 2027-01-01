import re
from datetime import datetime
def clean_text(text):
    text = re.sub(r'[ \t]+', ' ', text)
    text = re.sub(r'\n+', '\n', text)
    return text.strip()


def extract_batch_numbers(text):
    patterns = [
        r'\b(?:Batch(?:es)?(?:\s*(?:Nos?\b\.?|Numbers?\b|affected\b))?|B\.?\s*No\b\.?)\s*[:\-]?\s*((?=[A-Z0-9\-]*\d)[A-Z0-9\-]{3,})'
    ]

    batch_numbers = []

    for pattern in patterns:
        matches = re.findall(pattern, text, re.IGNORECASE)
        batch_numbers.extend(matches)

    return list(dict.fromkeys(batch_numbers))


def extract_field(text, field_names):

    lines = text.splitlines()

    known_labels = [
        "Medicine Name",
        "Drug Name",
        "Product Name",
        "Manufacturer",
        "Company Name",
        "Reason",
        "Alert Reason",
        "Alert Date",
        "Date",
        "Batch No",
        "Batch Number",
        "Source"
    ]

    for i, line in enumerate(lines):

        for field in field_names:

            pattern = rf'^{field}\s*[:\-]?\s*(.*)$'

            match = re.search(pattern, line.strip(), re.IGNORECASE)

            if match:

                value = match.group(1).strip()

                if value:
                    return value

                # Check the next line if the value is missing
                if i + 1 < len(lines):

                    next_line = lines[i + 1].strip()

                    # Don't mistake another field label for a value
                    if next_line.lower() not in [
                        label.lower() for label in known_labels
                    ]:
                        if next_line:
                            return next_line

    return None

def process_extracted_text(text):

    cleaned_text = clean_text(text)

    batches = extract_batch_numbers(cleaned_text)

    medicine_name = extract_field(
        cleaned_text,
        [r'Medicine Name', r'Drug Name', r'Product Name']
    )

    manufacturer = extract_field(
        cleaned_text,
        [r'Manufacturer', r'Company Name']
    )

    reason = extract_field(
        cleaned_text,
        [r'Reason', r'Alert Reason']
    )

    alert_date = extract_field(
        cleaned_text,
        [r'Alert Date', r'Date']
    )

    return {
        "cleaned_text": cleaned_text,
        "batch_numbers": batches,
        "medicine_name": medicine_name,
        "manufacturer": manufacturer,
        "reason": reason,
        "alert_date": alert_date
    }
def validate_alert(alert):

    errors = []

    required_fields = [
        "medicine_name",
        "manufacturer",
        "batch_number",
        "reason",
        "alert_date",
        "source_url"
    ]

    # STEP 1: Check required fields
    for field in required_fields:
        if not alert.get(field) or not str(alert[field]).strip():
            errors.append(f"Missing field: {field}")

    # STEP 2: Validate batch number
    batch_number = str(alert.get("batch_number") or "").strip()

    if batch_number and not re.fullmatch(
        r"[A-Z0-9-]+", batch_number, re.IGNORECASE
    ):
        errors.append("Invalid batch number format.")

    # STEP 3: Validate alert date
    if alert.get("alert_date"):
        try:
            alert_date = datetime.strptime(
                alert["alert_date"], "%Y-%m-%d"
            ).date()

            today = datetime.today().date()

            if alert_date > today:
                errors.append("Alert date cannot be in the future.")

        except ValueError:
            errors.append("Invalid alert date format. Use YYYY-MM-DD.")

    # STEP 4: Return validation result
    return {
        "valid": len(errors) == 0,
        "errors": errors
    }