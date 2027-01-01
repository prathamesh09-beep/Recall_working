from data_processing.pdf_extractor import extract_text_from_pdf
from data_processing.data_cleaner import process_extracted_text, validate_alert
from data_processing.database_importer import import_alerts


def process_and_import_pdf(pdf_path, source_url):

    print("\nSTEP 1: Extracting PDF text...")

    extracted_text = extract_text_from_pdf(pdf_path)

    print("\n========== RAW EXTRACTED TEXT ==========")
    print(extracted_text)
    print("========================================")

    print("PDF extraction completed!")

    print("\nSTEP 2: Extracting medicine-alert details...")

    result = process_extracted_text(extracted_text)

    print("\nEXTRACTED FIELD DETAILS:")
    print("Medicine:", result["medicine_name"])
    print("Manufacturer:", result["manufacturer"])
    print("Batch:", result["batch_numbers"])
    print("Reason:", result["reason"])
    print("Alert Date:", result["alert_date"])

    if not result["batch_numbers"]:
        print("\nNo batch numbers found. Nothing imported.")
        return

    alerts = []

    for batch in result["batch_numbers"]:

        alert = {
            "medicine_name": result["medicine_name"],
            "manufacturer": result["manufacturer"],
            "batch_number": batch,
            "reason": result["reason"],
            "alert_date": result["alert_date"],
            "source_url": source_url
        }

        alerts.append(alert)

    print("\nSTEP 3: Validating extracted records...")

    for alert in alerts:

        validation = validate_alert(alert)

        if not validation["valid"]:

            print("\nVALIDATION FAILED!")

            for error in validation["errors"]:
                print("-", error)

            print("\nImport cancelled. Please review the PDF.")
            return

    print("\nAll records passed validation!")

    print("\nSTEP 4: Importing records into SQLite...")

    import_alerts(alerts)

    print("\nPDF processing and validation completed!")


if __name__ == "__main__":

    pdf_path = input("Enter PDF file path: ").strip().strip('"')

    source_url = input("Enter source reference: ").strip()

    process_and_import_pdf(pdf_path, source_url)