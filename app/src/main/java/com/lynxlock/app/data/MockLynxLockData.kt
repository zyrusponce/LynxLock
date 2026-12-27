package com.lynxlock.app.data

import com.lynxlock.app.ui.model.BlockableApp
import com.lynxlock.app.ui.model.Reviewer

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

object MockLynxLockData {

    const val MAX_EMERGENCY_PASSES = 1
    const val EMERGENCY_PASS_RESET_LABEL = "Resets Monday"
    const val EMERGENCY_PASS_MIN_WORDS = 20
    const val EMERGENCY_PASS_WAIT_SECONDS = 60

    /** Eight mock installed apps that can be blocked. */
    val installedApps: List<BlockableApp> = listOf(
        BlockableApp("tiktok", "TikTok", "com.zhiliaoapp.musically", "TT", 2),
        BlockableApp("facebook", "Facebook", "com.facebook.katana", "FB", 0),
        BlockableApp("messenger", "Messenger", "com.facebook.orca", "MS", 1),
        BlockableApp("instagram", "Instagram", "com.instagram.android", "IG", 3),
        BlockableApp("youtube", "YouTube", "com.google.android.youtube", "YT", 0),
        BlockableApp("mobile-legends", "Mobile Legends", "com.mobile.legends", "ML", 2),
        BlockableApp("x", "X", "com.twitter.android", "X", 1),
        BlockableApp("shopee", "Shopee", "com.shopee.ph", "SP", 3),
    )

    /** Safety apps pinned as ALWAYS ALLOWED in every blocklist. */
    val safetyApps: List<BlockableApp> = listOf(
        BlockableApp("phone", "Phone / Dialer", "com.android.dialer", "PH", 0, alwaysAllowed = true),
        BlockableApp("sms", "SMS / Messages", "com.google.android.apps.messaging", "SM", 0, alwaysAllowed = true),
    )

    val defaultBlockedAppIds: Set<String> = setOf(
        "tiktok", "facebook", "messenger", "instagram", "youtube", "mobile-legends",
    )

    val reviewers: List<Reviewer> = listOf(
        ReviewerParser.buildReviewer(
            id = "sql",
            title = "BSIT — SQL Joins & Normalization",
            rawText = SQL_RAW,
            chunkSize = 5,
        ),
        ReviewerParser.buildReviewer(
            id = "os",
            title = "OS — Process Scheduling",
            rawText = OS_RAW,
            chunkSize = 7,
        ),
    )
}
