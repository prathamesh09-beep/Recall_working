from database import connect_db
from rapidfuzz import fuzz
def verify_batch(scanned_batch):
    # STEP 1: Validate input
    if not scanned_batch or not scanned_batch.strip():
        return {
            "status": "INVALID_INPUT",
            "message": "Please enter a valid batch number."
        }
    scanned_batch = scanned_batch.strip().upper()
    # STEP 2: Connect to database
    connection = connect_db()
    try:
        cursor = connection.cursor()
        cursor.execute("""
            SELECT medicine_name,
                   manufacturer,
                   batch_number,
                   reason,
                   alert_date,
                   source_url
            FROM medicine_alerts
        """)
        records = cursor.fetchall()
    finally:
        connection.close()
    # STEP 3: Exact Matching
    for record in records:
        database_batch = (record[2] or "").strip().upper()
        if scanned_batch == database_batch:
            return {
                "status": "EXACT_MATCH",
                "medicine": record[0],
                "manufacturer": record[1],
                "batch_number": record[2],
                "reason": record[3],
                "alert_date": record[4],
                "source": record[5]
            }
    # STEP 4: Fuzzy Matching
    possible_matches = []
    for record in records:
        database_batch = (record[2] or "").strip().upper()
        # Ignore empty or very short batch numbers
        if len(database_batch) < 5:
            continue
        score = fuzz.ratio(
            scanned_batch,
            database_batch
        )
        if score >= 85:
            possible_matches.append({
                "medicine": record[0],
                "manufacturer": record[1],
                "batch_number": record[2],
                "similarity": score,
                "reason": record[3],
                "alert_date": record[4],
                "source": record[5]
            })
    # STEP 5: Return Possible Matches
    if possible_matches:
        possible_matches.sort(
            key=lambda x: x["similarity"],
            reverse=True
        )
        return {
            "status": "POSSIBLE_MATCH",
            "matches": possible_matches,
            "message": "Similar batch numbers found. Manual verification required."
        }
    # STEP 6: No Match
    return {
        "status": "NO_MATCH",
        "message": "No matching batch number found in the available alert database. This does not establish medicine safety."
    }