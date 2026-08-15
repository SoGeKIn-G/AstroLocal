package com.astrolocal.core.data.di

import android.content.Context
import androidx.room.Room
import com.astrolocal.core.data.db.AstroDatabase
import com.astrolocal.core.data.db.ProfileDao
import com.astrolocal.core.data.db.ReadingDao
import com.astrolocal.core.data.auth.AccountRepository
import com.astrolocal.core.data.auth.AuthProvider
import com.astrolocal.core.data.auth.FirebaseAuthProvider
import com.astrolocal.core.data.place.BundledPlaceResolver
import com.astrolocal.core.data.place.PlaceResolver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AstroDatabase =
        Room.databaseBuilder(context, AstroDatabase::class.java, AstroDatabase.NAME)
            .build()

    @Provides
    fun provideProfileDao(database: AstroDatabase): ProfileDao = database.profileDao()

    @Provides
    fun provideReadingDao(database: AstroDatabase): ReadingDao = database.readingDao()

    @Provides
    @Singleton
    fun providePlaceResolver(resolver: BundledPlaceResolver): PlaceResolver = resolver

    /**
     * Cloud accounts when Firebase is configured, device-local accounts otherwise.
     *
     * Chosen once at startup by asking Firebase whether it actually initialised, which only
     * happens if a google-services.json was bundled. The app therefore ships working, and
     * adding that file is the entire migration to real accounts.
     */
    @Provides
    @Singleton
    fun provideAuthProvider(
        firebase: FirebaseAuthProvider,
        local: AccountRepository,
    ): AuthProvider = if (firebase.isAvailable()) firebase else local
}
