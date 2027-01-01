import sqlite3
# Connect directly to the database
connection = sqlite3.connect("recallcheck.db")
cursor = connection.cursor()
# Sample medicine records (fictional testing data)
medicines = [
    (
        "Medicine A",
        "Company X",
        "AB12345",
        "Sample quality alert",
        "2026-12-01",
        "Fictional test record"
    ),
    (
        "Medicine B",
        "Company Y",
        "CD45678",
        "Sample quality alert",
        "2026-12-02",
        "Fictional test record"
    ),
    (
        "Medicine C",
        "Company Z",
        "EF78901",
        "Sample quality alert",
        "2026-12-03",
        "Fictional test record"
    )
]
# Insert records without duplicating existing sample batches
for medicine in medicines:
    cursor.execute("""
        SELECT alert_id
        FROM medicine_alerts
        WHERE batch_number = ?
    """, (medicine[2],))
    if cursor.fetchone() is None:
        cursor.execute("""
            INSERT INTO medicine_alerts
            (
                medicine_name,
                manufacturer,
                batch_number,
                reason,
                alert_date,
                source_url
            )
            VALUES (?, ?, ?, ?, ?, ?)
        """, medicine)
        print("Medicine record inserted successfully!")
    else:
        print("Record already exists:", medicine[2])
connection.commit()
connection.close()
print("Sample data operation completed!")