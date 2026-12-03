
import sqlite3

DATABASE_NAME = "kavach.db"

connection = sqlite3.connect(DATABASE_NAME)
cursor = connection.cursor()

cursor.execute("PRAGMA table_info(scan_history)")

existing_columns = [
    column[1] for column in cursor.fetchall()
]

if "verification_result" not in existing_columns:
    cursor.execute(
        "ALTER TABLE scan_history ADD COLUMN verification_result TEXT"
    )
    print("Added verification_result column.")

if "information_requirements" not in existing_columns:
    cursor.execute(
        "ALTER TABLE scan_history ADD COLUMN information_requirements TEXT"
    )
    print("Added information_requirements column.")

if "internship_role" not in existing_columns:
    cursor.execute(
        "ALTER TABLE scan_history ADD COLUMN internship_role VARCHAR(255)"
    )
    print("Added internship_role column.")

connection.commit()
connection.close()

print("KAVACH database updated successfully!")
