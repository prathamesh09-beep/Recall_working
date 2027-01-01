from database import connect_db
def create_tables():
    connection = connect_db()
    cursor = connection.cursor()
    cursor.execute("""
        CREATE TABLE IF NOT EXISTS medicine_alerts (
        alert_id INTEGER PRIMARY KEY AUTOINCREMENT,
        medicine_name TEXT NOT NULL,
        manufacturer TEXT,
        batch_number TEXT NOT NULL,
        reason TEXT,
        alert_date TEXT,
        source_url TEXT
        )
    """)
    cursor.execute("""
        CREATE TABLE IF NOT EXISTS database_updates (
        update_id INTEGER PRIMARY KEY AUTOINCREMENT,
        version TEXT,
        last_updated TEXT,
        total_records INTEGER
    )
    """)
    connection.commit()
    connection.close()
    print("Database tables created successfully!")
if __name__ == "__main__":
    create_tables()