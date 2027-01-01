import pymupdf
import pytesseract
from PIL import Image
import os
import io
# Configure Tesseract OCR path


def extract_text_from_pdf(pdf_path):

    # STEP 1: Check whether PDF exists
    if not os.path.isfile(pdf_path):
        raise FileNotFoundError(
            f"PDF file not found: {pdf_path}"
        )

    # STEP 2: Open PDF
    try:
        document = pymupdf.open(pdf_path)

    except Exception as error:
        raise ValueError(
            f"Unable to open PDF: {error}"
        )

    extracted_text = ""

    try:

        # STEP 3: Check encryption
        if document.is_encrypted:
            raise ValueError(
                "This PDF is password protected."
            )

        # STEP 4: Process every page
        for page_number, page in enumerate(document):

            print(
                f"\nProcessing page {page_number + 1}..."
            )

            # Try normal text extraction first
            text = page.get_text("text", sort=True)

            # STEP 5: Use OCR if no selectable text exists
            if not text.strip():

                print("No selectable text found.")
                print("Starting OCR...")

                # Convert PDF page into an image
                pix = page.get_pixmap(
                    matrix=pymupdf.Matrix(2, 2),
                    alpha=False
                )

                image_bytes = pix.tobytes("png")

                image = Image.open(
                    io.BytesIO(image_bytes)
                )

                # Extract text using Tesseract
                text = pytesseract.image_to_string(
                    image,
                    config="--psm 6"
                )

                print("OCR completed!")

            else:
                print("Selectable text extracted successfully.")

            # STEP 6: Store page text
            extracted_text += (
                f"\n--- PAGE {page_number + 1} ---\n"
            )

            extracted_text += text

    finally:
        document.close()

    # STEP 7: Check extraction result
    if not extracted_text.strip():

        print("\nWarning: No text could be extracted.")

    return extracted_text


# STEP 8: Run independently
if __name__ == "__main__":

    pdf_path = input(
        "\nEnter the PDF file path: "
    ).strip().strip('"')

    try:

        result = extract_text_from_pdf(pdf_path)

        print("\n========== EXTRACTED TEXT ==========")

        print(result[:5000])

        # Save extracted text
        with open(
            "extracted_alerts.txt",
            "w",
            encoding="utf-8"
        ) as file:

            file.write(result)

        print(
            "\nExtracted text saved successfully!"
        )

    except Exception as error:

        print("\nError:", error)