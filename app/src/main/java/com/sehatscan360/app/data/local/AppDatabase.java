package com.sehatscan360.app.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(entities = {ScanEntity.class}, version = 1, exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {
    /** Background threads for every database write, so the UI thread is never blocked. */
    public static final ExecutorService IO = Executors.newFixedThreadPool(2);
    private static volatile AppDatabase instance;

    public abstract ScanDao scanDao();

    public static AppDatabase get(Context c) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(c.getApplicationContext(),
                            AppDatabase.class, "sehat.db").build();
                }
            }
        }
        return instance;
    }
}
