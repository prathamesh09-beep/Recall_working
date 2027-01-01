from database import connect_db
def insert_medicine(
    medicine_name,
    manufacturer,
    batch_number,
    reason,
    alert_date,
    source_url
):
    connection = connect_db()
    cursor = connection.cursor()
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
             medicine_name,
             manufacturer,
             batch_number,
             reason,
             alert_date,
             source_url
         ))
    connection.commit()
    connection.close()
    print("Medicine record inserted successfully!")