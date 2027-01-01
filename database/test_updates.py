from database import connect_db

connection = connect_db()
cursor = connection.cursor()

# Check database update history
cursor.execute("""
    SELECT
        update_id,
        version,
        last_updated,
        total_records
    FROM database_updates
    ORDER BY update_id DESC
""")

updates = cursor.fetchall()

print("\n========== DATABASE UPDATE HISTORY ==========")

if updates:

    for update in updates:
        print("\nUpdate ID:", update[0])
        print("Version:", update[1])
        print("Last Updated:", update[2])
        print("Total Records:", update[3])

else:
    print("No update history found.")

connection.close()