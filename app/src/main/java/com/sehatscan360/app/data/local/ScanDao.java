package com.sehatscan360.app.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface ScanDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(ScanEntity s);

    @Query("SELECT * FROM scans WHERE ownerUid = :uid AND deletedAt = 0 ORDER BY createdAt DESC")
    LiveData<List<ScanEntity>> observe(String uid);

    @Query("SELECT * FROM scans WHERE ownerUid = :uid AND deletedAt = 0 ORDER BY createdAt DESC LIMIT 3")
    LiveData<List<ScanEntity>> observeRecent(String uid);

    @Query("SELECT * FROM scans WHERE ownerUid = :uid AND deletedAt > 0 ORDER BY deletedAt DESC")
    LiveData<List<ScanEntity>> observeDeleted(String uid);

    @Query("DELETE FROM scans WHERE ownerUid = 'guest'")
    void purgeGuest();

    @Query("SELECT * FROM scans WHERE ownerUid = :uid AND deletedAt = 0 ORDER BY createdAt DESC")
    List<ScanEntity> allActive(String uid);

    @Query("SELECT * FROM scans WHERE ownerUid = :uid AND type = :type AND deletedAt = 0 ORDER BY createdAt DESC LIMIT 8")
    List<ScanEntity> recentOfType(String uid, String type);

    @Query("SELECT * FROM scans WHERE ownerUid = :uid AND syncState != 'SYNCED'")
    List<ScanEntity> pending(String uid);

    @Query("SELECT * FROM scans WHERE ownerUid = :uid AND syncState = 'SYNCED'")
    List<ScanEntity> allSynced(String uid);

    @Query("SELECT * FROM scans WHERE id = :id")
    ScanEntity get(String id);

    @Query("DELETE FROM scans WHERE id = :id")
    void purge(String id);

    @Query("DELETE FROM scans WHERE ownerUid = :uid")
    void purgeOwner(String uid);

    /** Moves guest scans into a new account so nothing is lost. */
    @Query("UPDATE scans SET ownerUid = :uid, syncState = 'PENDING' WHERE ownerUid = 'guest'")
    void adoptGuestScans(String uid);
}
