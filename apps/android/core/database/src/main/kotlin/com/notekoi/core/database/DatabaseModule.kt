package com.notekoi.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): NoteKoiDatabase =
        Room.databaseBuilder(context, NoteKoiDatabase::class.java, "notekoi.db")
            .addMigrations(NoteKoiDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideDownloadedFileDao(db: NoteKoiDatabase): DownloadedFileDao = db.downloadedFileDao()

    @Provides
    fun provideReadingProgressDao(db: NoteKoiDatabase): ReadingProgressDao = db.readingProgressDao()
}
