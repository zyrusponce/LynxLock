package com.lynxlock.app.data

/** Seed reviewers and shared constants. User data lives in Room and DataStore. */
object MockLynxLockData {

    const val MAX_EMERGENCY_PASSES = 1
    const val EMERGENCY_PASS_RESET_LABEL = "Resets 7 days after use"
    const val EMERGENCY_PASS_MIN_WORDS = 20
    const val EMERGENCY_PASS_WAIT_SECONDS = 60

    /** Distractor packages pre-selected on first run when they are installed. */
    val KNOWN_DISTRACTOR_PACKAGES: Set<String> = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.facebook.orca",
        "com.instagram.android",
        "com.google.android.youtube",
        "com.twitter.android",
        "com.android.chrome",
        "com.mobile.legends",
        "com.shopee.ph",
    )

    val seedReviewers: List<SeedReviewer> = listOf(
        SeedReviewer(
            title = "BSIT — SQL Joins & Normalization",
            rawText = SQL_RAW,
            chunkSize = 5,
        ),
        SeedReviewer(
            title = "OS — Process Scheduling",
            rawText = OS_RAW,
            chunkSize = 7,
        ),
    )
}

data class SeedReviewer(
    val title: String,
    val rawText: String,
    val chunkSize: Int,
)

private const val SQL_RAW = """INNER JOIN - Returns only the rows where the join condition matches in both tables.
LEFT JOIN - Returns every row from the left table, plus matching rows from the right table; unmatched right columns are NULL.
RIGHT JOIN - Returns every row from the right table, plus matching rows from the left table; unmatched left columns are NULL.
FULL OUTER JOIN - Returns all rows from both tables and fills NULL where the other side has no match.
CROSS JOIN - Returns the Cartesian product: every row from the first table paired with every row from the second.
Primary Key - A column or set of columns that uniquely identifies each row and can never be NULL.
Foreign Key - A column that references the primary key of another table to enforce referential integrity.
First Normal Form (1NF) - Every column holds a single atomic value and there are no repeating groups.
Second Normal Form (2NF) - The table is in 1NF and every non-key column depends on the whole primary key, not part of it.
Third Normal Form (3NF) - The table is in 2NF and no non-key column depends on another non-key column."""

private const val OS_RAW = """Burst Time - Burst time is the total CPU time a process needs to finish execution.
Arrival Time - Arrival time is the moment a process enters the ready queue.
Turnaround Time - Turnaround time is the total time from arrival to completion: waiting time plus burst time.
Waiting Time - Waiting time is the total time a process spends waiting in the ready queue.
Response Time - Response time is the time from arrival until the process first gets the CPU.
First-Come, First-Served (FCFS) - A non-preemptive algorithm that runs processes in the order they arrive.
Round Robin - Round Robin is a preemptive algorithm that gives each process a fixed time quantum in circular order."""
