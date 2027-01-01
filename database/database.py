import sqlite3
DATABASE_NAME = "recallcheck.db"
def connect_db():
    connection = sqlite3.connect(DATABASE_NAME)
    return connection