from data_processing.pdf_extractor import extract_text_from_pdf
from data_processing.data_cleaner import process_extracted_text
def process_pdf(pdf_path):
    print("\nReading PDF...")
    # Extract text
    extracted_text = extract_text_from_pdf(pdf_path)
    print("PDF extraction completed.")
    # Clean and process text
    print("\nCleaning extracted data...")
    result = process_extracted_text(extracted_text)
    # Display results
    print("\n========== PROCESSING RESULT ==========")
    print("\nExtracted Batch Numbers:")
    if result["batch_numbers"]:
        for batch in result["batch_numbers"]:
            print("-", batch)
    else:
        print("No batch numbers identified.")
    print("\nProcessing completed successfully.")
    return result
if __name__ == "__main__":
    pdf_path = input(
        "\nEnter PDF file path: "
    ).strip().strip('"')
    try:
        result = process_pdf(pdf_path)
        with open(
            "processed_alert.txt",
            "w",
            encoding="utf-8"
        ) as file:
            file.write(result["cleaned_text"])
        print("\nProcessed text saved successfully!")
    except Exception as error:
        print("\nError:", error)