package com.sehatscan360.app.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** One scan stored on the phone. IDs are UUIDs so scans made offline never clash. */
@Entity(tableName = "scans", indices = {@Index("ownerUid")})
public class ScanEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    public String ownerUid;
    public String personId = "self";
    public String type;          // heart (cough, eyelid, voice come in Step 3)
    public long createdAt;
    public long updatedAt;
    public int quality;          // 0..100
    public String level;         // green, amber, red, none
    public String metricsJson;   // {"bpm":72,"hrvMs":41,"resting":true}
    public String note;
    public String waveformJson;  // up to 300 numbers
    public String syncState;     // PENDING, SYNCED, FAILED
    public long deletedAt;       // 0 = alive
}
