package com.teleppapp.teleprompter.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.teleppapp.teleprompter.data.db.ScriptDao
import com.teleppapp.teleprompter.data.db.TeleDatabase
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): TeleDatabase =
        Room.databaseBuilder(context, TeleDatabase::class.java, "teleprompter.db").build()

    @Provides
    fun scriptDao(db: TeleDatabase): ScriptDao = db.scriptDao()
}
