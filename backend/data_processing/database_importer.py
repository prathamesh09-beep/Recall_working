from database import connect_db
from datetime import datetime


def import_alerts(alerts):

    connection = connect_db()
    cursor = connection.cursor()

    inserted_count = 0
    skipped_count = 0

    try:

        # STEP 1: Process incoming alert records
        for alert in alerts:

            cursor.execute("""
                SELECT alert_id FROM medicine_alerts
                WHERE UPPER(TRIM(batch_number)) = UPPER(TRIM(?))
                  AND UPPER(TRIM(medicine_name)) = UPPER(TRIM(?))
                  AND UPPER(TRIM(IFNULL(manufacturer, ''))) = UPPER(TRIM(?))
                  AND alert_date = ?
            """, (alert["batch_number"], alert["medicine_name"],
                  alert["manufacturer"], alert["alert_date"]))

            existing_record = cursor.fetchone()

            if existing_record:

                print(
                    "Already exists:",
                    alert["batch_number"]
                )

                skipped_count += 1
                continue

            # STEP 2: Insert new alert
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
            """, (
                alert["medicine_name"],
                alert["manufacturer"],
                alert["batch_number"],
                alert["reason"],
                alert["alert_date"],
                alert["source_url"]
            ))

            inserted_count += 1

        # STEP 3: Count total database records
        cursor.execute("""
            SELECT COUNT(*)
            FROM medicine_alerts
        """)

        total_records = cursor.fetchone()[0]

        # STEP 4: Generate update information
        update_time = datetime.now().strftime(
            "%Y-%m-%d %H:%M:%S"
        )

        version = "1.0"

        # STEP 5: Save database update history
        cursor.execute("""
            INSERT INTO database_updates
            (
                version,
                last_updated,
                total_records
            )
            VALUES (?, ?, ?)
        """, (
            version,
            update_time,
            total_records
        ))

        # STEP 6: Commit changes
        connection.commit()

        print("\nDatabase update successful!")

        print("Records inserted:", inserted_count)
        print("Records skipped:", skipped_count)
        print("Total database records:", total_records)
        print("Last updated:", update_time)
        print("Database version:", version)

    except Exception:

        connection.rollback()
        raise

    finally:

        connection.close()


if __name__ == "__main__":

    sample_alerts = [
        {
            "medicine_name": "Test Medicine D",
            "manufacturer": "Test Company D",
            "batch_number": "GH12345",
            "reason": "Fictional quality alert",
            "alert_date": "2026-12-04",
            "source_url": "Fictional test record"
        }
    ]

    import_alerts(sample_alerts)