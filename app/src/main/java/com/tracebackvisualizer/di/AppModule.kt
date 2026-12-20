package com.tracebackvisualizer.di

import android.content.Context
import androidx.room.Room
import com.tracebackvisualizer.data.analyzer.ChaquopyAnalysisEngine
import com.tracebackvisualizer.data.database.AnalysisDao
import com.tracebackvisualizer.data.database.TraceBackDatabase
import com.tracebackvisualizer.domain.analyzer.AnalysisEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import okhttp3.OkHttpClient

/** Application-wide bindings. Everything is constructed once and shared. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAnalysisEngine(): AnalysisEngine = ChaquopyAnalysisEngine()

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TraceBackDatabase =
        Room.databaseBuilder(context, TraceBackDatabase::class.java, "traceback.db")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideAnalysisDao(database: TraceBackDatabase): AnalysisDao = database.analysisDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()
}
